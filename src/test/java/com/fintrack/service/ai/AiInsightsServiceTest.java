package com.fintrack.service.ai;

import com.fintrack.dto.ai.insights.CategoryAnalysisResponse;
import com.fintrack.dto.ai.insights.FinancialSummaryResponse;
import com.fintrack.dto.ai.insights.MonthlyInsightResponse;
import com.fintrack.dto.ai.insights.PersonalizedRecommendationsResponse;
import com.fintrack.entity.Account;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountStatus;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.CategoryExpenseProjection;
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
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiInsightsServiceTest {

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AiClientService aiClientService;

    @InjectMocks
    private AiInsightsService aiInsightsService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("test@fintrack.com");
        testUser.setUsername("testuser");
        when(currentUserService.getCurrentActiveUser()).thenReturn(testUser);
    }

    @Test
    void shouldCalculateAccurateFinancialSummary() {
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 30);

        when(transactionRepository.sumAmountByTypeAndDateRange(eq("test@fintrack.com"), eq(TransactionType.INCOME), any(), any()))
                .thenReturn(BigDecimal.valueOf(5000.00));
        when(transactionRepository.sumAmountByTypeAndDateRange(eq("test@fintrack.com"), eq(TransactionType.EXPENSE), any(), any()))
                .thenReturn(BigDecimal.valueOf(3000.00));

        CategoryExpenseProjection proj = mock(CategoryExpenseProjection.class);
        when(proj.getCategoryName()).thenReturn("Food & Dining");
        when(transactionRepository.findCategoryWiseExpenses(eq("test@fintrack.com"), eq(TransactionType.EXPENSE), any(), any()))
                .thenReturn(List.of(proj));

        Account acc = new Account();
        when(accountRepository.findAllByUser_EmailAndStatus("test@fintrack.com", AccountStatus.ACTIVE))
                .thenReturn(List.of(acc));
        when(accountRepository.sumBalanceByUserEmailAndStatus("test@fintrack.com", AccountStatus.ACTIVE))
                .thenReturn(BigDecimal.valueOf(12000.00));

        FinancialSummaryResponse summary = aiInsightsService.getFinancialSummary("2026-11");

        assertNotNull(summary);
        assertEquals(BigDecimal.valueOf(5000.00), summary.getTotalIncome());
        assertEquals(BigDecimal.valueOf(3000.00), summary.getTotalExpense());
        assertEquals(BigDecimal.valueOf(2000.00), summary.getNetSavings());
        assertEquals(40.0, summary.getSavingsRate());
        assertEquals("Food & Dining", summary.getTopExpenseCategory());
        assertEquals(1, summary.getActiveAccountsCount());
        assertEquals(BigDecimal.valueOf(12000.00), summary.getTotalBalance());
    }

    @Test
    void shouldCalculateMonthOverMonthComparison() {
        when(transactionRepository.sumAmountByTypeAndDateRange(eq("test@fintrack.com"), eq(TransactionType.INCOME), any(), any()))
                .thenReturn(BigDecimal.valueOf(4000.00));
        when(transactionRepository.sumAmountByTypeAndDateRange(eq("test@fintrack.com"), eq(TransactionType.EXPENSE), any(), any()))
                .thenReturn(BigDecimal.valueOf(2000.00));

        MonthlyInsightResponse insight = aiInsightsService.getMonthlyComparison("2026-11");

        assertNotNull(insight);
        assertEquals("2026-11", insight.getCurrentMonth());
        assertEquals("2026-10", insight.getPreviousMonth());
        assertEquals("STABLE", insight.getSpendingTrend());
    }

    @Test
    void shouldFallbackToRuleBasedRecommendationsWhenAiUnavailable() {
        when(transactionRepository.sumAmountByTypeAndDateRange(anyString(), any(), any(), any()))
                .thenReturn(BigDecimal.valueOf(1000.00));
        when(accountRepository.findAllByUser_EmailAndStatus(anyString(), any()))
                .thenReturn(Collections.emptyList());
        when(accountRepository.sumBalanceByUserEmailAndStatus(anyString(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(transactionRepository.findCategoryWiseExpenses(anyString(), any(), any(), any()))
                .thenReturn(Collections.emptyList());

        when(aiClientService.isAiAvailable()).thenReturn(false);

        PersonalizedRecommendationsResponse response = aiInsightsService.getPersonalizedRecommendations("2026-11");

        assertNotNull(response);
        assertFalse(response.isAiGenerated());
        assertFalse(response.getRecommendations().isEmpty());
    }
}

