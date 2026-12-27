package com.sgr.ai.common.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * No AI job starts while an administrator has AI features switched off. The switch lives in sgr-backend-app and is asked
 * at most every 15 seconds. While that app cannot be reached, the last known answer counts; with none yet, nothing starts.
 * An older sgr-backend-app without a switch answers something else than 200, and that means on.
 */
@Component
public class AiSwitchCheck implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AiSwitchCheck.class);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final URI address;
    private final Duration kept;
    private Boolean on;
    private long askedAt;

    @Autowired
    public AiSwitchCheck(@Value("${app.switch.url:http://localhost:8081/backend/api/ai/on}") String address) {
        this(address, Duration.ofSeconds(15));
    }

    AiSwitchCheck(String address, Duration kept) {
        this.address = URI.create(address);
        this.kept = kept;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (isOn()) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"AI features are switched off\"}");
        return false;
    }

    synchronized boolean isOn() {
        if (on == null || System.nanoTime() - askedAt > kept.toNanos()) {
            try {
                HttpResponse<String> answer = http.send(HttpRequest.newBuilder(address).timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString());
                JsonNode body = answer.statusCode() == 200 ? json.readTree(answer.body()) : null;
                on = body == null || body.path("on").asBoolean(true);
                askedAt = System.nanoTime();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.warn("Could not ask whether AI features are on, so {}: {}", on == null ? "nothing starts" : "the last answer counts", e.toString());
            }
        }
        return Boolean.TRUE.equals(on);
    }
}
