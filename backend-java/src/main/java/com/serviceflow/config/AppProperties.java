package com.serviceflow.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String environment,
        String secretKey,
        String encryptionKey,
        int accessTokenExpireMinutes,
        List<String> corsOrigins,
        boolean rateLimitEnabled,
        boolean seedDemoData,
        String frontendDist,
        String adminEmail,
        String adminPassword,
        String adminName) {

    public boolean isProduction() {
        return "production".equalsIgnoreCase(environment);
    }
}
