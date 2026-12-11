package xyz.nikitacartes.easyauth.event;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthEventHandlerTest {
    @Test
    void commandItselfAndWithArguments() {
        assertTrue(AuthEventHandler.isAllowedCommand("help", "help"));
        assertTrue(AuthEventHandler.isAllowedCommand("help 2", "help"));
        assertTrue(AuthEventHandler.isAllowedCommand("tp x", "/tp"));
        assertTrue(AuthEventHandler.isAllowedCommand("tp x", " tp "));
    }

    @Test
    void notAPrefixMatch() {
        assertFalse(AuthEventHandler.isAllowedCommand("helpop", "help"));
        assertFalse(AuthEventHandler.isAllowedCommand("tpa", "tp"));
        assertFalse(AuthEventHandler.isAllowedCommand("tphere x", "tp"));
    }

    @Test
    void emptyOrMissingAllowsNothing() {
        assertFalse(AuthEventHandler.isAllowedCommand("help", null));
        assertFalse(AuthEventHandler.isAllowedCommand("help", ""));
        assertFalse(AuthEventHandler.isAllowedCommand("help", "/"));
    }
}
