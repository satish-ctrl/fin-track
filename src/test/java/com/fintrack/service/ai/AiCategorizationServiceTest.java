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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiCategorizationServiceTest {

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AiClientService aiClientService;

    @InjectMocks
    private AiCategorizationService aiCategorizationService;

    private User testUser;
    private Category foodCategory;
    private Category transportCategory;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("test@fintrack.com");
        when(currentUserService.getCurrentActiveUser()).thenReturn(testUser);

        foodCategory = new Category();
        foodCategory.setId(101L);
        foodCategory.setName("Food & Dining");

        transportCategory = new Category();
        transportCategory.setId(102L);
        transportCategory.setName("Transportation");
    }

    @Test
    void shouldSuggestCategoryFromHistoricalTransactions() {
        when(categoryRepository.findAllByUser_EmailOrderByNameAsc("test@fintrack.com"))
                .thenReturn(List.of(foodCategory, transportCategory));
        when(aiClientService.isAiAvailable()).thenReturn(false);

        Transaction pastTx = new Transaction();
        pastTx.setDescription("Starbucks coffee");
        pastTx.setCategory(foodCategory);

        when(transactionRepository.findTop20ByUser_EmailOrderByTransactionDateDescIdDesc("test@fintrack.com"))
                .thenReturn(List.of(pastTx));

        CategorizationSuggestRequest request = CategorizationSuggestRequest.builder()
                .description("Starbucks store #123")
                .amount(BigDecimal.valueOf(5.75))
                .build();

        CategorizationSuggestResponse response = aiCategorizationService.suggestCategory(request);

        assertNotNull(response);
        assertEquals(101L, response.getSuggestedCategoryId());
        assertEquals("Food & Dining", response.getSuggestedCategoryName());
        assertEquals("RULE_BASED", response.getSource());
        assertTrue(response.getConfidence() >= 0.85);
    }

    @Test
    void shouldSuggestCategoryUsingKeywordHeuristics() {
        when(categoryRepository.findAllByUser_EmailOrderByNameAsc("test@fintrack.com"))
                .thenReturn(List.of(foodCategory, transportCategory));
        when(aiClientService.isAiAvailable()).thenReturn(false);
        when(transactionRepository.findTop20ByUser_EmailOrderByTransactionDateDescIdDesc("test@fintrack.com"))
                .thenReturn(Collections.emptyList());

        CategorizationSuggestRequest request = CategorizationSuggestRequest.builder()
                .description("Uber trip downtown")
                .amount(BigDecimal.valueOf(24.50))
                .build();

        CategorizationSuggestResponse response = aiCategorizationService.suggestCategory(request);

        assertNotNull(response);
        assertEquals(102L, response.getSuggestedCategoryId());
        assertEquals("Transportation", response.getSuggestedCategoryName());
        assertEquals("RULE_BASED", response.getSource());
    }

    @Test
    void shouldSuggestCategoryUsingAiWhenAvailable() {
        when(categoryRepository.findAllByUser_EmailOrderByNameAsc("test@fintrack.com"))
                .thenReturn(List.of(foodCategory, transportCategory));
        when(aiClientService.isAiAvailable()).thenReturn(true);
        when(aiClientService.generateCompletion(anyString(), anyString()))
                .thenReturn("Food & Dining | 0.95");

        CategorizationSuggestRequest request = CategorizationSuggestRequest.builder()
                .description("Artisan bistro burger lunch")
                .amount(BigDecimal.valueOf(18.00))
                .build();

        CategorizationSuggestResponse response = aiCategorizationService.suggestCategory(request);

        assertNotNull(response);
        assertEquals(101L, response.getSuggestedCategoryId());
        assertEquals("Food & Dining", response.getSuggestedCategoryName());
        assertEquals(0.95, response.getConfidence());
        assertEquals("AI", response.getSource());
    }

    @Test
    void shouldHandleBatchCategorization() {
        when(categoryRepository.findAllByUser_EmailOrderByNameAsc("test@fintrack.com"))
                .thenReturn(List.of(foodCategory, transportCategory));
        when(aiClientService.isAiAvailable()).thenReturn(false);

        BatchCategorizationRequest batchRequest = BatchCategorizationRequest.builder()
                .items(List.of(
                        BatchCategorizationItem.builder().id("1").description("Subway lunch").amount(BigDecimal.valueOf(12)).build(),
                        BatchCategorizationItem.builder().id("2").description("Gas petrol station").amount(BigDecimal.valueOf(45)).build()
                ))
                .build();

        BatchCategorizationResponse response = aiCategorizationService.suggestBatch(batchRequest);

        assertNotNull(response);
        assertEquals(2, response.getTotalProcessed());
        assertEquals(2, response.getSuggestions().size());
    }
}

