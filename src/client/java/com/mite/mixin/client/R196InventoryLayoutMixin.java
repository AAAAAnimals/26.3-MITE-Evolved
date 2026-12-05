package com.mite.mixin.client;

import net.minecraft.world.inventory.InventoryMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * O-242 · RS-011：把现代 {@code InventoryMenu} 的合成槽位搬回 R196 的 1.6.4 坐标。
 *
 * <p><b>canonical 证据（逐行）</b>：{@code vv.java:11-25}（R196 玩家物品栏容器 {@code vv extends MITEContainerCrafting}）：
 * <pre>
 *   this.a(new wd(this.player, this.craft_matrix, this.craft_result, 0, 144, 36));   // 产出槽 (144,36)
 *   for y in 0..1: for x in 0..1:
 *       this.a(new we(this.craft_matrix, x + y*2, 88 + x*18, 26 + y*18));            // 2x2 合成格 (88,26)/(106,26)/(88,44)/(106,44)
 * </pre>
 *
 * <p><b>26.3 现状</b>：{@code InventoryMenu.<init>} 调 {@code addResultSlot(owner, 154, 28)} 与
 * {@code addCraftingGridSlots(98, 18)}（javap：owner = {@code InventoryMenu}，即调用点静态接收者类型）⇒ 合成区整体
 * 平移 (+10,-8)、产出槽 (-10,+8)。R196 的副手槽本就不存在（端口由 4 个既有 mixin 屏蔽 slot 45/40，见
 * {@code R196NoOffhandCheck}），故本 mixin 只搬 5 个槽；护甲 (8,8+18i)/背包 (8,84+18y)/快捷栏 (8,142) R196 与现代一致，不动。
 *
 * <p><b>坐标只影响客户端**渲染与命中框**</b>（服务端不发送槽位坐标，槽索引不变）⇒ 搬动不影响容器同步/快速移动逻辑；
 * 世界内不掉落任何东西。{@code Minecraft.levelExtractor}/{@code Slot.x,y} 为 {@code public final}，故必须在此处（构造
 * 期）改参，不能事后改字段。
 */
@Mixin(InventoryMenu.class)
public abstract class R196InventoryLayoutMixin {
	/** canonical {@code vv.java:13} 产出槽 x={@code 144}（现代 154）。 */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/InventoryMenu;addResultSlot(Lnet/minecraft/world/entity/player/Player;II)Lnet/minecraft/world/inventory/Slot;"),
			index = 1)
	private int mite$r196ResultSlotX(int x) {
		return 144;
	}

	/** canonical {@code vv.java:13} 产出槽 y={@code 36}（现代 28）。 */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/InventoryMenu;addResultSlot(Lnet/minecraft/world/entity/player/Player;II)Lnet/minecraft/world/inventory/Slot;"),
			index = 2)
	private int mite$r196ResultSlotY(int y) {
		return 36;
	}

	/** canonical {@code vv.java:18} 2x2 合成格 left={@code 88}（现代 98）。 */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/InventoryMenu;addCraftingGridSlots(II)V"), index = 0)
	private int mite$r196CraftGridX(int x) {
		return 88;
	}

	/** canonical {@code vv.java:18} 2x2 合成格 top={@code 26}（现代 18）。 */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/InventoryMenu;addCraftingGridSlots(II)V"), index = 1)
	private int mite$r196CraftGridY(int y) {
		return 26;
	}
}
