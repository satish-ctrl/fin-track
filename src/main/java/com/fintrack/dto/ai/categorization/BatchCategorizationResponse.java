package com.fintrack.dto.ai.categorization;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchCategorizationResponse {
    private int totalProcessed;
    private List<CategorizationSuggestResponse> suggestions;
}

