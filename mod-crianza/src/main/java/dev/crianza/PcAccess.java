package dev.crianza;

import com.cobblemon.mod.common.client.gui.pc.PCGUI;
import com.cobblemon.mod.common.client.gui.pc.StorageWidget;
import java.lang.reflect.Field;

public final class PcAccess {
    private PcAccess() {}

    public static StorageWidget storage(PCGUI gui) {
        try {
            Field field = PCGUI.class.getDeclaredField("storageWidget");
            field.setAccessible(true);
            return (StorageWidget) field.get(gui);
        } catch (ReflectiveOperationException exception) {
            return null;
        }
    }
}
