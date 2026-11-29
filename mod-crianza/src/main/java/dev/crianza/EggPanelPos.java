package dev.crianza;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;

public final class EggPanelPos {
    private static final Gson GSON = new GsonBuilder().create();
    private static boolean loaded;
    private static boolean saved;
    private static int x;
    private static int y;

    private EggPanelPos() {}

    public static boolean hasSaved() {
        load();
        return saved;
    }

    public static int x() {
        load();
        return x;
    }

    public static int y() {
        load();
        return y;
    }

    public static void save(int nextX, int nextY) {
        x = nextX;
        y = nextY;
        saved = true;
        loaded = true;
        JsonObject root = new JsonObject();
        root.addProperty("x", x);
        root.addProperty("y", y);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            /* La posición se mantiene mientras el PC siga abierto. */
        }
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            JsonObject root = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (root == null || !root.has("x") || !root.has("y")) return;
            x = root.get("x").getAsInt();
            y = root.get("y").getAsInt();
            saved = true;
        } catch (RuntimeException | IOException ignored) {
            saved = false;
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("crianza").resolve("grupo-huevo.json");
    }
}
