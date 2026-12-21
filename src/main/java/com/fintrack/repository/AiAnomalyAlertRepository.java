package com.fintrack.repository;

import com.fintrack.entity.AiAnomalyAlert;
import com.fintrack.enums.AnomalySeverity;
import com.fintrack.enums.AnomalyType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AiAnomalyAlertRepository extends JpaRepository<AiAnomalyAlert, Long> {

    Page<AiAnomalyAlert> findAllByUser_EmailOrderByAnomalyDateDescCreatedDesc(
            String email,
            Pageable pageable
    );

    Page<AiAnomalyAlert> findAllByUser_EmailAndIsReadOrderByAnomalyDateDescCreatedDesc(
            String email,
            boolean isRead,
            Pageable pageable
    );

    List<AiAnomalyAlert> findAllByUser_EmailOrderByAnomalyDateDescCreatedDesc(String email);

    Optional<AiAnomalyAlert> findByIdAndUser_Email(Long id, String email);

    long countByUser_Email(String email);

    long countByUser_EmailAndIsRead(String email, boolean isRead);

    long countByUser_EmailAndSeverity(String email, AnomalySeverity severity);

    boolean existsByUser_EmailAndTransaction_IdAndType(
            String email,
            Long transactionId,
            AnomalyType type
    );

    boolean existsByUser_EmailAndTypeAndCategoryNameAndAnomalyDate(
            String email,
            AnomalyType type,
            String categoryName,
            LocalDate anomalyDate
    );

    Optional<AiAnomalyAlert> findTopByUser_EmailOrderByAnomalyDateDesc(String email);
}

