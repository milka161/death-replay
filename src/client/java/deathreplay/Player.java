package deathreplay;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Plays the recording: puts the camera outside and draws the remembered entities. */
public final class Player {
    private static List<Recorder.Frame> frames;
    private static boolean playing;
    private static float time, hold;
    private static int death;
    private static CameraType before;
    private static float yaw, pitch = 18, distance, zoom;
    private static Vec3 position = Vec3.ZERO;

    public static boolean playing() { return playing; }
    public static boolean ready() { return frames != null; }
    public static float yaw() { return yaw; }
    public static float pitch() { return pitch; }
    public static Vec3 position() { return position; }
    public static float fov() { return 70 - zoom * 14; }
    /** From 0 to 1. */
    static float progress() { return frames == null ? 0 : time / (frames.size() - 1); }
    static float deathAt() { return (float) death / (frames.size() - 1); }
    public static float time() { return time; }
    static int length() { return frames.size(); }

    static void load(List<Recorder.Frame> f) {
        if (f.size() < 30) return;
        frames = f; death = 0; while (death < f.size() - 1 && !f.get(death).dead()) death++;
    }
    static void forget() { stop(); frames = null; }

    static void start() {
        if (frames == null || playing) return;
        Minecraft mc = Minecraft.getInstance();
        Blocks.begin(mc.level); playing = true; time = 0; pitch = 18; hold = 0; zoom = 0; distance = 0;
        before = mc.options.getCameraType(); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); // hides the hand
        yaw = frames.getFirst().yaw() + 35;
        Vec3 killer = killer(); // from the side, both of you are in the picture
        if (killer != null) { Vec3 to = killer.subtract(frames.get(death).at()); if (to.horizontalDistanceSqr() > 1) yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)) + 65; }
        yaw = best(eye(0), yaw, 180);
    }
    static void stop() {
        if (!playing) return;
        playing = false; Blocks.end();
        if (before != null) Minecraft.getInstance().options.setCameraType(before);
    }

    private static Vec3 killer() {
        var f = frames.get(death); Vec3 best = null; double d = 24 * 24;
        for (var e : f.entities().entrySet()) if (e.getKey() != f.me() && e.getValue() instanceof LivingEntityRenderState s) { Vec3 p = new Vec3(s.x, s.y, s.z); double q = p.distanceToSqr(f.at()); if (q < d) { d = q; best = p; } }
        return best;
    }
    private static Vec3 eye(float t) {
        int i = Math.min((int) t, frames.size() - 1), j = Math.min(i + 1, frames.size() - 1);
        return frames.get(i).at().lerp(frames.get(j).at(), t - i).add(0, 1.25, 0);
    }

    /** Called once per picture by the camera. */
    public static boolean frame() {
        if (!playing) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { stop(); return false; }
        float dt = mc.isPaused() ? 0 : Math.min(mc.getDeltaTracker().getRealtimeDeltaTicks(), 4), speed = 1;
        if (DeathReplay.settings.slowMotion) speed = time < death - 22 ? 1 : time < death + 4 ? 0.35f : 0.8f;
        float old = time; time = Math.min(time + dt * speed, frames.size() - 1.001f);
        for (int i = (int) old + 1; i <= (int) time; i++) { Blocks.upTo(frames.get(i).tick()); for (Vec3 b : frames.get(i).booms()) mc.level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, true, b.x, b.y, b.z, 1, 0, 0); }
        if (time >= frames.size() - 1.01f && (hold += dt) > 24) { DeathReplay.ended(); return false; }
        zoom += ((DeathReplay.settings.slowMotion && time > death - 22 ? 1 : 0) - zoom) * Math.min(1, dt * 0.06f);

        Vec3 eye = eye(time);
        float low = 3, was = pitch;
        pitch = 18; float want = best(eye, yaw + dt * 0.35f, 90), room = free(eye, want), aim = 18; // drifts around slowly and turns away from walls
        if (room < 3) { pitch = low; float flat = best(eye, yaw + dt * 0.35f, 90); if (free(eye, flat) > room + 0.7f) { want = flat; aim = low; } } // under a low roof
        pitch = was + Mth.clamp(aim - was, -2 * dt, 2 * dt);
        yaw += Mth.clamp(Mth.wrapDegrees(want - yaw), -4 * dt, 4 * dt);
        float free = free(eye, yaw);
        distance = distance == 0 || free < distance ? free : distance + (free - distance) * Math.min(1, dt * 0.12f);
        position = eye.subtract(Vec3.directionFromRotation(pitch, yaw).scale(distance));
        return true;
    }

    /** The direction with the most room, as close as possible to the wanted one. */
    private static float best(Vec3 eye, float wanted, int range) {
        float best = wanted, score = -99;
        for (int o = 0; o <= range; o += 15) for (int s = -1; s <= 1; s += 2) {
            float v = Math.min(free(eye, wanted + o * s), 5) - o * 0.012f;
            if (v > score + 0.01f) { score = v; best = wanted + o * s; }
            if (o == 0) { if (v > 4.4f) return wanted; break; }
        }
        for (int o = 0; o < 360; o += 90) { // straight along a tunnel
            float off = Math.abs(Mth.wrapDegrees(o - wanted)), v = Math.min(free(eye, o), 5) - off * 0.012f;
            if (off <= range + 15 && v > score + 0.01f) { score = v; best = wanted + Mth.wrapDegrees(o - wanted); }
        }
        return best;
    }
    private static float free(Vec3 eye, float yaw) {
        Minecraft mc = Minecraft.getInstance(); Vec3 dir = Vec3.directionFromRotation(pitch, yaw).scale(-1), side = new Vec3(-dir.z, 0, dir.x).normalize().scale(0.25);
        float most = 5.5f;
        for (Vec3 o : new Vec3[]{Vec3.ZERO, side, side.scale(-1), new Vec3(0, 0.2, 0), new Vec3(0, -0.2, 0)}) {
            HitResult h = mc.level.clip(new ClipContext(eye.add(o), eye.add(o).add(dir.scale(5.8)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (h.getType() != HitResult.Type.MISS) most = Math.min(most, (float) h.getLocation().distanceTo(eye.add(o)) - 0.3f);
        }
        return Math.max(most, 0.6f);
    }

    // ------------------------------------------------------------------ drawing

    private record Soft(double x, double y, double z, float body, float yaw, float pitch, float walk, float speed, float age, float dying, float swing) {
        static Soft of(EntityRenderState s) {
            LivingEntityRenderState l = s instanceof LivingEntityRenderState q ? q : null;
            return new Soft(s.x, s.y, s.z, l == null ? 0 : l.bodyRot, l == null ? 0 : l.yRot, l == null ? 0 : l.xRot, l == null ? 0 : l.walkAnimationPos, l == null ? 0 : l.walkAnimationSpeed, s.ageInTicks, l == null ? 0 : l.deathTime, s instanceof ArmedEntityRenderState a ? a.attackTime : 0);
        }
        void to(EntityRenderState s) { mix(s, this, 0); }
        /** Between two ticks the pose is blended, so slow motion stays smooth. */
        void mix(EntityRenderState s, Soft n, float k) {
            s.x = Mth.lerp(k, x, n.x); s.y = Mth.lerp(k, y, n.y); s.z = Mth.lerp(k, z, n.z); s.ageInTicks = Mth.lerp(k, age, n.age);
            if (s instanceof LivingEntityRenderState l) { l.bodyRot = Mth.rotLerp(k, body, n.body); l.yRot = Mth.rotLerp(k, yaw, n.yaw); l.xRot = Mth.lerp(k, pitch, n.pitch); l.walkAnimationPos = Mth.lerp(k, walk, n.walk); l.walkAnimationSpeed = Mth.lerp(k, speed, n.speed); l.deathTime = Mth.lerp(k, dying, n.dying); }
            if (s instanceof ArmedEntityRenderState a) a.attackTime = n.swing < swing ? swing : Mth.lerp(k, swing, n.swing);
        }
    }
    private static final Map<EntityRenderState, Soft> CHANGED = new HashMap<>();

    static void draw(LevelRenderContext ctx) {
        CHANGED.forEach((s, o) -> o.to(s)); CHANGED.clear(); // give the last picture its own values back
        if (!playing) return;
        Minecraft mc = Minecraft.getInstance();
        int i = (int) time; float k = time - i;
        var now = frames.get(i).entities(); var next = frames.get(Math.min(i + 1, frames.size() - 1)).entities();
        var camera = ctx.levelState().cameraRenderState; PoseStack pose = ctx.poseStack();
        for (var e : now.entrySet()) {
            EntityRenderState s = e.getValue(), n = next.get(e.getKey());
            if (n != null && n != s) { Soft a = Soft.of(s), b = CHANGED.getOrDefault(n, Soft.of(n)); if (Math.abs(a.x - b.x) + Math.abs(a.y - b.y) + Math.abs(a.z - b.z) < 8) { CHANGED.put(s, a); a.mix(s, b, k); } }
            s.distanceToCameraSq = camera.pos.distanceToSqr(s.x, s.y, s.z);
            mc.getEntityRenderDispatcher().submit(s, camera, s.x - camera.pos.x, s.y - camera.pos.y, s.z - camera.pos.z, pose, ctx.submitNodeCollector());
        }
    }
}
