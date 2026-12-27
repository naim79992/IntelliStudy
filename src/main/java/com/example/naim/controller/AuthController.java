package com.example.naim.controller;

import com.example.naim.model.User;
import com.example.naim.repository.UserRepository;
import com.example.naim.security.JwtUtils;
import com.example.naim.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import com.example.naim.dto.LoginRequest;
import com.example.naim.dto.SignupRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.example.naim.service.EmailService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import com.example.naim.service.RefreshTokenService;
import com.example.naim.model.RefreshToken;
import java.util.UUID;
import java.util.Optional;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AuthenticationManager authenticationManager;
    private final EmailService emailService;
    private final RefreshTokenService refreshTokenService;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    @PostMapping("/signup")
    public ResponseEntity<?> registerUser(@Valid @RequestBody SignupRequest signupRequest) {
        if (userRepository.findByEmail(signupRequest.email()).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email is already taken!"));
        }

        String token = UUID.randomUUID().toString();
        User user = User.builder()
                .email(signupRequest.email())
                .password(passwordEncoder.encode(signupRequest.password()))
                .fullName(signupRequest.fullName())
                .provider("LOCAL")
                .enabled(false)
                .verificationToken(token)
                .build();

        userRepository.save(user);
        
        try {
            emailService.sendVerificationEmail(user.getEmail(), token);
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of("message", "User registered, but failed to send verification email. Please contact support."));
        }

        return ResponseEntity.ok(Map.of("message", "User registered successfully! Please check your email to verify your account."));
    }

    @GetMapping("/verify")
    public ResponseEntity<?> verifyUser(@RequestParam String token) {
        Optional<User> userOptional = userRepository.findByVerificationToken(token);
        if (userOptional.isEmpty()) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header(HttpHeaders.LOCATION, "/login.html?error=invalid_token")
                    .build();
        }

        User user = userOptional.get();
        user.setEnabled(true);
        user.setVerificationToken(null);
        userRepository.save(user);

        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, "/login.html?verified=true")
                .build();
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest, 
                                            HttpServletRequest request, 
                                            HttpServletResponse response) {
        
        Optional<User> userOptional = userRepository.findByEmail(loginRequest.email());
        if (userOptional.isPresent() && !userOptional.get().isEnabled()) {
            return ResponseEntity.status(403).body(Map.of("message", "Email not verified. Please check your inbox."));
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.email(), loginRequest.password()));

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        String jwt = jwtUtils.generateJwtToken(authentication);
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();

        RefreshTokenService.IssuedToken issuedRefresh = refreshTokenService.createRefreshToken(userPrincipal.getUser().getId());
        addJwtCookie(response, jwt, 24 * 60 * 60);

        return ResponseEntity.ok(Map.of(
                "token", jwt,
                "refreshToken", issuedRefresh.rawToken(),
                "email", userPrincipal.getUsername(),
                "fullName", userPrincipal.getUser().getFullName(),
                "picture", userPrincipal.getUser().getPictureUrl() != null ? userPrincipal.getUser().getPictureUrl() : ""
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) return ResponseEntity.status(401).body(Map.of("authenticated", false));
        
        User user = principal.getUser();
        return ResponseEntity.ok(Map.of(
                "authenticated", true,
                "id", user.getId(),
                "email", user.getEmail(),
                "name", user.getFullName(),
                "picture", user.getPictureUrl() != null ? user.getPictureUrl() : "",
                "provider", user.getProvider()
        ));
    }

    @GetMapping("/status")
    public ResponseEntity<?> status(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(Map.of("authenticated", principal != null));
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<?> refreshToken(@RequestBody Map<String, String> request, HttpServletResponse response) {
        String requestRefreshToken = request.get("refreshToken");
        RefreshTokenService.IssuedToken rotated = refreshTokenService.rotateRefreshToken(requestRefreshToken);
        String newJwt = jwtUtils.generateTokenFromUsername(rotated.entity().getUser().getEmail());
        addJwtCookie(response, newJwt, 24 * 60 * 60);

        return ResponseEntity.ok(Map.of(
                "token", newJwt,
                "refreshToken", rotated.rawToken()
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        
        // Invalidate Session
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        // Clear JWT Cookie
        addJwtCookie(response, null, 0);

        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    private void addJwtCookie(HttpServletResponse response, String jwt, int maxAgeSeconds) {
        Cookie cookie = new Cookie("JWT-TOKEN", jwt);
        cookie.setHttpOnly(true);
        cookie.setSecure(false); // Configure via property when served over HTTPS
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeSeconds);
        response.addCookie(cookie);
    }

}
