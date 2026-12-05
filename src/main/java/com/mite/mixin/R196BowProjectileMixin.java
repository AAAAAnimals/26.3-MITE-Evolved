package com.mite.mixin;

import com.mite.content.MiteBows;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 弓的**搭箭取弹**：把现代 {@code Player.getProjectile} 换成
 * {@code ud.getReadiedArrow():169-198} 的语义（{@code wp:36-46} 的松手取箭、{@code wp:105-113} 的右键门）。
 *
 * <p><b>缺口（本 mixin 修的）</b>：{@link MiteBows#releaseProjectileStack(Player)} 早已写出权威实现，
 * 但**没有任何生产调用点**——{@code MiteBows:234-236} 自己登记了 IR-003「需替换松手路径上的
 * {@code Player.getProjectile}」。缺它时现代逻辑三处偏离 R196：
 * <ol>
 *   <li>取箭范围：现代 {@code Player.getProjectile:1873-1878} 扫 **整个背包容器**（{@code 0..35}，含主区
 *       9..35），R196 {@code ud:169-177 getHotbarSlotContainArrow} 只扫**快捷栏 0..8** ⇒ 箭只在主区时
 *       现代仍能射，R196 不能；</li>
 *   <li>创造模式兜底：现代 {@code Player:1880} 返回 {@code new ItemStack(Items.ARROW)}，而端口已把
 *       {@code minecraft:arrow} 物理注销（{@code resources/mite/remove_items.txt}）⇒ 该实例没有注册表 id，
 *       进箭实体后 {@code ItemStack.CODEC} 编码失败（箭实体存档写坏）；</li>
 *   <li>副手/手持箭：现代 {@code getHeldProjectile:1866} 先看手持，R196 无此支。</li>
 * </ol>
 *
 * <p><b>口径（逐行对齐 canonical）</b>：
 * <ul>
 *   <li>{@code wp:39-46}：{@code arrow = player.bn.getReadiedArrow()}；{@code null} 且**非**创造模式 ⇒ 返回
 *       {false}（不射出、不耗耐久）；{@code null} 且创造模式 ⇒ {@code player.nocked_arrow}，而
 *       {@code wp:111-113} 把它置为 {@code yc.arrowFlint}（{@code ItemArrow.material_types[0]}）；</li>
 *   <li>{@code ud:171}：命中条件 {@code b() instanceof ItemArrow && b > 0}，
 *       {@link MiteBows#selectedArrowStack(Player)} 同条件同顺序，{@link MiteBows#releaseProjectileStack(Player)}
 *       在此基础上补创造兜底；</li>
 *   <li>{@code wp:105-108 onItemRightClick}：非创造且无箭 ⇒ 不能拉弓；现代 {@code BowItem.use:97-100} 以
 *       {@code getProjectile(...).isEmpty()} 表达同一条门 ⇒ 本注入让 {@code use} 与 {@code releaseUsing}
 *       （{@code BowItem:28/97}，两处调用点）自动同源，不需要分别改。</li>
 * </ul>
 *
 * <p><b>只对弓生效</b>：{@code instanceof BowItem} 覆盖 R196 全部三把弓（{@code yc:280-281} 的
 * {@code bowMithril}/{@code bowAncientMetal} 与现代 {@code minecraft:bow} 承载的基础弓，
 * 见 {@code MiteBows:20-23}）。弩（{@code CrossbowItem}）不属于 R196 线，保持现代行为不变。
 *
 * <p><b>消耗/耐久不在本类</b>：箭的 1 发消耗与弓 1 点耐久由宿主
 * {@code ProjectileWeaponItem.shoot:71} / {@code useAmmo:124-144} 完成，与 {@code wp:75-80}
 * （{@code tryDamageHeldItem(nb.j,1)} + {@code consumeArrow()}）同量。
 */
@Mixin(Player.class)
public class R196BowProjectileMixin {
	/**
	 * {@code Player.getProjectile} 的 R196 替身（弓专用）。
	 *
	 * @param heldWeapon 手持武器（{@code BowItem.releaseUsing:28} / {@code use:97} 传入）
	 * @param cir        返回值出口：命中弓时直接给出 R196 的搭箭结果
	 */
	@Inject(method = "getProjectile", at = @At("HEAD"), cancellable = true)
	private void mite$r196BowProjectile(ItemStack heldWeapon, CallbackInfoReturnable<ItemStack> cir) {
		if (heldWeapon == null || heldWeapon.isEmpty() || !(heldWeapon.getItem() instanceof BowItem)) {
			return;
		}

		cir.setReturnValue(MiteBows.releaseProjectileStack((Player) (Object) this));
	}
}
