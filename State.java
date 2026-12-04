package ru.yori.client;

import net.minecraft.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

public class State {
    public static LivingEntity target;
    public static long targetTime;
    public static double speed;
    public static final List<Long> left = new ArrayList<>();
    public static final List<Long> right = new ArrayList<>();
    public static final List<double[]> jumps = new ArrayList<>();

    public static void setTarget(LivingEntity e) {
        target = e;
        targetTime = System.currentTimeMillis();
    }

    public static LivingEntity activeTarget() {
        if (target != null && target.isAlive() && System.currentTimeMillis() - targetTime < 4000) return target;
        return null;
    }

    public static void click(int button) {
        long now = System.currentTimeMillis();
        if (button == 0) left.add(now);
        else if (button == 1) right.add(now);
    }

    public static int cps(List<Long> l) {
        long now = System.currentTimeMillis();
        l.removeIf(t -> now - t > 1000);
        return l.size();
    }
}
