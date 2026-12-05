package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * canonical {@code nn.spentTickInFire():263-274} 的 {@code :265 e(1)}（NF-014）。
 *
 * <p>A-295/A-296 (2026-11-07): only sphere ItemEntity contact now uses
 * {@link #tickSphereItemContact(Entity)} before movement. Its host contact wrapper and ignition are suppressed.
 * The retired generic {@link #tickInFireDamage(Entity)} stays a no-op; the legacy notes below describe other entities.
 *
 * <p><b>两套火伤害，务必分开看</b>（这是本项最容易做错的地方）：
 * <ul>
 *   <li><b>{@code nb.a} = {@code "inFire"}，每 tick 一次</b>：{@code nn.java:2}
 *       {@code public static nb a = new nb("inFire").l();}；来源是
 *       {@code nn:263-274 spentTickInFire()} 的首句 {@code this.e(1)}（{@code :265}），而
 *       {@code e(int):1313-1317} 是
 *       {@code if (isHarmedByFire() && (this instanceof of || this.ac % 10 == 0)) attackEntityFrom(new Damage(nb.a, par1));}
 *       —— 生物（{@code of}）每 tick、非生物每 10 tick。<b>26.3 的 {@code BaseFireBlock.entityInside}
 *       （{@code BaseFireBlock.java:127-134}，{@code fireDamage = 1.0F}）已每 tick 施加同一发
 *       {@code inFire} 伤害，故本类不再补这一发（2026-10-27 审计退役，见
 *       {@link #tickInFireDamage(Entity)} 的说明）。</li>
 *   <li><b>{@code nb.b} = {@code "onFire"}，每 20 tick 一次</b>：{@code nn.java:3}；来源是
 *       {@code nn.c()} 里的 {@code :533-548}，具体 {@code :537-539}
 *       {@code if (this.d % 20 == 0) attackEntityFrom(new Damage(nb.b, 1.0F));}。宿主
 *       {@code Entity.java:563-565} 的 {@code remainingFireTicks % 20 == 0 ⇒ hurtServer(onFire, 1.0F)}
 *       <b>正是这一段，已忠实实现，任何人不得再抑制或合并</b>。</li>
 * </ul>
 *
 * <p>调用点：{@code nn.java:550 this.checkForContactWithFireAndLava();}（在 {@code nn.c()} 内），
 * 每实体 tick 一次；本类的注入点放在宿主 {@code Entity.baseTick} 的 {@code setRemainingFireTicks}
 * <b>之前</b>，与 canonical「先 {@code :265} 伤害、后 {@code :301} 自身灭火」同序。
 *
 * <p>已登记差异：
 * <ol>
 *   <li>{@code nn:798-803 isInFire()} 里 {@code q.isUnderworld()} / {@code q.isTheNether()} 的
 *       {@code mantleOrCore} 特例在端口无对应方块（{@code aqz.mantleOrCore} 未移植），故只实现
 *       {@code isBoundingBoxBurning(bbox.e(0.001,0.001,0.001), false)} 这一支
 *       （{@code abw:2856-2876}：AABB 覆盖格逐一比对 {@code aqz.aw}）。</li>
 *   <li>{@code isHarmedByFire()} 用端口既有映射 {@code !fireImmune()}（先例：
 *       {@code MiteAvoidFireGoal.java:28-29}、{@code MiteDamageImmunity.java:25}、
 *       {@code MiteEntities.java:33/34/36/42/43/48/70/74}）——canonical 的 {@code of:2531} 恒 true、
 *       各免疫类覆写 false，端口统一落在实体注册的 {@code .fireImmune()}。</li>
 *   <li>与 {@link MiteBlockDissolve}（凝胶方块接触 {@code inFire} 1.0F）属不同语义：那是方块主动
 *       伤害接触者，这里是「实体站在火方块里」的被动态，两者互不替代。</li>
 * </ol>
 */
public final class MiteFireBlockDamage {

	private MiteFireBlockDamage() {
	}

	/** canonical {@code nn:265 e(1)}：每 tick 1.0 点 {@code nb.a}（{@code "inFire"}）伤害。 */
	private static final float AMOUNT = 1.0F;

	/**
	 * <b>已退役（2026-10-27 火链对抗式审计，NF-014）——不要恢复。</b>
	 *
	 * <p>26.3 的 {@code BaseFireBlock.entityInside}（{@code reference/mc-26.3-src/net/minecraft/world/level/block/BaseFireBlock.java:127-134}）
	 * 已经对每个接触火方块的实体 {@code runAfter(FIRE_IGNITE, e -> e.hurt(damageSources().inFire(), this.fireDamage))}，
	 * {@code fireDamage} = {@code 1.0F}（{@code FireBlock.java:55} 的 {@code super(properties, 1.0F)}、
	 * {@code BaseFireBlock.java:29-34}），并且经 {@code LivingEntity.aiStep:3130-3132 → Entity.applyEffectsFromBlocks:989-1008}
	 * <b>每 tick</b> 执行一次。本方法原先在 {@code Entity.baseTick} 里再打同样一发
	 * {@code hurtServer(inFire, 1.0F)} ⇒ 燃烧中站在火方块里会变成 <b>2.0/tick</b>
	 * （canonical 只有 {@code nn:265 e(1)} 的 1.0/tick）。全仓无任何 mixin 抑制该 vanilla 路径，故必须退役本注入。
	 *
	 * <p>退役后对齐情况：
	 * <ul>
	 *   <li>生物（{@code of}）：vanilla 每 tick 1.0 {@code inFire} = canonical {@code nn:1314} 的
	 *       {@code this instanceof of} 分支，<b>逐值相等</b>。</li>
	 *   <li>非生物：canonical 每 10 tick 一次（{@code nn:1314} 的 {@code this.ac % 10 == 0}），vanilla 每 tick
	 *       一次 ⇒ 非生物受到的 {@code inFire} 频次为 canonical 的 10 倍（已记入回执 knownDifferences；
	 *       彻底对齐需在 {@code BaseFireBlock.entityInside} 上新增 mixin 抑制非生物那一次，属主窗注册范围）。</li>
	 *   <li>{@code isInFire()} 的环境特例（{@code nn:798-803} 的 {@code mantleOrCore} 支）仍无端口对应方块，
	 *       与退役前一致。</li>
	 * </ul>
	 */
	public static void tickInFireDamage(Entity entity) {
		// RETIRED：vanilla BaseFireBlock.entityInside 已每 tick 施加同一发 inFire 1.0F 伤害。
		// 保留签名与调用点，仅为让 R196FireBlockDamageMixin 的注入点继续合法存在（本方法不产生任何效果）。
	}

	/** Only the five ItemGelatinousSphere variants, not the thrown projectile or other slime-material items. */
	public static boolean isSphereItem(Entity entity) {
		return entity instanceof net.minecraft.world.entity.item.ItemEntity item
				&& MiteGelatinousSpheres.subtypeOf(item.getItem().getItem()) >= 0;
	}

	/**
	 * A-295/A-296: nn:533-550 decrements positive fire before nn:291-305 checks the pre-movement box.
	 * ss:783-789 delegates to the sphere's slime material (akc:106: catches fire and is harmed by fire).
	 * Other entities retain their existing host contact path. No random calls occur here.
	 */
	public static void tickSphereItemContact(Entity entity) {
		if (!isSphereItem(entity) || entity.isRemoved()
				|| !(entity.level() instanceof net.minecraft.server.level.ServerLevel level)
				|| entity.isInLava()) {
			return;
		}
		if (!isInFire(level, entity)) {
			if (entity.getRemainingFireTicks() <= 0) {
				entity.setRemainingFireTicks(-1); // nn:297-298; getFireResistance():2795-2797 == 1
			}
			return;
		}

		if (entity.tickCount % 10 == 0) {
			// Direct server entry bypasses the suppressed host Entity.hurt(inFire) wrapper.
			entity.hurtServer(level, entity.damageSources().inFire(), AMOUNT); // nn:1313-1316
		}
		// nn:263-274 does not recheck removal after e(1); sphere items never douse fire themselves.
		if (!MiteWetTicks.isWet(entity)) {
			int fireTicks = entity.getRemainingFireTicks() + 1; // ++d even when already positive
			entity.setRemainingFireTicks(fireTicks);
			if (fireTicks == 0) {
				entity.igniteForSeconds(8.0F); // existing seconds entry supplies canonical 8*20+10
			}
		}
	}

	/**
	 * canonical {@code nn:798-803 isInFire()} 的主支：
	 * {@code q.isBoundingBoxBurning(bbox.e(0.001,0.001,0.001), false)} → {@code abw:2856-2876}。
	 */
	public static boolean isInFire(Level level, Entity entity) {
		AABB box = entity.getBoundingBox().deflate(0.001D);
		int minX = Mth.floor(box.minX);
		int maxX = Mth.floor(box.maxX);
		int minY = Mth.floor(box.minY);
		int maxY = Mth.floor(box.maxY);
		int minZ = Mth.floor(box.minZ);
		int maxZ = Mth.floor(box.maxZ);

		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.FIRE)) {
						return true; // abw:2868 的 block_id == aqz.aw
					}
				}
			}
		}

		return false;
	}

	/** canonical {@code nn:1332-1338} + {@code of:2531}：端口映射为 {@code !fireImmune()}。 */
	private static boolean isHarmedByFire(Entity entity) {
		return !entity.fireImmune();
	}
}
