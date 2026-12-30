package deathreplay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

/** Remembers how everything around you looked, tick by tick: the finished pictures of the entities, ready to be drawn again. */
public final class Recorder {
    /** After the death it keeps running until the body has fallen over. */
    static final int AFTER = 24;
    private static final int REACH = 40, MOST = 60;

    record Frame(long tick, int me, Vec3 at, float eyes, float yaw, Map<Integer, EntityRenderState> entities, List<Vec3> booms, boolean dead) {}
    private static final ArrayDeque<Frame> FRAMES = new ArrayDeque<>();
    private static ClientLevel level;
    private static LocalPlayer body;
    private static int sinceDeath;
    private static long clock;
    static long clock() { return clock; }
    static boolean running() { return body != null && sinceDeath <= AFTER; }
    private static void clear() { FRAMES.clear(); Blocks.clear(); }

    /** Things that only hang or stand around stay as they are. */
    public static boolean recorded(Entity e) { return !(e instanceof BlockAttachedEntity || e instanceof ArmorStand || e instanceof Display || e instanceof Interaction || e instanceof Marker); }
    public static int size() { return FRAMES.size(); }

    /** Returns the finished recording once, shortly after the death. */
    static List<Frame> tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) { clear(); level = null; body = null; return null; }
        if (mc.level != level || p != body) { clear(); level = mc.level; body = p; sinceDeath = 0; }
        if (mc.isPaused() || p.isSpectator() || sinceDeath > AFTER) return null;
        if (p.isDeadOrDying()) sinceDeath++; else sinceDeath = 0; // a totem or a plugin may bring you back

        Vec3 at = p.position(); Frame last = FRAMES.peekLast();
        if (last != null && last.at.distanceToSqr(at) > 24 * 24) { clear(); last = null; } // teleported
        List<Entity> near = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) if (recorded(e) && e != p && !e.isInvisibleTo(p) && e.distanceToSqr(at) < REACH * REACH) near.add(e);
        if (near.size() > MOST) { near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(at))); near = near.subList(0, MOST); }
        near.add(p);
        Map<Integer, EntityRenderState> states = new HashMap<>(near.size() * 2);
        for (Entity e : near) { EntityRenderState s = mc.getEntityRenderDispatcher().extractEntity(e, 1); s.outlineColor = 0; states.put(e.getId(), s); }
        List<Vec3> booms = new ArrayList<>();
        if (last != null) for (var o : last.entities.entrySet()) {
            if (states.containsKey(o.getKey())) continue;
            EntityRenderState s = o.getValue();
            if (s instanceof CreeperRenderState c && c.swelling > 0.5f && c.deathTime == 0 || s instanceof net.minecraft.client.renderer.entity.state.TntRenderState t && t.fuseRemainingInTicks < 4) booms.add(new Vec3(s.x, s.y + 0.5, s.z));
        }
        FRAMES.add(new Frame(clock++, p.getId(), at, p.getEyeHeight(), p.getYRot(), states, booms, sinceDeath > 0));
        while (FRAMES.size() > DeathReplay.settings.seconds * 20 + sinceDeath) FRAMES.poll();
        Blocks.prune(FRAMES.getFirst().tick);
        if (sinceDeath < AFTER) return null;
        sinceDeath = AFTER + 1;
        List<Frame> done = List.copyOf(FRAMES); FRAMES.clear(); Blocks.cut();
        return done;
    }
}
