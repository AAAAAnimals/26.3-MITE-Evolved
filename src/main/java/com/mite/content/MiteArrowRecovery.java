package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

/**
 * R196 箭回收——箭命中玩家射击的生物后，按概率把箭**收进该生物的容器**（{@code contained_items}），
 * 生物死亡时随其它容器物一并掉出。
 *
 * <p><b>canonical</b>：
 * <ul>
 *   <li>{@code of.attackEntityFrom:731-733}：{@code if (damage.isArrowFromPlayer()) this.tryAddArrowToContainedItems((uh)damage.getImmediateEntity());}；</li>
 *   <li>{@code of.tryAddArrowToContainedItems:1331-1341}：
 *       {@code if (entity_arrow.a == 1) { ItemArrow item_arrow = entity_arrow.item_arrow; uf player = entity_arrow.c.getAsPlayer();
 *       if (this.ab.nextInt(5) < aaw.a(aau.arrow_recovery.z, player.getHeldItemStack())) { this.addContainedItem(item_arrow); }
 *       else { item_arrow.addToEntityContainedItemsWithChance(this.ab, this); } }}；
 *       {@code entity_arrow.a == 1} 的置位见 {@code uh:53-55}（发射者为玩家 {@code uf}）；</li>
 *   <li>{@code ItemArrow.addToEntityContainedItemsWithChance:54-61}：
 *       {@code if (rand.nextFloat() < this.getChanceOfRecovery()) { entity.addContainedItem(this); return true; } else { return false; }}；</li>
 *   <li>{@code of.addContainedItem:2385-2391} → 存物品**类型**（count 1）；{@code of.dropContainedItems:2440-2446} 每个 {@code this.b(id, 1)}；</li>
 *   <li>死亡掉落门 {@code of:886-891}：{@code if (!g_() && doMobLoot) { ...; this.dropContainedItems(); }}（**不受**重摔门限制）；</li>
 *   <li>{@code of:758} 消失门 {@code contained_items.isEmpty()}（端口 {@link com.mite.mixin.R196DespawnMixin} 已读同一容器）。</li>
 * </ul>
 *
 * <p><b>端口映射</b>：R196 单一通用 {@code contained_items}（物品 id 列表）在端口由
 * {@link MiteAttachments#ENDERMAN_ITEMS}（{@code ItemStack} 列表）承载；箭回收与末影人拾取共用此容器，
 * 与 canonical 的「一个 {@code contained_items}」一致。调用方在现代 {@code hurtServer:1218-1233}
 * 的无敌帧判定之后、两处伤害虚调用之前检查传入伤害至少为 1，再尝试收纳（{@code of:712-735}）。
 *
 * <p><b>登记（近似/未完成）</b>：
 * <ul>
 *   <li>R196 用**受击者自身**的随机源 {@code this.ab}（每实体 {@code Random}）；端口用 {@code self.getRandom()}，语义一致，
 *       但 26.3 随机源与 R196 每实体 {@code Random} 的实现不同（既有全局差异，非本条引入）；</li>
 *   <li>R196 {@code of:727} 的半心门按两处调用接入；宿主在此之前的玩家/PvP/冷却判定仍是现代适配；</li>
 *   <li>软泥（{@code EntityGelatinousCube.tryAddArrowToContainedItems:433-443}）的酸性豁免：
 *       {@code isAcidic() && item_arrow.isHarmedByAcid()} ⇒ 只播 {@code steam_with_hiss} 并返回，不抽随机；</li>
 *   <li>{@code tg.tryAddArrowToContainedItems:472} 仅排除 R196 末影人的注册身份，不排除同底类的其他怪物；</li>
 *   <li>体内物存档读取顺序与燃烧实体向掉落物传火分别待核对。</li>
 * </ul>
 */
public final class MiteArrowRecovery {
	private MiteArrowRecovery() {
	}

	/**
	 * R196 {@code of.tryAddArrowToContainedItems:1331-1341}，含子类覆写链
	 * （{@code EntityGelatinousCube:433-443} 酸性豁免、{@code tg:472} 末端人空覆写）。
	 */
	public static void tryAddArrow(LivingEntity self, AbstractArrow arrow, Player shooter) {
		// ── 子类覆写先于 of:1331 执行，且两者都不抽随机 ──

		// tg.java:472-473（末端人，0.6×2.9/40HP/攻击 10）：空覆写 ⇒ 箭永不进入容器。
		if (self.getType() == net.minecraft.world.entity.EntityTypes.ENDERMAN) {
			return;
		}

		// Only the ten R196 ItemArrow types participate in this recovery chain.
		ItemStack arrowStack = arrow.getPickupItemStackOrigin();
		if (!MiteArrows.isMiteArrow(arrowStack)) {
			return;
		}

		// EntityGelatinousCube.java:433-443：酸性软泥先把手上的箭按酸蚀蒸掉，不再回收。
		if (self instanceof MiteGelatinousCube cube && cube.isAcidic()
				&& MiteItemDissolve.isHarmedBy(arrowStack, true)) {   // :435 item_arrow.isHarmedByAcid()
			if (self.level() instanceof ServerLevel serverLevel) {
				MiteEntityFX.steamWithHiss(serverLevel, arrow);     // :437 entity_arrow.entityFX(steam_with_hiss)
			}

			return;
		}

		// of:1332: pickup eligibility precedes every recovery random draw.
		if (arrow.pickup != AbstractArrow.Pickup.ALLOWED) {
			return;
		}

		// of:1335 evaluates the target's RNG before reading the shooter's held enchantment.
		if (self.getRandom().nextInt(5) < MiteEnchantments.itemLevel(shooter.getMainHandItem(), "mite:arrow_recovery")) {
			addContainedItem(self, arrowStack);
			return;
		}

		// of:1338 item_arrow.addToEntityContainedItemsWithChance(this.ab, this) → ItemArrow:55 nextFloat() < getChanceOfRecovery()。
		if (self.getRandom().nextFloat() < MiteArrows.recoveryChance(arrowStack)) {
			addContainedItem(self, arrowStack);
		}
	}

	/** R196 {@code of.addContainedItem:2385-2391}：存物品类型、count 1。 */
	public static void addContainedItem(LivingEntity self, ItemStack stack) {
		List<ItemStack> previous = self.getAttached(MiteAttachments.ENDERMAN_ITEMS);
		// Codec.listOf() may restore an immutable list. Never mutate the attached value in place.
		List<ItemStack> contained = previous == null ? new ArrayList<>() : new ArrayList<>(previous);
		contained.add(new ItemStack(stack.getItem(), 1));
		self.setAttached(MiteAttachments.ENDERMAN_ITEMS, contained);
	}

	/** R196 {@code of.dropContainedItems:2440-2446}：逐个 {@code this.b(id, 1)}。 */
	public static void dropContainedItems(LivingEntity self, ServerLevel level) {
		List<ItemStack> contained = self.getAttached(MiteAttachments.ENDERMAN_ITEMS);

		if (contained == null || contained.isEmpty()) {
			return;
		}

		for (ItemStack stack : contained) {
			self.spawnAtLocation(level, new ItemStack(stack.getItem(), 1), self.getBbHeight() * 0.5F);
		}

		self.setAttached(MiteAttachments.ENDERMAN_ITEMS, new ArrayList<>());
	}
}
