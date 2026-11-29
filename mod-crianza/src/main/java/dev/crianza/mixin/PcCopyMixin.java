package dev.crianza.mixin;

import com.cobblemon.mod.common.client.gui.pc.PCGUI;
import com.cobblemon.mod.common.client.gui.pc.StorageWidget;
import com.cobblemon.mod.common.pokemon.Pokemon;
import dev.crianza.CrianzaExporter;
import dev.crianza.CrianzaPanel;
import dev.crianza.EggFilter;
import dev.crianza.EggPanelPos;
import dev.crianza.FavoriteBoxes;
import dev.crianza.IvSummary;
import dev.crianza.PcAccess;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PCGUI.class)
public abstract class PcCopyMixin extends Screen {
    @Unique
    private Button crianza$star;
    @Unique
    private boolean crianza$rebuild;
    @Unique
    private int crianza$starBox = Integer.MIN_VALUE;
    @Unique
    private boolean crianza$drag;
    @Unique
    private boolean crianza$pressed;
    @Unique
    private int crianza$dragX;
    @Unique
    private int crianza$dragY;
    @Unique
    private int crianza$panelX = Integer.MIN_VALUE;
    @Unique
    private int crianza$panelY;
    @Unique
    private int crianza$panelW;
    @Unique
    private int crianza$panelH;
    @Unique
    private boolean crianza$pointer;

    protected PcCopyMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void crianza$addPcTools(CallbackInfo ci) {
        if (!crianza$pointer) {
            crianza$pointer = true;
            Screen screen = (Screen) (Object) this;
            ScreenMouseEvents.allowMouseClick(screen).register((current, mouseX, mouseY, button) ->
                button != 0 || !CrianzaPanel.click(mouseX, mouseY));
            ScreenMouseEvents.allowMouseScroll(screen).register((current, mouseX, mouseY, horizontal, vertical) ->
                !CrianzaPanel.scroll(mouseX, mouseY, vertical));
            ScreenMouseEvents.afterMouseRelease(screen).register((current, mouseX, mouseY, button) -> CrianzaPanel.release());
            ScreenKeyboardEvents.allowKeyPress(screen).register((current, key, scancode, modifiers) ->
                !CrianzaPanel.blocksKey(key, scancode) && !FavoriteBoxes.blocksKey(key, scancode));
            ScreenKeyboardEvents.afterKeyPress(screen).register((current, key, scancode, modifiers) -> {
                if (FavoriteBoxes.keyPressed(key)) crianza$rebuild = true;
            });
        }
        EditBox pageBox = new EditBox(this.font, 0, 0, 88, 16, Component.literal("Página"));
        pageBox.setMaxLength(16);
        pageBox.setHint(Component.literal("Nombre"));
        addWidget(pageBox);
        FavoriteBoxes.attachField(pageBox);
        PCGUI gui = (PCGUI) (Object) this;
        StorageWidget storage = PcAccess.storage(gui);
        int baseX = Math.max(0, (this.width - PCGUI.BASE_WIDTH) / 2);
        int baseY = (this.height - PCGUI.BASE_HEIGHT) / 2;

        addRenderableWidget(Button.builder(Component.literal("Copiar caja"), button -> CrianzaExporter.exportOpenPc(false))
            .bounds(baseX, baseY + PCGUI.BASE_HEIGHT + 3, 100, 16)
            .build());

        addRenderableWidget(Button.builder(Component.literal(EggFilter.buttonText()), button -> {
            EggFilter.toggleMenu();
            crianza$rebuild = true;
        }).bounds(baseX + 104, baseY + PCGUI.BASE_HEIGHT + 3, 120, 16).build());

        crianza$star = addRenderableWidget(Button.builder(
            storage == null ? Component.literal("☆") : FavoriteBoxes.starLabel(storage.getBox()),
            button -> {
                StorageWidget current = PcAccess.storage(gui);
                if (current == null) return;
                FavoriteBoxes.toggle(current.getBox());
                crianza$rebuild = true;
            }
        ).bounds(baseX + 232, baseY + 12, 16, 16).build());

        if (EggFilter.menuOpen()) {
            crianza$addGroupButtons(baseX, baseY + PCGUI.BASE_HEIGHT + 22);
        } else if (storage != null) {
            crianza$addFavoriteButtons(gui, storage, baseX, baseY + PCGUI.BASE_HEIGHT + 22);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void crianza$rebuildAfterClick(CallbackInfo ci) {
        if (!crianza$rebuild) return;
        crianza$rebuild = false;
        rebuildWidgets();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void crianza$refreshStar(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        try {
            StorageWidget storage = PcAccess.storage((PCGUI) (Object) this);
            if (crianza$star != null && storage != null && storage.getBox() != crianza$starBox) {
                crianza$starBox = storage.getBox();
                crianza$star.setMessage(FavoriteBoxes.starLabel(crianza$starBox));
                FavoriteBoxes.show(crianza$starBox);
            }
            crianza$dragPanel(mouseX, mouseY);
            crianza$drawEggGroups(graphics);
            CrianzaPanel.drag(mouseX, mouseY, this.width, this.height);
            CrianzaPanel.render(graphics, this.font, mouseX, mouseY, this.width, this.height);
        } catch (Throwable ignored) {
            /* Un fallo al leer la especie no puede cerrar el juego. */
        }
    }

    @Unique
    private void crianza$dragPanel(int mouseX, int mouseY) {
        long window = Minecraft.getInstance().getWindow().getWindow();
        boolean down = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (down && !crianza$pressed && !CrianzaPanel.dragging() && !CrianzaPanel.contains(mouseX, mouseY)
            && crianza$panelX != Integer.MIN_VALUE && crianza$inside(mouseX, mouseY)) {
            crianza$drag = true;
            crianza$dragX = mouseX - crianza$panelX;
            crianza$dragY = mouseY - crianza$panelY;
        }
        if (crianza$drag && down) crianza$place(mouseX - crianza$dragX, mouseY - crianza$dragY);
        if (!down && crianza$drag) {
            crianza$drag = false;
            EggPanelPos.save(crianza$panelX, crianza$panelY);
        }
        crianza$pressed = down;
    }

    @Unique
    private boolean crianza$inside(double mouseX, double mouseY) {
        return mouseX >= crianza$panelX && mouseX < crianza$panelX + crianza$panelW
            && mouseY >= crianza$panelY && mouseY < crianza$panelY + crianza$panelH;
    }

    @Unique
    private void crianza$place(int x, int y) {
        int maxX = Math.max(0, this.width - crianza$panelW);
        int maxY = Math.max(0, this.height - crianza$panelH);
        crianza$panelX = Math.max(0, Math.min(maxX, x));
        crianza$panelY = Math.max(0, Math.min(maxY, y));
    }

    @Unique
    private void crianza$drawEggGroups(GuiGraphics graphics) {
        Pokemon pokemon = ((PCGUI) (Object) this).getPreviewPokemon$common();
        if (pokemon == null) {
            crianza$panelX = Integer.MIN_VALUE;
            return;
        }
        List<String> lines = new java.util.ArrayList<>();
        lines.add("Grupo Huevo:");
        List<String> groups = IvSummary.eggGroups(pokemon);
        if (groups.isEmpty()) lines.add("—");
        else for (String group : groups) lines.add(IvSummary.eggLabel(group));

        int textWidth = 0;
        for (String line : lines) textWidth = Math.max(textWidth, this.font.width(line));
        crianza$panelW = textWidth + 12;
        crianza$panelH = lines.size() * 10 + 8;
        if (!crianza$drag) {
            if (EggPanelPos.hasSaved()) crianza$place(EggPanelPos.x(), EggPanelPos.y());
            else {
                int baseX = Math.max(0, (this.width - PCGUI.BASE_WIDTH) / 2);
                int baseY = (this.height - PCGUI.BASE_HEIGHT) / 2;
                crianza$place(baseX, baseY + PCGUI.BASE_HEIGHT + 42);
            }
        }

        int x = crianza$panelX;
        int y = crianza$panelY;
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(0, 0, 500);
            graphics.fill(x, y, x + crianza$panelW, y + crianza$panelH, 0xFF2A2A2E);
            graphics.fill(x + 1, y + 1, x + crianza$panelW - 1, y + crianza$panelH - 1, 0xFF4A4A50);
            graphics.fill(x + 1, y + 1, x + crianza$panelW - 1, y + 2, 0xFF8A8A92);
            graphics.fill(x + 1, y + 1, x + 2, y + crianza$panelH - 1, 0xFF6E6E76);
            graphics.fill(x + 1, y + crianza$panelH - 2, x + crianza$panelW - 1, y + crianza$panelH - 1, 0xFF2E2E32);
            graphics.fill(x + crianza$panelW - 2, y + 1, x + crianza$panelW - 1, y + crianza$panelH - 1, 0xFF2E2E32);
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawString(this.font, lines.get(i), x + 6, y + 5 + i * 10, 0xFFF2F2F2, false);
            }
        } finally {
            pose.popPose();
        }
    }

    @Unique
    private void crianza$addFavoriteButtons(PCGUI gui, StorageWidget storage, int x, int y) {
        int cursor = x;
        int row = y;
        int limit = storage.getPcGui().getPc().getBoxes().size();
        for (int box : FavoriteBoxes.boxes()) {
            if (box < 0 || box >= limit) continue;
            int target = box;
            String label = FavoriteBoxes.buttonLabel(box);
            int width = Math.min(96, Math.max(22, this.font.width(label) + 10));
            addRenderableWidget(Button.builder(Component.literal(label), button -> {
                StorageWidget current = PcAccess.storage(gui);
                if (current != null) current.setBox(target);
            }).bounds(cursor, row, width, 16).build());
            cursor += width + 2;
            if (cursor > x + 320) {
                cursor = x;
                row += 18;
            }
        }
        if (FavoriteBoxes.isFavorite(storage.getBox())) FavoriteBoxes.placeField(cursor, row, storage.getBox());
    }

    @Unique
    private void crianza$addGroupButtons(int x, int y) {
        int cursor = x;
        int row = y;
        addRenderableWidget(Button.builder(Component.literal("Todos"), button -> {
            EggFilter.choose(null);
            crianza$rebuild = true;
        }).bounds(cursor, row, 62, 16).build());
        cursor += 64;
        for (String id : EggFilter.IDS) {
            String label = IvSummary.eggLabel(id);
            addRenderableWidget(Button.builder(Component.literal(label), button -> {
                EggFilter.choose(id);
                crianza$rebuild = true;
            }).bounds(cursor, row, 62, 16).build());
            cursor += 64;
            if (cursor > x + 300) {
                cursor = x;
                row += 18;
            }
        }
    }
}
