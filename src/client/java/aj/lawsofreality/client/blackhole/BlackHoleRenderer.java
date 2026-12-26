package aj.lawsofreality.client.blackhole;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.blackhole.BlackHoleEntity;
import aj.lawsofreality.blackhole.BlackHoleTimeline;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.multiplayer.ClientLevel;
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
 * <p>To replace the animation, for example with a Blender render, only {@code textures/entity/black_hole.png} has to
 * change. The constants below describe its layout, and the README has the full instructions.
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
	private static final float SHOCKWAVE_SIZE = 70.0F;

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

		float blast = (state.age - BlackHoleTimeline.EXPLOSION_TIME) / BlackHoleTimeline.BLAST_TICKS;

		if (blast > 0.0F && blast < 1.0F) {
			float grown = 1.0F - (1.0F - blast) * (1.0F - blast);
			submitPicture(poseStack, collector, camera, SHOCKWAVE, SHOCKWAVE_SIZE * grown, 0.0F, 0.0F, 1.0F, 1.0F, (int) (255 * (1.0F - blast)));
		}
	}

	private static void submitPicture(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, RenderType type,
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
