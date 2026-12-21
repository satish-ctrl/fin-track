package com.fintrack.repository;

import com.fintrack.entity.AiChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {

    List<AiChatMessage> findAllByConversation_IdOrderByCreatedAsc(Long conversationId);

    List<AiChatMessage> findTop10ByConversation_IdOrderByCreatedDesc(Long conversationId);
}

