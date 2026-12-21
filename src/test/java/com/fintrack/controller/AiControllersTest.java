package com.fintrack.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintrack.dto.ai.categorization.BatchCategorizationItem;
import com.fintrack.dto.ai.categorization.BatchCategorizationRequest;
import com.fintrack.dto.ai.categorization.BatchCategorizationResponse;
import com.fintrack.dto.ai.categorization.CategorizationSuggestRequest;
import com.fintrack.dto.ai.categorization.CategorizationSuggestResponse;
import com.fintrack.dto.ai.chat.ChatRequest;
import com.fintrack.dto.ai.chat.ChatResponse;
import com.fintrack.dto.ai.chat.ConversationDetailResponse;
import com.fintrack.dto.ai.chat.ConversationSummaryResponse;
import com.fintrack.dto.ai.insights.CategoryAnalysisResponse;
import com.fintrack.dto.ai.insights.FinancialSummaryResponse;
import com.fintrack.dto.ai.insights.MonthlyInsightResponse;
import com.fintrack.dto.ai.insights.PersonalizedRecommendationsResponse;
import com.fintrack.dto.ai.prediction.CategoryPredictionResponse;
import com.fintrack.dto.ai.prediction.MonthlyPredictionResponse;
import com.fintrack.dto.ai.anomaly.AnomalyAlertResponse;
import com.fintrack.dto.ai.anomaly.AnomalySummaryResponse;
import com.fintrack.service.ai.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AiControllersTest {

    private MockMvc insightsMockMvc;
    private MockMvc chatMockMvc;
    private MockMvc categorizationMockMvc;
    private MockMvc predictionMockMvc;
    private MockMvc anomalyMockMvc;

    @Mock
    private AiInsightsService aiInsightsService;

    @Mock
    private AiChatService aiChatService;

    @Mock
    private AiCategorizationService aiCategorizationService;

    @Mock
    private AiPredictionService aiPredictionService;

    @Mock
    private AiAnomalyService aiAnomalyService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        insightsMockMvc = MockMvcBuilders
                .standaloneSetup(new AiInsightsController(aiInsightsService))
                .build();

        chatMockMvc = MockMvcBuilders
                .standaloneSetup(new AiChatController(aiChatService))
                .build();

        categorizationMockMvc = MockMvcBuilders
                .standaloneSetup(new AiCategorizationController(aiCategorizationService))
                .build();

        predictionMockMvc = MockMvcBuilders
                .standaloneSetup(new AiPredictionController(aiPredictionService))
                .build();

        anomalyMockMvc = MockMvcBuilders
                .standaloneSetup(new AiAnomalyController(aiAnomalyService))
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    // MODULE 1 TESTS
    @Test
    void testGetInsightsSummary() throws Exception {
        when(aiInsightsService.getFinancialSummary("2026-11"))
                .thenReturn(FinancialSummaryResponse.builder().period("2026-11").totalIncome(BigDecimal.valueOf(5000)).build());

        insightsMockMvc.perform(get("/api/ai/insights/summary").param("month", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("2026-11"));
    }

    @Test
    void testGetInsightsMonthly() throws Exception {
        when(aiInsightsService.getMonthlyComparison("2026-11"))
                .thenReturn(MonthlyInsightResponse.builder().currentMonth("2026-11").spendingTrend("STABLE").build());

        insightsMockMvc.perform(get("/api/ai/insights/monthly").param("month", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spendingTrend").value("STABLE"));
    }

    @Test
    void testGetInsightsCategories() throws Exception {
        when(aiInsightsService.getCategoryAnalysis("2026-11"))
                .thenReturn(CategoryAnalysisResponse.builder().period("2026-11").totalExpense(BigDecimal.valueOf(1500)).build());

        insightsMockMvc.perform(get("/api/ai/insights/categories").param("month", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("2026-11"));
    }

    @Test
    void testGetInsightsRecommendations() throws Exception {
        when(aiInsightsService.getPersonalizedRecommendations("2026-11"))
                .thenReturn(PersonalizedRecommendationsResponse.builder().aiGenerated(false).recommendations(Collections.emptyList()).build());

        insightsMockMvc.perform(get("/api/ai/insights/recommendations").param("month", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiGenerated").value(false));
    }

    // MODULE 2 TESTS
    @Test
    void testChatEndpoint() throws Exception {
        ChatRequest req = ChatRequest.builder().message("What is my balance?").build();
        ChatResponse resp = ChatResponse.builder().conversationId(1L).reply("Your balance is $5,000.").build();

        when(aiChatService.processChat(any(ChatRequest.class))).thenReturn(resp);

        chatMockMvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value(1))
                .andExpect(jsonPath("$.reply").value("Your balance is $5,000."));
    }

    @Test
    void testGetConversations() throws Exception {
        when(aiChatService.getUserConversations())
                .thenReturn(List.of(ConversationSummaryResponse.builder().id(1L).title("Test").build()));

        chatMockMvc.perform(get("/api/ai/chat/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void testDeleteConversation() throws Exception {
        chatMockMvc.perform(delete("/api/ai/chat/conversations/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Conversation deleted successfully"));
    }

    // MODULE 3 TESTS
    @Test
    void testSuggestCategory() throws Exception {
        CategorizationSuggestRequest req = CategorizationSuggestRequest.builder().description("Uber trip").build();
        CategorizationSuggestResponse resp = CategorizationSuggestResponse.builder()
                .suggestedCategoryId(10L)
                .suggestedCategoryName("Transportation")
                .confidence(0.9)
                .source("RULE_BASED")
                .build();

        when(aiCategorizationService.suggestCategory(any(CategorizationSuggestRequest.class))).thenReturn(resp);

        categorizationMockMvc.perform(post("/api/ai/categorization/suggest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestedCategoryId").value(10))
                .andExpect(jsonPath("$.suggestedCategoryName").value("Transportation"));
    }

    @Test
    void testBatchSuggestCategories() throws Exception {
        BatchCategorizationRequest req = BatchCategorizationRequest.builder()
                .items(List.of(BatchCategorizationItem.builder().description("Lunch").build()))
                .build();
        BatchCategorizationResponse resp = BatchCategorizationResponse.builder()
                .totalProcessed(1)
                .suggestions(List.of(CategorizationSuggestResponse.builder().suggestedCategoryName("Food").build()))
                .build();

        when(aiCategorizationService.suggestBatch(any(BatchCategorizationRequest.class))).thenReturn(resp);

        categorizationMockMvc.perform(post("/api/ai/categorization/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessed").value(1));
    }

    // MODULE 4 TESTS
    @Test
    void testGetMonthlyPrediction() throws Exception {
        when(aiPredictionService.predictMonthlyExpenses(1))
                .thenReturn(MonthlyPredictionResponse.builder().forecastPeriod("Next Month").insufficientData(false).build());

        predictionMockMvc.perform(get("/api/ai/predictions/monthly").param("monthsAhead", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forecastPeriod").value("Next Month"));
    }

    @Test
    void testGetCategoryPredictions() throws Exception {
        when(aiPredictionService.predictCategoryExpenses("2026-12"))
                .thenReturn(CategoryPredictionResponse.builder().targetMonth("2026-12").insufficientData(false).build());

        predictionMockMvc.perform(get("/api/ai/predictions/categories").param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetMonth").value("2026-12"));
    }

    // MODULE 5 TESTS
    @Test
    void testGetAnomalies() throws Exception {
        when(aiAnomalyService.getAnomalies(any(), any()))
                .thenReturn(new PageImpl<>(Collections.emptyList(), org.springframework.data.domain.PageRequest.of(0, 20), 0));

        anomalyMockMvc.perform(get("/api/ai/anomalies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void testGetAnomalySummary() throws Exception {
        when(aiAnomalyService.getSummary())
                .thenReturn(AnomalySummaryResponse.builder().totalAnomalies(3).unreadCount(1).build());

        anomalyMockMvc.perform(get("/api/ai/anomalies/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAnomalies").value(3))
                .andExpect(jsonPath("$.unreadCount").value(1));
    }

    @Test
    void testMarkAnomalyAsRead() throws Exception {
        when(aiAnomalyService.markAsRead(5L))
                .thenReturn(AnomalyAlertResponse.builder().id(5L).isRead(true).build());

        anomalyMockMvc.perform(patch("/api/ai/anomalies/5/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.isRead").value(true));
    }
}
