package com.fintrack.repository;

import com.fintrack.entity.AiConversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiConversationRepository extends JpaRepository<AiConversation, Long> {

    List<AiConversation> findAllByUser_EmailOrderByUpdatedDesc(String email);

    Page<AiConversation> findAllByUser_EmailOrderByUpdatedDesc(String email, Pageable pageable);

    Optional<AiConversation> findByIdAndUser_Email(Long id, String email);

    boolean existsByIdAndUser_Email(Long id, String email);

    void deleteByIdAndUser_Email(Long id, String email);
}

