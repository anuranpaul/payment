package com.eigen.payment;

import com.eigen.payment.security.EncryptionService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EncryptionServiceTest {
    private final EncryptionService encryption = new EncryptionService("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");

    @Test
    void usesRandomizedAuthenticatedEncryptionAndRoundTrips() {
        String first = encryption.encrypt("4111111111111111");
        String second = encryption.encrypt("4111111111111111");
        assertNotEquals(first, second);
        assertEquals("4111111111111111", encryption.decrypt(first));
    }

    @Test
    void detectsCiphertextTampering() {
        byte[] bytes = java.util.Base64.getDecoder().decode(encryption.encrypt("sensitive"));
        bytes[bytes.length - 1] ^= 1;
        assertThrows(IllegalStateException.class,
                () -> encryption.decrypt(java.util.Base64.getEncoder().encodeToString(bytes)));
    }
}
