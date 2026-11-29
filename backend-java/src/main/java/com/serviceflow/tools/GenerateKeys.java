package com.serviceflow.tools;

import com.serviceflow.crypto.Fernet;
import java.security.SecureRandom;
import java.util.Base64;

/** Prints fresh secrets (see README for how to run it). */
public final class GenerateKeys {
    public static void main(String[] args) {
        byte[] secret = new byte[48];
        new SecureRandom().nextBytes(secret);
        System.out.println("SECRET_KEY=" + Base64.getUrlEncoder().withoutPadding().encodeToString(secret));
        System.out.println("ENCRYPTION_KEY=" + Fernet.generateKey());
    }
}
