package deathreplay.test;

import deathreplay.*;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.DeathScreen;

public class Scenes extends Play {
    @Override
    void scene(String name) {
        clearToasts(); cmd("gamerule minecraft:keep_inventory true"); ctx.runOnClient(mc -> { DeathReplay.settings.auto = true; DeathReplay.settings.seconds = 10; });
        switch (name) { case "zombie" -> zombie(); case "creeper" -> creeper(); case "cave" -> cave(); case "control" -> control(); case "edges" -> edges(); case "film" -> film(); default -> throw new IllegalArgumentException(name); }
    }
    void walk(boolean on) { ctx.runOnClient(mc -> mc.options.keyUp.setDown(on)); }
    boolean playing() { return ctx.computeOnClient(mc -> Player.playing()); }
    void click(String label) { ctx.runOnClient(mc -> { for (AbstractWidget w : Screens.getWidgets(mc.gui.screen())) if (w.visible && w.active && w.getMessage().getString().equals(label)) { ((net.minecraft.client.gui.components.Button) w).onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0)); return; } throw new IllegalStateException("no button " + label); }); ctx.waitTicks(2); }
    void film(String tag, int every) { for (int i = 0; playing() && i < 600; i++) { if (i % every == 0) pic(tag); ctx.waitTicks(1); } }

    void zombie() {
        cmd("time set midnight", "item replace entity @a weapon.mainhand with iron_sword", "item replace entity @a armor.chest with diamond_chestplate", "summon zombie 0 " + gy + " 9 {equipment:{mainhand:{id:\"iron_axe\",count:1}},attributes:[{id:\"attack_damage\",base:9}]}", "summon cow 4 " + gy + " 4");
        walk(true); ctx.waitTicks(30); walk(false); ctx.runOnClient(mc -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND)); until("dies", 500, mc -> mc.player.isDeadOrDying());
        check("not playing at once", !playing()); pic("dead"); until("replay starts", 40, mc -> Player.playing()); check("third person behind the scenes", ctx.computeOnClient(mc -> mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK));
        check("respawn can be clicked during the replay", ctx.computeOnClient(mc -> Screens.getWidgets(mc.gui.screen()).getFirst().active && Screens.getWidgets(mc.gui.screen()).getFirst().visible));
        film("replay", 30); check("ends by itself", !playing()); check("camera is back", ctx.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson())); pic("after");
        click("Watch replay"); check("plays again", playing()); ctx.waitTicks(20); click("Respawn"); until("alive", 60, mc -> mc.player.isAlive() && mc.gui.screen() == null); check("stopped", !playing() && ctx.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson())); ctx.waitTicks(10); pic("alive");
    }
    void creeper() {
        cmd("forceload add -16 -16 16 16"); // alone and dead the server unloads the area; others nearby would keep it
        cmd("summon creeper 0 " + gy + " 7 {ExplosionRadius:5b}"); ctx.waitTicks(60); until("dies", 300, mc -> mc.player.isDeadOrDying()); until("replay starts", 40, mc -> Player.playing()); check("blocks recorded " + Blocks.count(), Blocks.count() > 10); check("the crater is not there yet", ctx.computeOnClient(mc -> crater(mc) == 0)); film("replay", 22); check("the crater is there again", ctx.computeOnClient(mc -> crater(mc) > 10));
        check("ends", !playing()); click("Watch replay"); ctx.waitTicks(10); cmd("setblock 0 " + (gy - 2) + " 0 gold_block", "setblock 0 " + (gy - 1) + " 1 diamond_block"); ctx.waitTicks(5); check("the server changed blocks during the replay", server.computeOnServer(x -> x.overworld().getBlockState(new net.minecraft.core.BlockPos(0, gy - 2, 0)).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK))); click("Skip replay"); check("skipped", !playing()); pic("after"); respawned();
    }
    /** Dead players get no block updates from the server. Once alive again the world must be the real one, new blocks included. */
    void respawned() {
        System.out.println("INFO client saw the new block while dead " + ctx.computeOnClient(mc -> mc.level.getBlockState(new net.minecraft.core.BlockPos(0, gy - 2, 0)).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)));
        click("Respawn"); until("alive again", 100, mc -> mc.player != null && mc.player.isAlive() && mc.gui.screen() == null); ctx.waitTicks(40);
        check("the server has the new block", server.computeOnServer(x -> x.overworld().getBlockState(new net.minecraft.core.BlockPos(0, gy - 2, 0)).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK))); check("the new block is there", ctx.computeOnClient(mc -> mc.level.getBlockState(new net.minecraft.core.BlockPos(0, gy - 2, 0)).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK))); same(); pic("respawned");
    }
    int crater(net.minecraft.client.Minecraft mc) { int n = 0; for (var p : net.minecraft.core.BlockPos.betweenClosed(-9, gy - 3, -9, 9, gy - 1, 14)) if (mc.level.getBlockState(p).isAir()) n++; return n; }
    /** After the replay your world must be the real one again, block by block. */
    void same() {
        ctx.waitTicks(3);
        var real = server.computeOnServer(s -> states(s.overworld())); var seen = ctx.computeOnClient(mc -> states(mc.level)); int bad = 0;
        for (int i = 0; i < real.size(); i++) if (real.get(i) != seen.get(i)) { bad++; System.out.println("DIFF " + i + " server " + real.get(i) + " client " + seen.get(i)); }
        check("same world as the server, different blocks: " + bad, bad == 0);
    }
    java.util.List<net.minecraft.world.level.block.state.BlockState> states(net.minecraft.world.level.Level l) { var o = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>(); for (var p : net.minecraft.core.BlockPos.betweenClosed(-12, gy - 4, -12, 12, gy + 6, 16)) o.add(l.getBlockState(p)); return o; }
    /** The same block changes, but the replay never runs. */
    void control() {
        ctx.runOnClient(mc -> DeathReplay.settings.auto = false);
        cmd("forceload add -16 -16 16 16", "kill @a"); ctx.waitTicks(40);
        cmd("setblock 0 " + (gy - 2) + " 0 gold_block", "setblock 0 " + (gy - 1) + " 1 diamond_block"); ctx.waitTicks(20); respawned();
    }
    /** A tunnel two blocks high: the camera must stay inside. */
    void cave() {
        cmd("fill -5 " + (gy + 10) + " -20 5 " + (gy + 18) + " 20 stone", "fill 0 " + (gy + 12) + " -18 0 " + (gy + 13) + " 18 air", "setblock 0 " + (gy + 12) + " 4 torch", "tp @a 0.5 " + (gy + 12) + " -14 0 0"); ctx.waitTicks(20);
        walk(true); ctx.waitTicks(90); walk(false); cmd("kill @a"); until("replay starts", 60, mc -> Player.playing());
        int bad = 0, n = 0; for (int i = 0; playing() && i < 600; i++) { n++; if (ctx.computeOnClient(mc -> mc.level.getBlockState(net.minecraft.core.BlockPos.containing(Player.position())).isSolidRender())) bad++; if (i % 30 == 0) pic("cave"); ctx.waitTicks(1); }
        check("camera in the wall " + bad + " of " + n, bad == 0);
    }
    void edges() {
        ctx.runOnClient(mc -> mc.player.connection.sendCommand("deathreplay seconds 4")); ctx.waitTicks(140); check("buffer has a limit " + Recorder.size(), Recorder.size() == 80);
        cmd("tp @a 200 " + gy + " 200"); ctx.waitTicks(10); check("starts anew after a teleport " + Recorder.size(), Recorder.size() < 15); ctx.waitTicks(60);
        cmd("item replace entity @a weapon.offhand with totem_of_undying", "damage @p 100"); ctx.waitTicks(40); check("totem: no replay", !playing() && Recorder.size() > 40);
        ctx.runOnClient(mc -> mc.player.connection.sendCommand("deathreplay auto")); cmd("effect clear @a", "kill @a"); ctx.waitTicks(60); check("waits for the button", !playing()); pic("button"); click("Watch replay"); check("plays on click", playing()); ctx.waitTicks(5); click("Respawn"); ctx.waitTicks(40);
        cmd("gamerule minecraft:immediate_respawn true", "kill @a"); ctx.waitTicks(60); check("immediate respawn", !playing() && ctx.computeOnClient(mc -> mc.player.isAlive()));
        cmd("gamerule minecraft:immediate_respawn false", "execute in the_nether run tp @a 0 80 0"); ctx.waitTicks(60); cmd("kill @a"); ctx.waitTicks(60); check("dies in the nether", ctx.computeOnClient(mc -> mc.gui.screen() instanceof DeathScreen)); click("Respawn"); ctx.waitTicks(60); check("back home", !playing());
    }
    int n;
    void film() {
        cmd("time set 11500", "place feature oak -6 " + gy + " 12", "place feature oak 7 " + gy + " 9", "place feature birch 3 " + gy + " 17", "item replace entity @a weapon.mainhand with iron_sword", "item replace entity @a armor.chest with iron_chestplate", "item replace entity @a armor.head with iron_helmet", "summon zombie 2 " + gy + " 16");
        ctx.runOnClient(mc -> mc.options.keyJump.setDown(false)); walk(true); ctx.waitTicks(40); walk(false); cmd("execute as @a at @s run summon creeper ~2 ~ ~-9 {ExplosionRadius:4b}", "damage @p 9");
        for (int i = 0; i < 400 && !ctx.computeOnClient(mc -> mc.player.isDeadOrDying()); i++) { if (i % 12 == 0) ctx.runOnClient(mc -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND)); ctx.waitTicks(1); }
        until("replay", 60, mc -> Player.playing()); for (int i = 0; playing() && i < 700; i++) { ctx.takeScreenshot(TestScreenshotOptions.of(String.format("f%04d", n++)).disableCounterPrefix()); ctx.waitTicks(2); } check("filmed " + n, n > 60);
    }
}
