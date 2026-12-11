package xyz.nikitacartes.easyauth.mixin;

//? if forge {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.players.PlayerList;
import xyz.nikitacartes.easyauth.event.AuthEventHandler;
import java.net.SocketAddress;
*///?}
import com.mojang.authlib.GameProfile;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.nikitacartes.easyauth.EasyAuth;
import xyz.nikitacartes.easyauth.integrations.MojangUuidCache;
import xyz.nikitacartes.easyauth.interfaces.ConnectionAuth;
import xyz.nikitacartes.easyauth.storage.PlayerEntryV1;
import xyz.nikitacartes.easyauth.utils.Identity;
import xyz.nikitacartes.easyauth.utils.PlayersCache;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static xyz.nikitacartes.easyauth.integrations.MojangApi.getUuid;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.*;

@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin {
    //? if >= 1.20.2 {
    @Shadow
    public GameProfile authenticatedProfile;
    //?} else {
    /*@Shadow
    public GameProfile gameProfile;
    *///?}

    @Shadow
    private ServerLoginPacketListenerImpl.State state;

    @Final
    @Shadow
    MinecraftServer server;

    @Final
    @Shadow
    Connection connection;

    //? if forge {
    /*// The Mojang verified owner of a name takes it from a session that has not logged in
    @WrapOperation(method = "handleAcceptedLogin()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;canPlayerLogin(Ljava/net/SocketAddress;Lcom/mojang/authlib/GameProfile;)Lnet/minecraft/network/chat/Component;"))
    private Component easyAuth$accountOwnerTakesName(PlayerList manager, SocketAddress address, GameProfile profile, Operation<Component> original) {
        return AuthEventHandler.canJoinReplacingUnauthenticated(((ConnectionAuth) connection).easyAuth$isMojangVerified(),
                profile, manager, () -> original.call(manager, address, profile));
    }
    *///?}

    @Unique
    private static final Pattern pattern = Pattern.compile("^[a-zA-Z0-9_]{1,16}$");

    /**
     * Checks whether the player has purchased an account.
     * If so, server is presented as online, and continues as in normal-online mode.
     * Otherwise, player is marked as ready to be accepted into the game.
     *
     * @param packet
     * @param ci
     */
    @Inject(
            method = "handleHello(Lnet/minecraft/network/protocol/login/ServerboundHelloPacket;)V",
            at = @At(
                    value = "INVOKE",
                    //? if >= 1.20.2 {
                    target = "Lnet/minecraft/server/MinecraftServer;usesAuthentication()Z"
                    //?} else {
                    /*target = "Lcom/mojang/authlib/GameProfile;<init>(Ljava/util/UUID;Ljava/lang/String;)V",
                    shift = At.Shift.AFTER,
                    remap = false
                    *///?}
            ),
            cancellable = true
    )
    private void checkPremium(ServerboundHelloPacket packet, CallbackInfo ci) {
        String username = packet.name();

        LogDebug("UUID of player " + username + " is " + packet.profileId());

        PlayerEntryV1 playerData;
        try {
            playerData = PlayersCache.loadOrRegister(username);
        } catch (RuntimeException e) {
            // Failing open here would show a registered player as unregistered, and let a new password replace theirs
            LogError("Database unavailable during login for " + username, e);
            ((ServerLoginPacketListenerImpl) (Object) this).disconnect(EasyAuth.langConfig.databaseError.get());
            ci.cancel();
            return;
        }
        easyAuth$cachedName = username;
        easyAuth$cachedEntry = playerData;

        if (server.usesAuthentication()) {
            if (Identity.isSeparated()) {
                easyAuth$decidePerConnection(packet, playerData, ci);
                return;
            }
            try {
                Matcher matcher = pattern.matcher(username);

                if (playerData.onlineAccount == PlayerEntryV1.OnlineAccount.FALSE) {
                    LogDebug("Player " + username + " is forced to be offline");

                    easyAuth$acceptOffline(username, ci);
                    return;
                }
                if (playerData.onlineAccount == PlayerEntryV1.OnlineAccount.TRUE) {
                    LogDebug("Player " + username + " is cached as online player. Authentication continues as vanilla");
                    return;
                }
                if (!matcher.matches()) {
                    // Player definitely doesn't have a mojang account
                    LogDebug("Player " + username + " doesn't have a valid username for Mojang account");

                    playerData.onlineAccount = PlayerEntryV1.OnlineAccount.FALSE;
                    playerData.update();

                    easyAuth$acceptOffline(username, ci);
                } else {
                    UUID onlineUuid = getUuid(username);

                    if ((EasyAuth.extendedConfig.preventOfflinePlayersWithOnlineUsernames && onlineUuid != null) || checkUuid(packet.profileId(), onlineUuid)) {
                        // Caches the request
                        playerData.onlineAccount = PlayerEntryV1.OnlineAccount.TRUE;
                        playerData.update();
                        // Authentication continues in the original method
                    } else {
                        if (onlineUuid == null) {
                            LogDebug("Player " + username + " doesn't have a Mojang account");
                            playerData.onlineAccount = PlayerEntryV1.OnlineAccount.FALSE;
                            playerData.update();
                        } else {
                            LogInfo("Player " + username + " has a Mojang account, but UUID mismatch: expected " + onlineUuid + ", got " + packet.profileId());
                            if (!EasyAuth.extendedConfig.checkOfflinePlayersWithOnlineUsernames) {
                                playerData.onlineAccount = PlayerEntryV1.OnlineAccount.FALSE;
                                playerData.update();
                            }
                        }
                        easyAuth$acceptOffline(username, ci);
                    }
                }
            } catch (IOException | RuntimeException e) {
                // A RuntimeException (an unexpected API answer, for example) would otherwise escape the login
                // handler and drop the connection, instead of falling back like a failed lookup.
                LogError("checkPremium error", e);
                // Vanilla online auth must not be started by accident for an offline client
                UUID clientUuid = easyAuth$clientUuid(packet);
                boolean looksOnline = clientUuid != null && clientUuid.version() == 4;
                if (!looksOnline && !EasyAuth.extendedConfig.preventOfflinePlayersWithOnlineUsernames) {
                    easyAuth$acceptOffline(username, ci);
                }
            }
        }
    }

    // The PlayersCache entry this connection put. If the connection closes before the player joins, it is removed,
    // so names that only said hello (a flood of new names, for example) do not stay in memory.
    @Unique
    private volatile String easyAuth$cachedName = null;

    @Unique
    private volatile PlayerEntryV1 easyAuth$cachedEntry = null;

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void easyAuth$forgetCachedEntry(CallbackInfo ci) {
        PlayerEntryV1 entry = easyAuth$cachedEntry;
        if (entry != null) {
            PlayersCache.remove(easyAuth$cachedName, entry);
        }
    }

    // Result of the Mojang API lookup made off the Netty thread for this connection, used when the hello runs again
    @Unique
    private volatile Boolean easyAuth$lookupResult = null;

    @Unique
    private volatile boolean easyAuth$lookupPending = false;

    // The account type is decided by this client only, never by what an earlier join with the same name stored
    @Unique
    private void easyAuth$decidePerConnection(ServerboundHelloPacket packet, PlayerEntryV1 playerData, CallbackInfo ci) {
        String username = packet.name();
        boolean offlineByDefault = EasyAuth.config.offlineByDefault && playerData.onlineAccount != PlayerEntryV1.OnlineAccount.TRUE;

        boolean needsOnlineAuth = false;
        if (!offlineByDefault && pattern.matcher(username).matches()) {
            UUID clientUuid = easyAuth$clientUuid(packet);
            boolean preventOffline = EasyAuth.extendedConfig.preventOfflinePlayersWithOnlineUsernames;
            Boolean decided = easyAuth$lookupResult != null ? easyAuth$lookupResult
                    : MojangUuidCache.decideWithoutLookup(username, clientUuid, preventOffline);
            if (decided == null) {
                // The Mojang API has to be asked. Ask it on another thread and run this hello again with the answer,
                // instead of holding the Netty thread, which also serves other connections, for up to the timeouts.
                ci.cancel();
                if (easyAuth$lookupPending) {
                    return; // a second hello while the first one waits
                }
                easyAuth$lookupPending = true;
                ServerLoginPacketListenerImpl self = (ServerLoginPacketListenerImpl) (Object) this;
                MojangUuidCache.lookupLater(() -> {
                    easyAuth$lookupResult = MojangUuidCache.needsOnlineAuth(username, clientUuid, preventOffline);
                    if (!connection.isConnected()) {
                        return;
                    }
                    try {
                        self.handleHello(packet);
                    } catch (RuntimeException e) {
                        LogError("Login of " + username + " failed after the Mojang API lookup", e);
                        self.disconnect(Component.translatable("multiplayer.disconnect.invalid_player_data"));
                    }
                });
                return;
            }
            needsOnlineAuth = decided;
        }

        if (needsOnlineAuth) {
            LogDebug("Player " + username + ": connection continues with online authentication");
            ((ConnectionAuth) connection).easyAuth$setMojangVerified(!connection.isMemoryConnection());
            return;
        }
        LogDebug("Player " + username + ": connection is accepted as offline");
        easyAuth$acceptOffline(username, ci);
    }

    @Unique
    private UUID easyAuth$clientUuid(ServerboundHelloPacket packet) {
        //? if >= 1.20.2 {
        return packet.profileId();
        //?} else {
        /*return packet.profileId().orElse(null);
        *///?}
    }

    @Unique
    private void easyAuth$acceptOffline(String username, CallbackInfo ci) {
        //? if >= 1.20.2 {
        this.authenticatedProfile = getGameProfile(username);
        //?} else {
        /*this.gameProfile = getGameProfile(username);
        *///?}
        // Set the state after the profile: tick() on the server thread reads the profile when it sees the state
        state = getReadyState();
        ci.cancel();
    }

    @Unique
    private GameProfile getGameProfile(String name) {
        // Check if player has a forced UUID set
        PlayerEntryV1 playerData = PlayersCache.get(name);
        if (playerData != null && playerData.forcedUuid != null && !playerData.forcedUuid.isEmpty()) {
            try {
                UUID forcedUuid = UUID.fromString(playerData.forcedUuid);
                LogInfo("Using forced UUID " + forcedUuid + " for player " + name);
                return new GameProfile(forcedUuid, name);
            } catch (IllegalArgumentException e) {
                LogError("Invalid forced UUID for player " + name + ": " + playerData.forcedUuid, e);
            }
        }
        //? if >= 1.20.2 {
        return new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        //?} else {
        /*return new GameProfile(null, name);
        *///?}
    }

    @Unique
    private ServerLoginPacketListenerImpl.State getReadyState() {
        //? if >= 1.20.2 {
        return ServerLoginPacketListenerImpl.State.VERIFYING;
        //?} elif forge {
        /*// Forge's own offline login goes through NEGOTIATING (FML handshake and PlayerNegotiationEvent, where
        // mods such as LuckPerms pre-load the user). tick() moves it to READY_TO_ACCEPT afterwards.
        return ServerLoginPacketListenerImpl.State.NEGOTIATING;
        *///?} else {
        /*return ServerLoginPacketListenerImpl.State.READY_TO_ACCEPT;
        *///?}
    }

    @Unique
    private boolean checkUuid(UUID uuid, UUID onlineUuid) {
        return uuid.equals(onlineUuid);
    }

    @Unique
    private boolean checkUuid(Optional<UUID> uuid, UUID onlineUuid) {
        return uuid.isPresent() && uuid.get().equals(onlineUuid);
    }
}
