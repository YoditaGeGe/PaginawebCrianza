package dev.crianza;

import com.cobblemon.mod.common.pokemon.Pokemon;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class IvFilter {
    private static final List<String> KEYS = List.of("hp", "atk", "def", "spa", "spd", "spe");
    private static final Set<String> selected = new LinkedHashSet<>();

    private IvFilter() {}

    public static List<String> keys() {
        return KEYS;
    }

    public static List<String> selected() {
        List<String> copy = new ArrayList<>();
        for (String key : KEYS) {
            if (selected.contains(key)) copy.add(key);
        }
        return copy;
    }

    public static boolean active() {
        return !selected.isEmpty();
    }

    public static boolean selected(String key) {
        return selected.contains(key);
    }

    public static void replace(List<String> keys) {
        selected.clear();
        for (String key : keys) {
            if (KEYS.contains(key)) selected.add(key);
        }
    }

    public static void toggle(String key) {
        if (!KEYS.contains(key)) return;
        if (!selected.remove(key)) selected.add(key);
        PanelMemory.save();
    }

    public static void clear() {
        if (selected.isEmpty()) return;
        selected.clear();
        PanelMemory.save();
    }

    public static boolean matches(Pokemon pokemon) {
        if (selected.isEmpty()) return false;
        List<IvSummary.StatIv> ivs = IvSummary.read(pokemon);
        for (String key : selected) {
            boolean perfect = false;
            for (IvSummary.StatIv iv : ivs) {
                if (iv.key().equals(key) && iv.value() == 31) perfect = true;
            }
            if (!perfect) return false;
        }
        return true;
    }

    public static int frameColor() {
        String only = null;
        int count = 0;
        for (String key : KEYS) {
            if (!selected.contains(key)) continue;
            only = key;
            count++;
        }
        if (count == 1 && only != null) return IvSummary.color(only);
        return 0xFF7EE7FF;
    }

    public static String label(String key) {
        return switch (key) {
            case "hp" -> "PS";
            case "atk" -> "Ataque";
            case "def" -> "Defensa";
            case "spa" -> "At.Esp";
            case "spd" -> "Def.Esp";
            default -> "Velocidad";
        };
    }

    public static String summary() {
        StringBuilder builder = new StringBuilder();
        for (String key : KEYS) {
            if (!selected.contains(key)) continue;
            if (!builder.isEmpty()) builder.append(", ");
            builder.append(label(key));
        }
        return builder.toString();
    }
}
