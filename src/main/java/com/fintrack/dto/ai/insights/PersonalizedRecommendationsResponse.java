package com.fintrack.dto.ai.insights;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PersonalizedRecommendationsResponse {
    private List<RecommendationItem> recommendations;
    private boolean aiGenerated;
    private String disclaimer;
}

