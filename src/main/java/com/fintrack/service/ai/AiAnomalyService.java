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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class AiAnomalyService {

    private static final Logger log = LoggerFactory.getLogger(AiAnomalyService.class);

    private final CurrentUserService currentUserService;
    private final AiAnomalyAlertRepository alertRepository;
    private final TransactionRepository transactionRepository;

    @Value("${app.ai.anomaly.std-dev-multiplier:2.5}")
    private double stdDevMultiplier;

    @Value("${app.ai.anomaly.category-spike-threshold:1.5}")
    private double categorySpikeThreshold;

    @Value("${app.ai.anomaly.min-transactions-for-baseline:5}")
    private int minTransactionsForBaseline;

    public AiAnomalyService(
            CurrentUserService currentUserService,
            AiAnomalyAlertRepository alertRepository,
            TransactionRepository transactionRepository
    ) {
        this.currentUserService = currentUserService;
        this.alertRepository = alertRepository;
        this.transactionRepository = transactionRepository;
    }

    public Page<AnomalyAlertResponse> getAnomalies(Boolean unreadOnly, Pageable pageable) {
        User user = currentUserService.getCurrentActiveUser();

        // Run detection scan to catch any newly created transactions
        detectAnomaliesForUser(user);

        Page<AiAnomalyAlert> page;
        if (Boolean.TRUE.equals(unreadOnly)) {
            page = alertRepository.findAllByUser_EmailAndIsReadOrderByAnomalyDateDescCreatedDesc(
                    user.getEmail(), false, pageable
            );
        } else {
            page = alertRepository.findAllByUser_EmailOrderByAnomalyDateDescCreatedDesc(
                    user.getEmail(), pageable
            );
        }

        return page.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public AnomalySummaryResponse getSummary() {
        User user = currentUserService.getCurrentActiveUser();

        long total = alertRepository.countByUser_Email(user.getEmail());
        long unread = alertRepository.countByUser_EmailAndIsRead(user.getEmail(), false);
        long critical = alertRepository.countByUser_EmailAndSeverity(user.getEmail(), AnomalySeverity.CRITICAL);
        long high = alertRepository.countByUser_EmailAndSeverity(user.getEmail(), AnomalySeverity.HIGH);
        long medium = alertRepository.countByUser_EmailAndSeverity(user.getEmail(), AnomalySeverity.MEDIUM);
        long low = alertRepository.countByUser_EmailAndSeverity(user.getEmail(), AnomalySeverity.LOW);

        Optional<AiAnomalyAlert> top = alertRepository.findTopByUser_EmailOrderByAnomalyDateDesc(user.getEmail());
        LocalDate latestDate = top.map(AiAnomalyAlert::getAnomalyDate).orElse(null);

        return AnomalySummaryResponse.builder()
                .totalAnomalies(total)
                .unreadCount(unread)
                .criticalCount(critical)
                .highCount(high)
                .mediumCount(medium)
                .lowCount(low)
                .latestAnomalyDate(latestDate)
                .build();
    }

    public AnomalyAlertResponse markAsRead(Long alertId) {
        User user = currentUserService.getCurrentActiveUser();
        AiAnomalyAlert alert = alertRepository.findByIdAndUser_Email(alertId, user.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Anomaly alert not found or access denied"
                ));

        alert.setRead(true);
        alert.onUpdate();
        AiAnomalyAlert saved = alertRepository.save(alert);
        return mapToResponse(saved);
    }

    public void detectAnomaliesForUser(User user) {
        LocalDate now = LocalDate.now();
        LocalDate lookbackStart = now.minusDays(90);

        List<Transaction> transactions = transactionRepository
                .findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                        user.getEmail(), TransactionType.EXPENSE, lookbackStart, now
                );

        if (transactions.size() < minTransactionsForBaseline) {
            log.debug("User {} has fewer than {} expense transactions; skipping statistical anomaly scan.",
                    user.getEmail(), minTransactionsForBaseline);
            return;
        }

        // 1. Unusually Large Transactions Detection (Z-Score)
        detectTransactionSpikes(user, transactions);

        // 2. Category Spending Spikes Detection
        detectCategorySpikes(user, transactions, now);
    }

    private void detectTransactionSpikes(User user, List<Transaction> transactions) {
        int n = transactions.size();
        double sum = 0.0;
        for (Transaction t : transactions) {
            sum += t.getAmount().doubleValue();
        }
        double mean = sum / n;

        double sumSquares = 0.0;
        for (Transaction t : transactions) {
            double diff = t.getAmount().doubleValue() - mean;
            sumSquares += diff * diff;
        }
        double stdDev = Math.sqrt(sumSquares / Math.max(1, n - 1));

        // Threshold = mean + multiplier * stdDev
        double threshold = mean + stdDevMultiplier * stdDev;

        for (Transaction t : transactions) {
            double amount = t.getAmount().doubleValue();
            if (amount > threshold && amount > mean * 1.5) {
                // Check duplicate
                boolean exists = alertRepository.existsByUser_EmailAndTransaction_IdAndType(
                        user.getEmail(), t.getId(), AnomalyType.TRANSACTION_SPIKE
                );
                if (!exists) {
                    double zScore = stdDev > 0 ? (amount - mean) / stdDev : 0.0;
                    AnomalySeverity severity = (zScore >= 4.0) ? AnomalySeverity.CRITICAL :
                            ((zScore >= 3.0) ? AnomalySeverity.HIGH : AnomalySeverity.MEDIUM);

                    String catName = t.getCategory() != null ? t.getCategory().getName() : "Uncategorized";
                    String desc = (t.getDescription() != null && !t.getDescription().isBlank())
                            ? t.getDescription()
                            : "Expense";

                    AiAnomalyAlert alert = new AiAnomalyAlert();
                    alert.setUser(user);
                    alert.setTransaction(t);
                    alert.setType(AnomalyType.TRANSACTION_SPIKE);
                    alert.setSeverity(severity);
                    alert.setTitle("Unusually High Transaction: " + desc);
                    alert.setDescription(String.format(
                            "Transaction of $%.2f exceeds your 90-day average ($%.2f) by %.1f standard deviations.",
                            amount, mean, zScore
                    ));
                    alert.setAmount(t.getAmount());
                    alert.setExpectedAmount(BigDecimal.valueOf(mean).setScale(2, RoundingMode.HALF_UP));
                    alert.setCategoryName(catName);
                    alert.setAnomalyDate(t.getTransactionDate());
                    alert.setRead(false);

                    alertRepository.save(alert);
                }
            }
        }
    }

    private void detectCategorySpikes(User user, List<Transaction> transactions, LocalDate now) {
        YearMonth currentMonth = YearMonth.from(now);
        YearMonth previousMonth1 = currentMonth.minusMonths(1);
        YearMonth previousMonth2 = currentMonth.minusMonths(2);
        YearMonth previousMonth3 = currentMonth.minusMonths(3);

        Map<String, BigDecimal> currentTotals = new HashMap<>();
        Map<String, List<BigDecimal>> historicalMonthTotals = new HashMap<>();

        for (Transaction t : transactions) {
            if (t.getCategory() == null) continue;
            String catName = t.getCategory().getName();
            YearMonth ym = YearMonth.from(t.getTransactionDate());

            if (ym.equals(currentMonth)) {
                currentTotals.merge(catName, t.getAmount(), BigDecimal::add);
            } else if (ym.equals(previousMonth1) || ym.equals(previousMonth2) || ym.equals(previousMonth3)) {
                historicalMonthTotals.computeIfAbsent(catName, k -> new ArrayList<>())
                        .add(t.getAmount());
            }
        }

        for (Map.Entry<String, BigDecimal> entry : currentTotals.entrySet()) {
            String catName = entry.getKey();
            BigDecimal currentAmount = entry.getValue();

            List<BigDecimal> pastAmounts = historicalMonthTotals.get(catName);
            if (pastAmounts != null && pastAmounts.size() >= 2) {
                BigDecimal sumPast = pastAmounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal avgPast = sumPast.divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);

                if (avgPast.compareTo(BigDecimal.valueOf(10.0)) > 0) { // filter out negligible baselines
                    BigDecimal spikeCutoff = avgPast.multiply(BigDecimal.valueOf(categorySpikeThreshold));
                    if (currentAmount.compareTo(spikeCutoff) > 0) {
                        LocalDate anomalyDate = currentMonth.atDay(1);
                        boolean exists = alertRepository.existsByUser_EmailAndTypeAndCategoryNameAndAnomalyDate(
                                user.getEmail(), AnomalyType.CATEGORY_SPIKE, catName, anomalyDate
                        );

                        if (!exists) {
                            double ratio = currentAmount.divide(avgPast, 2, RoundingMode.HALF_UP).doubleValue();
                            AnomalySeverity severity = (ratio >= 2.5) ? AnomalySeverity.HIGH : AnomalySeverity.MEDIUM;

                            AiAnomalyAlert alert = new AiAnomalyAlert();
                            alert.setUser(user);
                            alert.setType(AnomalyType.CATEGORY_SPIKE);
                            alert.setSeverity(severity);
                            alert.setTitle("Spending Spike in " + catName);
                            alert.setDescription(String.format(
                                    "Current month spending in %s ($%.2f) is %.1fx higher than your 3-month trailing average ($%.2f).",
                                    catName, currentAmount.doubleValue(), ratio, avgPast.doubleValue()
                            ));
                            alert.setAmount(currentAmount);
                            alert.setExpectedAmount(avgPast);
                            alert.setCategoryName(catName);
                            alert.setAnomalyDate(anomalyDate);
                            alert.setRead(false);

                            alertRepository.save(alert);
                        }
                    }
                }
            }
        }
    }

    private AnomalyAlertResponse mapToResponse(AiAnomalyAlert alert) {
        return AnomalyAlertResponse.builder()
                .id(alert.getId())
                .transactionId(alert.getTransaction() != null ? alert.getTransaction().getId() : null)
                .type(alert.getType().name())
                .severity(alert.getSeverity().name())
                .title(alert.getTitle())
                .description(alert.getDescription())
                .amount(alert.getAmount())
                .expectedAmount(alert.getExpectedAmount())
                .categoryName(alert.getCategoryName())
                .anomalyDate(alert.getAnomalyDate())
                .isRead(alert.isRead())
                .createdAt(alert.getCreated())
                .build();
    }
}

