package xyz.nikitacartes.easyauth.utils;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import xyz.nikitacartes.easyauth.storage.PlayerEntryV1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static xyz.nikitacartes.easyauth.EasyAuth.*;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.*;

/**
 * Deletes the accounts without a password (created on the first connection, never registered) that were not seen
 * for {@code deleteUnregisteredAccountsAfterDays} days of running server. Time is the overworld game time, so days
 * when the server is off do not count. Only a forced uuid set by an admin keeps such an account.
 */
public final class AccountCleanup {
    public static final long TICKS_PER_DAY = 24L * 60 * 60 * 20;

    private static final AtomicBoolean RUNNING = new AtomicBoolean();
    private static ScheduledExecutorService scheduler;

    private AccountCleanup() {
    }

    public static synchronized void start(MinecraftServer server) {
        stop();
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "EasyAuth account cleanup");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleWithFixedDelay(() -> server.execute(() -> startPass(server)), 1, 60, TimeUnit.MINUTES);
    }

    public static synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    // Server thread: reads the game time and the online players, then works on the pool.
    private static void startPass(MinecraftServer server) {
        long days = extendedConfig.deleteUnregisteredAccountsAfterDays;
        if (days <= 0 || !server.isRunning() || !RUNNING.compareAndSet(false, true)) {
            return;
        }
        long now = server.overworld().getGameTime();
        Set<String> online = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(StoneCutterUtils.getUsername(player).toLowerCase(Locale.ENGLISH));
        }
        try {
            THREADPOOL.execute(() -> {
                try {
                    run(now, days * TICKS_PER_DAY, online);
                } catch (RuntimeException e) {
                    LogError("Account cleanup failed", e);
                } finally {
                    RUNNING.set(false);
                }
            });
        } catch (RejectedExecutionException e) {
            RUNNING.set(false);
        }
    }

    /**
     * Writes only the last seen time of an account without a password, read again from the database: the entry the
     * player holds can be older than the database (an admin may have set a password meanwhile) and must not be written.
     */
    public static void recordLastSeen(String username, long gameTime) {
        try {
            THREADPOOL.execute(() -> {
                synchronized (PlayersCache.lockFor(username)) {
                    try {
                        PlayerEntryV1 current = DB.getUserData(username);
                        if (current != null && current.password.isEmpty()) {
                            current.lastSeenGameTime = gameTime;
                            DB.updateUserData(current);
                        }
                    } catch (RuntimeException e) {
                        LogWarn("Could not record when " + username + " was last seen: " + e);
                    }
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Server stopping: the next cleanup pass gives the account the current time
        }
    }

    private static boolean keeps(PlayerEntryV1 entry) {
        return !entry.password.isEmpty() || (entry.forcedUuid != null && !entry.forcedUuid.isEmpty());
    }

    static void run(long now, long maxAge, Set<String> online) {
        HashMap<String, PlayerEntryV1> all;
        try {
            all = DB.getAllData();
        } catch (UnsupportedOperationException e) {
            return; // LevelDB
        }
        int stamped = 0;
        int deleted = 0;
        for (PlayerEntryV1 entry : all.values()) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            if (keeps(entry)) {
                continue;
            }
            // No time yet (account from before this option) or a time from a reset world: seen now
            boolean stamp = entry.lastSeenGameTime == null || entry.lastSeenGameTime > now;
            if (!stamp && now - entry.lastSeenGameTime < maxAge) {
                continue;
            }
            synchronized (PlayersCache.lockFor(entry.username)) {
                if (online.contains(entry.username.toLowerCase(Locale.ENGLISH)) || PlayersCache.isInUse(entry.username)) {
                    continue; // its leave records the time
                }
                // Read again: the account may have changed since getAllData
                PlayerEntryV1 current = DB.getUserData(entry.username);
                if (current == null || keeps(current)) {
                    continue;
                }
                if (current.lastSeenGameTime == null || current.lastSeenGameTime > now) {
                    current.lastSeenGameTime = now;
                    if (DB.updateUserData(current)) {
                        stamped++;
                    }
                } else if (now - current.lastSeenGameTime >= maxAge && DB.deleteUserData(current.username)) {
                    deleted++;
                }
            }
        }
        if (stamped > 0 || deleted > 0) {
            LogInfo("Account cleanup: deleted " + deleted + " accounts without a password not seen for "
                    + maxAge / TICKS_PER_DAY + " days, recorded the time of " + stamped);
        }
    }
}
