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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.lwjgl.glfw.GLFW;

public final class FavoriteBoxes {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final LinkedHashSet<Integer> BOXES = new LinkedHashSet<>();
    private static final Map<Integer, String> NAMES = new LinkedHashMap<>();
    private static boolean loaded;
    private static EditBox field;
    private static int editing = Integer.MIN_VALUE;

    private FavoriteBoxes() {}

    public static boolean isFavorite(int box) {
        load();
        return BOXES.contains(box);
    }

    public static void toggle(int box) {
        load();
        if (!BOXES.remove(box)) BOXES.add(box);
        save();
    }

    public static List<Integer> boxes() {
        load();
        return new ArrayList<>(BOXES);
    }

    public static String buttonLabel(int box) {
        String name = name(box);
        return name.isBlank() ? String.valueOf(box + 1) : name;
    }

    public static String name(int box) {
        load();
        String name = NAMES.get(box);
        return name == null ? "" : name;
    }

    public static void rename(int box, String raw) {
        load();
        String clean = raw == null ? "" : raw.trim().replace('\n', ' ');
        if (clean.length() > 16) clean = clean.substring(0, 16);
        String previous = NAMES.get(box);
        if (clean.isBlank()) {
            if (previous == null) return;
            NAMES.remove(box);
        } else if (clean.equals(previous)) {
            return;
        } else {
            NAMES.put(box, clean);
        }
        save();
    }

    public static MutableComponent starLabel(int box) {
        MutableComponent star = Component.literal(isFavorite(box) ? "★" : "☆");
        return isFavorite(box) ? star.withColor(0xFFD700) : star;
    }

    public static void attachField(EditBox box) {
        field = box;
        editing = Integer.MIN_VALUE;
        if (field != null) field.setVisible(false);
    }

    public static void placeField(int x, int y, int box) {
        if (field == null) return;
        field.setX(x);
        field.setY(y);
        field.setWidth(88);
        field.setHeight(16);
        show(box);
    }

    public static void show(int box) {
        if (field == null) return;
        if (!isFavorite(box)) {
            commit();
            field.setVisible(false);
            field.setFocused(false);
            editing = Integer.MIN_VALUE;
            return;
        }
        field.setVisible(true);
        if (editing == box) return;
        commit();
        editing = box;
        field.setValue(name(box));
    }

    public static boolean keyPressed(int key) {
        if (field == null || !field.isFocused()) return false;
        if (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_KP_ENTER) return false;
        commit();
        return true;
    }

    public static boolean blocksKey(int key, int scancode) {
        if (field == null || !field.isFocused()) return false;
        if (key == GLFW.GLFW_KEY_E || key == GLFW.GLFW_KEY_X) return true;
        return Minecraft.getInstance().options.keyInventory.matches(key, scancode);
    }

    private static void commit() {
        if (field == null || editing == Integer.MIN_VALUE) return;
        rename(editing, field.getValue());
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            JsonObject root = GSON.fromJson(Files.readString(file), JsonObject.class);
            JsonArray boxes = root == null ? null : root.getAsJsonArray("boxes");
            if (boxes == null) return;
            for (int i = 0; i < boxes.size(); i++) {
                if (boxes.get(i).isJsonPrimitive()) BOXES.add(boxes.get(i).getAsInt());
            }
            if (root.has("names") && root.get("names").isJsonObject()) {
                for (var entry : root.getAsJsonObject("names").entrySet()) {
                    if (!entry.getValue().isJsonPrimitive()) continue;
                    try {
                        NAMES.put(Integer.parseInt(entry.getKey()), entry.getValue().getAsString());
                    } catch (NumberFormatException ignored) {
                        /* Una clave vieja no impide cargar el resto. */
                    }
                }
            }
        } catch (RuntimeException | IOException ignored) {
            BOXES.clear();
        }
    }

    private static void save() {
        JsonArray boxes = new JsonArray();
        for (int box : BOXES) boxes.add(box);
        JsonObject names = new JsonObject();
        for (var entry : NAMES.entrySet()) names.addProperty(String.valueOf(entry.getKey()), entry.getValue());
        JsonObject root = new JsonObject();
        root.add("boxes", boxes);
        root.add("names", names);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            /* The buttons still work for this session. */
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("crianza").resolve("favoritos.json");
    }
}
