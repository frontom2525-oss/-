package ru.yori.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import org.lwjgl.opengl.GL11;
import ru.yori.client.module.ModuleManager;
import ru.yori.client.module.Modules;

import java.util.ArrayList;
import java.util.List;

/** Отрисовка в мире: шляпа, TargetESP, рамки, трейсеры, круги прыжка. */
public class WorldRender {
    private static Matrix4f M;
    private static double CX, CY, CZ;
    private static BufferBuilder bb;
    private static final int SEG = 40;

    public static void render(MatrixStack ms, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        Vector3d cam = mc.gameRenderer.getMainCamera().getPosition();
        M = ms.last().pose();
        CX = cam.x; CY = cam.y; CZ = cam.z;
        bb = Tessellator.getInstance().getBuilder();
        double time = System.currentTimeMillis() / 1000.0;

        Modules.ChinaHat hat = ModuleManager.get(Modules.ChinaHat.class);
        Modules.TargetESP te = ModuleManager.get(Modules.TargetESP.class);
        Modules.JumpCircles jc = ModuleManager.get(Modules.JumpCircles.class);
        Modules.BoxESP box = ModuleManager.get(Modules.BoxESP.class);
        Modules.Tracers tr = ModuleManager.get(Modules.Tracers.class);
        Modules.ItemESP itemEsp = ModuleManager.get(Modules.ItemESP.class);

        // ---- с учётом глубины (3D эффекты) ----
        boolean any3d = hat.enabled || (te.enabled && State.activeTarget() != null) || (jc.enabled && !State.jumps.isEmpty());
        if (any3d) {
            setup(true);
            if (hat.enabled) hat(mc, hat, pt);
            if (te.enabled) {
                LivingEntity t = State.activeTarget();
                if (t != null) targetEsp(te, t, pt, time);
            }
            if (jc.enabled) jumpCircles(jc);
            reset();
        }

        // ---- сквозь стены ----
        if (box.enabled || tr.enabled || (itemEsp.enabled && itemEsp.dropped.value)) {
            setup(false);
            if (box.enabled) boxes(mc, box, pt);
            if (tr.enabled) tracers(mc, tr, pt, cam);
            if (itemEsp.enabled && itemEsp.dropped.value) itemBoxes(mc, itemEsp, pt);
            reset();
        }
    }

    // ---------- состояние GL ----------
    private static void setup(boolean depth) {
        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
    }

    private static void reset() {
        RenderSystem.lineWidth(1.0F);
        RenderSystem.enableTexture();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void begin(int mode) { bb.begin(mode, DefaultVertexFormats.POSITION_COLOR); }

    private static void end() {
        bb.end();
        WorldVertexBufferUploader.end(bb);
    }

    private static void v(double x, double y, double z, int c) {
        bb.vertex(M, (float) (x - CX), (float) (y - CY), (float) (z - CZ))
                .color((c >> 16) & 255, (c >> 8) & 255, c & 255, (c >>> 24) & 255).endVertex();
    }

    private static double lerp(float pt, double a, double b) { return a + (b - a) * pt; }

    // ---------- китайская шляпа ----------
    private static void hat(Minecraft mc, Modules.ChinaHat hat, float pt) {
        double r = hat.radius.value, h = hat.height.value;
        for (PlayerEntity p : mc.level.players()) {
            boolean self = p == mc.player;
            if (self && mc.options.getCameraType().isFirstPerson()) continue;
            if (!self && !hat.others.value) continue;
            double x = lerp(pt, p.xo, p.getX());
            double y = lerp(pt, p.yo, p.getY()) + p.getBbHeight() + 0.05 - (p.isCrouching() ? 0.2 : 0.0);
            double z = lerp(pt, p.zo, p.getZ());

            begin(GL11.GL_TRIANGLE_FAN);
            v(x, y + h, z, Theme.alpha(Theme.at(0f), 0xC8));
            for (int i = 0; i <= SEG; i++) {
                double a = Math.PI * 2 * i / SEG;
                v(x + Math.cos(a) * r, y, z + Math.sin(a) * r, Theme.alpha(Theme.at(i / (float) SEG), 0x96));
            }
            end();

            RenderSystem.lineWidth(2.0F);
            begin(GL11.GL_LINE_STRIP);
            for (int i = 0; i <= SEG; i++) {
                double a = Math.PI * 2 * i / SEG;
                v(x + Math.cos(a) * r, y, z + Math.sin(a) * r, Theme.alpha(Theme.at(i / (float) SEG), 0xFF));
            }
            end();
        }
    }

    // ---------- кольцо-полоса ----------
    private static void ringStrip(double x, double y, double z, double r1, double r2, float phase, int alpha) {
        begin(GL11.GL_TRIANGLE_STRIP);
        for (int i = 0; i <= SEG; i++) {
            double a = Math.PI * 2 * i / SEG;
            double cs = Math.cos(a), sn = Math.sin(a);
            int c = Theme.alpha(Theme.at(i / (float) SEG + phase), alpha);
            v(x + cs * r2, y, z + sn * r2, c);
            v(x + cs * r1, y, z + sn * r1, c);
        }
        end();
    }

    // ---------- TargetESP ----------
    private static void targetEsp(Modules.TargetESP te, LivingEntity t, float pt, double time) {
        double x = lerp(pt, t.xo, t.getX()), y = lerp(pt, t.yo, t.getY()), z = lerp(pt, t.zo, t.getZ());
        double w = t.getBbWidth(), h = t.getBbHeight();

        if (te.style.index == 0) {
            // кольцо, бегающее вверх-вниз со шлейфом
            double r = w * 0.8 + 0.1;
            for (int k = 0; k < 9; k++) {
                double ty = y + (0.5 + 0.5 * Math.sin(time * 2.6 - k * 0.2)) * h;
                int alpha = (int) (0xB4 * (1.0 - k / 9.0));
                ringStrip(x, ty, z, r, r + 0.07, 0f, alpha);
            }
        } else if (te.style.index == 1) {
            // пульсирующий ореол у ног
            double r = w * (0.8 + 0.25 * Math.sin(time * 3.0)) + 0.2;
            begin(GL11.GL_TRIANGLE_FAN);
            v(x, y + 0.03, z, Theme.alpha(Theme.at(0f), 0x00));
            for (int i = 0; i <= SEG; i++) {
                double a = Math.PI * 2 * i / SEG;
                v(x + Math.cos(a) * r, y + 0.03, z + Math.sin(a) * r, Theme.alpha(Theme.at(i / (float) SEG), 0x78));
            }
            end();
            ringStrip(x, y + 0.03, z, r - 0.05, r, 0f, 0xFF);
        } else {
            // вращающийся кристалл над головой
            double cy = y + h + 0.5 + Math.sin(time * 3.0) * 0.08;
            double s = 0.22, ang = time * 2.4;
            double[] ex = new double[4], ez = new double[4];
            for (int k = 0; k < 4; k++) {
                double a = ang + k * Math.PI / 2;
                ex[k] = x + Math.cos(a) * s;
                ez[k] = z + Math.sin(a) * s;
            }
            begin(GL11.GL_TRIANGLES);
            for (int k = 0; k < 4; k++) {
                int k2 = (k + 1) % 4;
                int c1 = Theme.alpha(Theme.at(k / 4f), 0xD2);
                int c2 = Theme.alpha(Theme.at(k / 4f + 0.25f), 0xA0);
                v(x, cy + s * 1.5, z, c1);
                v(ex[k], cy, ez[k], c2);
                v(ex[k2], cy, ez[k2], c2);
                v(x, cy - s * 1.5, z, c2);
                v(ex[k], cy, ez[k], c1);
                v(ex[k2], cy, ez[k2], c1);
            }
            end();
        }
    }

    // ---------- круги прыжка ----------
    private static void jumpCircles(Modules.JumpCircles jc) {
        long now = System.currentTimeMillis();
        State.jumps.removeIf(j -> now - (long) j[3] > 1100L);
        for (double[] j : State.jumps) {
            double age = (now - (long) j[3]) / 1100.0;
            double r = 0.25 + age * jc.size.value;
            int a = (int) (0xB4 * (1.0 - age));
            ringStrip(j[0], j[1] + 0.02, j[2], r - 0.12, r, (float) (age * 0.3), a);
        }
    }

    // ---------- рамки ----------
    private static List<Entity> targets(Minecraft mc, boolean players, boolean mobs) {
        List<Entity> list = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) continue;
            boolean isPlayer = e instanceof PlayerEntity;
            if (isPlayer ? !players : !mobs) continue;
            if (mc.player.distanceTo(e) > 128f) continue;
            list.add(e);
        }
        return list;
    }

    private static int colorFor(Entity e) {
        return e instanceof PlayerEntity ? Theme.alpha(Theme.primary(), 0xFF) : 0xFFFFA040;
    }

    private static void boxes(Minecraft mc, Modules.BoxESP cfg, float pt) {
        List<Entity> list = targets(mc, cfg.players.value, cfg.mobs.value);
        if (list.isEmpty()) return;
        RenderSystem.lineWidth(2.0F);
        begin(GL11.GL_LINES);
        for (Entity e : list) {
            double x = lerp(pt, e.xo, e.getX()), y = lerp(pt, e.yo, e.getY()), z = lerp(pt, e.zo, e.getZ());
            double hw = e.getBbWidth() / 2.0, h = e.getBbHeight();
            box(x - hw, y, z - hw, x + hw, y + h, z + hw, colorFor(e));
        }
        end();
    }

    private static void itemBoxes(Minecraft mc, Modules.ItemESP cfg, float pt) {
        RenderSystem.lineWidth(1.8F);
        begin(GL11.GL_LINES);
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof ItemEntity) || mc.player.distanceTo(e) > cfg.range.value) continue;
            double x = lerp(pt, e.xo, e.getX()), y = lerp(pt, e.yo, e.getY()), z = lerp(pt, e.zo, e.getZ());
            double hw = Math.max(0.18, e.getBbWidth() / 2.0), h = Math.max(0.28, e.getBbHeight());
            box(x - hw, y, z - hw, x + hw, y + h, z + hw, 0xFF55FF88);
        }
        end();
    }

    private static void line(double x1, double y1, double z1, double x2, double y2, double z2, int c) {
        v(x1, y1, z1, c);
        v(x2, y2, z2, c);
    }

    private static void box(double x1, double y1, double z1, double x2, double y2, double z2, int c) {
        line(x1, y1, z1, x2, y1, z1, c); line(x2, y1, z1, x2, y1, z2, c);
        line(x2, y1, z2, x1, y1, z2, c); line(x1, y1, z2, x1, y1, z1, c);
        line(x1, y2, z1, x2, y2, z1, c); line(x2, y2, z1, x2, y2, z2, c);
        line(x2, y2, z2, x1, y2, z2, c); line(x1, y2, z2, x1, y2, z1, c);
        line(x1, y1, z1, x1, y2, z1, c); line(x2, y1, z1, x2, y2, z1, c);
        line(x2, y1, z2, x2, y2, z2, c); line(x1, y1, z2, x1, y2, z2, c);
    }

    // ---------- трейсеры ----------
    private static void tracers(Minecraft mc, Modules.Tracers cfg, float pt, Vector3d cam) {
        List<Entity> list = targets(mc, cfg.players.value, cfg.mobs.value);
        if (list.isEmpty()) return;
        Vector3d look = mc.player.getViewVector(pt);
        double sx = cam.x + look.x * 0.6, sy = cam.y + look.y * 0.6, sz = cam.z + look.z * 0.6;
        RenderSystem.lineWidth(1.5F);
        begin(GL11.GL_LINES);
        for (Entity e : list) {
            double x = lerp(pt, e.xo, e.getX()), y = lerp(pt, e.yo, e.getY()), z = lerp(pt, e.zo, e.getZ());
            int c = colorFor(e);
            v(sx, sy, sz, c);
            v(x, y + e.getBbHeight() / 2.0, z, c);
        }
        end();
    }
}
