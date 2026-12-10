package xyz.nikitacartes.easyauth.utils;

import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
//? if >= 1.20.2 {
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
//?} else {
/*import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
*///?}

import java.util.ArrayList;
import java.util.List;

import static xyz.nikitacartes.easyauth.utils.EasyLogger.*;

/**
 * Custom payload packets of one player who has not authenticated yet. Some mods send a packet only once when the
 * player joins (e.g. voice chat), so they are delivered after the login instead of being dropped.
 * The limits keep an unauthenticated client from using this to fill the memory.
 */
public class PacketBuffer {
    private static final int MAX_PACKETS = 64;
    private static final int MAX_BYTES = 64 * 1024;

    private final List<Packet<?>> packets = new ArrayList<>();
    private int bytes = 0;

    public synchronized void add(String username, Packet<?> packet) {
        int size = size(packet);
        if (packets.size() >= MAX_PACKETS || bytes + size > MAX_BYTES) {
            LogDebug("Buffer of " + username + " is full, dropping custom packet " + id(packet));
            return;
        }
        packets.add(packet);
        bytes += size;
        LogDebug("Holding custom packet " + id(packet) + " of " + username + " until login");
    }

    public synchronized boolean isEmpty() {
        return packets.isEmpty();
    }

    private synchronized void clear() {
        packets.clear();
        bytes = 0;
    }

    /**
     * Drops the held packets without handling them (the player left or logged out before the login).
     */
    public synchronized void discard() {
        //? if < 1.20.2 {
        /*// The payload is a copy of the network buffer that only its handler would release
        for (Packet<?> packet : packets) {
            if (packet instanceof ServerboundCustomPayloadPacket custom) {
                try {
                    custom.getData().release();
                } catch (RuntimeException ignored) {
                    // already released
                }
            }
        }
        *///?}
        clear();
    }

    private synchronized List<Packet<?>> drain() {
        List<Packet<?>> drained = new ArrayList<>(packets);
        clear();
        return drained;
    }

    /**
     * Hands the held packets to the listener, in order. Must run on the server thread.
     */
    @SuppressWarnings("unchecked")
    public void deliver(String username, PacketListener listener) {
        for (Packet<?> packet : drain()) {
            LogDebug("Delivering held custom packet " + id(packet) + " of " + username);
            try {
                ((Packet<PacketListener>) packet).handle(listener);
            } catch (Exception e) {
                // A mod's handler must not crash the server thread
                LogWarn("Failed to deliver held custom packet " + id(packet) + " of " + username, e);
            }
        }
    }

    private static String id(Packet<?> packet) {
        if (!(packet instanceof ServerboundCustomPayloadPacket custom)) {
            return packet.getClass().getSimpleName();
        }
        //? if >= 1.20.5 {
        return custom.payload().type().id().toString();
        //?} else if >= 1.20.2 {
        /*return custom.payload().id().toString();
        *///?} else {
        /*return custom.getIdentifier().toString();
        *///?}
    }

    private static int size(Packet<?> packet) {
        //? if >= 1.20.2 {
        return 0; // the payload is already decoded; only the packet count limits it
        //?} else {
        /*return packet instanceof ServerboundCustomPayloadPacket custom ? custom.getData().readableBytes() : 0;
        *///?}
    }
}
