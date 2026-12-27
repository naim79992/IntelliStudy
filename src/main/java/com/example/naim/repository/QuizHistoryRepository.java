package com.example.naim.repository;

import com.example.naim.model.QuizHistory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuizHistoryRepository extends UserScopedHistoryRepository<QuizHistory, Long> {
    List<QuizHistory> findBySessionIdAndSourceTypeAndSourceRef(
        String sessionId, String sourceType, String sourceRef);
}
