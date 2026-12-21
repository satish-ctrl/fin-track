package com.fintrack.service.ai;

import com.fintrack.dto.ai.anomaly.AnomalyAlertResponse;
import com.fintrack.dto.ai.anomaly.AnomalySummaryResponse;
import com.fintrack.entity.AiAnomalyAlert;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.AnomalySeverity;
import com.fintrack.enums.AnomalyType;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.AiAnomalyAlertRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.service.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiAnomalyServiceTest {

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private AiAnomalyAlertRepository alertRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private AiAnomalyService aiAnomalyService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("test@fintrack.com");
        lenient().when(currentUserService.getCurrentActiveUser()).thenReturn(testUser);

        ReflectionTestUtils.setField(aiAnomalyService, "stdDevMultiplier", 2.5);
        ReflectionTestUtils.setField(aiAnomalyService, "categorySpikeThreshold", 1.5);
        ReflectionTestUtils.setField(aiAnomalyService, "minTransactionsForBaseline", 5);
    }

    @Test
    void shouldDetectUnusuallyLargeTransactionSpike() {
        List<Transaction> transactions = new ArrayList<>();
        // 9 normal transactions of $50
        for (long i = 1; i <= 9; i++) {
            Transaction t = new Transaction();
            t.setId(i);
            t.setAmount(BigDecimal.valueOf(50.00));
            t.setTransactionDate(LocalDate.now().minusDays(i));
            transactions.add(t);
        }
        // 1 extreme transaction of $2000
        Transaction extremeTx = new Transaction();
        extremeTx.setId(99L);
        extremeTx.setAmount(BigDecimal.valueOf(2000.00));
        extremeTx.setTransactionDate(LocalDate.now());
        extremeTx.setDescription("Luxury purchase");
        transactions.add(extremeTx);

        when(transactionRepository.findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                eq("test@fintrack.com"), eq(TransactionType.EXPENSE), any(), any()
        )).thenReturn(transactions);

        when(alertRepository.existsByUser_EmailAndTransaction_IdAndType("test@fintrack.com", 99L, AnomalyType.TRANSACTION_SPIKE))
                .thenReturn(false);

        aiAnomalyService.detectAnomaliesForUser(testUser);

        verify(alertRepository, atLeastOnce()).save(any(AiAnomalyAlert.class));
    }

    @Test
    void shouldPreventDuplicateAlertCreation() {
        List<Transaction> transactions = new ArrayList<>();
        for (long i = 1; i <= 9; i++) {
            Transaction t = new Transaction();
            t.setId(i);
            t.setAmount(BigDecimal.valueOf(50.00));
            t.setTransactionDate(LocalDate.now().minusDays(i));
            transactions.add(t);
        }
        Transaction extremeTx = new Transaction();
        extremeTx.setId(99L);
        extremeTx.setAmount(BigDecimal.valueOf(2000.00));
        extremeTx.setTransactionDate(LocalDate.now());
        transactions.add(extremeTx);

        when(transactionRepository.findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                anyString(), any(), any(), any()
        )).thenReturn(transactions);

        // Alert already exists!
        when(alertRepository.existsByUser_EmailAndTransaction_IdAndType("test@fintrack.com", 99L, AnomalyType.TRANSACTION_SPIKE))
                .thenReturn(true);

        aiAnomalyService.detectAnomaliesForUser(testUser);

        verify(alertRepository, never()).save(any(AiAnomalyAlert.class));
    }

    @Test
    void shouldSkipDetectionWhenInsufficientTransactions() {
        // Less than 5 transactions
        when(transactionRepository.findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                anyString(), any(), any(), any()
        )).thenReturn(List.of(new Transaction()));

        aiAnomalyService.detectAnomaliesForUser(testUser);

        verify(alertRepository, never()).save(any());
    }

    @Test
    void shouldMarkAlertAsReadForOwner() {
        AiAnomalyAlert alert = new AiAnomalyAlert();
        alert.setId(5L);
        alert.setUser(testUser);
        alert.setType(AnomalyType.TRANSACTION_SPIKE);
        alert.setSeverity(AnomalySeverity.HIGH);
        alert.setTitle("Alert 5");
        alert.setDescription("Desc");
        alert.setAnomalyDate(LocalDate.now());
        alert.setRead(false);

        when(alertRepository.findByIdAndUser_Email(5L, "test@fintrack.com"))
                .thenReturn(Optional.of(alert));
        when(alertRepository.save(any(AiAnomalyAlert.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AnomalyAlertResponse response = aiAnomalyService.markAsRead(5L);

        assertNotNull(response);
        assertTrue(response.isRead());
    }

    @Test
    void shouldDenyMarkAsReadForNonOwner() {
        when(alertRepository.findByIdAndUser_Email(999L, "test@fintrack.com"))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () ->
                aiAnomalyService.markAsRead(999L));
    }
}
