package deathreplay.mixin;

import deathreplay.Player;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No red veil and no big title in front of the replay. */
@Mixin(DeathScreen.class)
abstract class DeathScreenMixin {
    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void deathreplay$clear(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) { if (Player.playing()) ci.cancel(); }
    @Inject(method = "visitText", at = @At("HEAD"), cancellable = true)
    private void deathreplay$quiet(ActiveTextCollector output, CallbackInfo ci) { if (Player.playing()) ci.cancel(); }
}
