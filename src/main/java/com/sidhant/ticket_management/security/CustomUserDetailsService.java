package com.sidhant.ticket_management.security;

import com.sidhant.ticket_management.entity.Role;
import com.sidhant.ticket_management.entity.User;
import com.sidhant.ticket_management.repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return new AuthenticatedUser(user);
    }

    public static final class AuthenticatedUser extends org.springframework.security.core.userdetails.User {

        private final Long id;
        private final Role role;

        private AuthenticatedUser(User user) {
            super(user.getEmail(), user.getPassword(),
                    List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
            this.id = user.getId();
            this.role = user.getRole();
        }

        public Long getId() {
            return id;
        }

        public Role getRole() {
            return role;
        }
    }
}
