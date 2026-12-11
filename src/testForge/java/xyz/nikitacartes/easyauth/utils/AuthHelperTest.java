package xyz.nikitacartes.easyauth.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthHelperTest {
    @Test
    void asciiLimitIs71Bytes() {
        assertFalse(AuthHelper.isTooLongToHash("a".repeat(71)));
        assertTrue(AuthHelper.isTooLongToHash("a".repeat(72)));
    }

    @Test
    void accentedLettersCountTwoBytes() {
        // BCrypt reads at most 72 bytes; "ç" is 2 bytes in UTF-8
        assertFalse(AuthHelper.isTooLongToHash("ç".repeat(35)));
        assertTrue(AuthHelper.isTooLongToHash("ç".repeat(36)));
    }
}
