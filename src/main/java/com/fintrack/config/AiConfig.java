package com.fintrack.config;

import com.openai.client.OpenAIClient;
import io.micrometer.observation.ObservationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.setup.OpenAiSetup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Configuration
public class AiConfig {

    private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

    @Value("${openai.api.key:${OPENAI_API_KEY:}}")
    private String apiKey;

    @Value("${openai.model:${OPENAI_MODEL:gpt-4o-mini}}")
    private String modelName;

    @Bean
    public ChatModel openAiChatModel() {
        if (apiKey == null || apiKey.trim().isBlank() || apiKey.trim().startsWith("${")) {
            log.info("OpenAI API key is not configured. AI natural-language features will operate in unavailable/fallback mode.");
            return null;
        }
        log.info("Configuring Spring AI OpenAiChatModel with model: {}", modelName);
        OpenAIClient openAiClient = OpenAiSetup.setupSyncClient(
                "https://api.openai.com/v1",
                apiKey.trim(),
                null,
                null,
                null,
                null,
                false,
                false,
                modelName,
                Duration.ofSeconds(30),
                3,
                null,
                Map.of(),
                ObservationRegistry.NOOP,
                null,
                List.of()
        );
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(modelName)
                .temperature(0.3)
                .build();
        return OpenAiChatModel.builder()
                .openAiClient(openAiClient)
                .options(options)
                .build();
    }
}
