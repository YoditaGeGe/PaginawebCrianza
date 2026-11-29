package dev.crianza;

import com.cobblemon.mod.common.client.storage.ClientBox;
import com.cobblemon.mod.common.client.storage.ClientPC;
import java.lang.reflect.Method;
import net.minecraft.network.chat.Component;

public final class BoxNames {
    private BoxNames() {}

    public static String of(ClientPC pc, int box) {
        String fallback = "Caja " + (box + 1);
        try {
            if (pc == null || box < 0 || box >= pc.getBoxes().size()) return fallback;
            ClientBox clientBox = pc.getBoxes().get(box);
            Method getName = clientBox.getClass().getMethod("getName");
            Object name = getName.invoke(clientBox);
            if (!(name instanceof Component component)) return fallback;
            String text = component.getString().replaceAll("\\s+", " ").trim();
            if (text.isEmpty() || text.startsWith("cobblemon.")) return fallback;
            return text.length() <= 80 ? text : text.substring(0, 80);
        } catch (ReflectiveOperationException ignored) {
            return fallback;
        }
    }
}
