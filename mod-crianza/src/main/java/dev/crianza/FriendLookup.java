package dev.crianza;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.world.scores.PlayerTeam;

public final class FriendLookup {
    private static final Pattern HERE = Pattern.compile("(?i)conectando a\\s+([\\p{L}0-9_\\- ]{2,32})");
    private static final Pattern ACCEPTED = Pattern.compile("(?i)([A-Za-z0-9_]{1,16})\\s+acept[oó]\\s+tu\\s+solicitud");
    private static final Pattern GROUP = Pattern.compile("^\\s*(?:\\[([^\\]]+)\\]|([\\p{L}0-9_\\- ]{2,32}))\\s*(?:\\(\\d+\\))?\\s*:\\s*(.+)$");
    private static final String[] PROBES = {"glist", "listservers", "servers", "online", "who", "conectados", "jugadores"};
    private static final String[] LOCATORS = {
        "find", "where", "whereis", "seen", "locate", "buscar", "localizar", "whois", "playerinfo"
    };

    private static final Map<String, Boolean> online = new HashMap<>();
    private static final Map<String, String> worlds = new HashMap<>();
    private static final List<String> captured = new ArrayList<>();
    private static String here = "";
    private static String locator;
    private static String probe;
    private static int probeAt;
    private static boolean treeRead;
    private static boolean probeDead;
    private static int nextId = 80_000;
    private static int waitingId = -1;
    private static String waitingName = "";
    private static int waitingTicks;
    private static int pause;
    private static int captureTicks;
    private static int refresh;

    private FriendLookup() {}

    public static void register() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> note(message.getString()));
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> allow(message.getString(), overlay));
    }

    public static void suggestions(int id, List<String> texts, String tooltip) {
        if (id != waitingId || waitingName.isEmpty()) return;
        String wanted = waitingName;
        waitingId = -1;
        waitingName = "";
        for (String text : texts) {
            if (text == null) continue;
            String clean = text.trim();
            if (!clean.equalsIgnoreCase(wanted)) continue;
            online.put(wanted.toLowerCase(Locale.ROOT), true);
            if (tooltip != null && !tooltip.isBlank()) worlds.put(wanted.toLowerCase(Locale.ROOT), tooltip.trim());
            return;
        }
    }

    public static void tick(Minecraft client) {
        ClientPacketListener connection = client.getConnection();
        if (connection == null || client.player == null) return;
        if (waitingId >= 0 && --waitingTicks <= 0) {
            waitingId = -1;
            waitingName = "";
        }
        if (captureTicks > 0 && --captureTicks == 0) applyCapture();
        if (!SocialScreen.friendsOpen() || client.screen instanceof ChatScreen) return;
        if (PanelMemory.friendNames().isEmpty()) return;
        if (!treeRead) readTree(connection);
        noticeTeams(client, connection);
        if (pause > 0) pause--;
        if (refresh > 0) refresh--;
        if (captureTicks > 0 || pause > 0) return;
        if (!probeDead && refresh == 0 && probe != null) {
            captured.clear();
            captureTicks = 60;
            client.player.connection.sendCommand(probe);
            refresh = 300;
            return;
        }
        if (waitingId >= 0) return;
        for (String name : PanelMemory.friendNames()) {
            if (Boolean.TRUE.equals(online(name))) continue;
            ask(connection, name);
            pause = 4;
            return;
        }
    }

    public static Boolean online(String name) {
        if (name == null) return null;
        return online.get(name.toLowerCase(Locale.ROOT));
    }

    public static String world(String name) {
        if (name == null) return null;
        return worlds.get(name.toLowerCase(Locale.ROOT));
    }

    public static String here() {
        return here;
    }

    private static boolean allow(String raw, boolean overlay) {
        if (overlay || captureTicks <= 0 || raw == null) return true;
        String text = raw.replace('\u00A7', ' ').trim();
        if (text.isEmpty() || text.contains("»")) return true;
        boolean listed = looksListed(text);
        if (captureTicks > 40 || listed) captured.add(text);
        return captureTicks <= 40 && !listed;
    }

    private static boolean looksListed(String text) {
        if (GROUP.matcher(text).find()) return true;
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("desconoc") || lower.contains("unknown") || lower.contains("permiso") || lower.contains("permission")) {
            return true;
        }
        for (String name : PanelMemory.friendNames()) {
            if (hasName(text, name)) return true;
        }
        return false;
    }

    private static void applyCapture() {
        String blob = String.join("\n", captured);
        String lower = blob.toLowerCase(Locale.ROOT);
        captured.clear();
        if (lower.isBlank()
            || lower.contains("desconoc")
            || lower.contains("unknown command")
            || lower.contains("permiso")
            || lower.contains("permission")) {
            advanceProbe();
            return;
        }
        Map<String, String> found = new HashMap<>();
        int groups = 0;
        for (String line : blob.split("\n")) {
            Matcher matcher = GROUP.matcher(line.trim());
            if (matcher.find()) {
                groups++;
                String world = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
                for (String part : matcher.group(3).split(",")) {
                    String name = part.trim();
                    if (name.matches("[A-Za-z0-9_]{1,16}")) found.put(name.toLowerCase(Locale.ROOT), world.trim());
                }
                continue;
            }
            for (String friend : PanelMemory.friendNames()) {
                if (hasName(line, friend)) found.putIfAbsent(friend.toLowerCase(Locale.ROOT), "");
            }
        }
        if (found.isEmpty() && groups == 0) {
            advanceProbe();
            return;
        }
        boolean network = groups >= 2;
        for (String friend : PanelMemory.friendNames()) {
            String key = friend.toLowerCase(Locale.ROOT);
            if (found.containsKey(key)) {
                online.put(key, true);
                String world = found.get(key);
                if (world != null && !world.isBlank()) worlds.put(key, world);
            } else if (network) {
                online.put(key, false);
                worlds.remove(key);
            }
        }
        refresh = 300;
    }

    private static void advanceProbe() {
        probeAt++;
        if (probeAt >= PROBES.length) {
            probeDead = true;
            probe = null;
            return;
        }
        probe = PROBES[probeAt];
        refresh = 0;
    }

    private static void ask(ClientPacketListener connection, String name) {
        if (!name.matches("[A-Za-z0-9_]{1,16}")) return;
        int id = nextId++;
        waitingId = id;
        waitingName = name;
        waitingTicks = 40;
        connection.send(new ServerboundCommandSuggestionPacket(id, "/tpa " + name));
    }

    private static void noticeTeams(Minecraft client, ClientPacketListener connection) {
        if (client.level == null) return;
        for (String friend : PanelMemory.friendNames()) {
            if (listed(connection, friend) || Boolean.TRUE.equals(online(friend))) continue;
            for (PlayerTeam team : client.level.getScoreboard().getPlayerTeams()) {
                for (String member : team.getPlayers()) {
                    if (!member.equalsIgnoreCase(friend)) continue;
                    online.put(friend.toLowerCase(Locale.ROOT), true);
                }
            }
        }
    }

    private static boolean listed(ClientPacketListener connection, String name) {
        for (PlayerInfo info : connection.getListedOnlinePlayers()) {
            if (info.getProfile() != null && name.equalsIgnoreCase(info.getProfile().getName())) return true;
        }
        return false;
    }

    private static void readTree(ClientPacketListener connection) {
        if (connection.getCommands() == null) return;
        treeRead = true;
        CommandNode<?> root = connection.getCommands().getRoot();
        for (String name : LOCATORS) {
            CommandNode<?> node = root.getChild(name);
            if (node == null) continue;
            String prefix = playerCommand(node, name);
            if (prefix != null) {
                locator = prefix;
                break;
            }
        }
        for (String name : PROBES) {
            if (root.getChild(name) != null) {
                probe = name;
                probeAt = indexOf(name);
                return;
            }
        }
        probe = PROBES[0];
        probeAt = 0;
    }

    private static int indexOf(String name) {
        for (int i = 0; i < PROBES.length; i++) {
            if (PROBES[i].equals(name)) return i;
        }
        return 0;
    }

    private static String playerCommand(CommandNode<?> node, String prefix) {
        for (CommandNode<?> child : node.getChildren()) {
            if (!(child instanceof LiteralCommandNode<?>)) return prefix;
        }
        for (CommandNode<?> child : node.getChildren()) {
            if (child instanceof LiteralCommandNode<?> literal) {
                String nested = playerCommand(literal, prefix + " " + literal.getName());
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static void note(String raw) {
        if (raw == null || raw.isBlank()) return;
        String text = raw.replace('\u00A7', ' ').trim();
        if (!text.toLowerCase(Locale.ROOT).contains("conectando al mundo")) {
            Matcher hereMatch = HERE.matcher(text);
            if (hereMatch.find()) here = hereMatch.group(1).trim().replaceAll("\\.$", "");
        }
        Matcher accepted = ACCEPTED.matcher(text);
        if (accepted.find()) online.put(accepted.group(1).toLowerCase(Locale.ROOT), true);
    }

    private static boolean hasName(String text, String name) {
        return Pattern.compile("(?i)(^|[^A-Za-z0-9_])" + Pattern.quote(name) + "([^A-Za-z0-9_]|$)").matcher(text).find();
    }
}
