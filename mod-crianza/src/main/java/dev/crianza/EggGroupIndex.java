package dev.crianza;

import com.cobblemon.mod.common.pokemon.Pokemon;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * El cliente de Cobblemon no trae los grupos huevo en la especie sincronizada,
 * y los JSON de data/ no están en el resource manager del cliente.
 * Este mapa sale de esos JSON y viaja dentro del mod.
 */
public final class EggGroupIndex {
    private static final Map<String, List<String>> GROUPS = new HashMap<>();
    private static boolean loaded;

    private EggGroupIndex() {}

    public static List<String> groupsFor(Pokemon pokemon) {
        ensure();
        if (pokemon == null || pokemon.getSpecies() == null) return List.of();
        String name = pokemon.getSpecies().getName();
        List<String> found = lookup(name);
        if (found == null) {
            try {
                found = lookup(pokemon.getSpecies().showdownId());
            } catch (Throwable ignored) {
                found = null;
            }
        }
        if (found == null) found = GROUPS.get("#" + pokemon.getSpecies().getNationalPokedexNumber());
        return found == null ? List.of() : found;
    }

    private static List<String> lookup(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        List<String> found = GROUPS.get(lower);
        if (found != null) return found;
        return GROUPS.get(lower.replaceAll("[^a-z0-9]", ""));
    }

    private static void ensure() {
        if (loaded) return;
        loaded = true;
        try (InputStreamReader reader = new InputStreamReader(
            EggGroupIndex.class.getResourceAsStream("/assets/crianza/egg_groups.json"),
            StandardCharsets.UTF_8
        )) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                List<String> groups = new ArrayList<>();
                for (JsonElement element : entry.getValue().getAsJsonArray()) {
                    groups.add(element.getAsString());
                }
                GROUPS.put(entry.getKey(), List.copyOf(groups));
            }
        } catch (Exception ignored) {
            loaded = false;
        }
    }
}
