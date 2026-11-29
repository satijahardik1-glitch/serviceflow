package com.serviceflow.config;

import com.serviceflow.crypto.Fernet;
import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Fails fast at startup when the configuration is unsafe for production. */
@Component
public class ConfigGuard {

    private static final Set<String> INSECURE_SECRETS =
            Set.of("", "change-me-in-production", "change-this-to-a-long-random-string", "replace-with-a-long-random-string");

    private final AppProperties props;

    public ConfigGuard(AppProperties props) {
        this.props = props;
    }

    @PostConstruct
    void validate() {
        if (props.encryptionKey() != null && !props.encryptionKey().isBlank()) {
            new Fernet(props.encryptionKey()); // throws IllegalArgumentException if malformed
        }
        if (!props.isProduction()) {
            return;
        }
        List<String> problems = new ArrayList<>();
        String secret = props.secretKey() == null ? "" : props.secretKey();
        if (INSECURE_SECRETS.contains(secret) || secret.length() < 32) {
            problems.add("SECRET_KEY must be a random string of at least 32 characters");
        }
        if (props.encryptionKey() == null || props.encryptionKey().isBlank()) {
            problems.add("ENCRYPTION_KEY is required (32 random bytes, url-safe base64 - see README)");
        }
        if (props.corsOrigins().contains("*")) {
            problems.add("CORS_ORIGINS must not contain '*'");
        }
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Insecure production configuration: " + String.join("; ", problems));
        }
    }
}
