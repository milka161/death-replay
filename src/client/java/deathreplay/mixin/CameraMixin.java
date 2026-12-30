package deathreplay.mixin;

import deathreplay.Player;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow protected abstract void setPosition(Vec3 p);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "alignWithEntity", at = @At("RETURN"))
    private void deathreplay$outside(float partialTicks, CallbackInfo ci) {
        if (!Player.frame()) return;
        setRotation(Player.yaw(), Player.pitch()); setPosition(Player.position());
    }

    /** The view of a dead player is tilted and zoomed; from outside it must stand straight. */
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void deathreplay$straight(CameraRenderState state, float partialTicks, CallbackInfo ci) {
        if (Player.playing()) { state.entityRenderState.isLiving = false; state.entityRenderState.isDeadOrDying = false; state.entityRenderState.isPlayer = false; }
    }
    @Inject(method = "modifyFovBasedOnDeathOrFluid", at = @At("HEAD"), cancellable = true)
    private void deathreplay$fov(float partialTicks, float fov, CallbackInfoReturnable<Float> cir) { if (Player.playing()) cir.setReturnValue(Player.fov()); }
}
