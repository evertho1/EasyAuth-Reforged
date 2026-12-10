package xyz.nikitacartes.easyauth.integrations;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static xyz.nikitacartes.easyauth.EasyAuth.extendedConfig;
import static xyz.nikitacartes.easyauth.EasyAuth.gameDirectory;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.*;

/**
 * Cached name -> Mojang uuid lookups (kept in memory and in {@code EasyAuth/mojang-cache.json}),
 * and the decision whether a connection has to pass online authentication.
 */
public class MojangUuidCache {
    // Answers this recent are trusted even if the client uuid differs, to not hammer the rate limited API
    private static final long MIN_REFRESH_MILLIS = 60_000;

    private static final Gson gson = new Gson();
    private static Map<String, Entry> cache;

    private static final class Entry {
        UUID uuid; // null: no Mojang account has this name
        long checkedAt;

        Entry(UUID uuid, long checkedAt) {
            this.uuid = uuid;
            this.checkedAt = checkedAt;
        }
    }

    /**
     * @param username       name sent by the client, already checked to be a possible Mojang name
     * @param clientUuid     uuid sent by the client, may be null
     * @param preventOffline offline players must not use the names of Mojang accounts
     * @return true if the connection has to continue with online authentication
     */
    public static boolean needsOnlineAuth(String username, UUID clientUuid, boolean preventOffline) {
        // Mojang uuids are random (version 4); offline uuids are name based (version 3)
        boolean looksOnline = clientUuid != null && clientUuid.version() == 4;
        if (!looksOnline && !preventOffline) {
            return false;
        }

        String key = username.toLowerCase(Locale.ENGLISH);
        Entry cached = get(key);
        if (cached != null) {
            long age = System.currentTimeMillis() - cached.checkedAt;
            boolean fresh = age < extendedConfig.mojangApiSettings.cacheExpirySeconds * 1000L;
            if (age < MIN_REFRESH_MILLIS || (fresh && (preventOffline || (cached.uuid != null && cached.uuid.equals(clientUuid))))) {
                return matches(cached, clientUuid, preventOffline);
            }
        }

        long start = System.currentTimeMillis();
        try {
            Entry entry = new Entry(MojangApi.getUuid(username), System.currentTimeMillis());
            LogDebug("Mojang API lookup for " + username + " took " + (System.currentTimeMillis() - start) + " ms");
            put(key, entry);
            return matches(entry, clientUuid, preventOffline);
        } catch (IOException | RuntimeException e) {
            LogWarn("Mojang API lookup for " + username + " failed after " + (System.currentTimeMillis() - start) + " ms: " + e);
            if (cached != null) {
                return matches(cached, clientUuid, preventOffline);
            }
            // Unknown name. A client with a Mojang style uuid has to prove it; others stay offline,
            // unless offline players must be kept away from online names (then fail closed).
            return looksOnline || preventOffline;
        }
    }

    private static boolean matches(Entry entry, UUID clientUuid, boolean preventOffline) {
        return entry.uuid != null && (preventOffline || entry.uuid.equals(clientUuid));
    }

    private static Path file() {
        return gameDirectory.resolve("EasyAuth").resolve("mojang-cache.json");
    }

    private static synchronized Entry get(String key) {
        if (cache == null) {
            cache = new HashMap<>();
            try {
                if (Files.exists(file())) {
                    Map<String, Entry> loaded = gson.fromJson(Files.readString(file(), StandardCharsets.UTF_8),
                            new TypeToken<Map<String, Entry>>() {}.getType());
                    if (loaded != null) {
                        cache.putAll(loaded);
                    }
                }
            } catch (IOException | RuntimeException e) {
                LogWarn("Failed to read " + file() + ": " + e);
            }
        }
        return cache.get(key);
    }

    private static synchronized void put(String key, Entry entry) {
        get(key); // loads the file, so it is not overwritten with a partial map
        cache.put(key, entry);
        try {
            Files.createDirectories(file().getParent());
            Path temp = file().resolveSibling("mojang-cache.json.tmp");
            Files.writeString(temp, gson.toJson(cache), StandardCharsets.UTF_8);
            Files.move(temp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LogWarn("Failed to write " + file() + ": " + e);
        }
    }
}
