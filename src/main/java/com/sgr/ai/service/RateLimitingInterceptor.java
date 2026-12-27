package com.sgr.ai.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Applies {@link RateLimitingService} to people; our own servers, which have their own limits, are let through. */
@Component
public class RateLimitingInterceptor implements HandlerInterceptor {

    private final RateLimitingService limits;
    private final Set<String> ownServers;

    public RateLimitingInterceptor(RateLimitingService limits, @Value("${app.rate-limit.exempt-clients:sgr-main-genai}") String exempt) {
        this.limits = limits;
        this.ownServers = Arrays.stream(exempt.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        if (who == null || !(who.getPrincipal() instanceof Jwt jwt)) {
            return true;
        }
        String client = jwt.getClaimAsString("azp");
        if (client != null && ownServers.contains(client)) {
            return true;
        }
        long wait = limits.secondsToWait(jwt.getSubject() == null ? who.getName() : jwt.getSubject());
        if (wait == 0) {
            return true;
        }
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", String.valueOf(wait));
        response.setContentType("text/plain");
        response.getWriter().write("Too many requests. Please try again in a minute.");
        return false;
    }
}
