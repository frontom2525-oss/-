package ru.yori.client;

import ru.yori.client.module.Modules.Interface;

public class Theme {
    private static final int[][] C = {
            {0xFFB46BFF, 0xFF6B7BFF}, // Purple
            {0xFF4DA3FF, 0xFF4DFFE0}, // Blue
            {0xFFFF5C7A, 0xFFFF9A5C}, // Red
            {0xFF4DFF88, 0xFFD0FF4D}, // Green
            {0xFFFF6BD6, 0xFFB46BFF}, // Pink
            {0xFFFF9A3C, 0xFFFF4D6B}, // Orange
            {0xFF9AE7FF, 0xFF6B9BFF}  // Ice
    };

    public static int primary() { return C[Interface.THEME.index][0]; }
    public static int secondary() { return C[Interface.THEME.index][1]; }

    /** Цвет градиента в точке pos (0..1), с анимацией если включена. */
    public static int at(float pos) {
        float t;
        if (Interface.ANIM.value) {
            float ph = (System.currentTimeMillis() % 5000L) / 5000f;
            float x = (pos * 0.6f + ph) % 1f;
            if (x < 0) x += 1f;
            t = 1f - Math.abs(2f * x - 1f);
        } else {
            t = Math.max(0f, Math.min(1f, pos));
        }
        return Render.lerp(primary(), secondary(), t);
    }

    public static int alpha(int c, int a) { return ((a & 255) << 24) | (c & 0xFFFFFF); }

    /** Фон панелей HUD (без размытия, обычная тёмная плашка). */
    public static int hudBg() {
        int a = (int) (Interface.HUD_ALPHA.value * 255);
        return alpha(0x0B0B14, a);
    }

    /** Размытие только в меню и только в режиме "Матовое". */
    public static boolean blur() { return Interface.GLASS.index == 2 && Interface.BLUR.value; }
}
