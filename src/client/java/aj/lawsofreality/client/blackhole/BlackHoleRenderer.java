package aj.lawsofreality.client.blackhole;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.blackhole.BlackHoleEntity;
import aj.lawsofreality.blackhole.BlackHoleTimeline;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the black hole as a picture that always faces the camera and plays an animation from a sprite sheet.
 *
 * <p>The sheets are rendered in Blender by {@code tools/blender/effects.py}. The constants below describe their layout,
 * and the README explains how to change them.
 */
public class BlackHoleRenderer extends EntityRenderer<BlackHoleEntity, BlackHoleRenderState> {
	/** Frames run left to right, then top to bottom, and loop without a seam. */
	private static final int SHEET_COLUMNS = 8;
	private static final int SHEET_ROWS = 4;
	private static final float FRAMES_PER_TICK = 0.8F;
	/** How much of the width of a frame the black sphere covers. */
	private static final float SPHERE_SHARE = 0.277F;

	private static final RenderType BLACK_HOLE = RenderTypes.entityTranslucentEmissive(LawsOfReality.id("textures/entity/black_hole.png"));
	private static final Identifier SHOCKWAVE_TEXTURE = LawsOfReality.id("textures/entity/shockwave.png");
	private static final RenderType SHOCKWAVE = RenderTypes.entityTranslucentEmissive(SHOCKWAVE_TEXTURE);
	private static final float SHOCKWAVE_SIZE = 160.0F;
	private static final int SHOCKWAVE_TICKS = 30;

	/** The explosion is a second sheet that plays once. */
	private static final int EXPLOSION_COLUMNS = 8;
	private static final int EXPLOSION_ROWS = 6;
	private static final RenderType EXPLOSION = RenderTypes.entityTranslucentEmissive(LawsOfReality.id("textures/entity/explosion.png"));
	/** Half the width of the picture. The fire fills about 80% of it, so it reaches a little past the crater. */
	private static final float EXPLOSION_SIZE = 90.0F;
	/** The ground hides the lower half, so the fire is drawn a little higher. */
	private static final float EXPLOSION_LIFT = 20.0F;

	public BlackHoleRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public BlackHoleRenderState createRenderState() {
		return new BlackHoleRenderState();
	}

	/** The picture and the flying blocks reach far beyond the entity itself. */
	@Override
	protected boolean affectedByCulling(BlackHoleEntity entity) {
		return false;
	}

	@Override
	public void extractRenderState(BlackHoleEntity entity, BlackHoleRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.age = entity.age() + partialTick;
		state.blocks.clear();

		for (BlackHoleEntity.Debris debris : entity.debris()) {
			float progress = (state.age - debris.startAge()) / BlackHoleEntity.Debris.LIFETIME;

			if (progress < 1.0F) {
				state.blocks.add(flyingBlock(entity, debris, progress));
			}
		}
	}

	/** Blocks spiral inward: slowly at first, then faster, circling and shrinking as they get close. */
	private static BlackHoleRenderState.FlyingBlock flyingBlock(BlackHoleEntity entity, BlackHoleEntity.Debris debris, float progress) {
		Vec3 start = Vec3.atCenterOf(debris.from()).subtract(entity.position());
		double closeness = progress * progress;
		double remaining = 1.0 - closeness;
		double angle = 2.5 * closeness * (1.0 + closeness);
		double x = (start.x * Math.cos(angle) - start.z * Math.sin(angle)) * remaining;
		double z = (start.x * Math.sin(angle) + start.z * Math.cos(angle)) * remaining;
		double y = start.y * remaining * remaining;

		MovingBlockRenderState block = new MovingBlockRenderState();
		ClientLevel level = (ClientLevel) entity.level();
		block.randomSeedPos = debris.from();
		block.blockPos = BlockPos.containing(entity.getX() + x, entity.getY() + y, entity.getZ() + z);
		block.blockState = debris.state();
		block.biome = level.getBiome(block.blockPos);
		block.cardinalLighting = level.cardinalLighting();
		block.lightEngine = level.getLightEngine();
		return new BlackHoleRenderState.FlyingBlock(block, (float) x, (float) y, (float) z, progress * 540.0F, (float) (1.0 - 0.85 * closeness));
	}

	@Override
	public void submit(BlackHoleRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);

		for (BlackHoleRenderState.FlyingBlock flying : state.blocks) {
			poseStack.pushPose();
			poseStack.translate(flying.x(), flying.y(), flying.z());
			poseStack.rotateDegrees(Axis.YP, flying.rotation());
			poseStack.rotateDegrees(Axis.XP, flying.rotation() * 0.7F);
			poseStack.scale(flying.scale(), flying.scale(), flying.scale());
			poseStack.translate(-0.5, -0.5, -0.5);
			collector.submitMovingBlock(poseStack, flying.block(), state.outlineColor);
			poseStack.popPose();
		}

		float sphere = (float) BlackHoleTimeline.size(state.age);

		if (sphere > 0.0F) {
			int frame = (int) (state.age * FRAMES_PER_TICK) % (SHEET_COLUMNS * SHEET_ROWS);
			float u = (float) (frame % SHEET_COLUMNS) / SHEET_COLUMNS;
			float v = (float) (frame / SHEET_COLUMNS) / SHEET_ROWS;
			submitPicture(poseStack, collector, camera, BLACK_HOLE, sphere / SPHERE_SHARE, u, v, 1.0F / SHEET_COLUMNS, 1.0F / SHEET_ROWS, 255);
		}

		float sinceExplosion = state.age - BlackHoleTimeline.EXPLOSION_TIME;

		if (sinceExplosion > 0.0F) {
			submitExplosion(poseStack, collector, camera, sinceExplosion);
		}
	}

	private static void submitExplosion(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, float age) {
		float wave = age / SHOCKWAVE_TICKS;

		if (wave < 1.0F) {
			float grown = 1.0F - (1.0F - wave) * (1.0F - wave);
			submitPicture(poseStack, collector, camera, SHOCKWAVE, SHOCKWAVE_SIZE * grown, 0.0F, 0.0F, 1.0F, 1.0F, (int) (255 * (1.0F - wave)));
		}

		int frames = EXPLOSION_COLUMNS * EXPLOSION_ROWS;
		float position = age / BlackHoleTimeline.BLAST_TICKS * frames;
		int frame = (int) position;
		poseStack.pushPose();
		poseStack.translate(0.0F, EXPLOSION_LIFT, 0.0F);

		// The next frame fades in over the current one, which makes about 10 frames per second look smooth.
		if (frame < frames) {
			submitExplosionFrame(poseStack, collector, camera, frame, 255);
		}

		if (frame + 1 < frames) {
			submitExplosionFrame(poseStack, collector.order(1), camera, frame + 1, (int) (255 * (position - frame)));
		}

		poseStack.popPose();
	}

	private static void submitExplosionFrame(PoseStack poseStack, OrderedSubmitNodeCollector collector, CameraRenderState camera, int frame, int alpha) {
		submitPicture(poseStack, collector, camera, EXPLOSION, EXPLOSION_SIZE, (float) (frame % EXPLOSION_COLUMNS) / EXPLOSION_COLUMNS,
				(float) (frame / EXPLOSION_COLUMNS) / EXPLOSION_ROWS, 1.0F / EXPLOSION_COLUMNS, 1.0F / EXPLOSION_ROWS, alpha);
	}

	private static void submitPicture(PoseStack poseStack, OrderedSubmitNodeCollector collector, CameraRenderState camera, RenderType type,
			float halfSize, float u, float v, float width, float height, int alpha) {
		poseStack.pushPose();
		poseStack.rotate(camera.orientation);
		collector.submitCustomGeometry(poseStack, type, (pose, vertices) -> {
			vertex(vertices, pose, -halfSize, -halfSize, u, v + height, alpha);
			vertex(vertices, pose, halfSize, -halfSize, u + width, v + height, alpha);
			vertex(vertices, pose, halfSize, halfSize, u + width, v, alpha);
			vertex(vertices, pose, -halfSize, halfSize, u, v, alpha);
		});
		poseStack.popPose();
	}

	private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float u, float v, int alpha) {
		vertices.addVertex(pose, x, y, 0.0F)
				.setColor(255, 255, 255, alpha)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightCoordsUtil.FULL_BRIGHT)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}
}
