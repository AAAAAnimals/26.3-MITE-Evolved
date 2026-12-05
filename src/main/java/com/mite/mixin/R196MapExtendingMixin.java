package com.mite.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.MapExtendingRecipe;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 地图扩图的两道额外匹配门（canonical `aad.java:16-39` + `aaf.java:367-377`）：
 *
 * <ol>
 *   <li><b>中心地图数量必须恰好 1</b>（SF-0055）：`aad` 先做形状匹配，再要求中心 `count == 1`；
 *       现代 `MapExtendingRecipe.matches` 只查 `MAP_ID`/`scale`，`filled_map` 上限 16 ⇒ 两张同 ID 地图也会被接受。</li>
 *   <li><b>地图 ID 可用性门</b>（SF-0056）：R196 的 map id 分配器上界 31999，`peek` 下一张为 32000 时扩图结果被压掉；
 *       现代 allocator 是无上限 int。</li>
 * </ol>
 *
 * <p>端口无 R196 分配器 ⇒ 以「已填地图的 MAP_ID ≥ 31999 即拒绝」等价建模：R196 侧当最后发出的是 31999 时
 * 下一张为 32000，正是本条件；尚未用满时两者都放行，行为一致。
 */
@Mixin(MapExtendingRecipe.class)
public class R196MapExtendingMixin {
	@Inject(method = "matches", at = @At("HEAD"), cancellable = true)
	private void mite$r196ExtendGates(CraftingInput input, Level level, CallbackInfoReturnable<Boolean> cir) {
		ItemStack map = ItemStack.EMPTY;

		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);

			if (stack.has(DataComponents.MAP_ID)) {
				map = stack;
				break;
			}
		}

		if (map.isEmpty()) {
			return; // 交给现代逻辑（会返回 false）
		}

		if (map.getCount() != 1) {
			cir.setReturnValue(false);
			return;
		}

		net.minecraft.world.level.saveddata.maps.MapId mapId = map.get(DataComponents.MAP_ID);

		if (mapId != null && mapId.id() >= 31999) {
			cir.setReturnValue(false);
		}
	}
}