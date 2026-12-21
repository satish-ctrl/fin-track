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
public class CategoryPredictionItem {
    private Long categoryId;
    private String categoryName;
    private BigDecimal historicalAverage;
    private BigDecimal predictedExpense;
    private String trend;
    private String confidenceLevel;
    private boolean insufficientData;
}

