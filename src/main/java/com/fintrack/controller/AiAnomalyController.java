package com.fintrack.controller;

import com.fintrack.dto.ai.anomaly.AnomalyAlertResponse;
import com.fintrack.dto.ai.anomaly.AnomalySummaryResponse;
import com.fintrack.service.ai.AiAnomalyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai/anomalies")
@Tag(name = "AI Anomaly Detection", description = "Statistical detection of spending spikes and unusual transactions")
public class AiAnomalyController {

    private final AiAnomalyService aiAnomalyService;

    public AiAnomalyController(AiAnomalyService aiAnomalyService) {
        this.aiAnomalyService = aiAnomalyService;
    }

    @GetMapping
    @Operation(summary = "List detected financial anomalies and alerts")
    public ResponseEntity<Page<AnomalyAlertResponse>> getAnomalies(
            @RequestParam(required = false) Boolean unreadOnly,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(aiAnomalyService.getAnomalies(unreadOnly, pageable));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get anomaly alerts summary and counts by severity")
    public ResponseEntity<AnomalySummaryResponse> getSummary() {
        return ResponseEntity.ok(aiAnomalyService.getSummary());
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark an anomaly alert as read")
    public ResponseEntity<AnomalyAlertResponse> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(aiAnomalyService.markAsRead(id));
    }
}

