package xyz.nikitacartes.easyauth.integrations;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
        Boolean decided = decideWithoutLookup(username, clientUuid, preventOffline);
        if (decided != null) {
            return decided;
        }

        boolean looksOnline = clientUuid != null && clientUuid.version() == 4;
        String key = username.toLowerCase(Locale.ENGLISH);
        Entry cached = get(key);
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

    /**
     * The same decision as {@link #needsOnlineAuth}, when it can be made without asking the Mojang API.
     *
     * @return the decision, or null if the API has to be asked (a network call that can take seconds)
     */
    public static Boolean decideWithoutLookup(String username, UUID clientUuid, boolean preventOffline) {
        // Mojang uuids are random (version 4); offline uuids are name based (version 3)
        boolean looksOnline = clientUuid != null && clientUuid.version() == 4;
        if (!looksOnline && !preventOffline) {
            return false;
        }

        Entry cached = get(username.toLowerCase(Locale.ENGLISH));
        if (cached != null) {
            long age = System.currentTimeMillis() - cached.checkedAt;
            boolean fresh = age < extendedConfig.mojangApiSettings.cacheExpirySeconds * 1000L;
            if (age < MIN_REFRESH_MILLIS || (fresh && (preventOffline || (cached.uuid != null && cached.uuid.equals(clientUuid))))) {
                return matches(cached, clientUuid, preventOffline);
            }
        }
        return null;
    }

    // Mojang API lookups run here, not on the Netty thread of the connection: a Netty thread serves many
    // connections, players already in game included, and a lookup can take up to the connect + read timeouts.
    private static final ExecutorService LOOKUPS = Executors.newFixedThreadPool(16, runnable -> {
        Thread thread = new Thread(runnable, "EasyAuth Mojang lookup");
        thread.setDaemon(true);
        return thread;
    });

    public static void lookupLater(Runnable lookup) {
        LOOKUPS.execute(lookup);
    }

    private static boolean matches(Entry entry, UUID clientUuid, boolean preventOffline) {
        return entry.uuid != null && (preventOffline || entry.uuid.equals(clientUuid));
    }

    private static Path file() {
        return gameDirectory.resolve("EasyAuth").resolve("mojang-cache.json");
    }

    // Read from the Netty threads (decideWithoutLookup), written from the lookup pool. The file is rewritten
    // whole on every new name, so that write must not hold the lock the Netty threads read under.
    private static volatile ConcurrentHashMap<String, Entry> cache;
    private static final Object WRITE_LOCK = new Object();

    private static ConcurrentHashMap<String, Entry> cache() {
        ConcurrentHashMap<String, Entry> loaded = cache;
        if (loaded == null) {
            synchronized (MojangUuidCache.class) {
                loaded = cache;
                if (loaded == null) {
                    ConcurrentHashMap<String, Entry> fresh = new ConcurrentHashMap<>();
                    try {
                        if (Files.exists(file())) {
                            Map<String, Entry> fromFile = gson.fromJson(Files.readString(file(), StandardCharsets.UTF_8),
                                    new TypeToken<Map<String, Entry>>() {}.getType());
                            if (fromFile != null) {
                                fromFile.forEach((key, entry) -> {
                                    if (key != null && entry != null) {
                                        fresh.put(key, entry);
                                    }
                                });
                            }
                        }
                    } catch (IOException | RuntimeException e) {
                        LogWarn("Failed to read " + file() + ": " + e);
                    }
                    cache = loaded = fresh;
                }
            }
        }
        return loaded;
    }

    private static Entry get(String key) {
        return cache().get(key);
    }

    private static void put(String key, Entry entry) {
        ConcurrentHashMap<String, Entry> map = cache(); // loads the file, so it is not overwritten with a partial map
        map.put(key, entry);
        synchronized (WRITE_LOCK) {
            try {
                Files.createDirectories(file().getParent());
                Path temp = file().resolveSibling("mojang-cache.json.tmp");
                Files.writeString(temp, gson.toJson(map), StandardCharsets.UTF_8);
                Files.move(temp, file(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                LogWarn("Failed to write " + file() + ": " + e);
            }
        }
    }
}
