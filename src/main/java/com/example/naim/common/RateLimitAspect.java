package com.example.naim.common;

import com.example.naim.security.SecurityUtils;
import com.example.naim.security.UserPrincipal;
import com.example.naim.service.interfaces.IRedisCacheService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private final IRedisCacheService redisCache;

    @Before("@annotation(rateLimited)")
    public void enforceRateLimit(RateLimited rateLimited) {
        String scopeKey = resolveCurrentScopeKey();
        String feature = rateLimited.feature().getValue();
        if (!redisCache.isAllowed(scopeKey, feature)) {
            throw new RateLimitExceededException(
                "Rate limit exceeded for " + feature + ". Please wait a moment and try again."
            );
        }
    }

    private String resolveCurrentScopeKey() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        UserPrincipal principal = (auth != null && auth.getPrincipal() instanceof UserPrincipal up) ? up : null;
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        HttpServletRequest req = (attrs != null) ? attrs.getRequest() : null;
        return SecurityUtils.resolveScopeKey(principal, req != null ? req.getSession(false) : null);
    }
}
