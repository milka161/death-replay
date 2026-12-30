package deathreplay;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Broken and placed blocks. The replay puts them back for you alone, lets them change again and leaves the real world behind. */
public final class Blocks {
    private record Change(long tick, BlockPos pos, BlockState old, BlockState now) {}
    private static final int MOST = 20000;
    private static final ArrayDeque<Change> LOG = new ArrayDeque<>();
    private static final Map<BlockPos, BlockState> REAL = new HashMap<>();
    private static List<Change> film = List.of();
    private static ClientLevel level;
    private static boolean mine;
    private static int next;

    /** Every change of a block on this client comes by here. True means: not now, the replay is running. */
    public static boolean changing(ClientLevel l, BlockPos pos, BlockState state) {
        if (mine) return false;
        if (!Minecraft.getInstance().isSameThread()) return false;
        if (level == l) return REAL.replace(pos, state) != null; // shown when the replay is over
        if (!Recorder.running()) return false;
        BlockState old = l.getBlockState(pos);
        if (old == state || old.hasBlockEntity() || state.hasBlockEntity()) return false; // a sign would lose its text
        if (LOG.size() >= MOST) LOG.poll();
        LOG.add(new Change(Recorder.clock(), pos.immutable(), old, state));
        return false;
    }
    static void clear() { LOG.clear(); }
    static void prune(long first) { while (!LOG.isEmpty() && LOG.peek().tick < first) LOG.poll(); }
    static void cut() { film = List.copyOf(LOG); LOG.clear(); }
    public static int count() { return film.size(); }

    static void begin(ClientLevel l) {
        level = l; next = 0; REAL.clear();
        for (Change c : film) REAL.computeIfAbsent(c.pos, l::getBlockState);
        for (int i = film.size() - 1; i >= 0; i--) set(film.get(i).pos, film.get(i).old);
    }
    static void upTo(long tick) { while (level != null && next < film.size() && film.get(next).tick <= tick) { Change c = film.get(next++); set(c.pos, c.now); } }
    static void end() {
        if (level != null && level == Minecraft.getInstance().level) REAL.forEach(Blocks::set);
        level = null; REAL.clear();
    }
    private static void set(BlockPos p, BlockState s) { mine = true; try { level.setBlock(p, s, 19, 512); } finally { mine = false; } }
}
