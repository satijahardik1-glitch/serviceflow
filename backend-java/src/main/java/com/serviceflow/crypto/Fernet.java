package com.serviceflow.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Fernet symmetric encryption (AES-128-CBC + HMAC-SHA256), wire-compatible with Python's
 * {@code cryptography.fernet.Fernet}. Data encrypted by the Python backend can be read here and vice versa
 * when the same key is used.
 */
public final class Fernet {

    private static final byte VERSION = (byte) 0x80;
    private static final int IV_LEN = 16, TS_LEN = 8, MAC_LEN = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] signingKey;
    private final byte[] encryptionKey;

    public Fernet(String urlSafeBase64Key) {
        byte[] key;
        try {
            key = Base64.getUrlDecoder().decode(urlSafeBase64Key.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Fernet key must be 32 url-safe base64-encoded bytes");
        }
        if (key.length != 32) {
            throw new IllegalArgumentException("Fernet key must be 32 url-safe base64-encoded bytes");
        }
        this.signingKey = Arrays.copyOfRange(key, 0, 16);
        this.encryptionKey = Arrays.copyOfRange(key, 16, 32);
    }

    public static String generateKey() {
        byte[] key = new byte[32];
        RANDOM.nextBytes(key);
        return Base64.getUrlEncoder().encodeToString(key);
    }

    public String encrypt(String plaintext) {
        byte[] iv = new byte[IV_LEN];
        RANDOM.nextBytes(iv);
        return encrypt(plaintext.getBytes(StandardCharsets.UTF_8), Instant.now().getEpochSecond(), iv);
    }

    /** Deterministic variant, exposed for tests. */
    String encrypt(byte[] data, long timestampSeconds, byte[] iv) {
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"), new IvParameterSpec(iv));
            byte[] ciphertext = cipher.doFinal(data);

            ByteBuffer body = ByteBuffer.allocate(1 + TS_LEN + IV_LEN + ciphertext.length);
            body.put(VERSION).putLong(timestampSeconds).put(iv).put(ciphertext);
            byte[] mac = hmac(body.array());

            ByteBuffer token = ByteBuffer.allocate(body.capacity() + MAC_LEN);
            token.put(body.array()).put(mac);
            return Base64.getUrlEncoder().encodeToString(token.array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        }
    }

    /** @throws FernetException when the token is malformed, tampered with, or encrypted with another key */
    public String decrypt(String token) {
        byte[] raw;
        try {
            raw = Base64.getUrlDecoder().decode(token.trim());
        } catch (IllegalArgumentException e) {
            throw new FernetException("Invalid token encoding");
        }
        if (raw.length < 1 + TS_LEN + IV_LEN + 16 + MAC_LEN || raw[0] != VERSION) {
            throw new FernetException("Invalid token");
        }
        byte[] signed = Arrays.copyOfRange(raw, 0, raw.length - MAC_LEN);
        byte[] mac = Arrays.copyOfRange(raw, raw.length - MAC_LEN, raw.length);
        if (!MessageDigest.isEqual(mac, hmac(signed))) {
            throw new FernetException("Invalid signature");
        }
        try {
            byte[] iv = Arrays.copyOfRange(signed, 1 + TS_LEN, 1 + TS_LEN + IV_LEN);
            byte[] ciphertext = Arrays.copyOfRange(signed, 1 + TS_LEN + IV_LEN, signed.length);
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"), new IvParameterSpec(iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new FernetException("Invalid token");
        }
    }

    private byte[] hmac(byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC failed", e);
        }
    }

    public static final class FernetException extends RuntimeException {
        public FernetException(String message) {
            super(message);
        }
    }
}
