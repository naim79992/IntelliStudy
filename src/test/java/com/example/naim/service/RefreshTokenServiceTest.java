package com.example.naim.service;

import com.example.naim.model.RefreshToken;
import com.example.naim.model.User;
import com.example.naim.repository.RefreshTokenRepository;
import com.example.naim.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private RefreshTokenService refreshTokenService;

    @Test
    void rotateRefreshTokenRevokesFamilyOnReuse() {
        ReflectionTestUtils.setField(refreshTokenService, "refreshTokenDurationMs", 60000L);
        User user = User.builder().id(1L).email("u@example.com").build();
        RefreshToken reused = RefreshToken.builder()
            .id(10L).user(user).token("hashed").familyId("fam-1").revoked(true)
            .expiryDate(Instant.now().plusSeconds(60)).build();

        when(refreshTokenRepository.findByToken(any())).thenReturn(Optional.of(reused));

        assertThrows(AccessDeniedException.class, () -> refreshTokenService.rotateRefreshToken("raw-token"));
        verify(refreshTokenRepository).revokeByFamilyId("fam-1");
    }

    @Test
    void rotateRefreshTokenIssuesNewTokenInSameFamily() {
        ReflectionTestUtils.setField(refreshTokenService, "refreshTokenDurationMs", 60000L);
        User user = User.builder().id(1L).email("u@example.com").build();
        RefreshToken active = RefreshToken.builder()
            .id(10L).user(user).token("hashed").familyId("fam-1").revoked(false)
            .expiryDate(Instant.now().plusSeconds(60)).build();

        when(refreshTokenRepository.findByToken(any())).thenReturn(Optional.of(active));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        RefreshTokenService.IssuedToken rotated = refreshTokenService.rotateRefreshToken("raw-token");
        assertNotNull(rotated.rawToken());
        assertEquals("fam-1", rotated.entity().getFamilyId());
        assertTrue(active.isRevoked());
    }
}
