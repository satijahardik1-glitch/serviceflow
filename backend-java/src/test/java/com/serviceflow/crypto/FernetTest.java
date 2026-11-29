package com.serviceflow.crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FernetTest {

    // Vectors produced by Python's cryptography.fernet.Fernet (the original backend)
    static final String KEY = "UJwyoUzZXtDRlqk3BxlKmfWFLkK1h5Zx7HvPVrWtGBk=";
    static final String PYTHON_TOKEN = "gAAAAABlU_EAAAECAwQFBgcICQoLDA0OD_h2Pp1JSE1eyGx-cHncqjIsbetRc24J3bTx5M84mYp0gczwwNig1lzwf_fS3gtXig==";
    static final String DEV_KEY = "XBRL4ftkC2EoenGhSK3BMDJYrfoIDY36snM3jBmLqpI=";
    static final String DEV_PYTHON_TOKEN = "gAAAAABq_tVzZ2ha-cxolSRMJfoWNimYgI9E8oJBD8AmSJXxsLId8xXZA4uaLerVm7ASgZgPhOjXCY5S86FzCLNVovxTvj_3Aw==";

    @Test
    void decryptsTokensProducedByPython() {
        assertEquals("XXXX-XXXX-1201", new Fernet(KEY).decrypt(PYTHON_TOKEN));
        assertEquals("Ünïcode ID 99", new Fernet(DEV_KEY).decrypt(DEV_PYTHON_TOKEN));
    }

    @Test
    void encryptionIsByteIdenticalToPythonForTheSameInputs() {
        byte[] iv = new byte[16];
        for (int i = 0; i < 16; i++) iv[i] = (byte) i;
        String token = new Fernet(KEY).encrypt("XXXX-XXXX-1201".getBytes(java.nio.charset.StandardCharsets.UTF_8), 1700000000L, iv);
        assertEquals(PYTHON_TOKEN, token);
    }

    @Test
    void roundTripAndRandomisedCiphertext() {
        Fernet f = new Fernet(Fernet.generateKey());
        String a = f.encrypt("secret-123"), b = f.encrypt("secret-123");
        assertTrue(a.startsWith("gAAAA"));
        assertNotEquals(a, b);
        assertEquals("secret-123", f.decrypt(a));
        assertEquals("secret-123", f.decrypt(b));
    }

    @Test
    void rejectsTamperedOrForeignTokens() {
        Fernet f = new Fernet(KEY);
        char[] chars = PYTHON_TOKEN.toCharArray();
        chars[60] = chars[60] == 'A' ? 'B' : 'A';
        assertThrows(Fernet.FernetException.class, () -> f.decrypt(new String(chars)));
        assertThrows(Fernet.FernetException.class, () -> new Fernet(Fernet.generateKey()).decrypt(PYTHON_TOKEN));
        assertThrows(Fernet.FernetException.class, () -> f.decrypt("not-a-token"));
        assertThrows(IllegalArgumentException.class, () -> new Fernet("too-short"));
    }
}
