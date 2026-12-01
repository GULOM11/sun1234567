package com.mrsun.purplehand.client;

import com.mrsun.purplehand.entity.ViolaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ViolaRenderer extends EntityRenderer<ViolaEntity> {
    public ViolaRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 2.3F;
        this.shadowStrength = 0.9F;
    }

    @Override
    public void render(ViolaEntity entity, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose();
        float bodyYaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        stack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        ViolaModelRenderer.draw(stack, buffers, light, overlay, ViolaAnimator.compute(entity, partial), entity.isEnraged());
        stack.popPose();
        super.render(entity, yaw, partial, stack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ViolaEntity entity) { return ViolaModelRenderer.texture("skin"); }
}
