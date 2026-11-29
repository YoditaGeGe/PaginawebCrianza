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

public final class PanelMemory {
    private static final Gson GSON = new GsonBuilder().create();
    private static boolean loaded;
    private static boolean placed;
    private static boolean collapsed;
    private static boolean friends;
    private static int x;
    private static int y;
    private static final List<String> friendNames = new ArrayList<>();

    private PanelMemory() {}

    public static boolean placed() {
        load();
        return placed;
    }

    public static boolean collapsed() {
        load();
        return collapsed;
    }

    public static boolean friends() {
        load();
        return friends;
    }

    public static int x() {
        load();
        return x;
    }

    public static int y() {
        load();
        return y;
    }

    public static void move(int nextX, int nextY) {
        load();
        x = nextX;
        y = nextY;
        placed = true;
    }

    public static void toggleCollapsed() {
        load();
        collapsed = !collapsed;
        save();
    }

    public static void setFriends(boolean next) {
        load();
        if (friends == next) return;
        friends = next;
        save();
    }

    public static List<String> friendNames() {
        load();
        return List.copyOf(friendNames);
    }

    public static boolean addFriend(String name) {
        load();
        String clean = name == null ? "" : name.trim();
        if (!clean.matches("[A-Za-z0-9_]{1,16}")) return false;
        for (String existing : friendNames) {
            if (existing.equalsIgnoreCase(clean)) return false;
        }
        friendNames.add(clean);
        save();
        return true;
    }

    public static void removeFriend(String name) {
        load();
        friendNames.removeIf(existing -> existing.equalsIgnoreCase(name));
        save();
    }

    public static void save() {
        load();
        JsonObject root = new JsonObject();
        root.addProperty("x", x);
        root.addProperty("y", y);
        root.addProperty("placed", placed);
        root.addProperty("collapsed", collapsed);
        root.addProperty("friends", friends);
        JsonArray stats = new JsonArray();
        for (String stat : IvFilter.selected()) stats.add(stat);
        root.add("stats", stats);
        JsonArray savedFriends = new JsonArray();
        for (String name : friendNames) savedFriends.add(name);
        root.add("friendList", savedFriends);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            /* La ventana sigue en su sitio mientras el PC esté abierto. */
        }
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            JsonObject root = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (root == null) return;
            if (root.has("placed") && root.get("placed").getAsBoolean() && root.has("x") && root.has("y")) {
                x = root.get("x").getAsInt();
                y = root.get("y").getAsInt();
                placed = true;
            }
            if (root.has("collapsed")) collapsed = root.get("collapsed").getAsBoolean();
            if (root.has("friends")) friends = root.get("friends").getAsBoolean();
            if (root.has("stats") && root.get("stats").isJsonArray()) {
                List<String> stats = new ArrayList<>();
                for (var element : root.getAsJsonArray("stats")) {
                    if (element.isJsonPrimitive()) stats.add(element.getAsString());
                }
                IvFilter.replace(stats);
            }
            friendNames.clear();
            if (root.has("friendList") && root.get("friendList").isJsonArray()) {
                for (var element : root.getAsJsonArray("friendList")) {
                    if (!element.isJsonPrimitive()) continue;
                    String name = element.getAsString();
                    if (name != null && name.matches("[A-Za-z0-9_]{1,16}")) friendNames.add(name);
                }
            }
        } catch (RuntimeException | IOException ignored) {
            placed = false;
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("crianza").resolve("panel.json");
    }
}
