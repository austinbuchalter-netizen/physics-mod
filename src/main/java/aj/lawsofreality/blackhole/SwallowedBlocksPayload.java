package aj.lawsofreality.blackhole;

import java.util.List;

import aj.lawsofreality.LawsOfReality;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Tells clients about a few of the blocks a black hole just swallowed, so they can show them flying in. */
public record SwallowedBlocksPayload(int entityId, List<BlockPos> positions, List<BlockState> states) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SwallowedBlocksPayload> TYPE = new CustomPacketPayload.Type<>(LawsOfReality.id("swallowed_blocks"));
	private static final int LIMIT = 64;
	public static final StreamCodec<RegistryFriendlyByteBuf, SwallowedBlocksPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SwallowedBlocksPayload::entityId,
			BlockPos.STREAM_CODEC.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list(LIMIT)), SwallowedBlocksPayload::positions,
			Block.BLOCK_STATE_REGISTRY_STREAM_CODEC.apply(ByteBufCodecs.list(LIMIT)), SwallowedBlocksPayload::states,
			SwallowedBlocksPayload::new);

	@Override
	public CustomPacketPayload.Type<SwallowedBlocksPayload> type() {
		return TYPE;
	}
}
