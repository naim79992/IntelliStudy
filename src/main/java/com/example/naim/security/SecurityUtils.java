package com.example.naim.security;

import com.example.naim.model.User;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.access.AccessDeniedException;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static User requireUser(UserPrincipal principal) {
        if (principal == null || principal.getUser() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        return principal.getUser();
    }

    public static String resolveScopeKey(UserPrincipal principal, HttpSession session) {
        if (principal != null && principal.getUser() != null) {
            return principal.getUser().getId().toString();
        }
        return (session != null) ? session.getId() : "anonymous";
    }
}
