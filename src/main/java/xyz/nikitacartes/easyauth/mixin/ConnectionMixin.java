package xyz.nikitacartes.easyauth.mixin;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
//? if >= 1.20.2 {
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
//?} else {
/*import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
*///?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.nikitacartes.easyauth.event.AuthEventHandler;
import xyz.nikitacartes.easyauth.interfaces.ConnectionAuth;
import xyz.nikitacartes.easyauth.interfaces.PlayerAuth;
import xyz.nikitacartes.easyauth.utils.PacketBuffer;

import static xyz.nikitacartes.easyauth.EasyAuth.extendedConfig;

@Mixin(Connection.class)
public abstract class ConnectionMixin implements ConnectionAuth {
    @Unique
    private volatile boolean easyAuth$mojangVerified = false;

    @Override
    public void easyAuth$setMojangVerified(boolean verified) {
        easyAuth$mojangVerified = verified;
    }

    @Override
    public boolean easyAuth$isMojangVerified() {
        return easyAuth$mojangVerified;
    }

    @Inject(method = "genericsFtw", at = @At("HEAD"), cancellable = true)
    private static void easyAuth$onHandlePacket(Packet<?> packet, PacketListener listener, CallbackInfo ci) {
        boolean isServerPlayNetworkHandler = listener instanceof ServerGamePacketListenerImpl;
        if (extendedConfig.allowAllPackets || (isServerPlayNetworkHandler && AuthEventHandler.isSkipAllAuthChecksApplicable(((ServerGamePacketListenerImpl) listener).player))) {
            return;
        }
        if (isServerPlayNetworkHandler) {
            ServerPlayer player = ((ServerGamePacketListenerImpl) listener).player;
            if (!((PlayerAuth) player).easyAuth$isAuthenticated()) {
                if (!AuthEventHandler.isAllowedPacket(player, packet)) {
                    boolean buffered = false;
                    if (extendedConfig.bufferCustomPacketsUntilLogin && packet instanceof ServerboundCustomPayloadPacket) {
                        if (!((PlayerAuth) player).easyAuth$bufferPacket(packet)) {
                            return; // authenticated meanwhile
                        }
                        buffered = true; // the buffer now owns it (and frees it if it has no room)
                    }
                    if (!buffered) {
                        // Cancelling skips handle(), which is what frees a custom payload before 1.20.2
                        PacketBuffer.release(packet);
                    }
                    ci.cancel();
                }
            }
        }
    }
}
