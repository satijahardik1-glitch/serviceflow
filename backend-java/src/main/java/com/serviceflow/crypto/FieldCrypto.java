package com.serviceflow.crypto;

import com.serviceflow.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import org.springframework.stereotype.Component;

/** Field-level encryption for sensitive values (ID numbers). Wire-compatible with the Python backend. */
@Component
public class FieldCrypto {

    private static final String TOKEN_PREFIX = "gAAAA";
    private final Fernet fernet;

    public FieldCrypto(AppProperties props) {
        String key = props.encryptionKey();
        if (key == null || key.isBlank()) {
            // development/test convenience only - production requires ENCRYPTION_KEY (see ConfigGuard)
            key = derive(props.secretKey());
        }
        this.fernet = new Fernet(key);
    }

    static String derive(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(("sf-enc:" + secret).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public String encrypt(String value) {
        return value == null || value.isEmpty() ? null : fernet.encrypt(value);
    }

    public String decrypt(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        if (!value.startsWith(TOKEN_PREFIX)) {
            return value; // legacy plaintext
        }
        try {
            return fernet.decrypt(value);
        } catch (Fernet.FernetException e) {
            return null;
        }
    }

    /** "•••• 1201": safe to show to the owner. */
    public String mask(String value) {
        String plain = decrypt(value);
        if (plain == null || plain.isEmpty()) {
            return null;
        }
        return "•••• " + plain.substring(Math.max(0, plain.length() - 4));
    }
}
