package com.mite.mixin;

import com.mite.content.MiteExplosionDropContext;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootParams;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * canonical {@code BlockDoubleSlab.dropBlockAsEntityItem:63-98}：双台阶被**爆炸**破坏时掉落对应**整块**
 * （非爆炸走 {@code d_(metadata):116-120} = 单台阶物品 ×2，与现代一致）。
 *
 * <p>映射照抄 canonical 分材质分支：
 * <ul>
 *   <li>{@code akc.d}（木）⇒ {@code aqz.O} 对应材质木板；</li>
 *   <li>{@code akc.stone} 子型 0/1/3/5/6/7 ⇒ stone / sandstone / cobblestone / stone bricks / netherrack / quartz block；</li>
 *   <li>{@code akc.obsidian} ⇒ obsidian。</li>
 * </ul>
 * 爆炸信号由 {@link MiteExplosionDropContext#wasExploded()} 提供（R196 {@code BlockBreakInfo.wasExploded()}）。
 */
@Mixin(BlockBehaviour.class)
public class R196DoubleSlabExplosionDropMixin {
	@Inject(method = "getDrops", at = @At("HEAD"), cancellable = true)
	private void mite$r196DoubleSlabExplosionDrops(BlockState state, LootParams.Builder params,
			CallbackInfoReturnable<List<ItemStack>> cir) {
		if (!(state.getBlock() instanceof SlabBlock)) {
			return;
		}

		if (!state.hasProperty(SlabBlock.TYPE) || state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE) {
			return;
		}

		if (!MiteExplosionDropContext.wasExploded()) {
			return;
		}

		Item full = fullBlockFor(state.getBlock());

		if (full == null) {
			return;
		}

		cir.setReturnValue(List.of(new ItemStack(full)));
	}

	private static Item fullBlockFor(Block slab) {
		String path = BuiltInRegistries.BLOCK.getKey(slab).getPath();
		String target = switch (path) {
			case "oak_slab" -> "minecraft:oak_planks";
			case "spruce_slab" -> "minecraft:spruce_planks";
			case "birch_slab" -> "minecraft:birch_planks";
			case "jungle_slab" -> "minecraft:jungle_planks";
			// no acacia / dark_oak branch: R196 only has the four art.java woods (oak/spruce/birch/jungle) and the
			// port removes minecraft:acacia_slab / minecraft:dark_oak_slab (remove_blocks.txt) together with their
			// planks, so those two cases were dead code that referenced unregistered ids
			// (R196NoRemovedVanillaRefCheck). canonical BlockDoubleSlab.dropBlockAsEntityItem:63-98 maps akc.d
			// (wood) through aqz.O, i.e. only the four R196 wood types exist.
			case "stone_slab" -> "minecraft:stone";
			case "sandstone_slab" -> "minecraft:sandstone";
			case "cobblestone_slab" -> "minecraft:cobblestone";
			case "stone_brick_slab" -> "minecraft:stone_bricks";
			case "nether_brick_slab" -> "minecraft:netherrack";
			case "quartz_slab" -> "minecraft:quartz_block";
			default -> null;
		};

		if (target == null) {
			return null;
		}

		return BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(target));
	}
}
