package com.fintrack.dto.ai.prediction;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryPredictionResponse {
    private String targetMonth;
    private List<CategoryPredictionItem> predictions;
    private String methodology;
    private boolean insufficientData;
    private String message;
    private String disclaimer;
}

