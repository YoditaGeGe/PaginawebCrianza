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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

public final class ChatLog {
    public record Line(String text, String speaker, String channel, String clan) {}

    private static final Gson GSON = new GsonBuilder().create();
    private static final Pattern SPEAKER = Pattern.compile("([A-Za-z0-9_]{1,16})\\s*»");
    private static final Pattern CLAN = Pattern.compile("\\[([^\\]]{1,32})\\]");
    private static final int LIMIT = 400;
    private static final List<Line> lines = new ArrayList<>();
    private static boolean loaded;

    private ChatLog() {}

    public static void add(String raw) {
        load();
        if (raw == null || raw.isBlank()) return;
        String text = raw.replace('\u00A7', ' ').replaceAll(" +", " ").trim();
        if (text.isEmpty()) return;
        if (GroupMail.marked(text)) {
            String body = GroupMail.body(text);
            if (body.isEmpty() || GroupMail.echo(body)) return;
            if (body.startsWith("#g|")) {
                if (SocialGroups.applyRoster(body)) {
                    String name = body.split("\\|", 3)[1];
                    GroupMail.notice("Grupo", "Entraste a " + name);
                }
                return;
            }
            if (body.startsWith("#x|")) {
                String name = body.substring(3).trim();
                if (SocialGroups.leave(name)) GroupMail.notice("Grupo", "Saliste de " + name);
                return;
            }
            String who = GroupMail.speaker(text);
            if (who.isEmpty()) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && who.equalsIgnoreCase(minecraft.player.getGameProfile().getName())) return;
            text = who + ": " + body;
            if (!lines.isEmpty() && lines.get(lines.size() - 1).text.equals(text)) return;
            GroupMail.ping(who, body);
            lines.add(new Line(text, who, "privado", ""));
            while (lines.size() > LIMIT) lines.remove(0);
            save();
            return;
        }
        if (!lines.isEmpty() && lines.get(lines.size() - 1).text.equals(text)) return;
        Matcher speaker = SPEAKER.matcher(text);
        String name = "";
        String channel = "sistema";
        String clan = "";
        if (speaker.find()) {
            name = speaker.group(1);
            String before = text.substring(0, speaker.start());
            Matcher clanMatch = CLAN.matcher(before);
            if (clanMatch.find()) {
                channel = "clan";
                clan = clanMatch.group(1).trim();
            } else {
                channel = "general";
            }
        }
        lines.add(new Line(text, name, channel, clan));
        while (lines.size() > LIMIT) lines.remove(0);
        save();
    }

    public static void addDirect(String speaker, String body, String group) {
        load();
        if (speaker == null || speaker.isBlank() || body == null || body.isBlank()) return;
        lines.add(new Line(speaker + ": " + body, speaker, "privado", group == null ? "" : group));
        while (lines.size() > LIMIT) lines.remove(0);
        save();
    }

    public static List<Line> lines() {
        load();
        return List.copyOf(lines);
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            JsonArray array = GSON.fromJson(Files.readString(file), JsonArray.class);
            if (array == null) return;
            for (var element : array) {
                if (!element.isJsonObject()) continue;
                JsonObject item = element.getAsJsonObject();
                lines.add(new Line(
                    text(item, "text"),
                    text(item, "speaker"),
                    text(item, "channel"),
                    text(item, "clan")
                ));
            }
            while (lines.size() > LIMIT) lines.remove(0);
        } catch (RuntimeException | IOException ignored) {
            lines.clear();
        }
    }

    private static String text(JsonObject item, String key) {
        return item.has(key) && item.get(key).isJsonPrimitive() ? item.get(key).getAsString() : "";
    }

    private static void save() {
        JsonArray array = new JsonArray();
        for (Line line : lines) {
            JsonObject item = new JsonObject();
            item.addProperty("text", line.text);
            item.addProperty("speaker", line.speaker);
            item.addProperty("channel", line.channel);
            item.addProperty("clan", line.clan);
            array.add(item);
        }
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(array), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            /* El historial sigue en memoria si el archivo no se puede escribir. */
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("crianza").resolve("chat.json");
    }
}
