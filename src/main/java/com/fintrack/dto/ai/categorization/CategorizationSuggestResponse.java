package com.fintrack.dto.ai.categorization;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategorizationSuggestResponse {
    private String description;
    private Long suggestedCategoryId;
    private String suggestedCategoryName;
    private Double confidence;
    private String source;
}

