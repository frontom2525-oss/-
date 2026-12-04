package ru.yori.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import ru.yori.client.module.Modules.Interface;

public class Render {
    public static int lerp(int a, int b, float t) {
        int r = 0;
        for (int s = 24; s >= 0; s -= 8) {
            int ca = (a >> s) & 255, cb = (b >> s) & 255;
            r |= ((int) (ca + (cb - ca) * t) & 255) << s;
        }
        return r;
    }

    public static boolean hit(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static void gradientText(MatrixStack ms, FontRenderer f, String s, float x, float y) {
        int n = s.length();
        float cx = x;
        for (int i = 0; i < n; i++) {
            String ch = String.valueOf(s.charAt(i));
            f.drawShadow(ms, ch, cx, y, Theme.at(n <= 1 ? 0f : i / (float) (n - 1)));
            cx += f.width(ch);
        }
    }

    public static void centered(MatrixStack ms, FontRenderer f, String s, float cx, float y, int color) {
        f.drawShadow(ms, s, cx - f.width(s) / 2f, y, color);
    }

    /** Скруглённый прямоугольник. */
    public static void roundRect(MatrixStack ms, int x1, int y1, int x2, int y2, int r, int c) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            AbstractGui.fill(ms, x1, y1, x2, y2, c);
            return;
        }
        AbstractGui.fill(ms, x1, y1 + r, x2, y2 - r, c);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            AbstractGui.fill(ms, x1 + inset, y1 + i, x2 - inset, y1 + i + 1, c);
            AbstractGui.fill(ms, x1 + inset, y2 - i - 1, x2 - inset, y2 - i, c);
        }
    }

    /** Горизонтальная градиентная полоса цветов темы. */
    public static void gradBar(MatrixStack ms, int x1, int y1, int x2, int y2) {
        int w = x2 - x1;
        if (w <= 0) return;
        for (int i = 0; i < w; i += 2) {
            AbstractGui.fill(ms, x1 + i, y1, Math.min(x1 + i + 2, x2), y2, Theme.at(i / (float) w));
        }
    }

    /** Мягкое свечение вокруг прямоугольника. */
    public static void glow(MatrixStack ms, int x1, int y1, int x2, int y2, int r, int color, int layers) {
        int base = (color >>> 24) & 255;
        for (int i = layers; i >= 1; i--) {
            int a = Math.max(2, base / (i + 1));
            roundRect(ms, x1 - i, y1 - i, x2 + i, y2 + i, r + i, Theme.alpha(color, a));
        }
    }

    /** Тонкая рамка по прямым краям. */
    public static void border(MatrixStack ms, int x1, int y1, int x2, int y2, int r, int c) {
        AbstractGui.fill(ms, x1 + r, y1, x2 - r, y1 + 1, c);
        AbstractGui.fill(ms, x1 + r, y2 - 1, x2 - r, y2, c);
        AbstractGui.fill(ms, x1, y1 + r, x1 + 1, y2 - r, c);
        AbstractGui.fill(ms, x2 - 1, y1 + r, x2, y2 - r, c);
    }

    /** Окно меню: стекло зависит от режима (матовое только здесь). */
    public static void window(MatrixStack ms, int x1, int y1, int x2, int y2) {
        int g = Interface.GLASS.index;
        if (g == 2) {
            glow(ms, x1, y1, x2, y2, 6, 0x30000000, 3);
            roundRect(ms, x1, y1, x2, y2, 6, 0xC4181826);
            roundRect(ms, x1 + 1, y1 + 1, x2 - 1, y1 + (y2 - y1) / 3, 5, 0x12FFFFFF);
            border(ms, x1, y1, x2, y2, 6, 0x34FFFFFF);
        } else if (g == 0) {
            roundRect(ms, x1, y1, x2, y2, 6, 0x4A10101C);
            border(ms, x1, y1, x2, y2, 6, 0x28FFFFFF);
        } else if (g == 1) {
            roundRect(ms, x1, y1, x2, y2, 6, 0xA010101C);
            border(ms, x1, y1, x2, y2, 6, 0x22FFFFFF);
        } else {
            roundRect(ms, x1, y1, x2, y2, 6, 0xF00C0C12);
            border(ms, x1, y1, x2, y2, 6, 0x1CFFFFFF);
        }
    }
}
