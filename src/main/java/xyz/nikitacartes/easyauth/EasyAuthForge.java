package xyz.nikitacartes.easyauth;

//? if forge {
/*import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import xyz.nikitacartes.easyauth.commands.AccountCommand;
import xyz.nikitacartes.easyauth.commands.AuthCommand;
import xyz.nikitacartes.easyauth.commands.LoginCommand;
import xyz.nikitacartes.easyauth.commands.LogoutCommand;
import xyz.nikitacartes.easyauth.commands.RegisterCommand;
import xyz.nikitacartes.easyauth.event.AuthEventHandler;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static xyz.nikitacartes.easyauth.EasyAuth.langConfig;
import static xyz.nikitacartes.easyauth.EasyAuth.loadConfigs;
import static xyz.nikitacartes.easyauth.EasyAuth.loadDatabase;
import static xyz.nikitacartes.easyauth.EasyAuth.migrateConfigs;
import static xyz.nikitacartes.easyauth.EasyAuth.reloadConfigs;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogInfo;

/^*
 * Forge 1.20.1 (47.x) entrypoint of the unofficial "EasyAuth Reforged" fork.
 * Server-side only: vanilla clients can join (displayTest = IGNORE_SERVER_VERSION).
 ^/
@Mod(EasyAuthForge.MOD_ID)
public class EasyAuthForge {
    public static final String MOD_ID = "easyauth";

    // Server for the reload listener; set on start, cleared on stop.
    private static volatile MinecraftServer runningServer;

    public EasyAuthForge() {
        EasyAuth.gameDirectory = FMLPaths.GAMEDIR.get();
        LogInfo("EasyAuth mod by NikitaCartes (unofficial Forge port: EasyAuth Reforged)");

        migrateConfigs();
        loadConfigs();
        loadDatabase();

        var gameBus = MinecraftForge.EVENT_BUS;
        gameBus.addListener(this::onRegisterCommands);
        gameBus.addListener(this::onServerStarted);
        gameBus.addListener(this::onServerStopped);
        gameBus.addListener(this::onAddReloadListeners);
        gameBus.addListener(this::onBreakBlock);
        gameBus.addListener(this::onUseBlock);
        gameBus.addListener(this::onUseItem);
        gameBus.addListener(this::onAttackEntity);
        gameBus.addListener(this::onUseEntity);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        var dispatcher = event.getDispatcher();
        RegisterCommand.registerCommand(dispatcher);
        LoginCommand.registerCommand(dispatcher);
        LogoutCommand.registerCommand(dispatcher);
        AuthCommand.registerCommand(dispatcher);
        AccountCommand.registerCommand(dispatcher);
    }

    private void onServerStarted(ServerStartedEvent event) {
        runningServer = event.getServer();
        EasyAuth.onStartServer(event.getServer());
    }

    private void onServerStopped(ServerStoppedEvent event) {
        try {
            EasyAuth.onStopServer(event.getServer());
        } finally {
            runningServer = null;
        }
    }

    // Equivalent of Fabric's START_DATA_PACK_RELOAD: reloads configs on /reload.
    private void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new PreparableReloadListener() {
            @Override
            public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                                                  ProfilerFiller prepProfiler, ProfilerFiller applyProfiler,
                                                  Executor backgroundExecutor, Executor gameExecutor) {
                return CompletableFuture.completedFuture(null)
                        .thenCompose(barrier::wait)
                        .thenRunAsync(() -> {
                            MinecraftServer server = runningServer;
                            if (server == null) {
                                return;
                            }
                            reloadConfigs(server);
                            langConfig.configurationReloaded.send(server);
                        }, gameExecutor);
            }
        });
    }

    private void onBreakBlock(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer)) {
            return;
        }
        if (!AuthEventHandler.onBreakBlock(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    // These Forge events are also fired on the client (single player, or a client that has the mod installed),
    // with a LocalPlayer. Only ServerPlayer carries the auth state, so the cast in AuthEventHandler would throw.
    private void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer)) {
            return;
        }
        if (AuthEventHandler.onUseBlock(event.getEntity()) == InteractionResult.FAIL) {
            event.setCanceled(true);
        }
    }

    private void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer)) {
            return;
        }
        if (AuthEventHandler.onUseItem(event.getEntity()).getResult() == InteractionResult.FAIL) {
            event.setCanceled(true);
        }
    }

    private void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer)) {
            return;
        }
        if (AuthEventHandler.onAttackEntity(event.getEntity()) == InteractionResult.FAIL) {
            event.setCanceled(true);
        }
    }

    private void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer)) {
            return;
        }
        if (AuthEventHandler.onUseEntity(event.getEntity()) == InteractionResult.FAIL) {
            event.setCanceled(true);
        }
    }
}
*///?}
