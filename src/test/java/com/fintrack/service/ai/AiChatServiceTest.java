package com.fintrack.service.ai;

import com.fintrack.dto.ai.chat.ChatRequest;
import com.fintrack.dto.ai.chat.ChatResponse;
import com.fintrack.dto.ai.chat.ConversationDetailResponse;
import com.fintrack.dto.ai.chat.ConversationSummaryResponse;
import com.fintrack.entity.AiConversation;
import com.fintrack.entity.User;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.AiChatMessageRepository;
import com.fintrack.repository.AiConversationRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.service.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiChatServiceTest {

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private AiConversationRepository conversationRepository;

    @Mock
    private AiChatMessageRepository chatMessageRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AiClientService aiClientService;

    @InjectMocks
    private AiChatService aiChatService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("test@fintrack.com");
        testUser.setUsername("testuser");
        when(currentUserService.getCurrentActiveUser()).thenReturn(testUser);
    }

    @Test
    void shouldThrowServiceUnavailableWhenAiNotAvailable() {
        when(aiClientService.isAiAvailable()).thenReturn(false);

        ChatRequest request = ChatRequest.builder()
                .message("What are my monthly expenses?")
                .build();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                aiChatService.processChat(request));

        assertEquals(503, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("unavailable"));
    }

    @Test
    void shouldProcessChatSuccessfullyWhenAiAvailable() {
        when(aiClientService.isAiAvailable()).thenReturn(true);

        AiConversation conv = new AiConversation();
        conv.setId(10L);
        conv.setUser(testUser);
        conv.setTitle("My question");

        when(conversationRepository.save(any(AiConversation.class))).thenReturn(conv);
        when(chatMessageRepository.findTop10ByConversation_IdOrderByCreatedDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        when(aiClientService.generateChatCompletion(anyString(), anyList(), anyString()))
                .thenReturn("Your total monthly expense is $1500.00.");

        ChatRequest request = ChatRequest.builder()
                .message("How much did I spend this month?")
                .build();

        ChatResponse response = aiChatService.processChat(request);

        assertNotNull(response);
        assertEquals(10L, response.getConversationId());
        assertEquals("Your total monthly expense is $1500.00.", response.getReply());
        verify(chatMessageRepository, times(2)).save(any());
    }

    @Test
    void shouldDenyAccessToConversationBelongingToAnotherUser() {
        when(conversationRepository.findByIdAndUser_Email(999L, "test@fintrack.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                aiChatService.getConversation(999L));

        assertEquals(404, ex.getStatusCode().value());
    }

    @Test
    void shouldDeleteOwnedConversation() {
        AiConversation conv = new AiConversation();
        conv.setId(10L);
        conv.setUser(testUser);

        when(conversationRepository.findByIdAndUser_Email(10L, "test@fintrack.com"))
                .thenReturn(Optional.of(conv));

        aiChatService.deleteConversation(10L);

        verify(conversationRepository).delete(conv);
    }
}

