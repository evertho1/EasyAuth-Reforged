package xyz.nikitacartes.easyauth.integrations;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class MojangApiTest {
    @Test
    void plainNameIsUnchanged() {
        assertEquals("Notch_123", MojangApi.encodeName("Notch_123"));
    }

    @Test
    void specialCharactersStayInOnePathSegment() {
        String encoded = MojangApi.encodeName("a/b?c#d e\"{");
        assertFalse(encoded.contains("/"));
        assertFalse(encoded.contains("?"));
        assertFalse(encoded.contains("#"));
        assertFalse(encoded.contains(" "));
        assertFalse(encoded.contains("+"));
        assertDoesNotThrow(() -> URI.create("https://api.mojang.com/users/profiles/minecraft/" + encoded));
    }
}
