package cn.leolezury.eternalstarlight.common.client.renderer.entity;

import cn.leolezury.eternalstarlight.common.EternalStarlight;
import cn.leolezury.eternalstarlight.common.client.model.entity.ConicerasModel;
import cn.leolezury.eternalstarlight.common.entity.living.animal.Coniceras;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ConicerasRenderer<T extends Coniceras> extends MobRenderer<T, ConicerasModel<T>> {
	private static final ResourceLocation ENTITY_TEXTURE = EternalStarlight.id("textures/entity/coniceras.png");

	public ConicerasRenderer(EntityRendererProvider.Context context) {
		super(context, new ConicerasModel<>(context.bakeLayer(ConicerasModel.LAYER_LOCATION)), 0.4f);
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		return ENTITY_TEXTURE;
	}
}
