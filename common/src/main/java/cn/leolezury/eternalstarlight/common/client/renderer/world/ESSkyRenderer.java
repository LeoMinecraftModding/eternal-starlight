package cn.leolezury.eternalstarlight.common.client.renderer.world;

import cn.leolezury.eternalstarlight.common.EternalStarlight;
import cn.leolezury.eternalstarlight.common.client.weather.ClientWeatherState;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ESSkyRenderer {
	private static final ResourceLocation DEAD_STAR_LOCATION = EternalStarlight.id("textures/environment/dead_star.png");
	private static final float FROZEN_DAY_TIME = 12500f;
	// DimensionType#timeOfDay of FROZEN_DAY_TIME
	private static final float FROZEN_TIME_OF_DAY = (float) (Mth.frac(FROZEN_DAY_TIME / 24000.0 - 0.25) * 2.0 + 0.5 - Math.cos(Mth.frac(FROZEN_DAY_TIME / 24000.0 - 0.25) * Math.PI) / 2.0) / 3.0F;
	private static final float STAR_SPHERE_RADIUS = 100.0F;
	private static final float DEAD_STAR_HALF_SIZE = 60.0F;
	// The opaque circle in dead_star.png is 48px wide in an 80px texture, i.e. 0.6 of the quad
	private static final float DEAD_STAR_DISK_RADIUS = DEAD_STAR_HALF_SIZE * 0.6F;
	private static final float STAR_HOLE_RADIUS = DEAD_STAR_DISK_RADIUS + 2.0F;
	private static final float STAR_FALLOFF_END_RADIUS = DEAD_STAR_HALF_SIZE;
	private static final float STAR_HOLE_ANGLE = (float) Mth.atan2(STAR_HOLE_RADIUS, STAR_SPHERE_RADIUS);
	private static final float STAR_FALLOFF_END_ANGLE = (float) Mth.atan2(STAR_FALLOFF_END_RADIUS, STAR_SPHERE_RADIUS);
	private static VertexBuffer starBuffer;

	public static boolean renderSky(ClientLevel level, Matrix4f modelViewMatrix, Matrix4f projectionMatrix, float partialTicks, Camera camera, Runnable setupFog) {
		Minecraft minecraft = Minecraft.getInstance();
		LevelRenderer levelRenderer = minecraft.levelRenderer;
		setupFog.run();

		if (starBuffer == null) {
			createStars();
		}

		FogType fogType = camera.getFluidInCamera();
		if (fogType != FogType.POWDER_SNOW && fogType != FogType.LAVA && !levelRenderer.doesMobEffectBlockSky(camera)) {
			PoseStack poseStack = new PoseStack();
			poseStack.mulPose(modelViewMatrix);

			Vec3 skyColor = level.getSkyColor(minecraft.gameRenderer.getMainCamera().getPosition(), partialTicks);
			float skyRed = (float) skyColor.x;
			float skyGreen = (float) skyColor.y;
			float skyBlue = (float) skyColor.z;
			FogRenderer.levelFogColor();
			Tesselator tesselator = Tesselator.getInstance();
			RenderSystem.depthMask(false);
			RenderSystem.setShaderColor(skyRed, skyGreen, skyBlue, 1.0F);
			ShaderInstance skyShader = RenderSystem.getShader();
			levelRenderer.skyBuffer.bind();
			levelRenderer.skyBuffer.drawWithShader(poseStack.last().pose(), projectionMatrix, skyShader);
			VertexBuffer.unbind();
			RenderSystem.enableBlend();
			float[] sunriseColor = level.effects().getSunriseColor(FROZEN_TIME_OF_DAY, partialTicks);
			if (sunriseColor != null) {
				RenderSystem.setShader(GameRenderer::getPositionColorShader);
				RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
				poseStack.pushPose();
				poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F));
				float sunriseYaw = Mth.sin(level.getSunAngle(partialTicks)) < 0.0F ? 180.0F : 0.0F;
				poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sunriseYaw));
				poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90.0F));
				Matrix4f sunriseMatrix = poseStack.last().pose();
				BufferBuilder sunriseFan = tesselator.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
				sunriseFan.addVertex(sunriseMatrix, 0.0F, 100.0F, 0.0F).setColor(sunriseColor[0], sunriseColor[1], sunriseColor[2], sunriseColor[3]);

				for (int step = 0; step <= 16; ++step) {
					float angle = (float) step * 6.2831855F / 16.0F;
					float sinAngle = Mth.sin(angle);
					float cosAngle = Mth.cos(angle);
					sunriseFan.addVertex(sunriseMatrix, sinAngle * 120.0F, cosAngle * 120.0F, -cosAngle * 40.0F * sunriseColor[3]).setColor(sunriseColor[0], sunriseColor[1], sunriseColor[2], 0.0F);
				}

				BufferUploader.drawWithShader(sunriseFan.buildOrThrow());
				poseStack.popPose();
			}

			RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
			poseStack.pushPose();

			float rainLevel = level.getRainLevel(partialTicks);
			if (ClientWeatherState.weather != null) {
				rainLevel = ClientWeatherState.weather.modifyRainLevel(rainLevel);
			} else {
				ClientWeatherState.levelTarget = rainLevel;
				rainLevel = ClientWeatherState.getRainLevel(partialTicks);
			}

			float rainBrightness = 1.0F - rainLevel;
			RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, rainBrightness);
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90.0F));
			poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(FROZEN_TIME_OF_DAY * 360.0F));
			Matrix4f deadStarMatrix = poseStack.last().pose();
			float deadStarHalfSize = DEAD_STAR_HALF_SIZE;
			RenderSystem.setShader(GameRenderer::getPositionTexShader);
			RenderSystem.setShaderTexture(0, DEAD_STAR_LOCATION);
			BufferBuilder deadStarQuad = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
			deadStarQuad.addVertex(deadStarMatrix, -deadStarHalfSize, 100.0F, -deadStarHalfSize).setUv(0.0F, 0.0F);
			deadStarQuad.addVertex(deadStarMatrix, deadStarHalfSize, 100.0F, -deadStarHalfSize).setUv(1.0F, 0.0F);
			deadStarQuad.addVertex(deadStarMatrix, deadStarHalfSize, 100.0F, deadStarHalfSize).setUv(1.0F, 1.0F);
			deadStarQuad.addVertex(deadStarMatrix, -deadStarHalfSize, 100.0F, deadStarHalfSize).setUv(0.0F, 1.0F);
			BufferUploader.drawWithShader(deadStarQuad.buildOrThrow());

			// Vanilla scales stars by getStarBrightness(partialTicks) * rainBrightness, this sky keeps them at full brightness
			float starBrightness = 1.0F;
			RenderSystem.setShaderColor(starBrightness, starBrightness, starBrightness, starBrightness);
			FogRenderer.setupNoFog();
			starBuffer.bind();
			starBuffer.drawWithShader(poseStack.last().pose(), projectionMatrix, GameRenderer.getPositionShader());
			VertexBuffer.unbind();
			setupFog.run();

			RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
			RenderSystem.disableBlend();
			RenderSystem.defaultBlendFunc();
			poseStack.popPose();
			RenderSystem.setShaderColor(0.0F, 0.0F, 0.0F, 1.0F);

			// The vanilla bottom sky disc (LevelRenderer#darkBuffer) is deliberately not drawn,
			// it would paint a black lower hemisphere whenever the camera eye is below y=63, cutting the star sphere in half.
			RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
			RenderSystem.depthMask(true);
		}

		return true;
	}

	private static void createStars() {
		if (starBuffer != null) {
			starBuffer.close();
		}

		starBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
		starBuffer.bind();
		starBuffer.upload(drawStars(Tesselator.getInstance()));
		VertexBuffer.unbind();
	}

	private static MeshData drawStars(Tesselator tesselator) {
		RandomSource randomSource = RandomSource.create(10842L);
		RandomSource densityRandom = RandomSource.create(336103L);
		BufferBuilder bufferBuilder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);

		for (int star = 0; star < 3000; ++star) {
			float starX = randomSource.nextFloat() * 2.0F - 1.0F;
			float starY = randomSource.nextFloat() * 2.0F - 1.0F;
			float starZ = randomSource.nextFloat() * 2.0F - 1.0F;
			float starSize = 0.15F + randomSource.nextFloat() * 0.1F;
			float lengthSq = Mth.lengthSquared(starX, starY, starZ);
			if (!(lengthSq <= 0.010000001F) && !(lengthSq >= 1.0F)) {
				Vector3f starCenter = (new Vector3f(starX, starY, starZ)).normalize(STAR_SPHERE_RADIUS);
				float rollAngle = (float) (randomSource.nextDouble() * 3.1415927410125732 * 2.0);
				Quaternionf rotation = (new Quaternionf()).rotateTo(new Vector3f(0.0F, 0.0F, -1.0F), starCenter).rotateZ(rollAngle);
				// Drop stars that would be drawn over the dead star's opaque disk (centered at local +Y),
				// fading the density back to normal around it so the sky still looks natural.
				float dot = starY / Mth.sqrt(lengthSq);
				float polarAngle = (float) Math.acos(Mth.clamp(dot, -1.0F, 1.0F));
				float keepChance = (float) Mth.smoothstep(Mth.clampedMap(polarAngle, STAR_HOLE_ANGLE, STAR_FALLOFF_END_ANGLE, 0.0F, 1.0F));
				if (densityRandom.nextFloat() < keepChance) {
					bufferBuilder.addVertex(starCenter.add((new Vector3f(starSize, -starSize, 0.0F)).rotate(rotation)));
					bufferBuilder.addVertex(starCenter.add((new Vector3f(starSize, starSize, 0.0F)).rotate(rotation)));
					bufferBuilder.addVertex(starCenter.add((new Vector3f(-starSize, starSize, 0.0F)).rotate(rotation)));
					bufferBuilder.addVertex(starCenter.add((new Vector3f(-starSize, -starSize, 0.0F)).rotate(rotation)));
				}
			}
		}

		return bufferBuilder.buildOrThrow();
	}
}
