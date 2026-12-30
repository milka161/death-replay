package deathreplay.mixin;

import deathreplay.Player;
import deathreplay.Recorder;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While the past is shown, the present is hidden. */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
    @Inject(method = "isEntityVisible", at = @At("HEAD"), cancellable = true)
    private void deathreplay$past(Entity e, Frustum f, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) { if (Player.playing() && Recorder.recorded(e)) cir.setReturnValue(false); }
}
