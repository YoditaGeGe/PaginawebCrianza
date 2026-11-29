package dev.crianza;

import com.cobblemon.mod.common.api.storage.pc.PCPosition;
import com.cobblemon.mod.common.client.gui.pc.PCGUI;
import com.cobblemon.mod.common.client.gui.pc.StorageWidget;
import com.cobblemon.mod.common.client.storage.ClientPC;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class CrianzaExporter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int COLS = 6;
    private static final int CARD_STEP_X = 216;
    private static final int CARD_STEP_Y = 224;

    private CrianzaExporter() {}

    public static void exportOpenPc(boolean allBoxes) {
        Minecraft client = Minecraft.getInstance();
        if (!(client.screen instanceof PCGUI gui)) {
            tell("Abre el PC de Cobblemon y pulsa la tecla de exportar.");
            return;
        }
        StorageWidget storage = PcAccess.storage(gui);
        if (storage == null) {
            tell("No pude leer la caja abierta.");
            return;
        }
        ClientPC pc = gui.getPc();
        if (allBoxes) {
            JsonArray pages = new JsonArray();
            int skipped = 0;
            for (int box = 0; box < pc.getBoxes().size(); box++) {
                ExportResult result = writeBox(pc, box);
                if (result.root() != null) pages.add(result.root().getAsJsonObject("page"));
                skipped += result.skipped();
            }
            if (pages.isEmpty()) {
                tell("El PC no tiene Pokémon exportables.");
                return;
            }
            JsonObject bundle = new JsonObject();
            bundle.addProperty("format", "crianza-pokemon-pages");
            bundle.addProperty("version", 1);
            bundle.addProperty("exportedAt", Instant.now().toString());
            bundle.add("pages", pages);
            boolean copied = copyToClipboard(GSON.toJson(bundle));
            tell("Se copiaron " + pages.size() + " cajas."
                + (skipped > 0 ? " " + skipped + " sin género quedaron fuera." : "")
                + (copied ? " En el cuaderno pulsa Ctrl+V." : " No pude copiarlas; usa los archivos de la carpeta crianza."));
            return;
        }
        int box = storage.getBox();
        ExportResult result = writeBox(pc, box);
        if (result.root() != null) {
            boolean copied = copyToClipboard(GSON.toJson(result.root()));
            tell(result.name() + " copiada (" + result.count() + " Pokémon)."
                + (result.skipped() > 0 ? " " + result.skipped() + " sin género quedaron fuera." : "")
                + (copied ? " En el cuaderno pulsa Ctrl+V." : " No pude copiarla; usa el archivo de la carpeta crianza."));
        } else {
            tell(BoxNames.of(pc, box) + " no tiene Pokémon con género para el cuaderno.");
        }
    }

    private record ExportResult(JsonObject root, int count, int skipped, String name) {}

    private static ExportResult writeBox(ClientPC pc, int box) {
        JsonArray saved = new JsonArray();
        int skipped = 0;
        int placed = 0;
        for (int slot = 0; slot < 30; slot++) {
            Pokemon pokemon = pc.get(new PCPosition(box, slot));
            if (pokemon == null) continue;
            JsonObject entry = toEntry(pokemon, placed);
            if (entry == null) {
                skipped++;
                continue;
            }
            saved.add(entry);
            placed++;
        }
        String boxName = BoxNames.of(pc, box);
        if (saved.isEmpty()) return new ExportResult(null, 0, skipped, boxName);

        String now = Instant.now().toString();
        JsonObject page = new JsonObject();
        page.addProperty("id", "caja-" + (box + 1) + "-" + System.currentTimeMillis());
        page.addProperty("name", boxName);
        page.addProperty("box", box + 1);
        page.add("saved", saved);
        page.add("pasted", new JsonArray());
        page.add("textBoxes", new JsonArray());
        page.add("drawing", JsonNull.INSTANCE);
        page.addProperty("updatedAt", now);

        JsonObject root = new JsonObject();
        root.addProperty("format", "crianza-pokemon-page");
        root.addProperty("version", 1);
        root.addProperty("exportedAt", now);
        root.add("page", page);

        Path folder = Minecraft.getInstance().gameDirectory.toPath().resolve("crianza");
        Path file = folder.resolve("caja-" + (box + 1) + ".crianza.json");
        try {
            Files.createDirectories(folder);
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            tell("No se pudo guardar la caja: " + exception.getMessage());
        }
        return new ExportResult(root, saved.size(), skipped, boxName);
    }

    private static boolean copyToClipboard(String text) {
        try {
            long window = Minecraft.getInstance().getWindow().getWindow();
            GLFW.glfwSetClipboardString(window, text);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static JsonObject toEntry(Pokemon pokemon, int index) {
        String gender = IvSummary.gender(pokemon);
        int dex = pokemon.getSpecies().getNationalPokedexNumber();
        if (gender == null || dex < 1 || dex > 1025) return null;

        List<IvSummary.StatIv> ivs = IvSummary.read(pokemon);
        JsonObject ivJson = new JsonObject();
        for (IvSummary.StatIv iv : ivs) ivJson.addProperty(iv.key(), iv.value());

        JsonArray eggs = new JsonArray();
        for (String group : IvSummary.eggGroups(pokemon)) eggs.add(group);

        int column = index % COLS;
        int row = index / COLS;
        JsonObject entry = new JsonObject();
        entry.addProperty("uid", pokemon.getUuid().toString());
        entry.addProperty("id", dex);
        entry.addProperty("name", pokemon.getSpecies().showdownId());
        entry.addProperty(
            "sprite",
            "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/" + dex + ".png"
        );
        entry.addProperty("gender", gender);
        entry.addProperty("nature", IvSummary.nature(pokemon));
        entry.add("eggGroups", eggs);
        entry.add("ivs", ivJson);
        entry.addProperty("level", Math.max(1, Math.min(100, pokemon.getLevel())));
        entry.addProperty("x", 28 + column * CARD_STEP_X);
        entry.addProperty("y", 28 + row * CARD_STEP_Y);
        entry.addProperty("isBaby", false);
        entry.addProperty("createdAt", Instant.now().toString());
        return entry;
    }

    private static void tell(String message) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal(message), false);
        }
    }
}
