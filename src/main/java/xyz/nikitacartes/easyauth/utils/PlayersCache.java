package xyz.nikitacartes.easyauth.utils;

import xyz.nikitacartes.easyauth.storage.PlayerEntryV1;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

import static xyz.nikitacartes.easyauth.EasyAuth.DB;
import static xyz.nikitacartes.easyauth.EasyAuth.config;

// PlayersCache for player data
public class PlayersCache {
    // Written from the Netty login threads (loadOrRegister in handleHello) and from the server thread,
    // so it has to be a concurrent map: a plain HashMap can lose entries or corrupt under concurrent puts.
    private static final ConcurrentHashMap<String, PlayerEntryV1> playerDataCache = new ConcurrentHashMap<>();

    public static void put(String username, PlayerEntryV1 data) {
        playerDataCache.put(username, data);
    }

    public static PlayerEntryV1 get(String username) {
        return playerDataCache.get(username);
    }

    public static PlayerEntryV1 getOrLoadOrRegister(String username) {
        PlayerEntryV1 playerEntryV1 = playerDataCache.get(username);
        // Cache should contain the player's data, but Floodgate players are not cached for some reason
        if (playerEntryV1 == null) {
            playerEntryV1 = loadOrRegister(username);
        }
        return playerEntryV1;
    }

    // Loading an account into the cache and AccountCleanup deleting it take the lock of the name, so the cleanup
    // never deletes the database row of an account a connection has just loaded (its later update would be lost).
    private static final Object[] LOCKS = new Object[64];

    static {
        for (int i = 0; i < LOCKS.length; i++) {
            LOCKS[i] = new Object();
        }
    }

    public static Object lockFor(String username) {
        return LOCKS[Math.floorMod(username.toLowerCase(Locale.ENGLISH).hashCode(), LOCKS.length)];
    }

    public static PlayerEntryV1 loadOrRegister(String username) {
        synchronized (lockFor(username)) {
            PlayerEntryV1 playerEntryV1 = DB.getUserData(username);
            if (playerEntryV1 == null) {
                playerEntryV1 = new PlayerEntryV1(username);
                if (config.offlineByDefault) {
                    playerEntryV1.onlineAccount = PlayerEntryV1.OnlineAccount.FALSE;
                }
                DB.registerUser(playerEntryV1);
            }
            playerDataCache.put(username, playerEntryV1);
            return playerEntryV1;
        }
    }

    /**
     * Whether a connection (logging in or in game) holds the account of this name. Call with {@link #lockFor} held.
     */
    public static boolean isInUse(String username) {
        for (String name : playerDataCache.keySet()) {
            if (name.equalsIgnoreCase(username)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Removes the entry only if it is still this one. Another connection with the same name may have put a
     * newer entry since, and that one must stay: it is read again when that connection joins.
     */
    public static void remove(String username, PlayerEntryV1 entry) {
        if (entry != null) {
            playerDataCache.remove(username, entry);
        }
    }

    public static PlayerEntryV1 getOrCreate(String username) {
        return playerDataCache.computeIfAbsent(username, PlayerEntryV1::new);
    }

}
