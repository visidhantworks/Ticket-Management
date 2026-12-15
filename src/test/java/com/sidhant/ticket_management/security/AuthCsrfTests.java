package com.sidhant.ticket_management.security;

import com.sidhant.ticket_management.config.CorsConfig;
import com.sidhant.ticket_management.controller.AuthController;
import com.sidhant.ticket_management.dto.response.LoginResponse;
import com.sidhant.ticket_management.entity.Role;
import com.sidhant.ticket_management.entity.User;
import com.sidhant.ticket_management.entity.UserSession;
import com.sidhant.ticket_management.repository.UserRepository;
import com.sidhant.ticket_management.repository.UserSessionRepository;
import com.sidhant.ticket_management.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class, properties = "jwt.secret=csrf-test-key-for-local-fixtures-only")
@Import({SecurityConfig.class, CustomUserDetailsService.class, JwtAuthenticationFilter.class,
        JwtService.class, CorsConfig.class})
class AuthCsrfTests {

    private static final String LOGIN_BODY = """
            {"email":"requestor@example.invalid","password":"local-test-fixture"}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserRepository users;

    @MockitoBean
    private UserSessionRepository sessions;

    @Test
    void loginRejectsAMissingCsrfHeader() throws Exception {
        var csrf = requestCsrfToken();
        mvc.perform(post("/api/auth/login").cookie(csrf.cookie()).contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(authService);
    }

    @Test
    void loginAcceptsTheCookieAndMatchingCsrfHeader() throws Exception {
        when(authService.login(any())).thenReturn(new LoginResponse("fixture-token", Role.REQUESTOR));
        var csrf = requestCsrfToken();

        mvc.perform(post("/api/auth/login").cookie(csrf.cookie()).header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
                .andExpect(status().isOk());
        verify(authService).login(any());
    }

    @Test
    void logoutRequiresCsrfEvenWhenTheBearerTokenIsValid() throws Exception {
        var email = "requestor@example.invalid";
        var sessionId = "requestor-session";
        var user = new User();
        user.setEmail(email);
        var session = new UserSession();
        session.setUser(user);
        session.setActive(true);
        session.setExpiresAt(LocalDateTime.now(ZoneId.systemDefault()).plusMinutes(5));
        when(sessions.findBySessionId(sessionId)).thenReturn(Optional.of(session));

        var bearer = "Bearer " + jwtService.generateToken(email, Role.REQUESTOR, sessionId);
        var csrf = requestCsrfToken();
        mvc.perform(post("/api/auth/logout").header("Authorization", bearer))
                .andExpect(status().isForbidden());
        verifyNoInteractions(authService);

        mvc.perform(post("/api/auth/logout").header("Authorization", bearer)
                        .cookie(csrf.cookie()).header(csrf.headerName(), csrf.token()))
                .andExpect(status().isOk());
        verify(authService).logout(sessionId);
    }

    private CsrfCredentials requestCsrfToken() throws Exception {
        var response = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse();
        var cookie = response.getCookie("XSRF-TOKEN");
        assertNotNull(cookie);
        assertTrue(cookie.isHttpOnly());
        var body = JsonMapper.builder().build().readTree(response.getContentAsByteArray());
        return new CsrfCredentials(cookie, body.get("headerName").asString(), body.get("token").asString());
    }

    private record CsrfCredentials(Cookie cookie, String headerName, String token) {
    }
}
