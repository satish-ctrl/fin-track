package com.fintrack.service.ai;

import com.fintrack.dto.ai.insights.*;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountStatus;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.CategoryExpenseProjection;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.service.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AiInsightsService {

    private static final Logger log = LoggerFactory.getLogger(AiInsightsService.class);

    private final CurrentUserService currentUserService;
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AiClientService aiClientService;

    public AiInsightsService(
            CurrentUserService currentUserService,
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            AiClientService aiClientService
    ) {
        this.currentUserService = currentUserService;
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.aiClientService = aiClientService;
    }

    public FinancialSummaryResponse getFinancialSummary(String monthStr) {
        User user = currentUserService.getCurrentActiveUser();
        YearMonth yearMonth = parseYearMonth(monthStr);
        LocalDate fromDate = yearMonth.atDay(1);
        LocalDate toDate = yearMonth.atEndOfMonth();

        BigDecimal totalIncome = transactionRepository.sumAmountByTypeAndDateRange(
                user.getEmail(), TransactionType.INCOME, fromDate, toDate
        );
        if (totalIncome == null) totalIncome = BigDecimal.ZERO;

        BigDecimal totalExpense = transactionRepository.sumAmountByTypeAndDateRange(
                user.getEmail(), TransactionType.EXPENSE, fromDate, toDate
        );
        if (totalExpense == null) totalExpense = BigDecimal.ZERO;

        BigDecimal netSavings = totalIncome.subtract(totalExpense);

        Double savingsRate = 0.0;
        if (totalIncome.compareTo(BigDecimal.ZERO) > 0) {
            savingsRate = netSavings.divide(totalIncome, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .doubleValue();
        }

        List<CategoryExpenseProjection> categoryExpenses = transactionRepository.findCategoryWiseExpenses(
                user.getEmail(), TransactionType.EXPENSE, fromDate, toDate
        );
        String topCategory = (categoryExpenses != null && !categoryExpenses.isEmpty())
                ? categoryExpenses.get(0).getCategoryName()
                : "None";

        List<?> activeAccounts = accountRepository.findAllByUser_EmailAndStatus(
                user.getEmail(), AccountStatus.ACTIVE
        );
        int activeAccountsCount = activeAccounts != null ? activeAccounts.size() : 0;

        BigDecimal totalBalance = accountRepository.sumBalanceByUserEmailAndStatus(
                user.getEmail(), AccountStatus.ACTIVE
        );
        if (totalBalance == null) totalBalance = BigDecimal.ZERO;

        return FinancialSummaryResponse.builder()
                .period(yearMonth.toString())
                .totalIncome(totalIncome)
                .totalExpense(totalExpense)
                .netSavings(netSavings)
                .savingsRate(savingsRate)
                .topExpenseCategory(topCategory)
                .activeAccountsCount(activeAccountsCount)
                .totalBalance(totalBalance)
                .build();
    }

    public MonthlyInsightResponse getMonthlyComparison(String monthStr) {
        User user = currentUserService.getCurrentActiveUser();
        YearMonth currentYearMonth = parseYearMonth(monthStr);
        YearMonth prevYearMonth = currentYearMonth.minusMonths(1);

        LocalDate curStart = currentYearMonth.atDay(1);
        LocalDate curEnd = currentYearMonth.atEndOfMonth();
        LocalDate prevStart = prevYearMonth.atDay(1);
        LocalDate prevEnd = prevYearMonth.atEndOfMonth();

        BigDecimal curIncome = defaultZero(transactionRepository.sumAmountByTypeAndDateRange(
                user.getEmail(), TransactionType.INCOME, curStart, curEnd));
        BigDecimal curExpense = defaultZero(transactionRepository.sumAmountByTypeAndDateRange(
                user.getEmail(), TransactionType.EXPENSE, curStart, curEnd));
        BigDecimal curSavings = curIncome.subtract(curExpense);

        BigDecimal prevIncome = defaultZero(transactionRepository.sumAmountByTypeAndDateRange(
                user.getEmail(), TransactionType.INCOME, prevStart, prevEnd));
        BigDecimal prevExpense = defaultZero(transactionRepository.sumAmountByTypeAndDateRange(
                user.getEmail(), TransactionType.EXPENSE, prevStart, prevEnd));
        BigDecimal prevSavings = prevIncome.subtract(prevExpense);

        Double incomeChangePercent = calculatePercentageChange(prevIncome, curIncome);
        Double expenseChangePercent = calculatePercentageChange(prevExpense, curExpense);
        Double savingsChangePercent = calculatePercentageChange(prevSavings, curSavings);

        String spendingTrend = "STABLE";
        if (expenseChangePercent != null) {
            if (expenseChangePercent > 5.0) {
                spendingTrend = "INCREASED";
            } else if (expenseChangePercent < -5.0) {
                spendingTrend = "DECREASED";
            }
        }

        return MonthlyInsightResponse.builder()
                .currentMonth(currentYearMonth.toString())
                .previousMonth(prevYearMonth.toString())
                .currentIncome(curIncome)
                .currentExpense(curExpense)
                .currentSavings(curSavings)
                .previousIncome(prevIncome)
                .previousExpense(prevExpense)
                .previousSavings(prevSavings)
                .incomeChangePercent(incomeChangePercent)
                .expenseChangePercent(expenseChangePercent)
                .savingsChangePercent(savingsChangePercent)
                .spendingTrend(spendingTrend)
                .build();
    }

    public CategoryAnalysisResponse getCategoryAnalysis(String monthStr) {
        User user = currentUserService.getCurrentActiveUser();
        YearMonth yearMonth = parseYearMonth(monthStr);
        LocalDate fromDate = yearMonth.atDay(1);
        LocalDate toDate = yearMonth.atEndOfMonth();

        List<CategoryExpenseProjection> projections = transactionRepository.findCategoryWiseExpenses(
                user.getEmail(), TransactionType.EXPENSE, fromDate, toDate
        );

        BigDecimal totalExpense = defaultZero(transactionRepository.sumAmountByTypeAndDateRange(
                user.getEmail(), TransactionType.EXPENSE, fromDate, toDate));

        List<Transaction> expenseTransactions = transactionRepository
                .findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                        user.getEmail(), TransactionType.EXPENSE, fromDate, toDate
                );

        List<CategoryExpenseDetail> details = new ArrayList<>();
        if (projections != null) {
            for (CategoryExpenseProjection p : projections) {
                BigDecimal amount = p.getTotalExpense() != null ? p.getTotalExpense() : BigDecimal.ZERO;
                Double percentage = 0.0;
                if (totalExpense.compareTo(BigDecimal.ZERO) > 0) {
                    percentage = amount.divide(totalExpense, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100))
                            .doubleValue();
                }

                long count = expenseTransactions.stream()
                        .filter(t -> t.getCategory() != null && t.getCategory().getId().equals(p.getCategoryId()))
                        .count();

                details.add(CategoryExpenseDetail.builder()
                        .categoryId(p.getCategoryId())
                        .categoryName(p.getCategoryName())
                        .amount(amount)
                        .percentage(percentage)
                        .transactionCount(count)
                        .build());
            }
        }

        return CategoryAnalysisResponse.builder()
                .period(yearMonth.toString())
                .totalExpense(totalExpense)
                .categories(details)
                .build();
    }

    public PersonalizedRecommendationsResponse getPersonalizedRecommendations(String monthStr) {
        FinancialSummaryResponse summary = getFinancialSummary(monthStr);
        CategoryAnalysisResponse categories = getCategoryAnalysis(monthStr);

        boolean isAi = false;
        List<RecommendationItem> items = null;

        if (aiClientService.isAiAvailable()) {
            try {
                items = generateAiRecommendations(summary, categories);
                if (items != null && !items.isEmpty()) {
                    isAi = true;
                }
            } catch (Exception ex) {
                log.warn("Failed to generate AI recommendations, falling back to rule-based engine: {}", ex.getMessage());
            }
        }

        if (items == null || items.isEmpty()) {
            items = generateRuleBasedRecommendations(summary, categories);
        }

        return PersonalizedRecommendationsResponse.builder()
                .recommendations(items)
                .aiGenerated(isAi)
                .disclaimer("Recommendations are generated for educational and financial management assistance only.")
                .build();
    }

    private List<RecommendationItem> generateAiRecommendations(
            FinancialSummaryResponse summary,
            CategoryAnalysisResponse categories
    ) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("User Monthly Financial Summary for ").append(summary.getPeriod()).append(":\n");
        prompt.append("- Total Verified Income: $").append(summary.getTotalIncome()).append("\n");
        prompt.append("- Total Verified Expense: $").append(summary.getTotalExpense()).append("\n");
        prompt.append("- Net Savings: $").append(summary.getNetSavings()).append("\n");
        prompt.append("- Savings Rate: ").append(String.format("%.1f%%", summary.getSavingsRate())).append("\n");
        prompt.append("- Top Spending Category: ").append(summary.getTopExpenseCategory()).append("\n");
        prompt.append("- Category Breakdown:\n");
        for (CategoryExpenseDetail cat : categories.getCategories()) {
            prompt.append("  * ").append(cat.getCategoryName()).append(": $").append(cat.getAmount())
                    .append(" (").append(String.format("%.1f%%", cat.getPercentage())).append(")\n");
        }

        String systemPrompt = """
                You are a certified financial advisor assistant. Analyze the user's verified financial figures.
                Generate exactly 3 to 4 personalized, practical recommendations.
                Format your response strictly as lines of:
                TITLE | SUGGESTION | TYPE (SAVINGS, BUDGETING, or EXPENSE_REDUCTION) | PRIORITY (HIGH, MEDIUM, or LOW)
                Do not include markdown headers or bullet points. Use one recommendation per line.
                """;

        String completion = aiClientService.generateCompletion(systemPrompt, prompt.toString());
        List<RecommendationItem> result = new ArrayList<>();
        if (completion != null) {
            String[] lines = completion.split("\\r?\\n");
            for (String line : lines) {
                String[] parts = line.split("\\|");
                if (parts.length >= 4) {
                    result.add(RecommendationItem.builder()
                            .title(parts[0].trim())
                            .suggestion(parts[1].trim())
                            .type(parts[2].trim().toUpperCase())
                            .priority(parts[3].trim().toUpperCase())
                            .build());
                }
            }
        }
        return result;
    }

    private List<RecommendationItem> generateRuleBasedRecommendations(
            FinancialSummaryResponse summary,
            CategoryAnalysisResponse categories
    ) {
        List<RecommendationItem> list = new ArrayList<>();

        if (summary.getTotalExpense().compareTo(summary.getTotalIncome()) > 0
                && summary.getTotalIncome().compareTo(BigDecimal.ZERO) > 0) {
            list.add(RecommendationItem.builder()
                    .title("Deficit Spending Alert")
                    .suggestion("Your monthly expenses exceed your income by $"
                            + summary.getTotalExpense().subtract(summary.getTotalIncome())
                            + ". Prioritize curbing discretionary spending to balance your budget.")
                    .type("EXPENSE_REDUCTION")
                    .priority("HIGH")
                    .build());
        } else if (summary.getSavingsRate() < 20.0 && summary.getTotalIncome().compareTo(BigDecimal.ZERO) > 0) {
            list.add(RecommendationItem.builder()
                    .title("Increase Savings Buffer")
                    .suggestion("Your current savings rate is " + String.format("%.1f%%", summary.getSavingsRate())
                            + ". Aim for a target of at least 20% by setting aside savings at the start of the month.")
                    .type("SAVINGS")
                    .priority("MEDIUM")
                    .build());
        } else if (summary.getSavingsRate() >= 30.0) {
            list.add(RecommendationItem.builder()
                    .title("Strong Savings Momentum")
                    .suggestion("Excellent work maintaining a " + String.format("%.1f%%", summary.getSavingsRate())
                            + " savings rate! Consider allocating surplus funds toward emergency reserves or low-risk investments.")
                    .type("SAVINGS")
                    .priority("LOW")
                    .build());
        }

        if (categories.getCategories() != null && !categories.getCategories().isEmpty()) {
            CategoryExpenseDetail topCat = categories.getCategories().get(0);
            if (topCat.getPercentage() > 35.0) {
                list.add(RecommendationItem.builder()
                        .title("High Spending in " + topCat.getCategoryName())
                        .suggestion(topCat.getCategoryName() + " represents " + String.format("%.1f%%", topCat.getPercentage())
                                + " of total expenses ($" + topCat.getAmount()
                                + "). Review these transactions to identify potential subscription or recurring savings.")
                        .type("BUDGETING")
                        .priority("HIGH")
                        .build());
            }
        }

        list.add(RecommendationItem.builder()
                .title("50/30/20 Budgeting Rule")
                .suggestion("Structure your spending into 50% essential needs, 30% wants, and 20% savings and debt reduction for optimal long-term financial health.")
                .type("BUDGETING")
                .priority("MEDIUM")
                .build());

        return list;
    }

    private YearMonth parseYearMonth(String monthStr) {
        if (monthStr != null && !monthStr.isBlank()) {
            try {
                return YearMonth.parse(monthStr.trim());
            } catch (DateTimeParseException ignored) {
                log.debug("Invalid month format '{}', defaulting to current month", monthStr);
            }
        }
        return YearMonth.now();
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private Double calculatePercentageChange(BigDecimal previous, BigDecimal current) {
        if (previous == null || current == null) return null;
        if (previous.compareTo(BigDecimal.ZERO) == 0) {
            return current.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0;
        }
        BigDecimal diff = current.subtract(previous);
        return diff.divide(previous, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .doubleValue();
    }
}

