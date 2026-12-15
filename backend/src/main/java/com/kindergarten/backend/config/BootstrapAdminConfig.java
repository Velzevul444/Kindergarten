package com.kindergarten.backend.config;

import com.kindergarten.backend.domain.Role;
import com.kindergarten.backend.domain.UserAccount;
import com.kindergarten.backend.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Configuration
public class BootstrapAdminConfig {
    @Bean
    ApplicationRunner bootstrapAdmin(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.email:}") String email,
            @Value("${app.bootstrap.name:System Administrator}") String name,
            @Value("${app.bootstrap.password:}") String password) {
        return args -> createIfConfigured(userAccountRepository, passwordEncoder, email, name, password);
    }

    @Transactional
    void createIfConfigured(
            UserAccountRepository repository,
            PasswordEncoder passwordEncoder,
            String email,
            String name,
            String password) {
        if (email == null || email.isBlank()) return;
        if (repository.findByEmailIgnoreCase(email.trim()).isPresent()) return;
        if (password == null || password.length() < 10) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD должен содержать не менее 10 символов");
        }
        UserAccount admin = new UserAccount();
        admin.setEmail(email.trim().toLowerCase(java.util.Locale.ROOT));
        admin.setName(name == null || name.isBlank() ? "System Administrator" : name.trim());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setEnabled(true);
        admin.setPasswordChangeRequired(true);
        admin.setRoles(Set.of(Role.ADMIN));
        repository.save(admin);
    }
}
