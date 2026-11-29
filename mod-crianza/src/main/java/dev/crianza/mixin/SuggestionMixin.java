package dev.crianza.mixin;

import dev.crianza.FriendLookup;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class SuggestionMixin {
    @Inject(method = "handleCommandSuggestions", at = @At("TAIL"))
    private void crianza$suggestions(ClientboundCommandSuggestionsPacket packet, CallbackInfo ci) {
        List<String> texts = new ArrayList<>();
        String tooltip = "";
        for (ClientboundCommandSuggestionsPacket.Entry entry : packet.suggestions()) {
            texts.add(entry.text());
            if (tooltip.isEmpty() && entry.tooltip().isPresent()) tooltip = entry.tooltip().get().getString();
        }
        FriendLookup.suggestions(packet.id(), texts, tooltip);
    }
}
