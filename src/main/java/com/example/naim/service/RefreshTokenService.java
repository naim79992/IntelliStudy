package com.example.naim.service;

import com.example.naim.common.CryptoUtils;
import com.example.naim.model.RefreshToken;
import com.example.naim.model.User;
import com.example.naim.repository.RefreshTokenRepository;
import com.example.naim.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    public record IssuedToken(String rawToken, RefreshToken entity) {}

    @Value("${app.jwtRefreshExpirationMs:604800000}")
    private Long refreshTokenDurationMs;

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;

    public Optional<RefreshToken> findByRawToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        return refreshTokenRepository.findByToken(CryptoUtils.sha256Hex(rawToken));
    }

    @Transactional
    public IssuedToken createRefreshToken(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        refreshTokenRepository.deleteByUser(user);
        return issueToken(user, UUID.randomUUID().toString());
    }

    @Transactional(noRollbackFor = AccessDeniedException.class)
    public IssuedToken rotateRefreshToken(String rawToken) {
        RefreshToken existing = findByRawToken(rawToken)
                .orElseThrow(() -> new AccessDeniedException("Invalid refresh token"));

        if (existing.isRevoked()) {
            log.warn("Refresh token reuse detected for familyId={}", existing.getFamilyId());
            refreshTokenRepository.revokeByFamilyId(existing.getFamilyId());
            throw new AccessDeniedException("Refresh token reuse detected. Please sign in again.");
        }

        if (existing.getExpiryDate().isBefore(Instant.now())) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new AccessDeniedException("Refresh token expired. Please sign in again.");
        }

        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        return issueToken(existing.getUser(), existing.getFamilyId());
    }

    @Transactional
    public int deleteByUserId(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return refreshTokenRepository.deleteByUser(user);
    }

    private IssuedToken issueToken(User user, String familyId) {
        String rawToken = UUID.randomUUID().toString();
        RefreshToken entity = RefreshToken.builder()
                .user(user)
                .token(CryptoUtils.sha256Hex(rawToken))
                .familyId(familyId)
                .revoked(false)
                .expiryDate(Instant.now().plusMillis(refreshTokenDurationMs))
                .build();
        RefreshToken saved = refreshTokenRepository.save(entity);
        return new IssuedToken(rawToken, saved);
    }
}
