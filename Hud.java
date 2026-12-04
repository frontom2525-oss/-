package ru.yori.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.play.NetworkPlayerInfo;
import net.minecraft.entity.LivingEntity;
import net.minecraft.world.World;
import ru.yori.client.module.Module;
import ru.yori.client.module.ModuleManager;
import ru.yori.client.module.Category;
import ru.yori.client.module.Modules;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Hud {
    private static float wx = 5f, shownHp = 0f;
    private static LivingEntity lastT;
    private static int frames, fps;
    private static long last = System.currentTimeMillis();

    public static void render(MatrixStack ms) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;

        frames++;
        long now = System.currentTimeMillis();
        if (now - last >= 1000) { fps = frames; frames = 0; last = now; }

        FontRenderer f = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        int y = 5;
        Modules.Watermark wm = ModuleManager.get(Modules.Watermark.class);
        if (wm.enabled) y = watermark(ms, mc, f, sw, wm) + 3;

        Modules.Coordinates cd = ModuleManager.get(Modules.Coordinates.class);
        if (cd.enabled) coords(ms, mc, f, y, cd);

        moduleList(ms, f, sw);

        Modules.TargetHUD th = ModuleManager.get(Modules.TargetHUD.class);
        if (th.enabled) targetHud(ms, mc, f, sw, sh, th);

        Modules.Keystrokes ks = ModuleManager.get(Modules.Keystrokes.class);
        if (ks.enabled) keystrokes(ms, mc, f, sh, ks);
    }

    // ---------- ватермарк ----------
    private static int ping(Minecraft mc) {
        if (mc.getConnection() == null) return 0;
        NetworkPlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? 0 : info.getLatency();
    }

    private static int watermark(MatrixStack ms, Minecraft mc, FontRenderer f, int sw, Modules.Watermark wm) {
        List<String> parts = new ArrayList<>();
        if (wm.nick.value) parts.add(mc.player.getName().getString());
        if (wm.fps.value) parts.add(fps + " fps");
        if (wm.ping.value) parts.add(ping(mc) + " ms");
        if (wm.time.value) {
            LocalTime t = LocalTime.now();
            parts.add(String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute()));
        }
        String info = String.join("  |  ", parts);
        int tw = f.width("YoriCheats");
        int w = tw + (info.isEmpty() ? 0 : f.width(info) + 14) + 14;
        int h = 16;

        // при открытом чате ватермарк плавно уезжает в центр
        float target = (mc.screen instanceof ChatScreen) ? (sw - w) / 2f : 5f;
        wx += (target - wx) * 0.18f;
        int x = Math.round(wx), y = 5;

        int style = wm.style.index;
        if (style != 1) {
            if (style == 2) Render.glow(ms, x, y, x + w, y + h, 4, Theme.alpha(Theme.primary(), 0x50), 4);
            Render.roundRect(ms, x, y, x + w, y + h, 4, Theme.hudBg());
            Render.gradBar(ms, x + 4, y, x + w - 4, y + 1);
            if (style == 2) Render.gradBar(ms, x + 4, y + h - 1, x + w - 4, y + h);
        }
        int tx = x + 7;
        f.drawShadow(ms, "Yori", tx, y + 4, 0xFFFFFFFF);
        Render.gradientText(ms, f, "Client", tx + f.width("Yori"), y + 4);
        if (!info.isEmpty()) {
            AbstractGui.fill(ms, tx + tw + 6, y + 4, tx + tw + 7, y + h - 4, 0x55FFFFFF);
            f.drawShadow(ms, info, tx + tw + 11, y + 4, 0xFFD0D4E0);
        }
        return y + h;
    }

    // ---------- координаты ----------
    private static void coords(MatrixStack ms, Minecraft mc, FontRenderer f, int y, Modules.Coordinates cd) {
        List<String> lines = new ArrayList<>();
        double x = mc.player.getX(), yy = mc.player.getY(), z = mc.player.getZ();
        lines.add(String.format(Locale.ROOT, "XYZ  %.1f  %.1f  %.1f", x, yy, z));
        if (cd.adaptive.value) {
            if (mc.level.dimension() == World.NETHER)
                lines.add(String.format(Locale.ROOT, "Overworld  %.0f  %.0f", x * 8, z * 8));
            else if (mc.level.dimension() == World.OVERWORLD)
                lines.add(String.format(Locale.ROOT, "Nether  %.0f  %.0f", x / 8, z / 8));
        }
        if (cd.facing.value) {
            String d = mc.player.getDirection().getName();
            lines.add("Facing  " + d.substring(0, 1).toUpperCase(Locale.ROOT) + d.substring(1));
        }
        if (cd.speed.value) lines.add(String.format(Locale.ROOT, "Speed  %.1f b/s", State.speed));

        int w = 0;
        for (String s : lines) w = Math.max(w, f.width(s));
        w += 14;
        int h = lines.size() * 11 + 5;
        Render.roundRect(ms, 5, y, 5 + w, y + h, 4, Theme.hudBg());
        AbstractGui.fill(ms, 5, y + 4, 6, y + h - 4, Theme.primary());
        for (int i = 0; i < lines.size(); i++) {
            f.drawShadow(ms, lines.get(i), 12, y + 4 + i * 11, 0xFFFFFFFF);
        }
    }

    // ---------- список модулей ----------
    private static void moduleList(MatrixStack ms, FontRenderer f, int sw) {
        Modules.ModuleList ml = ModuleManager.get(Modules.ModuleList.class);
        List<Module> act = new ArrayList<>();
        for (Module m : ModuleManager.modules) {
            m.hudAnim += ((m.enabled ? 1f : 0f) - m.hudAnim) * 0.2f;
            if (m.category == Category.HUD || m.category == Category.CLIENT) continue;
            if (m.hudAnim > 0.02f) act.add(m);
        }
        if (!ml.enabled) return;
        act.sort((a, b) -> f.width(b.name) - f.width(a.name));
        int y = 5, i = 0;
        for (Module m : act) {
            int w = f.width(m.name) + 10;
            int off = (int) ((1f - m.hudAnim) * (w + 8));
            int x2 = sw - 5 + off;
            int col = Theme.at(Math.min(1f, i / 8f));
            Render.roundRect(ms, x2 - w, y, x2, y + 12, 3, Theme.hudBg());
            if (ml.bar.value) AbstractGui.fill(ms, x2 - 1, y + 2, x2, y + 10, col);
            f.drawShadow(ms, m.name, x2 - w + 4, y + 2, col);
            y += 14;
            i++;
        }
    }

    // ---------- TargetHUD ----------
    private static void targetHud(MatrixStack ms, Minecraft mc, FontRenderer f, int sw, int sh, Modules.TargetHUD th) {
        LivingEntity t = State.activeTarget();
        if (t == null && th.crosshair.value && mc.crosshairPickEntity instanceof LivingEntity)
            t = (LivingEntity) mc.crosshairPickEntity;
        if (t == null || !t.isAlive()) return;

        if (t != lastT) { shownHp = t.getHealth(); lastT = t; }
        shownHp += (t.getHealth() - shownHp) * 0.15f;
        float max = Math.max(1f, t.getMaxHealth());
        float ratio = Math.max(0f, Math.min(1f, shownHp / max));

        int w = 134, h = 38;
        int x = sw / 2 + 24, y = sh / 2 + 22;
        Render.roundRect(ms, x, y, x + w, y + h, 5, Theme.hudBg());
        Render.gradBar(ms, x + 5, y, x + w - 5, y + 1);

        if (t instanceof AbstractClientPlayerEntity) {
            mc.getTextureManager().bind(((AbstractClientPlayerEntity) t).getSkinTextureLocation());
            RenderSystem.enableBlend();
            RenderSystem.color4f(1f, 1f, 1f, 1f);
            AbstractGui.blit(ms, x + 6, y + 6, 26, 26, 8.0F, 8.0F, 8, 8, 64, 64);
            AbstractGui.blit(ms, x + 6, y + 6, 26, 26, 40.0F, 8.0F, 8, 8, 64, 64);
        } else {
            Render.roundRect(ms, x + 6, y + 6, x + 32, y + 32, 4, Theme.alpha(Theme.primary(), 0x90));
            String n0 = t.getName().getString();
            if (!n0.isEmpty()) Render.centered(ms, f, n0.substring(0, 1).toUpperCase(Locale.ROOT), x + 19, y + 15, 0xFFFFFFFF);
        }

        String name = t.getName().getString();
        f.drawShadow(ms, f.plainSubstrByWidth(name, w - 44), x + 38, y + 6, 0xFFFFFFFF);
        Render.roundRect(ms, x + 38, y + 19, x + w - 7, y + 24, 2, 0x66000000);
        int bw = (int) ((w - 45) * ratio);
        if (bw > 0) Render.roundRect(ms, x + 38, y + 19, x + 38 + bw, y + 24, 2, Render.lerp(0xFFFF4D4D, 0xFF4DFF88, ratio));
        String hp = String.format(Locale.ROOT, "%.1f / %.1f   %.1fm", t.getHealth(), t.getMaxHealth(), mc.player.distanceTo(t));
        f.drawShadow(ms, hp, x + 38, y + 27, 0xFFB8BCCC);
    }

    // ---------- кнопки ----------
    private static void keystrokes(MatrixStack ms, Minecraft mc, FontRenderer f, int sh, Modules.Keystrokes ks) {
        int x = 6, y = sh / 2 - 34;
        key(ms, f, x + 20, y, 18, 18, "W", mc.options.keyUp.isDown());
        key(ms, f, x, y + 20, 18, 18, "A", mc.options.keyLeft.isDown());
        key(ms, f, x + 20, y + 20, 18, 18, "S", mc.options.keyDown.isDown());
        key(ms, f, x + 40, y + 20, 18, 18, "D", mc.options.keyRight.isDown());
        String l = ks.cps.value ? "L:" + State.cps(State.left) : "LMB";
        String r = ks.cps.value ? "R:" + State.cps(State.right) : "RMB";
        key(ms, f, x, y + 40, 29, 16, l, mc.options.keyAttack.isDown());
        key(ms, f, x + 29, y + 40, 29, 16, r, mc.options.keyUse.isDown());
        boolean sp = mc.options.keyJump.isDown();
        Render.roundRect(ms, x, y + 58, x + 58, y + 68, 3, sp ? Theme.alpha(Theme.primary(), 0xB0) : Theme.hudBg());
        AbstractGui.fill(ms, x + 14, y + 63, x + 44, y + 64, 0xFFFFFFFF);
    }

    private static void key(MatrixStack ms, FontRenderer f, int x, int y, int w, int h, String s, boolean down) {
        Render.roundRect(ms, x, y, x + w, y + h, 3, down ? Theme.alpha(Theme.primary(), 0xB0) : Theme.hudBg());
        Render.centered(ms, f, s, x + w / 2f, y + (h - 8) / 2f, 0xFFFFFFFF);
    }

    // ---------- прицел ----------
    public static void crosshair(MatrixStack ms, Modules.Crosshair c) {
        Minecraft mc = Minecraft.getInstance();
        int cx = mc.getWindow().getGuiScaledWidth() / 2;
        int cy = mc.getWindow().getGuiScaledHeight() / 2;
        int len = (int) c.size.value, t = (int) c.thick.value;
        int gap = (int) c.gap.value;
        if (c.dynamic.value && mc.player != null && State.speed > 1.0) gap += (int) Math.min(4, State.speed / 3.0);
        int col = Theme.at(0.5f);
        int o = 0xAA000000;
        int a = t / 2;
        int[][] bars = {
                {cx - gap - len, cy - a, cx - gap, cy - a + t},
                {cx + gap, cy - a, cx + gap + len, cy - a + t},
                {cx - a, cy - gap - len, cx - a + t, cy - gap},
                {cx - a, cy + gap, cx - a + t, cy + gap + len}
        };
        for (int[] b : bars) AbstractGui.fill(ms, b[0] - 1, b[1] - 1, b[2] + 1, b[3] + 1, o);
        for (int[] b : bars) AbstractGui.fill(ms, b[0], b[1], b[2], b[3], col);
        if (c.dot.value) {
            AbstractGui.fill(ms, cx - 1, cy - 1, cx + 1, cy + 1, col);
        }
    }
}
