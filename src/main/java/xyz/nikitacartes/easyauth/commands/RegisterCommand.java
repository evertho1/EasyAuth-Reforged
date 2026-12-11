package xyz.nikitacartes.easyauth.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import xyz.nikitacartes.easyauth.integrations.FabricPermissions;
import xyz.nikitacartes.easyauth.storage.PlayerEntryV1;
import xyz.nikitacartes.easyauth.interfaces.PlayerAuth;
import xyz.nikitacartes.easyauth.utils.AuthHelper;
import xyz.nikitacartes.easyauth.utils.StoneCutterUtils;
import xyz.nikitacartes.easyauth.utils.IpLimitManager;

import net.minecraft.server.MinecraftServer;

import java.time.ZonedDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.string;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static xyz.nikitacartes.easyauth.EasyAuth.*;
import static xyz.nikitacartes.easyauth.utils.AuthHelper.checkGlobalPassword;
import static xyz.nikitacartes.easyauth.utils.AuthHelper.hashPassword;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogError;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogRegister;


public class RegisterCommand {

    // Registering the "/reg" alias
    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (config.enableGlobalPassword && !config.singleUseGlobalPassword) {
            return;
        }
        LiteralCommandNode<CommandSourceStack> node = registerRegister(dispatcher);
        if (extendedConfig.aliases.register) {
            dispatcher.register(literal("reg")
                    .requires(FabricPermissions.require("easyauth.commands.register", true))
                    .redirect(node));
        }
    }

    // Registering the "/register" command
    public static LiteralCommandNode<CommandSourceStack> registerRegister(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (config.enableGlobalPassword && config.singleUseGlobalPassword) {
            return dispatcher.register(literal("register")
                    .requires(FabricPermissions.require("easyauth.commands.register", true))
                    .then(argument("globalPassword", string())
                            .then(argument("password", string())
                                    .then(argument("passwordAgain", string())
                                            .executes(ctx -> register(ctx.getSource(),
                                                    getString(ctx, "globalPassword"),
                                                    getString(ctx, "password"),
                                                    getString(ctx, "passwordAgain")))
                                    )
                            )
                    )
                    .executes(ctx -> {
                        langConfig.enterPassword.send(ctx.getSource());
                        return 0;
                    }));
        } else {
            return dispatcher.register(literal("register")
                    .requires(FabricPermissions.require("easyauth.commands.register", true))
                    .then(argument("password", string())
                            .then(argument("passwordAgain", string())
                                    .executes(ctx -> register(ctx.getSource(),
                                            getString(ctx, "password"),
                                            getString(ctx, "passwordAgain")))
                            )
                    )
                    .executes(ctx -> {
                        langConfig.enterPassword.send(ctx.getSource());
                        return 0;
                    }));
        }
    }

    private static int register(CommandSourceStack source, String globalPassword, String pass1, String pass2) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerAuth playerAuth = (PlayerAuth) player;

        if (playerAuth.easyAuth$isAuthenticated()) {
            langConfig.alreadyAuthenticated.send(source);
            return 0;
        }

        if (config.enableGlobalPassword && config.singleUseGlobalPassword) {
            // BCrypt takes a noticeable time, and a player who has not logged in can send this, so the global
            // password is checked off the server thread and the result is applied back on it, like /login does.
            UUID uuid = player.getUUID();
            if (!pendingGlobalChecks.add(uuid)) {
                // The previous /register of this player is still being checked
                return 0;
            }
            MinecraftServer server = source.getServer();
            try {
                THREADPOOL.submit(() -> {
                    Boolean correct;
                    try {
                        correct = checkGlobalPassword(globalPassword.toCharArray());
                    } catch (RuntimeException e) {
                        LogError("Global password check failed for " + StoneCutterUtils.getUsername(player), e);
                        correct = null;
                    }
                    Boolean result = correct;
                    server.execute(() -> {
                        try {
                            applyGlobalPasswordResult(source, player, playerAuth, result, pass1, pass2);
                        } finally {
                            pendingGlobalChecks.remove(uuid);
                        }
                    });
                });
            } catch (RejectedExecutionException e) {
                pendingGlobalChecks.remove(uuid);
                langConfig.unknownError.send(source);
            }
        }
        return 0;
    }

    // Players whose global password is being checked right now, so a spammed /register cannot queue many hashes
    private static final Set<UUID> pendingGlobalChecks = ConcurrentHashMap.newKeySet();

    // Runs on the server thread with the result of the global password check
    private static void applyGlobalPasswordResult(CommandSourceStack source, ServerPlayer player, PlayerAuth playerAuth,
                                                  Boolean correct, String pass1, String pass2) {
        // The player may have left, or logged in another way, while the password was checked
        if (player.hasDisconnected() || playerAuth.easyAuth$isAuthenticated()) {
            return;
        }
        if (correct == null) {
            langConfig.unknownError.send(source);
            return;
        }
        if (correct) {
            try {
                register(source, pass1, pass2);
            } catch (CommandSyntaxException e) {
                LogError("Register after the global password check failed", e);
            }
            return;
        }
        PlayerEntryV1 playerData = playerAuth.easyAuth$getPlayerEntryV1();

        playerData.loginTries++;
        if (playerData.loginTries >= config.maxLoginTries && config.maxLoginTries != -1) { // Player exceeded maxLoginTries
            String username = StoneCutterUtils.getUsername(player);
            LogRegister("Player " + username + " exceeded global password tries limit.");
            playerData.lastKickedDate = ZonedDateTime.now();
            playerData.loginTries = 0;
            playerData.update();
            player.connection.disconnect(langConfig.wrongGlobalPassword.get());
            return;
        }
        langConfig.wrongGlobalPassword.send(source);
    }

    // Method called for hashing the password & writing to DB
    private static int register(CommandSourceStack source, String pass1, String pass2) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerAuth playerAuth = (PlayerAuth) player;

        if (config.enableGlobalPassword && !config.singleUseGlobalPassword) {
            langConfig.loginRequired.send(source);
            return 0;
        } else if (playerAuth.easyAuth$isAuthenticated()) {
            langConfig.alreadyAuthenticated.send(source);
            return 0;
        } else if (!pass1.equals(pass2)) {
            langConfig.matchPassword.send(source);
            return 0;
        }

        if (pass1.length() < extendedConfig.minPasswordLength) {
            langConfig.minPasswordChars.send(source, extendedConfig.minPasswordLength);
            return 0;
        } else if (pass1.length() > extendedConfig.maxPasswordLength && extendedConfig.maxPasswordLength != -1) {
            langConfig.maxPasswordChars.send(source, extendedConfig.maxPasswordLength);
            return 0;
        } else if (AuthHelper.isTooLongToHash(pass1)) {
            langConfig.maxPasswordChars.send(source, AuthHelper.MAX_PASSWORD_BYTES);
            return 0;
        }

        // Check IP limit before allowing registration
        String username = StoneCutterUtils.getUsername(player);
        String ipAddress = playerAuth.easyAuth$getIpAddress();
        PlayerEntryV1 playerData = playerAuth.easyAuth$getPlayerEntryV1();
        if (IpLimitManager.isIpLimitExceeded(ipAddress, username, playerData)) {
            LogRegister("Player " + username + " exceeded IP limit from " + ipAddress);
            if (IpLimitManager.shouldBlockExcessRegistration()) {
                IpLimitManager.notifyAdmins(source.getServer(), ipAddress, username);
                langConfig.ipLimitExceeded.send(source);
                return 0;
            } else {
                // Just notify admins but allow registration
                IpLimitManager.notifyAdmins(source.getServer(), ipAddress, username);
            }
        }

        if (!playerData.password.isEmpty()) {
            langConfig.alreadyRegistered.send(source);
            return 0;
        }
        playerAuth.easyAuth$setAuthenticated(true);
        playerAuth.easyAuth$restoreTrueLocation();
        langConfig.registerSuccess.send(source);
        // player.getServer().getPlayerManager().sendToAll(new PlayerListS2CPacket(PlayerListS2CPacket.Action.ADD_PLAYER, player));

        // Hash off the server thread, then write the entry back on the server thread
        // (the entry is also read and written there, e.g. on logout).
        THREADPOOL.submit(() -> {
            String hash = hashPassword(pass1.toCharArray());
            source.getServer().execute(() -> {
                if (hash == null) {
                    // Nothing was saved: don't leave the player logged in on an account without a password.
                    LogRegister("Player " + username + "{" + player.getStringUUID() + "} could not be registered: password hashing failed");
                    playerAuth.easyAuth$setAuthenticated(false);
                    player.connection.disconnect(langConfig.unknownError.get());
                    return;
                }
                playerData.password = hash;
                playerData.registrationDate = ZonedDateTime.now();
                playerData.lastIp = playerAuth.easyAuth$getIpAddress();
                playerData.lastAuthenticatedDate = ZonedDateTime.now();
                playerAuth.easyAuth$setPlayerEntryV1(playerData);
                playerData.update();

                // Invalidate IP cache after registration
                IpLimitManager.invalidateCache(playerData.lastIp);

                LogRegister("Player " + username + "{" + player.getStringUUID() + "} successfully registered");
            });
        });
        return 0;
    }
}
