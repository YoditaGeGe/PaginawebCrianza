package dev.crianza.mixin;

import com.cobblemon.mod.common.client.gui.pc.StorageSlot;
import com.cobblemon.mod.common.client.gui.pc.StorageWidget;
import com.cobblemon.mod.common.pokemon.Pokemon;
import dev.crianza.EggFilter;
import dev.crianza.IvFilter;
import dev.crianza.IvSummary;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StorageWidget.class)
public abstract class StorageWidgetMixin {
    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void crianza$drawIvPhase(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        drawSlots(graphics, slots("boxSlots"));
        drawSlots(graphics, slots("partySlots"));
    }

    @SuppressWarnings("unchecked")
    private List<? extends StorageSlot> slots(String fieldName) {
        try {
            Field field = StorageWidget.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            return (List<? extends StorageSlot>) field.get(this);
        } catch (ReflectiveOperationException exception) {
            return List.of();
        }
    }

    private static void drawSlots(GuiGraphics graphics, List<? extends StorageSlot> slots) {
        Font font = Minecraft.getInstance().font;
        for (StorageSlot slot : slots) {
            if (!slot.shouldRender()) continue;
            Pokemon pokemon = slot.getPokemon();
            if (pokemon == null) continue;
            List<IvSummary.StatIv> perfect = IvSummary.perfect(IvSummary.read(pokemon));
            if (!perfect.isEmpty()) drawBadge(graphics, font, slot, perfect);
            boolean ivMatch = IvFilter.matches(pokemon);
            boolean eggMatch = matchesFilter(pokemon);
            if (ivMatch) drawFrame(graphics, slot, IvFilter.frameColor(), 0);
            if (eggMatch) drawFrame(graphics, slot, 0xFF8C7344, ivMatch ? 1 : 0);
        }
    }

    private static boolean matchesFilter(Pokemon pokemon) {
        String selected = EggFilter.selected();
        if (selected == null) return false;
        return IvSummary.eggGroups(pokemon).contains(selected);
    }

    private static void drawFrame(GuiGraphics graphics, StorageSlot slot, int color, int inset) {
        int x = slot.getX() + inset;
        int y = slot.getY() + inset;
        int right = slot.getX() + slot.getWidth() - inset;
        int bottom = slot.getY() + slot.getHeight() - inset;
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(0, 0, 450);
            graphics.fill(x, y, right, y + 1, color);
            graphics.fill(x, bottom - 1, right, bottom, color);
            graphics.fill(x, y, x + 1, bottom, color);
            graphics.fill(right - 1, y, right, bottom, color);
        } finally {
            pose.popPose();
        }
    }

    private static void drawBadge(GuiGraphics graphics, Font font, StorageSlot slot, List<IvSummary.StatIv> perfect) {
        List<String> texts = new java.util.ArrayList<>();
        List<Integer> colors = new java.util.ArrayList<>();
        if (perfect.size() >= 3) {
            texts.add(perfect.size() + "x31");
            colors.add(0xFFFCFCFC);
        } else {
            for (IvSummary.StatIv stat : perfect) {
                texts.add(stat.shortName());
                colors.add(IvSummary.color(stat.key()));
            }
        }

        int gap = 2;
        int textWidth = 0;
        for (int i = 0; i < texts.size(); i++) {
            if (i > 0) textWidth += gap;
            textWidth += font.width(texts.get(i));
        }
        float scale = texts.size() == 1 ? 0.72F : 0.55F;
        if (textWidth * scale > slot.getWidth() - 1) scale = (slot.getWidth() - 1) / (float) textWidth;

        int pixelW = Math.round(textWidth * scale);
        int x = slot.getX() + (slot.getWidth() - pixelW) / 2;
        int y = slot.getY() + slot.getHeight() - Math.round(8 * scale) - 1;

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 500);
        pose.scale(scale, scale, 1);
        int cursor = 0;
        for (int i = 0; i < texts.size(); i++) {
            if (i > 0) cursor += gap;
            drawOutlined(graphics, font, texts.get(i), cursor, 0, colors.get(i), scale);
            cursor += font.width(texts.get(i));
        }
        pose.popPose();
    }

    private static void drawOutlined(GuiGraphics graphics, Font font, String text, int x, int y, int color, float scale) {
        int ring = Math.max(1, Math.round(1F / scale));
        for (int ox = -ring; ox <= ring; ox++) {
            for (int oy = -ring; oy <= ring; oy++) {
                if (ox == 0 && oy == 0) continue;
                graphics.drawString(font, text, x + ox, y + oy, 0xFF000000, false);
            }
        }
        graphics.drawString(font, text, x, y, color, false);
    }
}
