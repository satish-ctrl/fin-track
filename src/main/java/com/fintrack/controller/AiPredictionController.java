package com.fintrack.controller;

import com.fintrack.dto.ai.prediction.CategoryPredictionResponse;
import com.fintrack.dto.ai.prediction.MonthlyPredictionResponse;
import com.fintrack.service.ai.AiPredictionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/predictions")
@Tag(name = "AI Expense Prediction", description = "Statistical forecasting of monthly and category expenses")
public class AiPredictionController {

    private final AiPredictionService aiPredictionService;

    public AiPredictionController(AiPredictionService aiPredictionService) {
        this.aiPredictionService = aiPredictionService;
    }

    @GetMapping("/monthly")
    @Operation(summary = "Forecast monthly expenses using statistical regression")
    public ResponseEntity<MonthlyPredictionResponse> getMonthlyPrediction(
            @RequestParam(required = false, defaultValue = "1") Integer monthsAhead
    ) {
        return ResponseEntity.ok(aiPredictionService.predictMonthlyExpenses(monthsAhead));
    }

    @GetMapping("/categories")
    @Operation(summary = "Forecast category-wise expenses for target month")
    public ResponseEntity<CategoryPredictionResponse> getCategoryPredictions(
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(aiPredictionService.predictCategoryExpenses(month));
    }
}

