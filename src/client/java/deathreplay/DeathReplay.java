package deathreplay;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DeathReplay implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("deathreplay");
    public static Settings settings;
    private static DeathScreen screen;
    private static AbstractWidget respawn, title;
    private static Button watch, skip;

    @Override
    public void onInitializeClient() {
        settings = Settings.load();
        ClientTickEvents.END_CLIENT_TICK.register(DeathReplay::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(Player::draw);
        ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
            if (!(s instanceof DeathScreen d)) return;
            var widgets = Screens.getWidgets(s);
            if (widgets.size() < 2) return;
            screen = d; respawn = widgets.get(0); title = widgets.get(1);
            watch = Button.builder(Component.translatable("deathreplay.watch"), b -> { Player.start(); layout(); }).bounds(w / 2 - 100, h / 4 + 120, 200, 20).build();
            skip = Button.builder(Component.translatable("deathreplay.skip"), b -> ended()).bounds(w / 2 + 4, h - 26, 150, 20).build();
            widgets.add(watch); widgets.add(skip);
            ScreenEvents.beforeExtract(s).register((x, g, mx, my, delta) -> film(g, x.width, x.height));
            layout();
        });
        ClientCommandRegistrationCallback.EVENT.register((d, registry) -> d.register(ClientCommands.literal("deathreplay")
            .then(ClientCommands.literal("auto").executes(c -> { settings.auto = !settings.auto; return done(c.getSource(), settings.auto ? "The replay starts by itself." : "The replay waits for the button on the death screen."); }))
            .then(ClientCommands.literal("slowmotion").executes(c -> { settings.slowMotion = !settings.slowMotion; return done(c.getSource(), "Slow motion " + (settings.slowMotion ? "on." : "off.")); }))
            .then(ClientCommands.literal("seconds").then(ClientCommands.argument("seconds", IntegerArgumentType.integer(3, 30)).executes(c -> { settings.seconds = IntegerArgumentType.getInteger(c, "seconds"); return done(c.getSource(), "The replay shows the last " + settings.seconds + " seconds."); })))));
    }
    private static int done(FabricClientCommandSource s, String text) { settings.save(); s.sendFeedback(Component.literal(text)); return 1; }

    private static void tick(Minecraft mc) {
        var film = Recorder.tick(mc);
        if (film != null) { Player.load(film); if (settings.auto && mc.gui.screen() instanceof DeathScreen) Player.start(); layout(); }
        if (Player.ready() && (mc.player == null || !mc.player.isDeadOrDying())) { Player.forget(); screen = null; } // alive again
        else if (Player.playing() && !(mc.gui.screen() instanceof DeathScreen)) Player.stop();
    }

    public static void ended() { Player.stop(); layout(); }

    /** The way back to life can be clicked all the time; during the film it only moves out of the picture. */
    private static void layout() {
        if (screen == null) return;
        int w = screen.width, h = screen.height; boolean film = Player.playing();
        respawn.setWidth(film ? 150 : 200); respawn.setPosition(film ? w / 2 - 154 : w / 2 - 100, film ? h - 26 : h / 4 + 72);
        title.visible = !film; skip.visible = film; watch.visible = !film && Player.ready();
    }

    private static void film(GuiGraphicsExtractor g, int w, int h) {
        if (!Player.playing()) return;
        var font = Minecraft.getInstance().font;
        g.fill(0, 0, w, 32, 0xFF000000); g.fill(0, h - 32, w, h, 0xFF000000);
        if (System.currentTimeMillis() / 600 % 2 == 0) g.fill(10, 13, 16, 19, 0xFFE0413A);
        g.text(font, "REPLAY", 21, 12, 0xFFFFFFFF, false);
        String left = String.format(java.util.Locale.ROOT, "%.1f s", Math.max(0, (Player.deathAt() - Player.progress()) * (Player.length() - 1) / 20)); // until the death
        g.text(font, left, w - 10 - font.width(left), 12, 0xFFB8B8B8, false);
        int x = (int) (w * Player.progress()), d = (int) (w * Player.deathAt());
        g.fill(0, h - 33, w, h - 32, 0xFF3A3A3A); g.fill(0, h - 33, x, h - 32, 0xFFE0413A); g.fill(d, h - 35, d + 1, h - 31, 0xFFFFFFFF);
    }
}
