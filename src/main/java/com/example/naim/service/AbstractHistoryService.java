package com.example.naim.service;

import com.example.naim.model.User;
import com.example.naim.repository.UserScopedHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Slf4j
@RequiredArgsConstructor
public abstract class AbstractHistoryService<T, ID> {
    protected final UserScopedHistoryRepository<T, ID> repo;
    protected final RedisTemplate<String, Object> redis;
    protected final String prefix;
    protected final Duration ttl;

    public abstract T saveEntity(User user, String sessionId, Object... params);

    protected void cacheLast(String sessionId, String value) {
        try {
            redis.opsForValue().set(prefix + ":" + sessionId + ":last", value, ttl);
        } catch (Exception e) {
            log.warn("Redis cacheLast failed for prefix={}: {}", prefix, e.getMessage());
        }
    }

    public Optional<String> getLastFromCache(String sessionId) {
        try {
            Object v = redis.opsForValue().get(prefix + ":" + sessionId + ":last");
            return Optional.ofNullable(v != null ? v.toString() : null);
        } catch (Exception e) {
            log.warn("Redis getLastFromCache failed for prefix={}: {}", prefix, e.getMessage());
            return Optional.empty();
        }
    }

    public List<T> getHistory(User user, String sessionId) {
        try {
            return (user != null)
                ? repo.findByUserOrderByCreatedAtDesc(user)
                : repo.findBySessionIdOrderByCreatedAtDesc(sessionId);
        } catch (Exception e) {
            log.warn("getHistory failed for prefix={}: {}", prefix, e.getMessage());
            return List.of();
        }
    }

    public long getCount(User user, String sessionId) {
        try {
            return (user != null)
                ? repo.countByUser(user)
                : repo.countBySessionId(sessionId);
        } catch (Exception e) {
            log.warn("getCount failed for prefix={}: {}", prefix, e.getMessage());
            return 0;
        }
    }

    @Transactional
    public void clearHistory(User user, String sessionId) {
        try {
            String cacheKey = (user != null) ? user.getId().toString() : sessionId;
            redis.delete(prefix + ":" + cacheKey + ":last");
        } catch (Exception e) {
            log.warn("Redis clearHistory failed for prefix={}: {}", prefix, e.getMessage());
        }
        deleteByUserOrSession(user, sessionId);
    }

    @Transactional
    protected void deleteByUserOrSession(User user, String sessionId) {
        try {
            if (user != null) {
                repo.deleteByUser(user);
            } else {
                repo.deleteBySessionId(sessionId);
            }
        } catch (Exception e) {
            log.warn("deleteByUserOrSession failed for prefix={}: {}", prefix, e.getMessage());
        }
    }
}
