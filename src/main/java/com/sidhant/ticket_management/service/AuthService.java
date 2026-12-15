package com.sidhant.ticket_management.service;

import com.sidhant.ticket_management.dto.request.LoginRequest;
import com.sidhant.ticket_management.dto.response.LoginResponse;
import com.sidhant.ticket_management.entity.UserSession;
import com.sidhant.ticket_management.exception.ActiveSessionException;
import com.sidhant.ticket_management.repository.UserRepository;
import com.sidhant.ticket_management.repository.UserSessionRepository;
import com.sidhant.ticket_management.security.CustomUserDetailsService.AuthenticatedUser;
import com.sidhant.ticket_management.security.JwtService;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final UserSessionRepository userSessionRepository;
    private final TransactionOperations transactions;

    public AuthService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            JwtService jwtService,
            UserSessionRepository userSessionRepository,
            TransactionOperations transactions) {

        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.userSessionRepository = userSessionRepository;
        this.transactions = transactions;
    }

    public LoginResponse login(LoginRequest request) {
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.getEmail(), request.getPassword())
        );
        var user = (AuthenticatedUser) authentication.getPrincipal();
        return transactions.execute(status -> startSession(user));
    }

    private LoginResponse startSession(AuthenticatedUser user) {
        var now = LocalDateTime.now(ZoneId.systemDefault());
        var userSession = userSessionRepository.findByUserId(user.getId()).orElseGet(() -> {
            var newSession = new UserSession();
            newSession.setUser(userRepository.getReferenceById(user.getId()));
            return newSession;
        });
        if (userSession.getExpiresAt() != null
                && userSession.isActive() && userSession.getExpiresAt().isAfter(now)) {
            throw new ActiveSessionException("This account already has an active session.");
        }

        var sessionId = UUID.randomUUID().toString();
        userSession.setSessionId(sessionId);
        userSession.setCreatedAt(now);
        userSession.setExpiresAt(now.plusHours(1));
        userSession.setActive(true);
        userSessionRepository.save(userSession);

        String token = jwtService.generateToken(user.getUsername(), user.getRole(), sessionId);
        return new LoginResponse(token, user.getRole());
    }
    public void logout(String sessionId) {

    Optional<UserSession> existingSession =
            userSessionRepository.findBySessionId(sessionId);

    if (existingSession.isPresent()) {

        UserSession session = existingSession.get();

        session.setActive(false);

        userSessionRepository.save(session);
    }
}
}
