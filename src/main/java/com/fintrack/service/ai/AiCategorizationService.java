package com.fintrack.service.ai;

import com.fintrack.dto.ai.categorization.BatchCategorizationItem;
import com.fintrack.dto.ai.categorization.BatchCategorizationRequest;
import com.fintrack.dto.ai.categorization.BatchCategorizationResponse;
import com.fintrack.dto.ai.categorization.CategorizationSuggestRequest;
import com.fintrack.dto.ai.categorization.CategorizationSuggestResponse;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.service.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AiCategorizationService {

    private static final Logger log = LoggerFactory.getLogger(AiCategorizationService.class);

    private final CurrentUserService currentUserService;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final AiClientService aiClientService;

    // Keyword dictionary mapping common transaction keywords to concept tags
    private static final Map<String, List<String>> KEYWORD_CONCEPT_MAP = new LinkedHashMap<>();

    static {
        KEYWORD_CONCEPT_MAP.put("food", List.of("starbucks", "mcdonald", "burger", "pizza", "restaurant", "cafe", "dinner", "lunch", "coffee", "subway", "chipotle", "doordash", "ubereats"));
        KEYWORD_CONCEPT_MAP.put("groceries", List.of("walmart", "target", "grocery", "groceries", "supermarket", "costco", "trader joe", "kroger", "whole foods", "aldi", "market"));
        KEYWORD_CONCEPT_MAP.put("transportation", List.of("uber", "lyft", "taxi", "train", "flight", "metro", "bus", "fuel", "gas", "petrol", "parking", "toll", "airline", "transit"));
        KEYWORD_CONCEPT_MAP.put("utilities", List.of("electric", "water", "utility", "internet", "wifi", "bill", "energy", "power", "gas bill", "phone", "verizon", "att", "t-mobile"));
        KEYWORD_CONCEPT_MAP.put("entertainment", List.of("netflix", "spotify", "hulu", "disney", "cinema", "movie", "game", "steam", "playstation", "xbox", "theatre", "concert"));
        KEYWORD_CONCEPT_MAP.put("shopping", List.of("amazon", "ebay", "shopping", "clothes", "apparel", "shoes", "zara", "h&m", "nike", "best buy", "mall"));
        KEYWORD_CONCEPT_MAP.put("health", List.of("doctor", "pharmacy", "medical", "hospital", "dentist", "medicine", "health", "cvs", "walgreens", "clinic", "gym", "fitness"));
        KEYWORD_CONCEPT_MAP.put("housing", List.of("rent", "mortgage", "apartment", "lease", "landlord", "hoa", "maintenance"));
        KEYWORD_CONCEPT_MAP.put("income", List.of("salary", "payroll", "dividend", "interest", "bonus", "stipend", "paycheck", "deposit"));
    }

    public AiCategorizationService(
            CurrentUserService currentUserService,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            AiClientService aiClientService
    ) {
        this.currentUserService = currentUserService;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.aiClientService = aiClientService;
    }

    public CategorizationSuggestResponse suggestCategory(CategorizationSuggestRequest request) {
        User user = currentUserService.getCurrentActiveUser();
        List<Category> userCategories = categoryRepository.findAllByUser_EmailOrderByNameAsc(user.getEmail());

        if (userCategories.isEmpty()) {
            return CategorizationSuggestResponse.builder()
                    .description(request.getDescription())
                    .suggestedCategoryId(null)
                    .suggestedCategoryName(null)
                    .confidence(0.0)
                    .source("NONE")
                    .build();
        }

        // Try AI first if available
        if (aiClientService.isAiAvailable()) {
            try {
                CategorizationSuggestResponse aiResponse = suggestCategoryWithAi(request.getDescription(), userCategories);
                if (aiResponse != null && aiResponse.getSuggestedCategoryId() != null) {
                    return aiResponse;
                }
            } catch (Exception ex) {
                log.warn("AI categorization failed, falling back to rule-based engine: {}", ex.getMessage());
            }
        }

        // Rule-based fallback
        return suggestCategoryRuleBased(request.getDescription(), user.getEmail(), userCategories);
    }

    public BatchCategorizationResponse suggestBatch(BatchCategorizationRequest request) {
        User user = currentUserService.getCurrentActiveUser();
        List<Category> userCategories = categoryRepository.findAllByUser_EmailOrderByNameAsc(user.getEmail());

        List<CategorizationSuggestResponse> suggestions = new ArrayList<>();
        if (request.getItems() != null) {
            for (BatchCategorizationItem item : request.getItems()) {
                CategorizationSuggestRequest req = CategorizationSuggestRequest.builder()
                        .description(item.getDescription())
                        .amount(item.getAmount())
                        .build();

                // For batch, use rule-based matching with AI fallback if needed to optimize speed & token usage
                CategorizationSuggestResponse resp;
                if (userCategories.isEmpty()) {
                    resp = CategorizationSuggestResponse.builder()
                            .description(item.getDescription())
                            .suggestedCategoryId(null)
                            .suggestedCategoryName(null)
                            .confidence(0.0)
                            .source("NONE")
                            .build();
                } else {
                    resp = suggestCategory(req);
                }
                suggestions.add(resp);
            }
        }

        return BatchCategorizationResponse.builder()
                .totalProcessed(suggestions.size())
                .suggestions(suggestions)
                .build();
    }

    private CategorizationSuggestResponse suggestCategoryWithAi(String description, List<Category> userCategories) {
        String categoryNames = userCategories.stream()
                .map(Category::getName)
                .collect(Collectors.joining(", "));

        String systemPrompt = """
                You are a smart personal expense categorization engine.
                Choose the single best category for the given transaction description strictly from the provided available categories.
                Format your response strictly as:
                CATEGORY_NAME | CONFIDENCE (a decimal between 0.0 and 1.0)
                If none fit reasonably, output:
                NONE | 0.0
                """;

        String userPrompt = "Transaction Description: \"" + description + "\"\nAvailable Categories: " + categoryNames;

        String completion = aiClientService.generateCompletion(systemPrompt, userPrompt);
        if (completion != null && completion.contains("|")) {
            String[] parts = completion.split("\\|");
            String suggestedName = parts[0].trim();
            double confidence = 0.5;
            try {
                confidence = Double.parseDouble(parts[1].trim());
            } catch (NumberFormatException ignored) {}

            for (Category c : userCategories) {
                if (c.getName().equalsIgnoreCase(suggestedName)) {
                    return CategorizationSuggestResponse.builder()
                            .description(description)
                            .suggestedCategoryId(c.getId())
                            .suggestedCategoryName(c.getName())
                            .confidence(Math.min(1.0, Math.max(0.0, confidence)))
                            .source("AI")
                            .build();
                }
            }
        }

        return null;
    }

    private CategorizationSuggestResponse suggestCategoryRuleBased(
            String description,
            String userEmail,
            List<Category> userCategories
    ) {
        String cleanDesc = description.trim().toLowerCase(Locale.ROOT);

        // 1. Check historical transactions for the user
        List<Transaction> pastTransactions = transactionRepository
                .findTop20ByUser_EmailOrderByTransactionDateDescIdDesc(userEmail);

        for (Transaction t : pastTransactions) {
            if (t.getCategory() != null && t.getDescription() != null) {
                String pastDesc = t.getDescription().trim().toLowerCase(Locale.ROOT);
                boolean directMatch = pastDesc.contains(cleanDesc) || cleanDesc.contains(pastDesc);
                boolean tokenMatch = false;
                if (!directMatch) {
                    Set<String> queryWords = Arrays.stream(cleanDesc.split("[^a-zA-Z0-9]+"))
                            .filter(w -> w.length() >= 3)
                            .collect(Collectors.toSet());
                    Set<String> pastWords = Arrays.stream(pastDesc.split("[^a-zA-Z0-9]+"))
                            .filter(w -> w.length() >= 3)
                            .collect(Collectors.toSet());
                    tokenMatch = queryWords.stream().anyMatch(pastWords::contains);
                }

                if (directMatch || tokenMatch) {
                    // Match category against userCategories
                    for (Category c : userCategories) {
                        if (c.getId().equals(t.getCategory().getId())) {
                            return CategorizationSuggestResponse.builder()
                                    .description(description)
                                    .suggestedCategoryId(c.getId())
                                    .suggestedCategoryName(c.getName())
                                    .confidence(0.90)
                                    .source("RULE_BASED")
                                    .build();
                        }
                    }
                }
            }
        }

        // 2. Keyword heuristic mapping
        for (Map.Entry<String, List<String>> entry : KEYWORD_CONCEPT_MAP.entrySet()) {
            String concept = entry.getKey();
            List<String> keywords = entry.getValue();

            boolean matchesKeyword = keywords.stream().anyMatch(cleanDesc::contains);
            if (matchesKeyword) {
                // Find user category that matches concept or any of the keywords
                for (Category c : userCategories) {
                    String catLower = c.getName().toLowerCase(Locale.ROOT);
                    if (catLower.contains(concept) || concept.contains(catLower)
                            || keywords.stream().anyMatch(catLower::contains)) {
                        return CategorizationSuggestResponse.builder()
                                .description(description)
                                .suggestedCategoryId(c.getId())
                                .suggestedCategoryName(c.getName())
                                .confidence(0.75)
                                .source("RULE_BASED")
                                .build();
                    }
                }
            }
        }

        // 3. Category Name Direct Substring Match
        for (Category c : userCategories) {
            String catLower = c.getName().toLowerCase(Locale.ROOT);
            if (cleanDesc.contains(catLower) || catLower.contains(cleanDesc)) {
                return CategorizationSuggestResponse.builder()
                        .description(description)
                        .suggestedCategoryId(c.getId())
                        .suggestedCategoryName(c.getName())
                        .confidence(0.60)
                        .source("RULE_BASED")
                        .build();
            }
        }

        // Fallback: Default to first category with low confidence
        Category defaultCategory = userCategories.get(0);
        return CategorizationSuggestResponse.builder()
                .description(description)
                .suggestedCategoryId(defaultCategory.getId())
                .suggestedCategoryName(defaultCategory.getName())
                .confidence(0.30)
                .source("RULE_BASED")
                .build();
    }
}
