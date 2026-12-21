package com.fintrack.dto.ai.insights;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyInsightResponse {
    private String currentMonth;
    private String previousMonth;
    private BigDecimal currentIncome;
    private BigDecimal currentExpense;
    private BigDecimal currentSavings;
    private BigDecimal previousIncome;
    private BigDecimal previousExpense;
    private BigDecimal previousSavings;
    private Double incomeChangePercent;
    private Double expenseChangePercent;
    private Double savingsChangePercent;
    private String spendingTrend;
}

