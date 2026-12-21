package com.fintrack.service.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@Service
public class AiClientService {

    private static final Logger log = LoggerFactory.getLogger(AiClientService.class);

    private final ChatModel chatModel;

    @Value("${openai.api.key:${OPENAI_API_KEY:}}")
    private String apiKey;

    @Value("${openai.timeout-seconds:30}")
    private int timeoutSeconds;

    @Value("${openai.max-tokens:1000}")
    private int maxTokens;

    private final ExecutorService executorService = Executors.newCachedThreadPool();

    public AiClientService(@Autowired(required = false) @Nullable ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public boolean isAiAvailable() {
        return chatModel != null
                && apiKey != null
                && !apiKey.trim().isBlank()
                && !apiKey.trim().startsWith("${");
    }

    public String generateCompletion(String systemPrompt, String userInput) {
        if (!isAiAvailable()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service is currently unavailable. OpenAI API key is not configured."
            );
        }

        String sanitizedInput = sanitizeInput(userInput);
        List<Message> messages = List.of(
                new SystemMessage(systemPrompt),
                new UserMessage(sanitizedInput)
        );

        return executePrompt(new Prompt(messages));
    }

    public String generateChatCompletion(String systemPrompt, List<Message> history, String userMessage) {
        if (!isAiAvailable()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service is currently unavailable. OpenAI API key is not configured."
            );
        }

        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(systemPrompt));
        if (history != null && !history.isEmpty()) {
            messages.addAll(history);
        }
        messages.add(new UserMessage(sanitizeInput(userMessage)));

        return executePrompt(new Prompt(messages));
    }

    private String executePrompt(Prompt prompt) {
        Future<String> future = executorService.submit(() -> {
            try {
                ChatResponse response = chatModel.call(prompt);
                if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_GATEWAY,
                            "Received empty response from OpenAI"
                    );
                }
                return response.getResult().getOutput().getText();
            } catch (Exception ex) {
                log.error("Error during OpenAI API invocation: {}", ex.getMessage());
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "OpenAI service request failed: " + ex.getMessage(),
                        ex
                );
            }
        });

        try {
            return future.get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException te) {
            future.cancel(true);
            log.warn("OpenAI API call timed out after {} seconds", timeoutSeconds);
            throw new ResponseStatusException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "AI service timed out"
            );
        } catch (ExecutionException ee) {
            Throwable cause = ee.getCause();
            if (cause instanceof ResponseStatusException rse) {
                throw rse;
            }
            log.error("AI service execution error: {}", cause.getMessage());
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "AI service error: " + cause.getMessage()
            );
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "AI call interrupted"
            );
        }
    }

    public String sanitizeInput(String input) {
        if (input == null) {
            return "";
        }
        String trimmed = input.trim();
        if (trimmed.length() > 2000) {
            trimmed = trimmed.substring(0, 2000);
        }
        // Neutralize prompt injection delimiter attempts
        return trimmed.replace("```", "'''");
    }
}
