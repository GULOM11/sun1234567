package com.mrsun.purplehand.client;

import com.mrsun.purplehand.ViolaMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Silliq OBJ modelni suyak (bone) ierarxiyasi bo'yicha harakatlantirib chizadi. */
public final class ViolaModelRenderer {
    public static final ResourceLocation MESH = new ResourceLocation(ViolaMod.MODID, "models/entity/mrsun1234567.obj");
    public record Bone(String name, String parent, float px, float py, float pz) {}
    /** Ota suyaklar bolalaridan oldin keladi. Pivotlar bloklarda, model old tomoni = -Z. */
    public static final Bone[] RIG = {
            new Bone("root", null, 0.0000F, 0.0000F, 0.0000F),
            new Bone("body", "root", 0.0000F, 0.2000F, 0.0000F),
            new Bone("finger_e2", "body", 0.3596F, 2.7840F, 0.0000F),
            new Bone("finger_e3", "body", -0.7424F, 2.7840F, 0.0000F),
            new Bone("finger_e5", "body", -1.3224F, 2.4940F, 0.0000F),
            new Bone("finger_e4", "body", -1.2934F, 1.6240F, 0.0000F),
            new Bone("finger_e1", "body", 0.6496F, 1.6240F, 0.0000F),
            new Bone("eye_e0", "body", -0.3236F, 2.1757F, -0.4100F),
            new Bone("pupil_e0", "eye_e0", -0.3459F, 2.1966F, -0.7167F),
            new Bone("eye_e1", "finger_e1", 1.5338F, 1.4043F, -0.4076F),
            new Bone("pupil_e1", "eye_e1", 1.5395F, 1.3950F, -0.6429F),
            new Bone("eye_e2", "finger_e2", 0.6278F, 3.9914F, -0.4100F),
            new Bone("pupil_e2", "eye_e2", 0.6160F, 4.0162F, -0.6662F),
            new Bone("eye_e3", "finger_e3", -1.1539F, 3.8738F, -0.4089F),
            new Bone("pupil_e3", "eye_e3", -1.1660F, 3.8904F, -0.6528F),
            new Bone("eye_e4", "finger_e4", -1.8283F, 1.7735F, -0.3962F),
            new Bone("pupil_e4", "eye_e4", -1.8490F, 1.7710F, -0.5999F),
            new Bone("eye_e5", "finger_e5", -1.9281F, 2.6421F, -0.4100F),
            new Bone("pupil_e5", "eye_e5", -1.9468F, 2.6510F, -0.6416F),
            new Bone("disc", "root", 0.0000F, 2.2000F, 0.8500F)
    };
    private static ObjMesh mesh;
    private static boolean failed;
    private static final Map<String, ResourceLocation> TEX = new HashMap<>();

    public static ResourceLocation texture(String mat) {
        return TEX.computeIfAbsent(mat, m -> new ResourceLocation(ViolaMod.MODID, "textures/entity/mrsun1234567/" + m + ".png"));
    }

    private static ObjMesh mesh() {
        if (mesh == null && !failed) {
            try { mesh = ObjMesh.load(Minecraft.getInstance().getResourceManager(), MESH); }
            catch (Exception ex) { failed = true; LogUtils.getLogger().error("Eye Hand OBJ model yuklanmadi", ex); }
        }
        return mesh;
    }

    public static void draw(PoseStack stack, MultiBufferSource buffers, int light, int overlay, ViolaAnimator.Pose pose, boolean enraged) {
        ObjMesh m = mesh();
        if (m == null) return;
        Map<String, PoseStack.Pose> poses = new HashMap<>();
        for (Bone b : RIG) {
            PoseStack.Pose parent = b.parent() == null ? stack.last() : poses.get(b.parent());
            PoseStack ps = new PoseStack();
            ps.last().pose().set(parent.pose());
            ps.last().normal().set(parent.normal());
            float[] off = pose.pos.get(b.name());
            float[] rot = pose.rot.get(b.name());
            ps.translate(b.px() + (off != null ? off[0] : 0F), b.py() + (off != null ? off[1] : 0F), b.pz() + (off != null ? off[2] : 0F));
            if (rot != null) {
                ps.mulPose(Axis.ZP.rotationDegrees(rot[2]));
                ps.mulPose(Axis.YN.rotationDegrees(rot[1]));
                ps.mulPose(Axis.XN.rotationDegrees(rot[0]));
            }
            float[] scl = pose.scl.get(b.name());
            if (scl != null) ps.scale(scl[0], scl[1], scl[2]);
            ps.translate(-b.px(), -b.py(), -b.pz());
            poses.put(b.name(), ps.last());
        }
        for (Map.Entry<String, Map<String, float[]>> mat : m.data.entrySet()) {
            boolean eye = false;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(texture(mat.getKey())));
            int l = eye ? 0xF000F0 : light; // qizil ko'zlar qorong'ida yonadi
            float g = enraged && !eye ? 0.82F : 1.0F;
            for (Map.Entry<String, float[]> part : mat.getValue().entrySet()) {
                PoseStack.Pose p = poses.getOrDefault(part.getKey(), stack.last());
                Matrix4f mx = p.pose(); Matrix3f nm = p.normal();
                float[] d = part.getValue();
                for (int i = 0; i + 23 < d.length; i += 24) {
                    put(vc, mx, nm, d, i, l, overlay, g); put(vc, mx, nm, d, i + 8, l, overlay, g);
                    put(vc, mx, nm, d, i + 16, l, overlay, g); put(vc, mx, nm, d, i + 16, l, overlay, g); // uchburchak = degenerat to'rtburchak
                }
            }
        }
    }

    private static void put(VertexConsumer vc, Matrix4f mx, Matrix3f nm, float[] d, int o, int light, int overlay, float g) {
        vc.vertex(mx, d[o], d[o + 1], d[o + 2]).color(1.0F, g, g, 1.0F).uv(d[o + 3], d[o + 4])
                .overlayCoords(overlay).uv2(light).normal(nm, d[o + 5], d[o + 6], d[o + 7]).endVertex();
    }

    private ViolaModelRenderer() {}
}
