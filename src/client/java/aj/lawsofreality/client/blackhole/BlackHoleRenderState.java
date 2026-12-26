package aj.lawsofreality.client.blackhole;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class BlackHoleRenderState extends EntityRenderState {
	/** Age of the black hole, including the part of the tick that has passed. */
	public float age;
	public final List<FlyingBlock> blocks = new ArrayList<>();

	/** Position relative to the center, rotation in degrees and size of one swallowed block. */
	public record FlyingBlock(MovingBlockRenderState block, float x, float y, float z, float rotation, float scale) {
	}
}
