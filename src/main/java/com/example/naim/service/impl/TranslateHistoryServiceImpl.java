package com.example.naim.service.impl;

import com.example.naim.model.TranslateHistory;
import com.example.naim.model.User;
import com.example.naim.repository.TranslateHistoryRepository;
import com.example.naim.service.AbstractHistoryService;
import com.example.naim.service.interfaces.ITranslateHistoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
public class TranslateHistoryServiceImpl extends AbstractHistoryService<TranslateHistory, Long> implements ITranslateHistoryService {
    private static final String PREFIX = "translate";
    private static final Duration TTL = Duration.ofHours(1);

    public TranslateHistoryServiceImpl(TranslateHistoryRepository repo, RedisTemplate<String, Object> redis) {
        super(repo, redis, PREFIX, TTL);
    }

    @Override
    public TranslateHistory saveEntity(User user, String sessionId, Object... params) {
        String translation = (String) params[0];
        TranslateHistory entity = TranslateHistory.builder()
            .user(user)
            .sessionId(sessionId)
            .inputText("Document Translation")
            .translatedText(translation)
            .build();
        try {
            entity = repo.save(entity);
        } catch (Exception e) {
            log.warn("MySQL saveTranslate failed: {}", e.getMessage());
        }
        cacheLast(sessionId, translation);
        return entity;
    }

    @Override
    public TranslateHistory saveHistory(User user, String sessionId, String translation) {
        return saveEntity(user, sessionId, translation);
    }
}
