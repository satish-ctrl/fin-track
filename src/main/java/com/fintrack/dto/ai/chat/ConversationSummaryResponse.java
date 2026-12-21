package com.fintrack.dto.ai.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationSummaryResponse {
    private Long id;
    private String title;
    private int messageCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

