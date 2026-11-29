package cn.leolezury.eternalstarlight.common.client.renderer.entity;

import cn.leolezury.eternalstarlight.common.EternalStarlight;
import cn.leolezury.eternalstarlight.common.client.model.entity.ConicerasModel;
import cn.leolezury.eternalstarlight.common.entity.living.animal.Coniceras;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ConicerasRenderer<T extends Coniceras> extends MobRenderer<T, ConicerasModel<T>> {
	private static final ResourceLocation ENTITY_TEXTURE = EternalStarlight.id("textures/entity/coniceras.png");

	public ConicerasRenderer(EntityRendererProvider.Context context) {
		super(context, new ConicerasModel<>(context.bakeLayer(ConicerasModel.LAYER_LOCATION)), 0.4f);
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		return ENTITY_TEXTURE;
	}

	@Override
	protected void setupRotations(T coniceras, PoseStack poseStack, float bob, float bodyYaw, float partialTick, float scale) {
		// Charging has to use the synced entity yaw.
		// The client-side body rotation only follows yRot while the mob is moving, and Coniceras stands still during the windup.
		float yaw = coniceras.isCharging() ? Mth.rotLerp(partialTick, coniceras.yRotO, coniceras.getYRot()) : bodyYaw;
		poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
		poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, coniceras.xBodyRotO, coniceras.xBodyRot)));
		// [Vanilla copy] LivingEntityRenderer#setupRotations, death roll only
		if (coniceras.deathTime > 0) {
			float deathRoll = Mth.sqrt(((float) coniceras.deathTime + partialTick - 1.0F) / 20.0F * 1.6F);
			poseStack.mulPose(Axis.ZP.rotationDegrees(Math.min(deathRoll, 1.0F) * this.getFlipDegrees(coniceras)));
		}
	}
}
