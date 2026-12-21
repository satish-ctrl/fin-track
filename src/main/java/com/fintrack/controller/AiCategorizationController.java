package com.fintrack.controller;

import com.fintrack.dto.ai.categorization.BatchCategorizationRequest;
import com.fintrack.dto.ai.categorization.BatchCategorizationResponse;
import com.fintrack.dto.ai.categorization.CategorizationSuggestRequest;
import com.fintrack.dto.ai.categorization.CategorizationSuggestResponse;
import com.fintrack.service.ai.AiCategorizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/categorization")
@Tag(name = "AI Expense Categorization", description = "Smart category suggestions based on descriptions and transaction history")
public class AiCategorizationController {

    private final AiCategorizationService aiCategorizationService;

    public AiCategorizationController(AiCategorizationService aiCategorizationService) {
        this.aiCategorizationService = aiCategorizationService;
    }

    @PostMapping("/suggest")
    @Operation(summary = "Suggest a category for a single transaction description")
    public ResponseEntity<CategorizationSuggestResponse> suggest(
            @Valid @RequestBody CategorizationSuggestRequest request
    ) {
        return ResponseEntity.ok(aiCategorizationService.suggestCategory(request));
    }

    @PostMapping("/batch")
    @Operation(summary = "Suggest categories for a batch of transactions (up to 50 items)")
    public ResponseEntity<BatchCategorizationResponse> suggestBatch(
            @Valid @RequestBody BatchCategorizationRequest request
    ) {
        return ResponseEntity.ok(aiCategorizationService.suggestBatch(request));
    }
}

