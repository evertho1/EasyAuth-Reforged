package xyz.nikitacartes.easyauth.interfaces;

/**
 * Per-connection login decision, implemented by {@code Connection}.
 */
public interface ConnectionAuth {
    /**
     * Marks that this connection goes through vanilla online authentication.
     * The server only accepts such a connection after Mojang verified it.
     */
    void easyAuth$setMojangVerified(boolean verified);

    boolean easyAuth$isMojangVerified();
}
