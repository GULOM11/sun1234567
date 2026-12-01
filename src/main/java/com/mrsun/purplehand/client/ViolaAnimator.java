
package com.mrsun.purplehand.client;

import com.mrsun.purplehand.entity.ViolaEntity;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

public final class ViolaAnimator {

    public static final class Pose {
        public final Map<String, float[]> rot = new HashMap<>();
        public final Map<String, float[]> pos = new HashMap<>();
        public final Map<String, float[]> scl = new HashMap<>();

        void r(String b, float x, float y, float z) {
            float[] a = rot.computeIfAbsent(b, k -> new float[3]);
            a[0] += x;
            a[1] += y;
            a[2] += z;
        }

        void p(String b, float x, float y, float z) {
            float[] a = pos.computeIfAbsent(b, k -> new float[3]);
            a[0] += x / 16F;
            a[1] += y / 16F;
            a[2] += z / 16F;
        }

        void s(String b, float x, float y, float z) {
            float[] a = scl.computeIfAbsent(b, k -> new float[]{1F, 1F, 1F});
            a[0] *= x;
            a[1] *= y;
            a[2] *= z;
        }
    }

    private static final float TAU = (float) (Math.PI * 2);

    private static final int IDLE_TICKS = 10;
    private static final int GATHER_TICKS = 10;
    private static final int CYCLE_TICKS = 20;

    private static final String[] EYE_IDS = {
        "e0", "e1", "e2", "e3", "e4", "e5"
    };

    private static final float[] SHIFT = {
        3.164F, 0.776F, 1.155F,
        0.839F, 0.480F, 0.514F
    };

    private static final String[] FINGER_IDS = {
        "e2", "e3", "e5", "e4", "e1"
    };

    private static final float[] FINGER_AMP = {
        6.0F, -6.0F, 5.0F, -5.0F, 5.0F
    };

    private static float sin(double v) {
        return (float) Math.sin(v);
    }

    private static float cos(double v) {
        return (float) Math.cos(v);
    }

    static float pw(float t, float... kv) {
        if (t <= kv[0]) return kv[1];

        for (int i = 0; i + 3 < kv.length; i += 2) {
            float t0 = kv[i];
            float v0 = kv[i + 1];
            float t1 = kv[i + 2];
            float v1 = kv[i + 3];

            if (t <= t1) {
                float s = t1 > t0
                    ? (t - t0) / (t1 - t0)
                    : 1F;

                s = s * s * (3F - 2F * s);

                return v0 + (v1 - v0) * s;
            }
        }

        return kv[kv.length - 1];
    }

    private static float win(float t, float a, float b, float v) {
        return t > a && t < b ? v : 0F;
    }

    /**
     * ASOSIY ANIMATSIYA
     *
     * 0-10 tick  = IDLE HOVER
     * 10-20 tick = GATHER
     *
     * Sikl cheksiz takrorlanadi.
     */
    public static Pose compute(ViolaEntity e, float partial) {

        Pose p = new Pose();

        float age = e.tickCount + partial;

        // O'LIM ANIMATSIYASI
        if (e.deathTime > 0) {

            float t = (e.deathTime + partial) / 20F;

            float fade = 1F - pw(
                t,
                0F, 0F,
                0.4F, 1F
            );

            eyes(p, e.tickCount, partial, fade);
            fingers(p, e.tickCount, partial, fade);

            shut(p, pw(
                t,
                0F, 0F,
                0.4F, 1F
            ));

            death(p, t);

            return p;
        }

        // 20 TICKLIK CHEKSIZ SIKL
        float cycle = ((e.tickCount % CYCLE_TICKS) + partial)
            % CYCLE_TICKS;

        // IDLE HOVER
        if (cycle < IDLE_TICKS) {

            eyes(p, e.tickCount, partial, 1F);

            fingers(p, e.tickCount, partial, 1F);

            idle(p, age / 20F, 1F);

        }

        // GATHER
        else {

            float local = cycle - IDLE_TICKS;

            gather(p, local);
        }

        return p;
    }

    /**
     * MODEL PREVIEW
     */
    public static Pose idlePose(float t) {

        Pose p = new Pose();

        float ticks = t * 20F;

        float cycle = ticks % CYCLE_TICKS;

        int tick = (int) Math.floor(ticks);

        float partial = ticks - tick;

        if (cycle < IDLE_TICKS) {

            eyes(p, tick, partial, 1F);

            fingers(p, tick, partial, 1F);

            idle(p, t, 1F);

        } else {

            gather(p, cycle - IDLE_TICKS);
        }

        return p;
    }

    /**
     * IDLE HOVER
     *
     * Tana havoda sekin tebranadi.
     * Ko'zlar va barmoqlar harakatlanadi.
     */
    static void idle(Pose p, float t, float w) {

        p.p(
            "root",
            0F,
            2.5F * sin(TAU * t / 3F) * w,
            0F
        );

        p.r(
            "body",
            2F * sin(TAU * t / 4F) * w,
            3F * sin(TAU * t / 5F) * w,
            2F * sin(TAU * t / 3.5F) * w
        );
    }

    /**
     * GATHER
     *
     * Ko'zlar yumiladi.
     * Barmoqlar ichkariga yig'iladi.
     * Tana siqiladi.
     *
     * Davomiyligi: 10 tick.
     */
    static void gather(Pose p, float local) {

        float env = pw(
            local,
            0F, 0F,
            2F, 1F,
            8F, 1F,
            10F, 0F
        );

        // KO'ZLAR
        float eyeScale = 1F - 0.94F * env;

        for (String id : EYE_IDS) {

            p.s(
                "eye_" + id,
                1F,
                eyeScale,
                1F
            );
        }

        // BARMОQLAR
        for (int i = 0; i < FINGER_IDS.length; i++) {

            float bend = FINGER_AMP[i] * env;

            p.r(
                "finger_" + FINGER_IDS[i],
                0F,
                0F,
                bend
            );
        }

        // TANA SIQILISHI
        p.s(
            "body",
            1F - 0.08F * env,
            1F - 0.12F * env,
            1F - 0.08F * env
        );

        p.r(
            "body",
            -8F * env,
            0F,
            0F
        );

        // MARKAZGA TORTILISH
        p.p(
            "root",
            0F,
            -1.5F * env,
            0F
        );

        // TEBRANISH
        p.r(
            "body",
            2F * sin(local * 0.8F) * env,
            3F * sin(local * 0.6F) * env,
            0F
        );
    }

    /**
     * KATTA KO'ZLAR ANIMATSIYASI
     */
    static void eyes(
        Pose p,
        int tick,
        float partial,
        float scale
    ) {

        int seg = tick / 10;

        float local = (tick - seg * 10) + partial;

        float cur = (seg & 1) == 0 ? 1F : -1F;

        float closed = local < 2F
            ? local / 2F
            : (local < 4F ? (4F - local) / 2F : 0F);

        closed = closed * closed * (3F - 2F * closed);

        float ys = 1F - 0.94F * closed * scale;

        float side = local < 2F ? -cur : cur;

        for (int i = 0; i < EYE_IDS.length; i++) {

            p.s(
                "eye_" + EYE_IDS[i],
                1F,
                ys,
                1F
            );

            p.p(
                "pupil_" + EYE_IDS[i],
                side * SHIFT[i] * scale,
                0F,
                0F
            );
        }
    }

    /**
     * BARMOQLAR ANIMATSIYASI
     */
    static void fingers(
        Pose p,
        int tick,
        float partial,
        float scale
    ) {

        int seg = tick / 10;

        float local = (tick - seg * 10) + partial;

        float cur = (seg & 1) == 0 ? 1F : -1F;

        float s = pw(
            local,
            0F, 0F,
            4F, 1F
        );

        float bend = cur * (2F * s - 1F) * scale;

        for (int i = 0; i < FINGER_IDS.length; i++) {

            float a = FINGER_AMP[i] * bend;

            p.r(
                "finger_" + FINGER_IDS[i],
                0F,
                0F,
                a
            );
        }
    }

    /**
     * KO'ZLARNI YUMISH
     */
    static void shut(Pose p, float k) {

        float ys = 1F - 0.9F * k;

        for (String id : EYE_IDS) {

            p.s(
                "eye_" + id,
                1F,
                ys,
                1F
            );
        }
    }

    /**
     * YURISH ANIMATSIYASI
     */
    static void gait(
        Pose p,
        float limb,
        float k,
        boolean run
    ) {

        float ph = limb * (run ? 0.55F : 0.45F);

        float bob = run ? 3F : 1.5F;

        float lean = run ? 14F : 5F;

        float sway = run ? 7F : 5F;

        float twist = run ? 9F : 5F;

        float s = sin(ph);

        p.p(
            "root",
            0F,
            bob * Math.abs(cos(ph)) * k,
            0F
        );

        p.r("root", lean * k, 0F, 0F);

        p.r(
            "body",
            2F * sin(2F * ph) * k,
            twist * s * k,
            sway * s * k
        );
    }

    /**
     * HUJUM ANIMATSIYALARI
     */
    static void action(Pose p, int id, float t) {

        switch (id) {

            case ViolaEntity.ACT_ATTACK -> {

                if (t > 1F) return;

                p.r(
                    "body",
                    pw(
                        t,
                        0F, 0F,
                        0.25F, -12F,
                        0.42F, 20F,
                        1F, 0F
                    ),
                    0F,
                    0F
                );

                p.p(
                    "body",
                    0F,
                    0F,
                    pw(
                        t,
                        0F, 0F,
                        0.25F, 4F,
                        0.42F, -16F,
                        0.7F, -6F,
                        1F, 0F
                    )
                );
            }

            case ViolaEntity.ACT_STOMP -> {

                if (t > 1.4F) return;

                p.p(
                    "root",
                    0F,
                    pw(
                        t,
                        0F, 0F,
                        0.5F, 14F,
                        0.68F, -3F,
                        0.85F, 0F
                    ),
                    0F
                );

                p.r(
                    "body",
                    pw(
                        t,
                        0F, 0F,
                        0.5F, -18F,
                        0.68F, 12F,
                        1.2F, 0F
                    ),
                    0F,
                    0F
                );
            }

            case ViolaEntity.ACT_BEAM -> {

                if (t > 1.6F) return;

                p.r(
                    "body",
                    pw(
                        t,
                        0F, 0F,
                        0.4F, -10F,
                        1.3F, -10F,
                        1.6F, 0F
                    ),
                    0F,
                    win(t, 0.95F, 1.3F, 2.5F * sin(60 * t))
                );

                p.p(
                    "body",
                    0F,
                    0F,
                    pw(
                        t,
                        0F, 0F,
                        0.3F, 3F,
                        1.3F, 3F,
                        1.6F, 0F
                    )
                );
            }

            case ViolaEntity.ACT_ROAR -> {

                if (t > 2F) return;

                float env = pw(
                    t,
                    0F, 0F,
                    0.4F, 1F,
                    1.5F, 1F,
                    2F, 0F
                );

                p.r(
                    "body",
                    -12F * env,
                    0F,
                    4F * env * sin(25 * t)
                );

                p.p("root", 0F, 3F * env, 0F);
            }

            case ViolaEntity.ACT_VORTEX -> {

                if (t > 2.75F) return;

                float env = pw(
                    t,
                    0F, 0F,
                    0.3F, 1F,
                    2.4F, 1F,
                    2.75F, 0F
                );

                p.r(
                    "body",
                    env * -8F,
                    env * t * 540F,
                    env * 4F * sin(10 * t)
                );

                p.p("root", 0F, env * 4F, 0F);
            }

            default -> {
            }
        }
    }

    /**
     * DEATH ANIMATSIYASI
     */
    static void death(Pose p, float t) {

        p.r(
            "root",
            pw(t, 0F, 0F, 1.4F, -88F),
            0F,
            0F
        );

        p.p(
            "root",
            0F,
            pw(t, 0F, 0F, 1.4F, 12F),
            0F
        );

        p.r(
            "body",
            pw(t, 0F, 0F, 1.2F, 12F),
            0F,
            pw(t, 0F, 0F, 1.2F, 10F)
        );
    }

    private ViolaAnimator() {
    }
}
