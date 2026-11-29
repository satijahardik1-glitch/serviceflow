package com.serviceflow.bootstrap;

import com.serviceflow.config.AppProperties;
import com.serviceflow.domain.User;
import com.serviceflow.repo.UserRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first admin from ADMIN_EMAIL / ADMIN_PASSWORD (/ ADMIN_NAME) on startup, if that user does not exist.
 * This is the production way to get an admin (demo seeding is disabled there). Remove the variables afterwards.
 */
@Component
@Order(2)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppProperties props;
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public AdminBootstrap(AppProperties props, UserRepository users, PasswordEncoder encoder) {
        this.props = props;
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = props.adminEmail() == null ? "" : props.adminEmail().strip().toLowerCase(Locale.ROOT);
        if (email.isEmpty()) {
            return;
        }
        String password = props.adminPassword() == null ? "" : props.adminPassword();
        if (password.length() < 12 || password.chars().noneMatch(Character::isDigit) || password.chars().noneMatch(Character::isLetter)) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at least 12 characters and contain letters and numbers");
        }
        if (users.findByEmail(email).isPresent()) {
            log.info("Admin {} already exists - nothing to do (you can remove ADMIN_EMAIL / ADMIN_PASSWORD now)", email);
            return;
        }
        User admin = new User();
        admin.name = props.adminName() == null || props.adminName().isBlank() ? "Platform Admin" : props.adminName();
        admin.email = email;
        admin.hashedPassword = encoder.encode(password);
        admin.role = "admin";
        users.save(admin);
        log.info("Admin {} created", email);
    }
}
