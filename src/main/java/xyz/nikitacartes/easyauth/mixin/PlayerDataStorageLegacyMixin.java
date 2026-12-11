//? if <1.21 {
/*package xyz.nikitacartes.easyauth.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
//? if >= 1.20.3 {
import net.minecraft.nbt.NbtAccounter;
//?}
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.nikitacartes.easyauth.utils.Identity;
import xyz.nikitacartes.easyauth.interfaces.PlayerAuth;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;

import static xyz.nikitacartes.easyauth.EasyAuth.*;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogDebug;
import static xyz.nikitacartes.easyauth.utils.EasyLogger.LogWarn;

@Mixin(PlayerDataStorage.class)
public class PlayerDataStorageLegacyMixin {
    @Final
    @Shadow
    private File playerDir;

    // Migration from an offline-uuid player file to the online one (online-mode server, not separated).
    //? if >= 1.20.5 {
    // From 1.20.5 load(Player, String) only reads the file; load(Player) datafixes it and calls player.load,
    // so returning the offline tag here is enough.
    @Inject(
            method = "load(Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;)Ljava/util/Optional;",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/io/File;exists()Z"
            ),
            cancellable = true
    )
    private void fileExists(Player player, String extension, CallbackInfoReturnable<Optional<CompoundTag>> cir, @Local File mixinFile) {
        if (mixinFile.exists() && mixinFile.isFile()) {
            return;
        }
        File file = easyAuth$offlineMigrationFile(player, extension);
        if (file != null) try {
            cir.setReturnValue(Optional.of(NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap())));
        } catch (IOException e) {
            LogWarn(String.format("Failed to load player data for: %s", player.getGameProfile().getName()));
        }
    }
    //?} else {
    /^// Before 1.20.5 load(Player) reads the file, datafixes it, calls player.load(tag) and (on Forge) fires
    // PlayerEvent.LoadFromFile itself. Cancelling it with the offline tag skipped all of that, so the migrated
    // inventory and position were never applied. Point the method at the offline file instead and let it run.
    @ModifyVariable(
            method = "load(Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/nbt/CompoundTag;",
            at = @At("STORE"),
            ordinal = 0
    )
    private File useOfflineFileWhenMigrating(File file, @Local(argsOnly = true) Player player) {
        if (file.exists() && file.isFile()) {
            return file;
        }
        File offlineFile = easyAuth$offlineMigrationFile(player, ".dat");
        return offlineFile != null ? offlineFile : file;
    }
    ^///?}

    @Unique
    private File easyAuth$offlineMigrationFile(Player player, String extension) {
        String playername = player.getGameProfile().getName().toLowerCase(Locale.ENGLISH);
        PlayerAuth playerAuth = (PlayerAuth) player;
        if (Boolean.parseBoolean(serverProp.getProperty("online-mode")) && !Identity.isSeparated() && playerAuth.easyAuth$isUsingMojangAccount()) {
            File file = new File(this.playerDir, UUIDUtil.createOfflinePlayerUUID(player.getGameProfile().getName()) + extension);
            if (file.exists() && file.isFile()) {
                LogDebug(String.format("Migrating data for %s", playername));
                return file;
            }
            return null;
        }
        LogDebug(
                String.format("Not migrating %s, as premium status is '%s' and its data file is not present.",
                        playername, playerAuth.easyAuth$isUsingMojangAccount())
        );
        return null;
    }

    @WrapOperation(method = "save(Lnet/minecraft/world/entity/player/Player;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;saveWithoutId(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag saveTrueLocation(Player player, CompoundTag tag, Operation<CompoundTag> original) {
        CompoundTag result = original.call(player, tag);
        if (player instanceof PlayerAuth playerAuth) {
            playerAuth.easyAuth$writeTrueLocation(result);
        }
        return result;
    }
}
*///?}
