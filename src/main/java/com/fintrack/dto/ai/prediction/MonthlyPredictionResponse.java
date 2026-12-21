package com.fintrack.dto.ai.prediction;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyPredictionResponse {
    private String forecastPeriod;
    private BigDecimal historicalMonthlyAverage;
    private String trendDirection;
    private List<MonthlyPredictionItem> predictions;
    private String methodology;
    private boolean insufficientData;
    private String message;
    private String disclaimer;
}

