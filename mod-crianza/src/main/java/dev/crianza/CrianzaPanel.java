package dev.crianza;

import com.cobblemon.mod.common.client.gui.pc.PCGUI;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

public final class CrianzaPanel {
    private static final int EXPANDED_W = 214;
    private static final int COLLAPSED_W = 118;
    private static final int COLLAPSED_H = 18;
    private static final int IV_H = 100;

    private static final List<Hit> hits = new ArrayList<>();
    private static int x;
    private static int y;
    private static int w;
    private static int h;
    private static int hoverX = Integer.MIN_VALUE;
    private static int hoverY = Integer.MIN_VALUE;
    private static boolean dragging;
    private static boolean dragMoved;
    private static int grabX;
    private static int grabY;

    private CrianzaPanel() {}

    public static boolean blocksKey(int key, int scancode) {
        return false;
    }

    public static boolean dragging() {
        return dragging;
    }

    public static boolean contains(double mouseX, double mouseY) {
        return w > 0 && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    public static void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, int screenW, int screenH) {
        hoverX = mouseX;
        hoverY = mouseY;
        place(screenW, screenH);
        hits.clear();

        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(0, 0, 800);
            chrome(graphics, x, y, w, h);
            graphics.drawString(font, font.plainSubstrByWidth("Filtro IV", w - 28), x + 6, y + 4, 0xFFF7FBFF, false);
            eye(graphics, x + w - 18, y + 3);
            if (!PanelMemory.collapsed()) drawIvs(graphics, font);
        } finally {
            pose.popPose();
        }
    }

    public static void drag(int mouseX, int mouseY, int screenW, int screenH) {
        if (!dragging) return;
        if (!mouseDown()) {
            release();
            return;
        }
        int nextX = clamp(mouseX - grabX, 0, Math.max(0, screenW - w));
        int nextY = clamp(mouseY - grabY, 0, Math.max(0, screenH - h));
        if (nextX == x && nextY == y) return;
        dragMoved = true;
        x = nextX;
        y = nextY;
        PanelMemory.move(nextX, nextY);
    }

    public static void release() {
        if (!dragging) return;
        dragging = false;
        if (dragMoved) PanelMemory.save();
        dragMoved = false;
    }

    public static boolean click(double mouseX, double mouseY) {
        try {
            if (!contains(mouseX, mouseY)) return false;
            for (Hit hit : hits) {
                if (!hit.contains(mouseX, mouseY)) continue;
                run(hit);
                return true;
            }
            grabX = (int) mouseX - x;
            grabY = (int) mouseY - y;
            dragging = true;
            dragMoved = false;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean scroll(double mouseX, double mouseY, double vertical) {
        return contains(mouseX, mouseY);
    }

    private static void place(int screenW, int screenH) {
        boolean collapsed = PanelMemory.collapsed();
        w = collapsed ? COLLAPSED_W : EXPANDED_W;
        h = collapsed ? COLLAPSED_H : IV_H;
        int px;
        int py;
        if (PanelMemory.placed()) {
            px = PanelMemory.x();
            py = PanelMemory.y();
        } else {
            int baseX = Math.max(0, (screenW - PCGUI.BASE_WIDTH) / 2);
            int baseY = Math.max(0, (screenH - PCGUI.BASE_HEIGHT) / 2);
            px = baseX + PCGUI.BASE_WIDTH + 4;
            py = baseY;
        }
        x = clamp(px, 0, Math.max(0, screenW - w));
        y = clamp(py, 0, Math.max(0, screenH - h));
    }

    private static void drawIvs(GuiGraphics graphics, Font font) {
        String hint = IvFilter.active() ? IvFilter.summary() + " en 31" : "Resalta los IV en 31";
        graphics.drawString(font, font.plainSubstrByWidth(hint, w - 12), x + 6, y + 20, 0xFFD0D0D0, false);
        List<String> keys = IvFilter.keys();
        int buttonW = (w - 12 - 8) / 3;
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            button(
                graphics,
                font,
                x + 6 + (i % 3) * (buttonW + 4),
                y + 34 + (i / 3) * 20,
                buttonW,
                16,
                IvFilter.label(key),
                IvFilter.selected(key),
                IvSummary.color(key),
                "stat",
                key
            );
        }
        button(graphics, font, x + 6, y + 78, w - 12, 16, "Quitar filtro", false, 0xFF8A8A92, "clear", "");
    }

    private static void run(Hit hit) {
        switch (hit.action) {
            case "eye" -> PanelMemory.toggleCollapsed();
            case "stat" -> IvFilter.toggle(hit.arg);
            case "clear" -> IvFilter.clear();
            default -> {
                return;
            }
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static void chrome(GuiGraphics graphics, int px, int py, int width, int height) {
        graphics.fill(px, py, px + width, py + height, 0xFF1C1C1E);
        graphics.fill(px + 1, py + 1, px + width - 1, py + height - 1, 0xFF3C3C42);
        int headerBottom = Math.min(py + height - 1, py + 15);
        graphics.fill(px + 1, py + 1, px + width - 1, headerBottom, 0xFF4A4A50);
        graphics.fill(px + 1, py + 1, px + width - 1, py + 2, 0xFF8A8A92);
        graphics.fill(px + 1, py + 1, px + 2, headerBottom, 0xFF6E6E76);
        if (headerBottom < py + height - 1) {
            graphics.fill(px + 1, headerBottom, px + width - 1, headerBottom + 1, 0xFF2A2A2E);
        }
    }

    private static void button(
        GuiGraphics graphics,
        Font font,
        int bx,
        int by,
        int bw,
        int bh,
        String text,
        boolean selected,
        int accent,
        String action,
        String arg
    ) {
        boolean hover = hoverX >= bx && hoverX < bx + bw && hoverY >= by && hoverY < by + bh;
        int fill = selected ? 0xFF6E6E76 : hover ? 0xFF62626A : 0xFF4A4A50;
        int shine = selected ? accent : hover ? 0xFFB4B4BC : 0xFF8A8A92;
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF2A2A2E);
        graphics.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, fill);
        graphics.fill(bx + 1, by + 1, bx + bw - 1, by + 2, shine);
        graphics.fill(bx + 1, by + bh - 2, bx + bw - 1, by + bh - 1, 0xFF2E2E32);
        if (selected) graphics.fill(bx + 1, by + 2, bx + 3, by + bh - 1, accent);
        int textX = bx + (bw - font.width(text)) / 2;
        graphics.drawString(font, text, Math.max(bx + 2, textX), by + (bh - 8) / 2, 0xFFEFEFEF, false);
        hits.add(new Hit(bx, by, bw, bh, action, arg));
    }

    private static void eye(GuiGraphics graphics, int bx, int by) {
        boolean open = !PanelMemory.collapsed();
        boolean hover = hoverX >= bx && hoverX < bx + 14 && hoverY >= by && hoverY < by + 12;
        graphics.fill(bx, by, bx + 14, by + 12, hover ? 0xFFB4B4BC : 0xFF2A2A2E);
        graphics.fill(bx + 1, by + 1, bx + 13, by + 11, hover ? 0xFF6E6E76 : 0xFF3C3C42);
        int ink = 0xFFF4F8FC;
        if (open) {
            graphics.fill(bx + 3, by + 4, bx + 11, by + 5, ink);
            graphics.fill(bx + 2, by + 5, bx + 4, by + 8, ink);
            graphics.fill(bx + 10, by + 5, bx + 12, by + 8, ink);
            graphics.fill(bx + 3, by + 8, bx + 11, by + 9, ink);
            graphics.fill(bx + 6, by + 5, bx + 8, by + 8, 0xFF1C1C1E);
        } else {
            graphics.fill(bx + 2, by + 6, bx + 12, by + 7, ink);
            graphics.fill(bx + 3, by + 5, bx + 5, by + 6, ink);
            graphics.fill(bx + 9, by + 5, bx + 11, by + 6, ink);
        }
        hits.add(new Hit(bx, by, 14, 12, "eye", ""));
    }

    private static boolean mouseDown() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record Hit(int x, int y, int w, int h, String action, String arg) {
        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        }
    }
}
