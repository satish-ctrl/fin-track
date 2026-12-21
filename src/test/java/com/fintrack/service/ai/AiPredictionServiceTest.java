package com.fintrack.service.ai;

import com.fintrack.dto.ai.prediction.CategoryPredictionResponse;
import com.fintrack.dto.ai.prediction.MonthlyPredictionResponse;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.TransactionType;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiPredictionServiceTest {

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private AiPredictionService aiPredictionService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("test@fintrack.com");
        when(currentUserService.getCurrentActiveUser()).thenReturn(testUser);
    }

    @Test
    void shouldHandleInsufficientHistoricalDataCleanly() {
        // Less than 2 distinct historical months
        when(transactionRepository.findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                eq("test@fintrack.com"), eq(TransactionType.EXPENSE), any(), any()
        )).thenReturn(Collections.emptyList());

        MonthlyPredictionResponse response = aiPredictionService.predictMonthlyExpenses(1);

        assertNotNull(response);
        assertTrue(response.isInsufficientData());
        assertEquals("LOW", response.getPredictions().get(0).getConfidenceLevel());
        assertNotNull(response.getDisclaimer());
    }

    @Test
    void shouldForecastExpensesWithLinearRegressionWhenDataSufficient() {
        List<Transaction> transactions = new ArrayList<>();
        LocalDate baseDate = LocalDate.now().minusMonths(3);

        // Month 1: $1000
        Transaction t1 = new Transaction();
        t1.setTransactionDate(baseDate.plusMonths(1));
        t1.setAmount(BigDecimal.valueOf(1000));
        transactions.add(t1);

        // Month 2: $1200
        Transaction t2 = new Transaction();
        t2.setTransactionDate(baseDate.plusMonths(2));
        t2.setAmount(BigDecimal.valueOf(1200));
        transactions.add(t2);

        // Month 3: $1400
        Transaction t3 = new Transaction();
        t3.setTransactionDate(baseDate.plusMonths(3));
        t3.setAmount(BigDecimal.valueOf(1400));
        transactions.add(t3);

        when(transactionRepository.findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                eq("test@fintrack.com"), eq(TransactionType.EXPENSE), any(), any()
        )).thenReturn(transactions);

        MonthlyPredictionResponse response = aiPredictionService.predictMonthlyExpenses(2);

        assertNotNull(response);
        assertFalse(response.isInsufficientData());
        assertEquals(2, response.getPredictions().size());
        assertEquals("INCREASING", response.getTrendDirection());
        assertTrue(response.getPredictions().get(0).getPredictedExpense().compareTo(BigDecimal.valueOf(1300)) > 0);
    }

    @Test
    void shouldForecastCategoryExpenses() {
        Category cat = new Category();
        cat.setId(10L);
        cat.setName("Groceries");

        when(categoryRepository.findAllByUser_EmailOrderByNameAsc("test@fintrack.com"))
                .thenReturn(List.of(cat));

        Transaction t1 = new Transaction();
        t1.setCategory(cat);
        t1.setTransactionDate(LocalDate.now().minusMonths(2));
        t1.setAmount(BigDecimal.valueOf(300));

        Transaction t2 = new Transaction();
        t2.setCategory(cat);
        t2.setTransactionDate(LocalDate.now().minusMonths(1));
        t2.setAmount(BigDecimal.valueOf(350));

        when(transactionRepository.findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                eq("test@fintrack.com"), eq(TransactionType.EXPENSE), any(), any()
        )).thenReturn(List.of(t1, t2));

        CategoryPredictionResponse response = aiPredictionService.predictCategoryExpenses(null);

        assertNotNull(response);
        assertEquals(1, response.getPredictions().size());
        assertEquals("Groceries", response.getPredictions().get(0).getCategoryName());
    }
}

