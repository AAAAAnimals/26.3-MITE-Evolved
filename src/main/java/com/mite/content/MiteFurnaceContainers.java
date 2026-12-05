package com.mite.content;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** 现代客户端菜单用SimpleContainer；同步炉体身份以复用服务端原版槽位规则。 */
public final class MiteFurnaceContainers {
	private MiteFurnaceContainers() { }
	private static final Map<Container, Block> CLIENT_BLOCKS = new WeakHashMap<>();
	public static Block block(Container container) {
		return container instanceof BlockEntity entity ? entity.getBlockState().getBlock() : CLIENT_BLOCKS.get(container);
	}
	public static void bind(Container container, Block block) {
		CLIENT_BLOCKS.put(container, block);
	}

	public static net.minecraft.world.inventory.DataSlot identitySlot(Container container) {
		return new net.minecraft.world.inventory.DataSlot() {
			@Override public int get() {
				Block block = block(container);
				return block == null ? 0 : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getId(block) + 1;
			}
			@Override public void set(int value) {
				bind(container, value == 0 ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK.byId(value - 1));
			}
		};
	}

	public static net.minecraft.world.inventory.DataSlot heatSlot(Container container) {
		return new net.minecraft.world.inventory.DataSlot() {
			private int heat;
			@Override public int get() { return container instanceof MiteFurnaceState state ? state.mite$getHeatLevel() : this.heat; }
			@Override public void set(int value) { this.heat = (byte) value; }
		};
	}
}
