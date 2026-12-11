package xyz.nikitacartes.easyauth.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import xyz.nikitacartes.easyauth.integrations.FabricPermissions;
import xyz.nikitacartes.easyauth.storage.PlayerEntryV1;
import xyz.nikitacartes.easyauth.utils.AuthHelper;
import xyz.nikitacartes.easyauth.interfaces.PlayerAuth;
import xyz.nikitacartes.easyauth.utils.StoneCutterUtils;
import xyz.nikitacartes.easyauth.utils.IpLimitManager;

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
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogError;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogLogin;

public class LoginCommand {

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> node = registerLogin(dispatcher); // Registering the "/login" command
        if (extendedConfig.aliases.login) {
            dispatcher.register(literal("l")
                    .requires(FabricPermissions.require("easyauth.commands.login", true))
                    .redirect(node));
        }
    }

    public static LiteralCommandNode<CommandSourceStack> registerLogin(CommandDispatcher<CommandSourceStack> dispatcher) {
        return dispatcher.register(literal("login")
                .requires(FabricPermissions.require("easyauth.commands.login", true))
                .then(argument("password", string())
                        .executes(ctx -> login(ctx.getSource(), getString(ctx, "password")) // Tries to authenticate user
                        ))
                .executes(ctx -> {
                    langConfig.enterPassword.send(ctx.getSource());
                    return 0;
                }));
    }

    // Players whose password is being checked right now, so a spammed /login cannot queue many hashes
    private static final Set<UUID> pendingLogins = ConcurrentHashMap.newKeySet();

    // Method called for checking the password
    private static int login(CommandSourceStack source, String pass) throws CommandSyntaxException {
        // Getting the player who send the command
        ServerPlayer player = source.getPlayerOrException();
        PlayerAuth playerAuth = (PlayerAuth) player;

        String username = StoneCutterUtils.getUsername(player);
        LogLogin("Player " + username + " is trying to login");
        if (playerAuth.easyAuth$isAuthenticated()) {
            LogLogin("Player " + username + " is already authenticated");
            langConfig.alreadyAuthenticated.send(source);
            return 0;
        }
        UUID uuid = player.getUUID();
        if (!pendingLogins.add(uuid)) {
            // The previous /login of this player is still being checked
            return 0;
        }
        PlayerEntryV1 playerData = playerAuth.easyAuth$getPlayerEntryV1();
        MinecraftServer server = source.getServer();

        // BCrypt takes a noticeable time (cost 12), so the password is checked off the server thread and the
        // result is applied back on it, like /register and /account do.
        try {
            THREADPOOL.submit(() -> {
                AuthHelper.PasswordOptions passwordResult;
                try {
                    passwordResult = AuthHelper.checkPassword(playerData, pass.toCharArray());
                } catch (RuntimeException e) {
                    LogError("Password check failed for " + username, e);
                    passwordResult = null;
                }
                AuthHelper.PasswordOptions result = passwordResult;
                server.execute(() -> {
                    try {
                        applyLoginResult(source, player, playerAuth, playerData, username, result);
                    } finally {
                        pendingLogins.remove(uuid);
                    }
                });
            });
        } catch (RejectedExecutionException e) {
            pendingLogins.remove(uuid);
            langConfig.unknownError.send(source);
        }
        return 0;
    }

    // Runs on the server thread with the result of the password check
    private static void applyLoginResult(CommandSourceStack source, ServerPlayer player, PlayerAuth playerAuth,
                                         PlayerEntryV1 playerData, String username, AuthHelper.PasswordOptions passwordResult) {
        // The player may have left, or logged in another way, while the password was checked
        if (player.hasDisconnected() || playerAuth.easyAuth$isAuthenticated()) {
            return;
        }
        if (passwordResult == null) {
            langConfig.unknownError.send(source);
            return;
        }

        if (passwordResult == AuthHelper.PasswordOptions.CORRECT) {
            LogLogin("Player " + username + " provide correct password");
            if (playerData.lastKickedDate.plusSeconds(config.resetLoginAttemptsTimeout).isAfter(ZonedDateTime.now())) {
                LogLogin("Player " + username + " will be kicked due to kick timeout");
                player.connection.disconnect(langConfig.loginTriesExceeded.get());
                return;
            }
            langConfig.successfullyAuthenticated.send(source);
            playerAuth.easyAuth$setAuthenticated(true);
            playerAuth.easyAuth$restoreTrueLocation();
            playerData.lastAuthenticatedDate = ZonedDateTime.now();
            playerData.loginTries = 0;
            String oldIp = playerData.lastIp;
            playerData.lastIp = playerAuth.easyAuth$getIpAddress();
            playerData.update();
            
            // Invalidate IP cache if IP changed
            if (!oldIp.equals(playerData.lastIp)) {
                IpLimitManager.invalidateCache(oldIp);
                IpLimitManager.invalidateCache(playerData.lastIp);
            }
            // player.getServer().getPlayerManager().sendToAll(new PlayerListS2CPacket(PlayerListS2CPacket.Action.ADD_PLAYER, player));
            return;
        } else if (passwordResult == AuthHelper.PasswordOptions.NOT_REGISTERED) {
            LogLogin("Player " + username + " is not registered");
            if (config.enableGlobalPassword && config.singleUseGlobalPassword) {
                langConfig.registerRequiredWithGlobalPassword.send(source);
                return;
            }
            langConfig.registerRequired.send(source);
            return;
        }
        playerData.loginTries++;
        if (playerData.loginTries >= config.maxLoginTries && config.maxLoginTries != -1) { // Player exceeded maxLoginTries
            LogLogin("Player " + username + " exceeded max login tries");
            // Send the player a different error message if the max login tries is 1.
            playerData.lastKickedDate = ZonedDateTime.now();
            playerData.loginTries = 0;
            playerData.update();
            if (config.maxLoginTries == 1) {
                player.connection.disconnect(langConfig.wrongPassword.get());
            } else {
                player.connection.disconnect(langConfig.loginTriesExceeded.get());
            }
            return;
        }
        LogLogin("Player " + username + " provided wrong password");
        // Sending wrong pass message
        langConfig.wrongPassword.send(source);
    }
}
