package com.mite.mixin;

import com.mite.content.MiteFishingLoot;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import java.util.List;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

/**
 * R196 钓鱼战利品：把现代 {@code FishingHook.retrieve} 里的战利品表抽取换成 canonical
 * {@code ul.java:386-410} 的 {@code getFishType()} 单件判定。
 *
 * <p>现代 {@code FishingHook.java:454-455}（{@code reference/mc-26.3-src}）：
 * {@code lootTable.getRandomItems(params)} ⇒ 走 {@code minecraft:gameplay/fishing} 权重表；
 * canonical 不吃战利品表，只用钩自身随机源抽一次 {@code nextFloat()<0.8F} 再按群系/33×33×4 方块扫描决定小鱼/大鱼
 * （见 {@link MiteFishingLoot}）。
 *
 * <p>替换只影响“抽出什么”，后面的抛射速度（{@code :459-464} 与 canonical {@code ul:430-437} 同式）、
 * 每件 {@code nextInt(6)+1} 经验球（{@code :466} = canonical {@code :440}）、{@code FISHES} 统计（{@code :467-469}）
 * 与鱼竿耐久（{@code dmg=1}，canonical {@code var1=1}）均保留现代路径。
 */
@Mixin(FishingHook.class)
public class R196FishingRetrieveMixin {
	/** ul.c():418-427: all hooked entities cost 3; later onGround still overrides to 2. */
	@ModifyConstant(method = "retrieve", constant = @Constant(intValue = 5))
	private int mite$r196HookedEntityWear(int modernWear) {
		return 3;
	}

	// 26.3 的 `LootTable.getRandomItems(LootParams)` 返回**擦除后的 `ObjectArrayList<ItemStack>`**
	// （javap：`getRandomItems:(L...LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;`），
	// 写 `Ljava/util/List;` 会 0 命中（实测扫描器 NOT FOUND 命中此条）。
	@WrapOperation(
			method = "retrieve",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<ItemStack> mite$r196FishingLoot(LootTable table, LootParams params,
			Operation<ObjectArrayList<ItemStack>> original) {
		FishingHook self = (FishingHook) (Object) this;

		if (!(self.level() instanceof ServerLevel server)) {
			return original.call(table, params);
		}

		var item = MiteFishingLoot.fishType(server, self.getRandom(), self.getX(), self.getY(), self.getZ());

		ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(1);
		loot.add(new ItemStack(item));
		return loot;
	}

	/** ul:193-199 accepts all nine xv rods; preserve the native offhand and lifetime gates. */
	@WrapOperation(method = "shouldStopFishing(Lnet/minecraft/world/entity/player/Player;)Z",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z", ordinal = 0), require = 1)
	private boolean mite$r196MainHandRod(ItemStack stack, Object item, Operation<Boolean> original) {
		if (original.call(stack, item)) return true;
		if (item != Items.FISHING_ROD || stack.isEmpty()) return false;
		var key = BuiltInRegistries.ITEM.getResourceKey(stack.getItem());
		if (key.isEmpty()) return false;
		return switch (key.get().identifier().toString()) {
			case "mite:flint_fishing_rod", "mite:obsidian_fishing_rod",
					"mite:copper_fishing_rod", "mite:silver_fishing_rod", "mite:gold_fishing_rod",
					"mite:iron_fishing_rod", "mite:mithril_fishing_rod", "mite:adamantium_fishing_rod",
					"mite:ancient_metal_fishing_rod" -> true;
			default -> false;
		};
	}
}
