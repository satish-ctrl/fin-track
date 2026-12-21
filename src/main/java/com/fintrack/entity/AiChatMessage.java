package com.fintrack.entity;

import com.fintrack.enums.AiChatRole;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "ai_chat_messages")
@Getter
@Setter
public class AiChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private AiConversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private AiChatRole role;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime created;

    @PrePersist
    protected void onCreate() {
        if (this.created == null) {
            this.created = OffsetDateTime.now();
        }
    }

    public AiChatMessage() {
    }

    public AiChatMessage(AiConversation conversation, AiChatRole role, String content) {
        this.conversation = conversation;
        this.role = role;
        this.content = content;
    }
}

