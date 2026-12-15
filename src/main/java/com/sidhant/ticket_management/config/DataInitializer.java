package com.sidhant.ticket_management.config;

import com.sidhant.ticket_management.entity.Role;
import com.sidhant.ticket_management.entity.User;
import com.sidhant.ticket_management.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public DataInitializer(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Bean
    CommandLineRunner initializeUsers(
            @Value("${TICKET_DEMO_REQUESTOR_PASSWORD:}") String requestorPassword,
            @Value("${TICKET_DEMO_SUPPORT_PASSWORD:}") String supportPassword,
            @Value("${TICKET_DEMO_SUPPORT2_PASSWORD:}") String secondSupportPassword) {
        return args -> {
            createDemoUser("Test Requestor", "requestor@test.com", requestorPassword, Role.REQUESTOR);
            createDemoUser("Test Support Engineer", "support@test.com", supportPassword, Role.SUPPORT_ENGINEER);
            createDemoUser("Second Support Engineer", "support2@test.com", secondSupportPassword, Role.SUPPORT_ENGINEER);
        };
    }

    private void createDemoUser(String name, String email, String password, Role role) {
        if (password.isBlank() || users.findByEmail(email).isPresent()) {
            return;
        }

        var user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(encoder.encode(password));
        user.setRole(role);
        users.save(user);
    }
}
