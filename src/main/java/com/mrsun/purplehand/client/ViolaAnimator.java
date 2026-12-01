package com.mrsun.purplehand.client;

import com.mrsun.purplehand.entity.ViolaEntity;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/**
 * Protsedural animatsiyalar: idle, walk, run, attack, slam, beam, roar, vortex, death.
 * Faqat 6 ta katta ko'z har 10 tickda yumilib, ochilib, o'ngga / chapga qaraydi; barmoqlar ham har 10 tickda qimirlaydi.
 * Orqadagi kichik ko'zlar qimirlamaydi.
 */
public final class ViolaAnimator {
    public static final class Pose {
        public final Map<String, float[]> rot = new HashMap<>(), pos = new HashMap<>(), scl = new HashMap<>();
        void r(String b, float x, float y, float z) { float[] a = rot.computeIfAbsent(b, k -> new float[3]); a[0] += x; a[1] += y; a[2] += z; }
        void p(String b, float x, float y, float z) { float[] a = pos.computeIfAbsent(b, k -> new float[3]); a[0] += x / 16F; a[1] += y / 16F; a[2] += z / 16F; }
        void s(String b, float x, float y, float z) { float[] a = scl.computeIfAbsent(b, k -> new float[]{1F, 1F, 1F}); a[0] *= x; a[1] *= y; a[2] *= z; }
    }
    private static final float TAU = (float) (Math.PI * 2);
    private static final String[] EYE_IDS = "e0", "e1", "e2", "e3", "e4", "e5";
    /** Qorachiq siljishi (piksel): har bir katta ko'z uchun. */
    private static final float[] SHIFT = 3.164F, 0.776F, 1.155F, 0.839F, 0.480F, 0.514F;
    private static final String[] FINGER_IDS = "e2", "e3", "e5", "e4", "e1";
    /** Barmoq burilish amplitudasi (gradus). */
    private static final float[] FINGER_AMP = 6.0F, -6.0F, 5.0F, -5.0F, 5.0F;
    private static float sin(double v) { return (float) Math.sin(v); }
    private static float cos(double v) { return (float) Math.cos(v); }

    static float pw(float t, float... kv) {
        if (t <= kv[0]) return kv[1];
        for (int i = 0; i + 3 < kv.length; i += 2) {
            float t0 = kv[i], v0 = kv[i + 1], t1 = kv[i + 2], v1 = kv[i + 3];
            if (t <= t1) { float s = t1 > t0 ? (t - t0) / (t1 - t0) : 1F; s = s * s * (3 - 2 * s); return v0 + (v1 - v0) * s; }
        }
        return kv[kv.length - 1];
    }
    private static float win(float t, float a, float b, float v) { return t > a && t < b ? v : 0F; }

    public static Pose compute(ViolaEntity e, float partial) {
        Pose p = new Pose();
        float age = e.tickCount + partial;
        if (e.deathTime > 0) {
            float t = (e.deathTime + partial) / 20F;
            eyes(p, e.tickCount, partial, 1F - pw(t, 0, 0, 0.4F, 1));
            fingers(p, e.tickCount, partial, 1F - pw(t, 0, 0, 0.4F, 1));
            shut(p, pw(t, 0, 0, 0.4F, 1));
            death(p, t);
            return p;
        }
        eyes(p, e.tickCount, partial, 1F);
        fingers(p, e.tickCount, partial, 1F);
        float limb = e.walkAnimation.position(partial);
        float amount = Mth.clamp(e.walkAnimation.speed(partial) * 1.6F, 0F, 1F);
        idle(p, age / 20F, Math.max(0.3F, 1F - amount));
        if (amount > 0.01F) gait(p, limb, amount, e.isSprinting());
        int act = e.getClientAction();
        if (act != 0) action(p, act, (age - e.getClientActionStart()) / 20F);
        if (e.isEnraged()) {
            p.p("root", 0.6F * sin(age * 1.3F), 0.8F * sin(age * 1.7F), 0);
            p.r("body", 0, 0, 3 * sin(age * 0.9F));
        }
        return p;
    }

    /** Kubok uchun: t - sekundlarda. */
    public static Pose idlePose(float t) {
        Pose p = new Pose();
        float ticks = t * 20F; int tick = (int) Math.floor(ticks);
        eyes(p, tick, ticks - tick, 1F); fingers(p, tick, ticks - tick, 1F); idle(p, t, 1F);
        return p;
    }

    /**
     * Har 10 tickda: 0-2 tick 6 ta katta ko'z yumiladi, 2-4 tick ochiladi; yumuq paytda qarash yo'nalishi almashadi
     * (bir siklda o'ngga, keyingisida chapga).
     */
    static void eyes(Pose p, int tick, float partial, float scale) {
        int seg = tick / 10;
        float local = (tick - seg * 10) + partial;
        float cur = (seg & 1) == 0 ? 1F : -1F;
        float closed = local < 2F ? local / 2F : (local < 4F ? (4F - local) / 2F : 0F);
        closed = closed * closed * (3F - 2F * closed);
        float ys = 1F - 0.94F * closed * scale;
        float side = local < 2F ? -cur : cur;
        for (int i = 0; i < EYE_IDS.length; i++) {
            p.s("eye_" + EYE_IDS[i], 1F, ys, 1F);
            p.p("pupil_" + EYE_IDS[i], side * SHIFT[i] * scale, 0, 0);
        }
    }

    /** Barmoqlar har 10 tickda yangi tomonga egiladi (4 tickda silliq o'tadi). */
    static void fingers(Pose p, int tick, float partial, float scale) {
        int seg = tick / 10;
        float local = (tick - seg * 10) + partial;
        float cur = (seg & 1) == 0 ? 1F : -1F;
        float s = pw(local, 0, 0, 4, 1);
        float bend = cur * (2F * s - 1F) * scale;
        for (int i = 0; i < FINGER_IDS.length; i++) {
            float a = FINGER_AMP[i] * bend;
            p.r("finger_" + FINGER_IDS[i], 0, 0, a);
        }
    }

    /** Katta ko'zlarni butunlay yumadi (o'lim). */
    static void shut(Pose p, float k) {
        float ys = 1F - 0.9F * k;
        for (String id : EYE_IDS) p.s("eye_" + id, 1F, ys, 1F);
    }

    static void idle(Pose p, float t, float w) {
        p.p("root", 0, 2.5F * sin(TAU * t / 3) * w, 0);
        p.r("body", 2 * sin(TAU * t / 4) * w, 3 * sin(TAU * t / 5) * w, 2 * sin(TAU * t / 3.5F) * w);
    }

    static void gait(Pose p, float limb, float k, boolean run) {
        float ph = limb * (run ? 0.55F : 0.45F);
        float bob = run ? 3F : 1.5F, lean = run ? 14F : 5F, sway = run ? 7F : 5F, twist = run ? 9F : 5F;
        float s = sin(ph);
        p.p("root", 0, bob * Math.abs(cos(ph)) * k, 0);
        p.r("root", lean * k, 0, 0);
        p.r("body", 2 * sin(2 * ph) * k, twist * s * k, sway * s * k);
    }

    static void action(Pose p, int id, float t) {
        switch (id) {
            case ViolaEntity.ACT_ATTACK -> {
                if (t > 1.0F) return;
                p.r("body", pw(t, 0, 0, .25F, -12, .42F, 20, 1, 0), 0, 0);
                p.p("body", 0, 0, pw(t, 0, 0, .25F, 4, .42F, -16, .7F, -6, 1, 0));
            }
            case ViolaEntity.ACT_STOMP -> {
                if (t > 1.4F) return;
                p.p("root", 0, pw(t, 0, 0, .5F, 14, .68F, -3, .85F, 0), 0);
                p.r("body", pw(t, 0, 0, .5F, -18, .68F, 12, 1.2F, 0), 0, 0);
            }
            case ViolaEntity.ACT_BEAM -> {
                if (t > 1.6F) return;
                p.r("body", pw(t, 0, 0, .4F, -10, 1.3F, -10, 1.6F, 0), 0, win(t, .95F, 1.3F, 2.5F * sin(60 * t)));
                p.p("body", 0, 0, pw(t, 0, 0, .3F, 3, 1.3F, 3, 1.6F, 0));
            }
            case ViolaEntity.ACT_ROAR -> {
                if (t > 2.0F) return;
                float env = pw(t, 0, 0, .4F, 1, 1.5F, 1, 2, 0);
                p.r("body", -12 * env, 0, 4 * env * sin(25 * t));
                p.p("root", 0, 3 * env, 0);
            }
            case ViolaEntity.ACT_VORTEX -> {
                if (t > 2.75F) return;
                float env = pw(t, 0, 0, .3F, 1, 2.4F, 1, 2.75F, 0);
                p.r("body", env * -8, env * t * 540F, env * 4 * sin(10 * t));
                p.p("root", 0, env * 4, 0);
            }
            default -> { }
        }
    }

    static void death(Pose p, float t) {
        p.r("root", pw(t, 0, 0, 1.4F, -88), 0, 0);
        p.p("root", 0, pw(t, 0, 0, 1.4F, 12), 0);
        p.r("body", pw(t, 0, 0, 1.2F, 12), 0, pw(t, 0, 0, 1.2F, 10));
    }

    private ViolaAnimator() {}
}
