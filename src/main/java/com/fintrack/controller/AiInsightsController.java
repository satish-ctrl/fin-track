package com.fintrack.controller;

import com.fintrack.dto.ai.insights.CategoryAnalysisResponse;
import com.fintrack.dto.ai.insights.FinancialSummaryResponse;
import com.fintrack.dto.ai.insights.MonthlyInsightResponse;
import com.fintrack.dto.ai.insights.PersonalizedRecommendationsResponse;
import com.fintrack.service.ai.AiInsightsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/insights")
@Tag(name = "AI Insights", description = "AI financial summary, trends, and personalized recommendations")
public class AiInsightsController {

    private final AiInsightsService aiInsightsService;

    public AiInsightsController(AiInsightsService aiInsightsService) {
        this.aiInsightsService = aiInsightsService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Get monthly financial summary")
    public ResponseEntity<FinancialSummaryResponse> getSummary(
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(aiInsightsService.getFinancialSummary(month));
    }

    @GetMapping("/monthly")
    @Operation(summary = "Get month-over-month comparison and spending trend")
    public ResponseEntity<MonthlyInsightResponse> getMonthly(
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(aiInsightsService.getMonthlyComparison(month));
    }

    @GetMapping("/categories")
    @Operation(summary = "Get category-wise expense breakdown and analysis")
    public ResponseEntity<CategoryAnalysisResponse> getCategories(
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(aiInsightsService.getCategoryAnalysis(month));
    }

    @GetMapping("/recommendations")
    @Operation(summary = "Get personalized saving and budgeting recommendations")
    public ResponseEntity<PersonalizedRecommendationsResponse> getRecommendations(
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(aiInsightsService.getPersonalizedRecommendations(month));
    }
}

