package com.fintrack.dto.ai.categorization;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchCategorizationRequest {

    @NotEmpty(message = "Items list must not be empty")
    @Size(max = 50, message = "Batch size cannot exceed 50 items")
    @Valid
    private List<BatchCategorizationItem> items;
}

