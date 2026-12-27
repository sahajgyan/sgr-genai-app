package com.sgr.ai.common.config;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

/**
 * Who may start and read AI jobs: our own servers only (their logins at Keycloak are listed in
 * {@code app.rate-limit.exempt-clients}). People reach the AI through sgr-backend-app, which knows their package.
 */
@Component
public class AiAccess implements AuthorizationManager<RequestAuthorizationContext> {

    private final Set<String> ownServers;

    public AiAccess(@Value("${app.rate-limit.exempt-clients:sgr-main-genai}") String ownServers) {
        this.ownServers = Arrays.stream(ownServers.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }

    @Override
    public AuthorizationDecision check(Supplier<Authentication> authentication, RequestAuthorizationContext context) {
        Authentication who = authentication.get();
        boolean ours = who != null
                && who.isAuthenticated()
                && who.getPrincipal() instanceof Jwt token
                && token.getClaimAsString("azp") != null
                && ownServers.contains(token.getClaimAsString("azp"));
        return new AuthorizationDecision(ours);
    }
}
