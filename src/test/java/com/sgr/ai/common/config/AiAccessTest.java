package com.sgr.ai.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

class AiAccessTest {

    private final AiAccess access = new AiAccess("sgr-main-genai, other-server");

    private boolean may(Authentication who) {
        return access.check(() -> who, new RequestAuthorizationContext(new MockHttpServletRequest("POST", "/api/workflows/submit/x"))).isGranted();
    }

    private static Authentication from(Map<String, Object> claims) {
        return new JwtAuthenticationToken(Jwt.withTokenValue("t").header("alg", "none").subject("s").claims(c -> c.putAll(claims)).build(), List.of());
    }

    @Test
    void onlyOurOwnServersGetIn() {
        assertThat(may(from(Map.of("azp", "sgr-main-genai")))).isTrue();
        assertThat(may(from(Map.of("azp", "other-server")))).isTrue();
        assertThat(may(from(Map.of("azp", "sgr-app", "upn", "Y")))).isFalse(); // an approved person's browser
        assertThat(may(from(Map.of("upn", "Y")))).isFalse();
        assertThat(may(new TestingAuthenticationToken("anonymousUser", null))).isFalse();
        assertThat(may(null)).isFalse();
    }

    @Test
    void theSwitchStopsEveryJob() throws Exception {
        AtomicReference<String> says = new AtomicReference<>("{\"on\":true}");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/on", call -> {
            byte[] body = says.get().getBytes();
            call.sendResponseHeaders(body.length == 0 ? 404 : 200, body.length == 0 ? -1 : body.length);
            call.getResponseBody().write(body);
            call.close();
        });
        server.start();
        String address = "http://127.0.0.1:" + server.getAddress().getPort() + "/on";
        AiSwitchCheck check = new AiSwitchCheck(address, Duration.ZERO);
        try {
            assertThat(check.isOn()).isTrue();
            says.set("{\"on\":false}");
            assertThat(check.isOn()).isFalse();
            MockHttpServletResponse answer = new MockHttpServletResponse();
            assertThat(check.preHandle(new MockHttpServletRequest(), answer, this)).isFalse();
            assertThat(answer.getStatus()).isEqualTo(503);
            says.set(""); // an older backend without a switch
            assertThat(check.isOn()).isTrue();
        } finally {
            server.stop(0);
        }
        assertThat(check.isOn()).isTrue(); // the last answer counts
        assertThat(new AiSwitchCheck(address, Duration.ZERO).isOn()).isFalse(); // never knew
    }
}
