package com.fintrack.dto.ai.anomaly;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnomalyAlertResponse {
    private Long id;
    private Long transactionId;
    private String type;
    private String severity;
    private String title;
    private String description;
    private BigDecimal amount;
    private BigDecimal expectedAmount;
    private String categoryName;
    private LocalDate anomalyDate;

    @JsonProperty("isRead")
    private boolean isRead;

    private OffsetDateTime createdAt;
}
