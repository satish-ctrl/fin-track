package com.fintrack.dto.ai.anomaly;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnomalySummaryResponse {
    private long totalAnomalies;
    private long unreadCount;
    private long criticalCount;
    private long highCount;
    private long mediumCount;
    private long lowCount;
    private LocalDate latestAnomalyDate;
}

