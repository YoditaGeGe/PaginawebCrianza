package dev.crianza;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class NetworkWorlds {
    private static final int GAP = 160;
    private static final int MAX_SERVERS = 40;

    private static final Map<String, String> worlds = new HashMap<>();
    private static final Queue<String> pending = new ArrayDeque<>();
    private static String here = "";
    private static boolean asking;
    private static boolean supported = true;
    private static boolean scanned;
    private static int wait;
    private static int cooldown;

    private NetworkWorlds() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Query.TYPE, Query.CODEC);
        PayloadTypeRegistry.playS2C().register(Query.TYPE, Query.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Query.TYPE, (payload, context) -> {
            byte[] data = payload.data.clone();
            context.client().execute(() -> read(data));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(NetworkWorlds::reset));
    }

    public static void tick(Minecraft client) {
        if (client.getConnection() == null || client.player == null) return;
        if (!SocialScreen.friendsOpen()) return;
        if (PanelMemory.friendNames().isEmpty()) return;
        if (cooldown > 0) cooldown--;
        if (asking) {
            if (wait-- <= 0) finish();
            else if (!pending.isEmpty()) send("PlayerList", pending.poll());
            return;
        }
        if (scanned && cooldown > 0) return;
        if (!ClientPlayNetworking.canSend(Query.TYPE)) {
            supported = false;
            return;
        }
        worlds.clear();
        pending.clear();
        asking = true;
        scanned = false;
        wait = 80;
        send("GetServers");
        send("GetServer");
    }

    public static String worldOf(String name) {
        if (name == null) return null;
        return worlds.get(name.toLowerCase(Locale.ROOT));
    }

    public static String here() {
        return here;
    }

    public static boolean known() {
        return supported && scanned;
    }

    public static String label(String server) {
        if (server == null || server.isBlank()) return "otro mundo";
        String[] parts = server.replace('_', ' ').replace('-', ' ').trim().split("\\s+");
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!text.isEmpty()) text.append(' ');
            text.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) text.append(part.substring(1));
        }
        return text.isEmpty() ? server : text.toString();
    }

    private static void read(byte[] data) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            String sub = in.readUTF();
            if ("GetServer".equals(sub)) {
                here = in.readUTF();
            } else if ("GetServers".equals(sub)) {
                String list = in.readUTF();
                pending.clear();
                if (list != null && !list.isBlank()) {
                    for (String server : list.split(",")) {
                        String name = server.trim();
                        if (!name.isEmpty() && pending.size() < MAX_SERVERS) pending.add(name);
                    }
                }
                wait = 40 + pending.size() * 3;
            } else if ("PlayerList".equals(sub)) {
                String server = in.readUTF();
                String players = in.readUTF();
                if (players != null && !players.isBlank()) {
                    for (String player : players.split(",")) {
                        String name = player.trim();
                        if (!name.isEmpty()) worlds.put(name.toLowerCase(Locale.ROOT), server);
                    }
                }
                if (pending.isEmpty()) finish();
            }
        } catch (IOException ignored) {
            finish();
        }
    }

    private static void finish() {
        asking = false;
        scanned = true;
        cooldown = GAP;
        pending.clear();
    }

    private static void reset() {
        worlds.clear();
        pending.clear();
        here = "";
        asking = false;
        supported = true;
        scanned = false;
        wait = 0;
        cooldown = 0;
    }

    private static void send(String... parts) {
        if (!ClientPlayNetworking.canSend(Query.TYPE)) {
            supported = false;
            finish();
            return;
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            for (String part : parts) out.writeUTF(part);
            ClientPlayNetworking.send(new Query(bytes.toByteArray()));
        } catch (IOException ignored) {
            supported = false;
            finish();
        }
    }

    private record Query(byte[] data) implements CustomPacketPayload {
        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("bungeecord", "main");
        private static final Type<Query> TYPE = new Type<>(ID);
        private static final StreamCodec<FriendlyByteBuf, Query> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeBytes(payload.data),
            buf -> {
                byte[] data = new byte[buf.readableBytes()];
                buf.readBytes(data);
                return new Query(data);
            }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
