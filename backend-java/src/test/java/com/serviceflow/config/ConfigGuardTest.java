package com.serviceflow.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.serviceflow.crypto.Fernet;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfigGuardTest {

    private static AppProperties props(String env, String secret, String encKey, List<String> cors) {
        return new AppProperties(env, secret, encKey, 480, cors, true, false, "../frontend/dist", "", "", "Admin");
    }

    @Test
    void productionRefusesWeakSecretMissingEncryptionKeyAndWildcardCors() {
        String key = Fernet.generateKey();
        var weakSecret = assertThrows(IllegalStateException.class,
                () -> new ConfigGuard(props("production", "change-me-in-production", key, List.of("https://a.example"))).validate());
        assertTrue(weakSecret.getMessage().contains("SECRET_KEY"));

        var noKey = assertThrows(IllegalStateException.class,
                () -> new ConfigGuard(props("production", "x".repeat(40), "", List.of("https://a.example"))).validate());
        assertTrue(noKey.getMessage().contains("ENCRYPTION_KEY"));

        var wildcard = assertThrows(IllegalStateException.class,
                () -> new ConfigGuard(props("production", "x".repeat(40), key, List.of("*"))).validate());
        assertTrue(wildcard.getMessage().contains("CORS"));
    }

    @Test
    void validProductionAndDevelopmentConfigsPass() {
        assertDoesNotThrow(() -> new ConfigGuard(props("production", "x".repeat(40), Fernet.generateKey(), List.of("https://a.example"))).validate());
        assertDoesNotThrow(() -> new ConfigGuard(props("development", "change-me-in-production", "", List.of("*"))).validate());
        assertThrows(IllegalArgumentException.class, () -> new ConfigGuard(props("development", "s", "not-a-fernet-key", List.of())).validate());
    }
}
