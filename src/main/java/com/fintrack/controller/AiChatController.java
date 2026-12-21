package com.fintrack.controller;

import com.fintrack.dto.ai.chat.ChatRequest;
import com.fintrack.dto.ai.chat.ChatResponse;
import com.fintrack.dto.ai.chat.ConversationDetailResponse;
import com.fintrack.dto.ai.chat.ConversationSummaryResponse;
import com.fintrack.service.ai.AiChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/chat")
@Tag(name = "AI Chatbot", description = "Conversational financial assistant with grounded user context")
public class AiChatController {

    private final AiChatService aiChatService;

    public AiChatController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    @PostMapping
    @Operation(summary = "Send a question to the financial AI assistant")
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(aiChatService.processChat(request));
    }

    @GetMapping("/conversations")
    @Operation(summary = "List conversation history for current user")
    public ResponseEntity<List<ConversationSummaryResponse>> getConversations() {
        return ResponseEntity.ok(aiChatService.getUserConversations());
    }

    @GetMapping("/conversations/{id}")
    @Operation(summary = "Get full conversation with all messages")
    public ResponseEntity<ConversationDetailResponse> getConversation(@PathVariable Long id) {
        return ResponseEntity.ok(aiChatService.getConversation(id));
    }

    @DeleteMapping("/conversations/{id}")
    @Operation(summary = "Delete a conversation")
    public ResponseEntity<Map<String, String>> deleteConversation(@PathVariable Long id) {
        aiChatService.deleteConversation(id);
        return ResponseEntity.ok(Map.of("message", "Conversation deleted successfully"));
    }
}

