package dev.crianza;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

public final class SocialGroups {
    public static final class Group {
        private final String name;
        private String kind;
        private final List<String> members = new ArrayList<>();

        private Group(String name, String kind) {
            this.name = name;
            this.kind = kind;
        }

        public String name() {
            return name;
        }

        public String kind() {
            return kind;
        }

        public List<String> members() {
            return List.copyOf(members);
        }
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static final List<Group> groups = new ArrayList<>();
    private static boolean loaded;
    private static int selected;

    private SocialGroups() {}

    public static List<Group> groups() {
        load();
        return List.copyOf(groups);
    }

    public static Group selected() {
        load();
        if (groups.isEmpty()) return null;
        if (selected < 0 || selected >= groups.size()) selected = 0;
        return groups.get(selected);
    }

    public static void select(int index) {
        load();
        if (index >= 0 && index < groups.size()) selected = index;
    }

    public static boolean add(String name, String kind) {
        load();
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty() || clean.length() > 16 || clean.contains("|") || clean.contains(",")) return false;
        for (Group group : groups) {
            if (group.name.equalsIgnoreCase(clean)) return false;
        }
        groups.add(new Group(clean, "clan".equals(kind) ? "clan" : "general"));
        selected = groups.size() - 1;
        save();
        return true;
    }

    public static void setKind(String kind) {
        Group group = selected();
        if (group == null) return;
        group.kind = "clan".equals(kind) ? "clan" : "general";
        save();
    }

    public static boolean addMember(String name) {
        Group group = selected();
        if (group == null) return false;
        String clean = name == null ? "" : name.trim();
        if (!clean.matches("[A-Za-z0-9_]{1,16}")) return false;
        if (!isMember(group, clean)) group.members.add(clean);
        save();
        share(group);
        return true;
    }

    public static void removeMember(String name) {
        Group group = selected();
        if (group == null || name == null) return;
        boolean removed = group.members.removeIf(member -> member.equalsIgnoreCase(name));
        if (!removed) return;
        save();
        GroupMail.deliver(List.of(name), "#x|" + group.name);
        share(group);
    }

    public static boolean applyRoster(String body) {
        load();
        String[] parts = body.split("\\|", 3);
        if (parts.length < 3) return false;
        String name = parts[1].trim();
        if (name.isEmpty() || name.length() > 16) return false;
        String me = self();
        List<String> next = new ArrayList<>();
        for (String piece : parts[2].split(",")) {
            String nick = piece.trim();
            if (!nick.matches("[A-Za-z0-9_]{1,16}") || nick.equalsIgnoreCase(me)) continue;
            if (!next.contains(nick)) next.add(nick);
        }
        if (next.isEmpty()) return false;
        Group group = find(name);
        boolean created = group == null;
        if (created) {
            group = new Group(name, "general");
            groups.add(group);
        }
        boolean changed = created || group.members.size() != next.size();
        if (!changed) {
            for (String nick : next) {
                if (!isMember(group, nick)) changed = true;
            }
        }
        group.members.clear();
        group.members.addAll(next);
        selected = groups.indexOf(group);
        save();
        return changed;
    }

    public static boolean leave(String name) {
        load();
        boolean removed = groups.removeIf(group -> group.name.equalsIgnoreCase(name));
        if (removed) {
            if (selected >= groups.size()) selected = Math.max(0, groups.size() - 1);
            save();
        }
        return removed;
    }

    public static List<ChatLog.Line> messages() {
        Group group = selected();
        if (group == null) return List.of();
        List<ChatLog.Line> found = new ArrayList<>();
        for (ChatLog.Line line : ChatLog.lines()) {
            if (!"privado".equals(line.channel())) continue;
            if (group.name.equals(line.clan())) {
                found.add(line);
                continue;
            }
            if (!line.clan().isEmpty()) continue;
            if (isMember(group, line.speaker()) || !knownMember(line.speaker())) found.add(line);
        }
        return found;
    }

    private static void share(Group group) {
        String me = self();
        List<String> roster = new ArrayList<>();
        if (!me.isEmpty()) roster.add(me);
        for (String member : group.members) {
            if (!member.equalsIgnoreCase(me)) roster.add(member);
        }
        GroupMail.deliver(roster, "#g|" + group.name + "|" + String.join(",", roster));
    }

    private static Group find(String name) {
        for (Group group : groups) {
            if (group.name.equalsIgnoreCase(name)) return group;
        }
        return null;
    }

    private static String self() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return "";
        return minecraft.player.getGameProfile().getName();
    }

    private static boolean isMember(Group group, String name) {
        for (String member : group.members) {
            if (member.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private static boolean knownMember(String name) {
        for (Group group : groups) {
            if (isMember(group, name)) return true;
        }
        return false;
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            JsonObject root = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (root == null || !root.has("groups")) return;
            for (var element : root.getAsJsonArray("groups")) {
                if (!element.isJsonObject()) continue;
                JsonObject item = element.getAsJsonObject();
                String name = item.has("name") ? item.get("name").getAsString() : "";
                if (name.isBlank() || name.length() > 16) continue;
                Group group = new Group(name, "clan".equals(text(item, "kind")) ? "clan" : "general");
                if (item.has("members") && item.get("members").isJsonArray()) {
                    for (var member : item.getAsJsonArray("members")) {
                        if (!member.isJsonPrimitive()) continue;
                        String value = member.getAsString();
                        if (value != null && value.matches("[A-Za-z0-9_]{1,16}")) group.members.add(value);
                    }
                }
                groups.add(group);
            }
        } catch (RuntimeException | IOException ignored) {
            groups.clear();
        }
    }

    private static String text(JsonObject item, String key) {
        return item.has(key) && item.get(key).isJsonPrimitive() ? item.get(key).getAsString() : "";
    }

    private static void save() {
        JsonArray array = new JsonArray();
        for (Group group : groups) {
            JsonObject item = new JsonObject();
            item.addProperty("name", group.name);
            item.addProperty("kind", group.kind);
            JsonArray members = new JsonArray();
            for (String member : group.members) members.add(member);
            item.add("members", members);
            array.add(item);
        }
        JsonObject root = new JsonObject();
        root.add("groups", array);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            /* El grupo sigue en memoria si el archivo no se puede escribir. */
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("crianza").resolve("grupos.json");
    }
}
