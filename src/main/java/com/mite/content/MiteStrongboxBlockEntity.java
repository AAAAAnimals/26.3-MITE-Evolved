package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** R196 TileEntityStrongbox: records the placing player; only the owner may open. */
public final class MiteStrongboxBlockEntity extends ChestBlockEntity {
	private String ownerName; // canonical TileEntityStrongbox.owner_name（玩家名，不是 UUID）

	public MiteStrongboxBlockEntity(BlockPos pos, BlockState state) {
		// BlockStrongbox:23-25 constructs the strongbox tile, not a vanilla chest tile.
		// ChestBlockEntity:65-70 validates this type against the block during construction.
		super(MiteBlocks.MITE_CHEST, pos, state);
	}

	/** BlockStrongbox:14-20 onBlockPlacedMITE: the placing player becomes the owner. */
	public void setOwner(Player player) {
		this.ownerName = player.getScoreboardName(); // canonical `this.owner_name = player.bu`
		setChanged();
		if (this.level != null && !this.level.isClientSide()) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 2);
		}
	}

	/** canonical TileEntityStrongbox.isOwner:31-33 = `player.bu.equals(owner_name)`（无 null 短路 ⇒ 无主箱谁都不能开）。 */
	public boolean isOwner(Player player) {
		return player.getScoreboardName().equals(this.ownerName);
	}

	/** asi:289-290: every hopper extraction is forbidden, independently of the owner. */
	@Override
	public boolean canTakeItem(net.minecraft.world.Container into, int slot, net.minecraft.world.item.ItemStack stack) {
		return false;
	}

	@Override protected net.minecraft.network.chat.Component getDefaultName() {
		String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this.getBlockState().getBlock()).getPath();
		String material = path.endsWith("_chest") ? path.substring(0, path.length() - "_chest".length()) : path;
		return net.minecraft.network.chat.Component.translatable("container.strongbox." + material);
	}

	@Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
		net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
		if (this.ownerName != null) tag.putString("owner_name", this.ownerName);
		return tag;
	}

	@Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}

	/** ank.a:204-239: every slot chooses one position, then splits 10..30 and draws Gaussian motion. */
	@Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (this.level == null || this.level.isClientSide() || !(state.getBlock() instanceof MiteStrongboxBlock box)) return;
		var random = box.contentDropRandom;
		for (int slot = 0; slot < this.getContainerSize(); ++slot) {
			var stack = this.getItem(slot);
			if (stack.isEmpty()) continue;
			float x = random.nextFloat() * 0.8F + 0.1F;
			float y = random.nextFloat() * 0.8F + 0.1F;
			float z = random.nextFloat() * 0.8F + 0.1F;
			while (!stack.isEmpty()) {
				int count = Math.min(random.nextInt(21) + 10, stack.getCount());
				var item = new net.minecraft.world.entity.item.ItemEntity(this.level,
						pos.getX() + x, pos.getY() + y, pos.getZ() + z, stack.split(count));
				float spread = 0.05F;
				item.setDeltaMovement((float) random.nextGaussian() * spread,
						(float) random.nextGaussian() * spread + 0.2F, (float) random.nextGaussian() * spread);
				this.level.addFreshEntity(item);
			}
		}
		// No super call: BlockEntity would run the modern Containers drop path a second time.
	}

	@Override protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (this.ownerName != null) output.putString("owner_name", this.ownerName); // canonical NBT key "owner_name"
	}

	@Override protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.ownerName = input.getString("owner_name").orElse(null);
	}
}
