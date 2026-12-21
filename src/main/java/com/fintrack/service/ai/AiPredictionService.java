package com.fintrack.service.ai;

import com.fintrack.dto.ai.prediction.*;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.service.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AiPredictionService {

    private final CurrentUserService currentUserService;
    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;

    public AiPredictionService(
            CurrentUserService currentUserService,
            TransactionRepository transactionRepository,
            CategoryRepository categoryRepository
    ) {
        this.currentUserService = currentUserService;
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
    }

    public MonthlyPredictionResponse predictMonthlyExpenses(Integer monthsAhead) {
        int forecastMonths = (monthsAhead != null && monthsAhead >= 1 && monthsAhead <= 6) ? monthsAhead : 1;
        User user = currentUserService.getCurrentActiveUser();

        YearMonth currentYearMonth = YearMonth.now();
        LocalDate startDate = currentYearMonth.minusMonths(12).atDay(1);
        LocalDate endDate = currentYearMonth.atEndOfMonth();

        List<Transaction> transactions = transactionRepository
                .findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                        user.getEmail(), TransactionType.EXPENSE, startDate, endDate
                );

        // Group expenses by YearMonth
        Map<YearMonth, BigDecimal> monthlyTotals = new TreeMap<>();
        for (Transaction t : transactions) {
            YearMonth ym = YearMonth.from(t.getTransactionDate());
            monthlyTotals.merge(ym, t.getAmount(), BigDecimal::add);
        }

        // Insufficient data handling: < 2 distinct historical months
        if (monthlyTotals.size() < 2) {
            BigDecimal baseline = monthlyTotals.values().stream()
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (!monthlyTotals.isEmpty()) {
                baseline = baseline.divide(BigDecimal.valueOf(monthlyTotals.size()), 2, RoundingMode.HALF_UP);
            }

            List<MonthlyPredictionItem> items = new ArrayList<>();
            for (int i = 1; i <= forecastMonths; i++) {
                YearMonth target = currentYearMonth.plusMonths(i);
                items.add(MonthlyPredictionItem.builder()
                        .targetMonth(target.toString())
                        .predictedExpense(baseline)
                        .lowerBound(baseline.multiply(BigDecimal.valueOf(0.8)).setScale(2, RoundingMode.HALF_UP))
                        .upperBound(baseline.multiply(BigDecimal.valueOf(1.2)).setScale(2, RoundingMode.HALF_UP))
                        .confidenceLevel("LOW")
                        .build());
            }

            return MonthlyPredictionResponse.builder()
                    .forecastPeriod(currentYearMonth.plusMonths(1) + " to " + currentYearMonth.plusMonths(forecastMonths))
                    .historicalMonthlyAverage(baseline)
                    .trendDirection("STABLE")
                    .predictions(items)
                    .methodology("Baseline average fallback due to insufficient historical periods.")
                    .insufficientData(true)
                    .message("At least 2 months of historical transaction data are required for statistical forecasting. Baseline estimates provided.")
                    .disclaimer("Statistical forecasts are mathematical estimates and not guaranteed financial outcomes.")
                    .build();
        }

        // Linear Regression Forecasting
        List<YearMonth> sortedMonths = new ArrayList<>(monthlyTotals.keySet());
        int n = sortedMonths.size();
        double sumX = 0;
        double sumY = 0;
        double sumXY = 0;
        double sumX2 = 0;

        double[] yVals = new double[n];
        for (int i = 0; i < n; i++) {
            double x = i + 1;
            double y = monthlyTotals.get(sortedMonths.get(i)).doubleValue();
            yVals[i] = y;
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumX2 += x * x;
        }

        double meanX = sumX / n;
        double meanY = sumY / n;
        double slope = (sumXY - sumX * sumY / n) / (sumX2 - sumX * sumX / n);
        if (Double.isNaN(slope)) slope = 0.0;
        double intercept = meanY - slope * meanX;

        // Calculate residual standard deviation for prediction intervals
        double sumSquaredResiduals = 0;
        for (int i = 0; i < n; i++) {
            double expected = slope * (i + 1) + intercept;
            double diff = yVals[i] - expected;
            sumSquaredResiduals += diff * diff;
        }
        double stdDev = Math.sqrt(sumSquaredResiduals / Math.max(1, n - 1));

        String trendDirection = "STABLE";
        if (Math.abs(meanY) > 0.001) {
            double relativeSlope = slope / meanY;
            if (relativeSlope > 0.03) {
                trendDirection = "INCREASING";
            } else if (relativeSlope < -0.03) {
                trendDirection = "DECREASING";
            }
        }

        String confidence = (n >= 6) ? "HIGH" : (n >= 3 ? "MEDIUM" : "LOW");

        List<MonthlyPredictionItem> items = new ArrayList<>();
        for (int k = 1; k <= forecastMonths; k++) {
            YearMonth targetMonth = currentYearMonth.plusMonths(k);
            double forecastX = n + k;
            double rawPrediction = Math.max(0.0, slope * forecastX + intercept);
            double lower = Math.max(0.0, rawPrediction - 1.96 * stdDev);
            double upper = rawPrediction + 1.96 * stdDev;

            items.add(MonthlyPredictionItem.builder()
                    .targetMonth(targetMonth.toString())
                    .predictedExpense(BigDecimal.valueOf(rawPrediction).setScale(2, RoundingMode.HALF_UP))
                    .lowerBound(BigDecimal.valueOf(lower).setScale(2, RoundingMode.HALF_UP))
                    .upperBound(BigDecimal.valueOf(upper).setScale(2, RoundingMode.HALF_UP))
                    .confidenceLevel(confidence)
                    .build());
        }

        return MonthlyPredictionResponse.builder()
                .forecastPeriod(currentYearMonth.plusMonths(1) + " to " + currentYearMonth.plusMonths(forecastMonths))
                .historicalMonthlyAverage(BigDecimal.valueOf(meanY).setScale(2, RoundingMode.HALF_UP))
                .trendDirection(trendDirection)
                .predictions(items)
                .methodology("Ordinary Least Squares (OLS) linear trend regression with 95% confidence intervals.")
                .insufficientData(false)
                .message("Statistical forecast calculated from " + n + " historical months.")
                .disclaimer("Statistical forecasts are mathematical estimates based on past spending patterns and not guaranteed financial outcomes.")
                .build();
    }

    public CategoryPredictionResponse predictCategoryExpenses(String targetMonthStr) {
        User user = currentUserService.getCurrentActiveUser();
        YearMonth targetMonth = parseYearMonth(targetMonthStr, YearMonth.now().plusMonths(1));

        List<Category> categories = categoryRepository.findAllByUser_EmailOrderByNameAsc(user.getEmail());
        if (categories.isEmpty()) {
            return CategoryPredictionResponse.builder()
                    .targetMonth(targetMonth.toString())
                    .predictions(Collections.emptyList())
                    .methodology("No user categories configured.")
                    .insufficientData(true)
                    .message("User has no categories configured.")
                    .disclaimer("Statistical forecasts are mathematical estimates and not guaranteed financial outcomes.")
                    .build();
        }

        YearMonth currentYearMonth = YearMonth.now();
        LocalDate startDate = currentYearMonth.minusMonths(6).atDay(1);
        LocalDate endDate = currentYearMonth.atEndOfMonth();

        List<Transaction> transactions = transactionRepository
                .findAllByUser_EmailAndTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                        user.getEmail(), TransactionType.EXPENSE, startDate, endDate
                );

        // Group transactions by category id -> YearMonth -> sum
        Map<Long, Map<YearMonth, BigDecimal>> categoryMonthlyMap = new HashMap<>();
        for (Transaction t : transactions) {
            if (t.getCategory() != null) {
                Long catId = t.getCategory().getId();
                YearMonth ym = YearMonth.from(t.getTransactionDate());
                categoryMonthlyMap.computeIfAbsent(catId, k -> new HashMap<>())
                        .merge(ym, t.getAmount(), BigDecimal::add);
            }
        }

        List<CategoryPredictionItem> predictionItems = new ArrayList<>();
        for (Category category : categories) {
            Map<YearMonth, BigDecimal> monthlyData = categoryMonthlyMap.getOrDefault(category.getId(), Collections.emptyMap());

            if (monthlyData.size() < 2) {
                BigDecimal avg = monthlyData.values().stream()
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (!monthlyData.isEmpty()) {
                    avg = avg.divide(BigDecimal.valueOf(monthlyData.size()), 2, RoundingMode.HALF_UP);
                }

                predictionItems.add(CategoryPredictionItem.builder()
                        .categoryId(category.getId())
                        .categoryName(category.getName())
                        .historicalAverage(avg)
                        .predictedExpense(avg)
                        .trend("STABLE")
                        .confidenceLevel("LOW")
                        .insufficientData(true)
                        .build());
            } else {
                List<YearMonth> sortedMonths = monthlyData.keySet().stream().sorted().toList();
                int n = sortedMonths.size();
                double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
                for (int i = 0; i < n; i++) {
                    double x = i + 1;
                    double y = monthlyData.get(sortedMonths.get(i)).doubleValue();
                    sumX += x;
                    sumY += y;
                    sumXY += x * y;
                    sumX2 += x * x;
                }
                double meanX = sumX / n;
                double meanY = sumY / n;
                double slope = (sumXY - sumX * sumY / n) / (sumX2 - sumX * sumX / n);
                if (Double.isNaN(slope)) slope = 0.0;
                double intercept = meanY - slope * meanX;

                double predicted = Math.max(0.0, slope * (n + 1) + intercept);

                String trend = "STABLE";
                if (Math.abs(meanY) > 0.001) {
                    if (slope / meanY > 0.05) trend = "INCREASING";
                    else if (slope / meanY < -0.05) trend = "DECREASING";
                }

                String confidence = (n >= 4) ? "HIGH" : "MEDIUM";

                predictionItems.add(CategoryPredictionItem.builder()
                        .categoryId(category.getId())
                        .categoryName(category.getName())
                        .historicalAverage(BigDecimal.valueOf(meanY).setScale(2, RoundingMode.HALF_UP))
                        .predictedExpense(BigDecimal.valueOf(predicted).setScale(2, RoundingMode.HALF_UP))
                        .trend(trend)
                        .confidenceLevel(confidence)
                        .insufficientData(false)
                        .build());
            }
        }

        return CategoryPredictionResponse.builder()
                .targetMonth(targetMonth.toString())
                .predictions(predictionItems)
                .methodology("Linear trend forecasting per category based on historical monthly spending.")
                .insufficientData(false)
                .message("Category predictions computed successfully.")
                .disclaimer("Statistical forecasts are mathematical estimates and not guaranteed financial outcomes.")
                .build();
    }

    private YearMonth parseYearMonth(String str, YearMonth defaultVal) {
        if (str != null && !str.isBlank()) {
            try {
                return YearMonth.parse(str.trim());
            } catch (DateTimeParseException ignored) {}
        }
        return defaultVal;
    }
}

