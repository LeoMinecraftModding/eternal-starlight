package cn.leolezury.eternalstarlight.common.client.renderer.entity;

import cn.leolezury.eternalstarlight.common.EternalStarlight;
import cn.leolezury.eternalstarlight.common.client.model.entity.SpiralArrowModel;
import cn.leolezury.eternalstarlight.common.entity.projectile.SpiralArrow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class SpiralArrowRenderer extends EntityRenderer<SpiralArrow> {
	private static final ResourceLocation TEXTURE_LOCATION = EternalStarlight.id("textures/entity/spiral_arrow.png");
	private final SpiralArrowModel<SpiralArrow> model;

	public SpiralArrowRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new SpiralArrowModel<>(context.bakeLayer(SpiralArrowModel.LAYER_LOCATION));
	}

	@Override
	public void render(SpiralArrow entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
		if (!entity.isAttached()) {
			poseStack.pushPose();
			float yRot = -Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
			float xRot = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot()) + 180;
			float bob = entity.tickCount + partialTicks;

			poseStack.scale(-1.0F, -1.0F, 1.0F);
			poseStack.translate(0.0F, -1.5F, 0.0F);

			this.model.prepareMobModel(entity, 0, 0, partialTicks);
			this.model.setupAnim(entity, 0, 0, bob, yRot, xRot);
			RenderType renderType = this.model.renderType(getTextureLocation(entity));
			VertexConsumer vertexConsumer = buffer.getBuffer(renderType);
			this.model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY);

			poseStack.popPose();
		}
		super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
	}

	@Override
	public ResourceLocation getTextureLocation(SpiralArrow entity) {
		return TEXTURE_LOCATION;
	}
}
