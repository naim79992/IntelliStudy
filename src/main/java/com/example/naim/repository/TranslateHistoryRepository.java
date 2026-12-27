package com.example.naim.repository;

import com.example.naim.model.TranslateHistory;
import org.springframework.stereotype.Repository;

@Repository
public interface TranslateHistoryRepository extends UserScopedHistoryRepository<TranslateHistory, Long> {
}
