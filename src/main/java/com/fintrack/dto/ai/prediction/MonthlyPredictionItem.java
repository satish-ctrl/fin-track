package com.fintrack.dto.ai.prediction;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyPredictionItem {
    private String targetMonth;
    private BigDecimal predictedExpense;
    private BigDecimal lowerBound;
    private BigDecimal upperBound;
    private String confidenceLevel;
}

