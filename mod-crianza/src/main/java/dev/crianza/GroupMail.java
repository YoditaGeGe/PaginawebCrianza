package dev.crianza;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public final class GroupMail {
    public static final String MARK = "«c»";
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Queue<String> queue = new ArrayDeque<>();
    private static final List<Sent> sent = new ArrayList<>();
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId(5000L);

    private GroupMail() {}

    public static boolean marked(String text) {
        return text != null && text.contains(MARK);
    }

    public static void send(String group, List<String> members, String text) {
        String body = text == null ? "" : text.replaceAll("[\\p{Cntrl}]", "").trim();
        if (body.isEmpty() || body.length() > 80 || body.contains("«")) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        if (body.startsWith("#")) return;
        remember(body);
        ChatLog.addDirect(minecraft.player.getGameProfile().getName(), body, group);
        deliver(members, body);
    }

    public static void deliver(List<String> members, String body) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || body == null || body.isBlank()) return;
        remember(body);
        String me = minecraft.player.getGameProfile().getName();
        for (String member : members) {
            if (member == null || !member.matches("[A-Za-z0-9_]{1,16}")) continue;
            if (member.equalsIgnoreCase(me)) continue;
            queue.add("msg " + member + " " + MARK + body);
        }
    }

    public static void tick(Minecraft client) {
        if (queue.isEmpty() || client.player == null) return;
        client.player.connection.sendCommand(queue.poll());
    }

    public static String speaker(String text) {
        int cut = text.indexOf(MARK);
        if (cut < 0) return "";
        Matcher names = NAME.matcher(text.substring(0, cut));
        String last = "";
        while (names.find()) last = names.group();
        return last;
    }

    public static String body(String text) {
        int cut = text.indexOf(MARK);
        if (cut < 0) return "";
        return text.substring(cut + MARK.length()).trim();
    }

    public static boolean echo(String body) {
        long now = System.currentTimeMillis();
        sent.removeIf(item -> now - item.at > 15000);
        for (Sent item : sent) {
            if (item.body.equals(body)) return true;
        }
        return false;
    }

    public static void ping(String speaker, String body) {
        notice("Grupo", speaker + ": " + body);
    }

    public static void notice(String title, String text) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.2F));
        SystemToast.add(minecraft.getToasts(), TOAST, Component.literal(title), Component.literal(text));
    }

    private static void remember(String body) {
        long now = System.currentTimeMillis();
        sent.removeIf(item -> now - item.at > 15000);
        sent.add(new Sent(body, now));
    }

    private record Sent(String body, long at) {}
}
