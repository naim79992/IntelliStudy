package com.example.naim.repository;

import com.example.naim.model.SummarizeHistory;
import org.springframework.stereotype.Repository;

@Repository
public interface SummarizeHistoryRepository extends UserScopedHistoryRepository<SummarizeHistory, Long> {
}
