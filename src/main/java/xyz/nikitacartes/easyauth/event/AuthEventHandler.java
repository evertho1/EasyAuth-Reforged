package xyz.nikitacartes.easyauth.event;

//? if < 1.21.9 {
/*import com.mojang.authlib.GameProfile;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
//? if >= 1.20.2 {
import net.minecraft.network.protocol.common.*;
//?}
//? if >= 1.20.5 {
import net.minecraft.network.protocol.cookie.ServerboundCookieResponsePacket;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
//?} else {
/*import net.minecraft.network.protocol.status.ServerboundPingRequestPacket;
*///?}
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
//? if >= 1.21.9 {
import net.minecraft.server.players.NameAndId;
//?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
//? if < 1.21.2 {
/*import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
*///?}
import xyz.nikitacartes.easyauth.integrations.VanishIntegration;
import xyz.nikitacartes.easyauth.storage.PlayerEntryV1;
import xyz.nikitacartes.easyauth.storage.database.DBReadException;
import xyz.nikitacartes.easyauth.integrations.FloodgateApiHelper;
import xyz.nikitacartes.easyauth.interfaces.ConnectionAuth;
import xyz.nikitacartes.easyauth.interfaces.PlayerAuth;
import xyz.nikitacartes.easyauth.utils.AccountCleanup;
import xyz.nikitacartes.easyauth.utils.Identity;
import xyz.nikitacartes.easyauth.utils.IpLimitManager;
import xyz.nikitacartes.easyauth.utils.PlayersCache;
import xyz.nikitacartes.easyauth.utils.StoneCutterUtils;
import xyz.nikitacartes.easyauth.utils.Utils;

//? if forge {
/*import java.util.List;
import java.util.function.Supplier;
*///?}
import java.net.SocketAddress;
import java.time.ZonedDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static xyz.nikitacartes.easyauth.EasyAuth.*;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogDebug;

/**
 * This class will take care of actions players try to do,
 * and cancel them if they aren't authenticated
 */
public class AuthEventHandler {

    public static Pattern usernamePattern;

    private static final Map<UUID, Long> lastAcceptedPacketByPlayer = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> administratorCache = new ConcurrentHashMap<>();

    public static boolean isAllowedPacket(ServerPlayer player, Packet<?> packet) {
        if (packet instanceof ServerboundKeepAlivePacket
                || packet instanceof ServerboundResourcePackPacket
                || packet instanceof ServerboundAcceptTeleportationPacket
                || packet instanceof ServerboundChatSessionUpdatePacket
                || packet instanceof ServerboundChatAckPacket
                || packet instanceof ServerboundClientCommandPacket
                || packet instanceof ServerboundCommandSuggestionPacket
                || packet instanceof ServerboundChatCommandPacket
                || packet instanceof ServerboundPingRequestPacket
                //? if >= 1.21.5 {
                || packet instanceof ServerboundPlayerLoadedPacket
                //?}
                //? if >= 1.21.2 {
                || packet instanceof ServerboundClientTickEndPacket
                //?}
                //? if >= 1.20.5 {
                || packet instanceof ServerboundCookieResponsePacket
                || packet instanceof ServerboundChatCommandSignedPacket
                //?}
                //? if >= 1.20.2 {
                || packet instanceof ServerboundPongPacket
                || packet instanceof ServerboundClientInformationPacket
                || packet instanceof ServerboundChunkBatchReceivedPacket
                || packet instanceof ServerboundConfigurationAcknowledgedPacket
                //?} else {
                /*|| packet instanceof ServerboundPongPacket
                // Sent right after joining (language, skin layers, main hand, chat visibility).
                // If it is dropped the client does not send it again until an option changes.
                || packet instanceof ServerboundClientInformationPacket
                *///?}
        ) {
            return true;
        }

        // Movement packets are handled separately
        if (packet instanceof ServerboundMovePlayerPacket ||
                packet instanceof ServerboundMovePlayerPacket.PosRot ||
                packet instanceof ServerboundMovePlayerPacket.Rot ||
                packet instanceof ServerboundMovePlayerPacket.StatusOnly ||
                packet instanceof ServerboundMovePlayerPacket.Pos ||
                packet instanceof ServerboundPlayerInputPacket) {
            return true;
        }

        // Unlike player movement, vehicle movement has no handler that puts the player back,
        // so a player who joins riding a boat or horse could move it around before logging in.
        if (extendedConfig.allowMovement && packet instanceof ServerboundMoveVehiclePacket) {
            return true;
        }

        if (extendedConfig.allowChat && packet instanceof ServerboundChatPacket) {
            return true;
        }

        if (extendedConfig.allowBlockInteraction && packet instanceof ServerboundUseItemOnPacket) {
            return true;
        }

        if (extendedConfig.allowEntityInteraction && packet instanceof ServerboundInteractPacket) {
            return true;
        }

        if (extendedConfig.allowItemUsing && packet instanceof ServerboundUseItemPacket) {
            return true;
        }

        //? if >=26.3 {
        if (packet instanceof ServerboundPunchPacket) {
        //?} else {
        /*if (packet instanceof ServerboundSwingPacket) {
        *///?}
            return extendedConfig.allowBlockInteraction || extendedConfig.allowEntityInteraction || extendedConfig.allowEntityAttacking;
        }
        
        if (packet instanceof ServerboundPlayerActionPacket actionPacket) {
            var action = actionPacket.getAction();
            if (action == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK ||
                    action == ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK ||
                    action == ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK) {
                return extendedConfig.allowBlockBreaking;
            }
            if (action == ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS ||
                    action == ServerboundPlayerActionPacket.Action.DROP_ITEM) {
                return extendedConfig.allowItemDropping;
            }
            if (action == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) {
                return extendedConfig.allowItemMoving;
            }
            if (action == ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM) {
                return extendedConfig.allowItemUsing;
            }
            return false;
        }

        if (extendedConfig.allowItemMoving && (
                packet instanceof ServerboundContainerClickPacket ||
                packet instanceof ServerboundSetCreativeModeSlotPacket ||
                packet instanceof ServerboundSetCarriedItemPacket ||
                packet instanceof ServerboundContainerClosePacket ||
                packet instanceof ServerboundContainerButtonClickPacket
        )) {
            return true;
        }

        if (packet instanceof ServerboundCustomPayloadPacket) {
            if (extendedConfig.allowCustomPackets) {
                return true;
            }

            if (extendedConfig.allowCustomPacketsForNonOp && !isAdministratorCached(player)) {
                return true;
            }

            //? if >= 1.20.5 {
            String customPacketIdentifier = ((ServerboundCustomPayloadPacket) packet).payload().type().id().toString();
            //?} else if >= 1.20.2 {
            /*String customPacketIdentifier = ((ServerboundCustomPayloadPacket) packet).payload().id().toString();
            *///?} else {
            /*String customPacketIdentifier = ((ServerboundCustomPayloadPacket) packet).getIdentifier().toString();
             *///?}

            if (isAllowedCustomPacket(customPacketIdentifier)) {
                return true;
            }

            if (config.debug) {
                LogDebug("Blocked custom packet " + customPacketIdentifier);
            }
        }

        //? if >= 1.21.6 {
        if (packet instanceof ServerboundCustomClickActionPacket) {
            if (extendedConfig.allowCustomPackets) {
                return true;
            }

            return extendedConfig.allowCustomPacketsForNonOp && !isAdministratorCached(player);
        }
        //?}

        return false;
    }

    public static boolean isAdministratorCached(ServerPlayer player) {
        UUID playerUuid = player.getUUID();
        return administratorCache.computeIfAbsent(playerUuid, ignored -> StoneCutterUtils.isAdministrator(player.server.getPlayerList(), player));
    }

    private static boolean isAllowedCustomPacket(String packetIdentifier) {
        if (packetIdentifier == null || extendedConfig.allowedCustomPackets == null) {
            return false;
        }

        for (String allowedPacketIdentifier : extendedConfig.allowedCustomPackets) {
            if (packetIdentifier.equals(allowedPacketIdentifier)) {
                return true;
            }
        }

        return false;
    }

    // Set only while a Mojang verified connection is being checked, see canJoinReplacingUnauthenticated
    private static boolean joiningMojangVerified = false;

    // A session that gives way to the owner of the Minecraft account: same name, other uuid and not logged in yet
    private static boolean isReplaceableByOwner(ServerPlayer other, String username, UUID joiningUuid) {
        return joiningMojangVerified && StoneCutterUtils.getUsername(other).equalsIgnoreCase(username)
                && !other.getUUID().equals(joiningUuid) && !((PlayerAuth) other).easyAuth$isAuthenticated();
    }

    //? if forge {
    /*// Runs the join checks of a login and, if a Mojang verified player passed all of them, kicks whoever holds the
    // name without having logged in. Offline connections never kick anyone.
    public static Component canJoinReplacingUnauthenticated(boolean mojangVerified, GameProfile profile, PlayerList manager,
                                                            Supplier<Component> checks) {
        joiningMojangVerified = mojangVerified && Identity.isSeparated() && manager.getServer().usesAuthentication();
        try {
            Component refusal = checks.get();
            if (refusal == null && joiningMojangVerified) {
                for (ServerPlayer other : List.copyOf(manager.getPlayers())) {
                    if (isReplaceableByOwner(other, profile.getName(), profile.getId())) {
                        LogDebug("Player " + profile.getName() + ": kicking the unauthenticated session, the account owner joined");
                        kickNow(other, langConfig.accountOwnerJoined.get());
                    }
                }
            }
            return refusal;
        } finally {
            joiningMojangVerified = false;
        }
    }

    // The listener's disconnect() only closes the channel later, and the owner must not be placed while this player is
    // still in the list. The close is queued after the packet, and waiting for it here lets the player be removed now.
    private static void kickNow(ServerPlayer player, Component reason) {
        Connection connection = player.connection.connection;
        connection.send(new ClientboundDisconnectPacket(reason));
        connection.disconnect(reason);
        connection.handleDisconnection();
    }
    *///?}

    /**
     * Player pre-join.
     * Returns text as a reason for disconnect or null to pass
     *
     * @param profile NameAndId|GameProfile of the player
     * @param manager PlayerList
     * @return Component if player should be disconnected
     */
    //? if >= 1.21.9 {
    public static Component checkCanPlayerJoinServer(NameAndId profile, PlayerList manager, SocketAddress socketAddress) {
    //?} else {
    /*public static Component checkCanPlayerJoinServer(GameProfile profile, PlayerList manager, SocketAddress socketAddress) {
    *///?}
        // No database: don't let anyone in (fail closed), like the halt on start
        if (DB == null || DB.isClosed()) {
            return langConfig.databaseError.getNonTranslatable();
        }

        // Getting the player. By this point, the player's game profile has been authenticated so the UUID is legitimate.
        String incomingPlayerUsername = StoneCutterUtils.getName(profile);
        Player onlinePlayer = manager.getPlayerByName(incomingPlayerUsername);

        // Same format as the address stored on the player (PlayerAuth#easyAuth$setIpAddress), so the comparisons
        // below and the IP limits work. Cutting toString() at the first ':' turned every IPv6 address into "[2001".
        String ip = Utils.getIp(socketAddress);
        if (ip == null) {
            ip = socketAddress.toString();
        }

        // The premium and the offline player of a name must never be online together. Vanilla only replaces sessions
        // with the same uuid, so refuse the new one (a logged in player is not kicked: an impostor must not remove the owner).
        // Sessions the account owner replaces are skipped here and kicked after all checks pass.
        UUID joiningUuid = StoneCutterUtils.getId(profile);
        int replacedSessionsOnIp = 0;
        if (Identity.isSeparated() && manager.getServer().usesAuthentication()) {
            for (ServerPlayer other : manager.getPlayers()) {
                if (isReplaceableByOwner(other, incomingPlayerUsername, joiningUuid)) {
                    if (ip.equals(((PlayerAuth) other).easyAuth$getIpAddress())) {
                        replacedSessionsOnIp++;
                    }
                } else if (StoneCutterUtils.getUsername(other).equalsIgnoreCase(incomingPlayerUsername) && !other.getUUID().equals(joiningUuid)) {
                    LogDebug("Player " + incomingPlayerUsername + " refused: another identity with this name is online");
                    return langConfig.playerAlreadyOnline.getNonTranslatable(incomingPlayerUsername);
                }
            }
        }

        // Player needs to be kicked, since there's already a player with that name
        // playing on the server
        if ((onlinePlayer != null) && ((PlayerAuth) onlinePlayer).easyAuth$isAuthenticated() && extendedConfig.preventAnotherLocationKick) {

            // if joining from same IP, allow the player to join
            if (!ip.equals(((PlayerAuth) onlinePlayer).easyAuth$getIpAddress())) {
                return langConfig.playerAlreadyOnline.getNonTranslatable(incomingPlayerUsername);
            }
        }

        // Checking if player username is valid. The pattern is generated when the config is (re)loaded.
        Matcher matcher = usernamePattern.matcher(incomingPlayerUsername);

        if (!(matcher.matches() || (extendedConfig.floodgateBypassRegex && FloodgateApiHelper.isFloodgatePlayer(StoneCutterUtils.getId(profile))))) {
            return langConfig.disallowedUsername.getNonTranslatable(extendedConfig.usernameRegexp);
        }
        // If the player name and registered name are different, kick the player if differentUsernameCase is enabled
        // Create in case of Floodgate player
        PlayerEntryV1 playerEntryV1;
        try {
            playerEntryV1 = PlayersCache.getOrLoadOrRegister(incomingPlayerUsername);
        } catch (DBReadException e) {
            return langConfig.databaseError.getNonTranslatable();
        }

        // A premium player does not share the offline identity: its spelling and failed logins do not apply.
        // The profile is final here, so anything but the offline (or forced) uuid passed online authentication.
        UUID incomingUuid = StoneCutterUtils.getId(profile);
        boolean separatePremium = Identity.isSeparated() && manager.getServer().usesAuthentication() && incomingUuid != null
                && !incomingUuid.equals(UUIDUtil.createOfflinePlayerUUID(incomingPlayerUsername))
                && !incomingUuid.toString().equalsIgnoreCase(playerEntryV1.forcedUuid);

        if (!separatePremium && !extendedConfig.allowCaseInsensitiveUsername && !playerEntryV1.username.equals(incomingPlayerUsername)) {
            return langConfig.differentUsernameCase.getNonTranslatable(incomingPlayerUsername);
        }

        if (!separatePremium && config.maxLoginTries != -1 && playerEntryV1.lastKickedDate.plusSeconds(config.resetLoginAttemptsTimeout).isAfter(ZonedDateTime.now())) {
            return langConfig.loginTriesExceeded.getNonTranslatable();
        }

        // Check concurrent session limit per IP
        boolean isOnlinePlayer = config.premiumAutoLogin && (onlinePlayer != null) && ((PlayerAuth) onlinePlayer).easyAuth$isUsingMojangAccount();
        if (IpLimitManager.isConcurrentSessionLimitExceeded(manager.getServer(), ip, isOnlinePlayer, replacedSessionsOnIp)) {
            LogDebug("Player " + incomingPlayerUsername + " blocked: concurrent session limit exceeded for IP " + ip);
            IpLimitManager.notifyAdmins(manager.getServer(), ip, incomingPlayerUsername);
            return langConfig.sessionLimitExceeded.getNonTranslatable();
        }

        return null;
    }

    public static void loadPlayerData(ServerPlayer player, Connection connection) {
        PlayerAuth playerAuth = (PlayerAuth) player;

        UUID playerUuid = player.getUUID();
        PlayerList playerManager = player.server.getPlayerList();
        administratorCache.put(playerUuid, StoneCutterUtils.isAdministrator(playerManager, player));

        // Create in case of Carpet player
        String username = StoneCutterUtils.getUsername(player);
        PlayerEntryV1 cache = PlayersCache.getOrCreate(username);
        boolean update = false;
        boolean mojangVerified = ((ConnectionAuth) connection).easyAuth$isMojangVerified();
        playerAuth.easyAuth$setMojangVerified(mojangVerified);
        // With separate identities the stored entry belongs to the offline player; premium players do not write to it
        boolean separate = Identity.isSeparated();
        if (!(separate && mojangVerified) && (cache.uuid == null || (separate && !cache.uuid.equals(player.getUUID())))) {
            cache.uuid = player.getUUID();
            update = true;
        }
        playerAuth.easyAuth$setPlayerEntryV1(cache);

        playerAuth.easyAuth$setIpAddress(connection);
        playerAuth.easyAuth$setSkipAuth();

        if (config.vanishUntilAuth) {
            ((PlayerAuth) player).easyAuth$wasVanished(VanishIntegration.isVanished(player));
        }

        if (playerAuth.easyAuth$canSkipAuth()) {
            playerAuth.easyAuth$setAuthenticated(true);

            update = false;
        } else if (cache.lastIp.equals(playerAuth.easyAuth$getIpAddress()) && cache.lastAuthenticatedDate.plusSeconds(config.sessionTimeout).isAfter(ZonedDateTime.now())) {
            playerAuth.easyAuth$setAuthenticated(true);

            cache.lastAuthenticatedDate = ZonedDateTime.now();
            update = true;
        }

        if (update) {
            cache.update();
        }

        if (isSkipAllAuthChecksApplicable(player)) {
            playerAuth.easyAuth$setAuthenticated(true);
        }

        if (config.vanishUntilAuth && !playerAuth.easyAuth$isAuthenticated()) {
            VanishIntegration.setVanished(player, true);
        }
    }

    // Player joining the server
    public static void onPlayerJoin(ServerPlayer player) {
        PlayerAuth playerAuth = (PlayerAuth) player;

        if (playerAuth.easyAuth$canSkipAuth()) {
            langConfig.onlinePlayerLogin.send(player);
            return;
        } else if (playerAuth.easyAuth$isAuthenticated()) {
            langConfig.validSession.send(player);
            return;
        } else if (isSkipAllAuthChecksApplicable(player)) {
            return;
        }

        // The cancelled doTick does not send the health. Without the health, the client of a dead player shows no death screen.
        if (player.isDeadOrDying()) {
            player.connection.send(new ClientboundSetHealthPacket(player.getHealth(), player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel()));
        }

        // Tries to rescue player from nether portal
        if (extendedConfig.tryPortalRescue) {
            BlockPos pos = player.blockPosition();
            player.teleportTo(pos.getX() + 0.5, player.getY(), pos.getZ() + 0.5);
            var world = StoneCutterUtils.getServerWorld(player);
            if (world.getBlockState(pos).getBlock().equals(Blocks.NETHER_PORTAL) || world.getBlockState(pos.above()).getBlock().equals(Blocks.NETHER_PORTAL)) {
                // Faking portal blocks to be air
                ClientboundBlockUpdatePacket feetPacket = new ClientboundBlockUpdatePacket(pos, Blocks.AIR.defaultBlockState());
                player.connection.send(feetPacket);

                ClientboundBlockUpdatePacket headPacket = new ClientboundBlockUpdatePacket(pos.above(), Blocks.AIR.defaultBlockState());
                player.connection.send(headPacket);
            }
        }
    }

    public static void onPlayerLeave(ServerPlayer player) {
        UUID playerUuid = player.getUUID();
        administratorCache.remove(playerUuid);
        lastAcceptedPacketByPlayer.remove(playerUuid);

        PlayerAuth playerAuth = (PlayerAuth) player;
        playerAuth.easyAuth$getPacketBuffer().discard();
        // The player keeps its own reference to the entry; the cache only hands it over from the login
        PlayerEntryV1 playerCache = playerAuth.easyAuth$getPlayerEntryV1();
        String username = StoneCutterUtils.getUsername(player);
        PlayersCache.remove(username, playerCache);
        // Last seen, for AccountCleanup. Only accounts without a password need it.
        long gameTime = StoneCutterUtils.getServerWorld(player).getServer().overworld().getGameTime();
        boolean needsLastSeen = playerCache == null || playerCache.password.isEmpty();
        if (playerAuth.easyAuth$canSkipAuth()) {
            if (needsLastSeen) {
                AccountCleanup.recordLastSeen(username, gameTime);
            }
            return;
        }

        if (playerAuth.easyAuth$isAuthenticated()) {
            // This branch already writes the whole entry: a second write of the time could land before it and be lost
            playerCache.lastSeenGameTime = gameTime;
            playerCache.lastAuthenticatedDate = ZonedDateTime.now();
            playerCache.update();
            return;
        }
        // No config check: the player can stay hidden after an admin disables hidePlayerCoords
        ((PlayerAuth) player).easyAuth$restoreTrueLocation();
        if (needsLastSeen) {
            AccountCleanup.recordLastSeen(username, gameTime);
        }
    }

    public static boolean isSkipAllAuthChecksApplicable(ServerPlayer player) {
        if (!extendedConfig.skipAllAuthChecks) {
            return false;
        }

        PlayerAuth playerAuth = (PlayerAuth) player;
        if (extendedConfig.skipAllAuthChecksNotForRegisteredPlayers && !playerAuth.easyAuth$getPlayerEntryV1().password.isEmpty()) {
            return false;
        }

        if (extendedConfig.skipAllAuthChecksNotForOperators && isAdministratorCached(player)) {
            return false;
        }

        return true;
    }

    // Player execute command
    public static InteractionResult onPlayerCommand(ServerPlayer player, String command) {
        // Getting the message to then be able to check it
        if (extendedConfig.allowCommands) {
            return InteractionResult.PASS;
        }
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (command == null) {
            return InteractionResult.PASS;
        }
        if (((PlayerAuth) player).easyAuth$isAuthenticated()) {
            return InteractionResult.PASS;
        }

        if (command.startsWith("login ")
                || command.startsWith("register ")
                || (extendedConfig.aliases.login && command.startsWith("l "))
                || (extendedConfig.aliases.register && command.startsWith("reg "))) {
            return InteractionResult.PASS;
        }

        String normalizedCommand = command.trim();
        if (normalizedCommand.startsWith("/")) {
            normalizedCommand = normalizedCommand.substring(1);
        }

        String lowercaseCommand = normalizedCommand.toLowerCase(Locale.ENGLISH);
        if (lowercaseCommand.equals("op")
                || lowercaseCommand.startsWith("op ")
                || lowercaseCommand.equals("minecraft:op")
                || lowercaseCommand.startsWith("minecraft:op ")
                || lowercaseCommand.equals("deop")
                || lowercaseCommand.startsWith("deop ")
                || lowercaseCommand.equals("minecraft:deop")
                || lowercaseCommand.startsWith("minecraft:deop ")) {
            administratorCache.clear();
        }

        String username = StoneCutterUtils.getUsername(player);
        for (String allowedCommand : extendedConfig.allowedCommands) {
            if (isAllowedCommand(command, allowedCommand)) {
                LogDebug("Player " + username + " executed command " + command + " without being authenticated.");
                return InteractionResult.PASS;
            }
        }
        LogDebug("Player " + username + " tried to execute command " + command + " without being authenticated.");
        ((PlayerAuth) player).easyAuth$sendAuthMessage();
        return InteractionResult.FAIL;
    }

    // Player chatting
    public static InteractionResult onPlayerChat(ServerPlayer player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowChat) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    // Player movement
    /**
     * Whether {@code command} is the allowed command itself or that command with arguments.
     * A plain prefix check let "help" also allow "helpop", or "tp" allow "tpa" and "tphere".
     */
    static boolean isAllowedCommand(String command, String allowedCommand) {
        if (allowedCommand == null) {
            return false;
        }
        String allowed = allowedCommand.trim();
        if (allowed.startsWith("/")) {
            allowed = allowed.substring(1);
        }
        if (allowed.isEmpty()) {
            return false;
        }
        return command.equals(allowed) || command.startsWith(allowed + " ");
    }

    public static InteractionResult onPlayerMove(ServerPlayer player) {
        // Player will fall if enabled (prevent fly kick)
        // Otherwise, movement should be disabled
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowMovement) {
            UUID playerUuid = player.getUUID();
            long now = System.nanoTime();
            long lastAcceptedPacket = lastAcceptedPacketByPlayer.getOrDefault(playerUuid, 0L);
            if (now >= lastAcceptedPacket + extendedConfig.teleportationTimeoutMs * 1_000_000L) {
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
                lastAcceptedPacketByPlayer.put(playerUuid, now);
            }
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    // Using a block (right-click function)
    public static InteractionResult onUseBlock(Player player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowBlockInteraction) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    // Breaking a block
    public static boolean onBreakBlock(Player player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowBlockBreaking) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return false;
        }
        return true;
    }

    // Using an item
    //? if >= 1.21.2 {
    public static InteractionResult onUseItem(Player player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowItemUsing) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }
    //?} else {
    /*public static InteractionResultHolder<ItemStack> onUseItem(Player player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowItemUsing) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResultHolder.fail(ItemStack.EMPTY);
        }

        return InteractionResultHolder.pass(ItemStack.EMPTY);
    }
    *///?}

    // Dropping an item
    public static InteractionResult onDropItem(Player player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowItemDropping) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    // Changing inventory (item moving etc.)
    public static InteractionResult onTakeItem(ServerPlayer player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowItemMoving) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }

    // Attacking an entity
    public static InteractionResult onAttackEntity(Player player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowEntityAttacking) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }

    // Interacting with entity
    public static InteractionResult onUseEntity(Player player) {
        if (!((PlayerAuth) player).easyAuth$isAuthenticated() && !extendedConfig.allowEntityInteraction) {
            ((PlayerAuth) player).easyAuth$sendAuthMessage();
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }

    public static void onPreLogin(ServerLoginPacketListenerImpl netHandler) {
        //? if >= 1.20.2 {
        if (extendedConfig.forcedOfflineUuid && netHandler.authenticatedProfile != null) {
            //? if >= 1.21.9 {
            netHandler.authenticatedProfile = UUIDUtil.createOfflineProfile(netHandler.authenticatedProfile.name());
            //?} else {
            /*netHandler.authenticatedProfile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(netHandler.authenticatedProfile.getName()), netHandler.authenticatedProfile.getName());
            *///?}
        }
        //?} else {
        /*if (extendedConfig.forcedOfflineUuid && netHandler.gameProfile != null) {
            netHandler.gameProfile = netHandler.createFakeProfile(netHandler.gameProfile);
        }
        *///?}
    }

}
