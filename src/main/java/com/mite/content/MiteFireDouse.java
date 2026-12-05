package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * canonical {@code abw.java:2899-2921 extinguishAllFireBlocksInBoundingBox}（NF-012）。
 *
 * <p><b>调用点</b>：canonical 只有一个 —— {@code nn.java:266}，位于
 * {@code nn.spentTickInFire():263-274} 内：
 * <pre>
 * if (!this.M) {
 *    this.e(1);                                    // :265 先受 1 点火焰伤
 *    if (this.onServer() &amp;&amp; this.canDouseFire()   // :266 以下为本方法复刻的门
 *        &amp;&amp; (!(this instanceof ss) || this.M)
 *        &amp;&amp; this.q.extinguishAllFireBlocksInBoundingBox(this.E) &amp;&amp; !this.M) {
 *       this.causeQuenchEffect();                  // :267
 *    }
 * }
 * </pre>
 * 该段由 {@code nn.checkForContactWithFireAndLava():291-306} 在 {@code isInFire()} 为真时每 tick 调用一次。
 *
 * <p><b>三层循环</b>（{@code abw:2901-2918}）：取 AABB 的 {@code getBlockCoordForMin/Max*}（= 向下取整），
 * x→y→z 三层遍历；命中 {@code block_id == aqz.aw.cF}（火方块）即 {@code douseFire(x, y, z, null)}，
 * 任一命中返回 true。{@code douseFire} 的语义在 {@code abw:5954-5964}：仅服务端 → {@code smoke_and_steam} 粒子
 * → {@code setBlockToAir} → 可选 {@code causeQuenchEffect}；端口对应物是
 * {@link MiteAncientMetalBucket#douseFire(net.minecraft.world.level.Level, BlockPos, net.minecraft.world.entity.player.Player)}
 * （已逐行移植同一段），故这里不再复制第二套熄灭语义。
 *
 * <p><b>门到 26.3 的映射</b>：
 * <ul>
 *   <li>{@code onServer()} ⇒ {@code level instanceof ServerLevel}。</li>
 *   <li>{@code !this.M}（外层 {@code nn:264}）⇒ 外层在 {@code baseTick} 的燃烧分支里，调用方已排除死亡实体；
 *       本方法额外要求 {@code !entity.isRemoved()}。</li>
 *   <li>{@code !(this instanceof ss) || this.M}：{@code ss} = 物品实体，而外层已要求 {@code !M}，
 *       故该式恒等价于「不是物品实体」⇒ {@code !(entity instanceof ItemEntity)}。</li>
 *   <li>{@code canDouseFire() = nn:1319-1320}（{@code hasModelItem() ? getModelItem().canDouseFire() : false}）：
 *       {@code getModelItem()} 基类返回 null（{@code nn:2791}），只有玩家/生物等覆写为手持物；
 *       {@code ye.canDouseFire():1092-1094} = 物品材质带 {@code canDouseFire} 标志，端口的等价谓词就是
 *       {@link MiteItemDissolve#canContentsDouseFire(net.minecraft.world.item.ItemStack)}（同一材质表口径）。</li>
 *   <li>{@code isInFire()} 门由本方法自身提供：只有包围盒里真的存在火方块才会命中并返回 true，
 *       火焰来源无关（岩浆/燃烧弹造成的着火不会灭火，与 canonical 一致）。</li>
 * </ul>
 *
 * <p><b>已登记差异</b>：① 调用点挂在 {@code Entity.baseTick} 的「燃烧中」分支（{@code remainingFireTicks > 0}），
 * 而 canonical 挂在 {@code isInFire()} 上 —— 前者是后者的超集，但超集部分（非火方块导致的着火）在本方法里
 * 一律扫不到火方块而 no-op，行为等价；② 抗火实体（{@code fireImmune}，{@code Entity.java:560-561} 直接 clearFire）
 * 不进入燃烧分支 ⇒ 不会灭火，而 canonical 只按 {@code !M} 判，抗火但手持可灭火物的生物本应也能灭火 ——
 * 该边界已登记，需要时改挂 {@code BaseFireBlock.entityInside} 侧。
 */
public final class MiteFireDouse {

	private MiteFireDouse() {
	}

	/** canonical {@code nn:266} 在本端口的一次等价求值：先过门，再逐格扫描并熄灭。 */
	public static void tickDouse(Entity entity) {
		if (!(entity.level() instanceof ServerLevel serverLevel)) {
			return; // canonical nn:266 的 onServer()
		}

		if (entity.isRemoved() || entity instanceof ItemEntity) {
			return; // 外层 !M + (!(this instanceof ss) || this.M)
		}

		if (!canDouseFire(entity)) {
			return; // canonical nn:1319-1320
		}

		if (extinguishAllFireBlocksInBoundingBox(serverLevel, entity)) {
			// canonical nn:267：extinguish 返回真且实体仍活着时播熄灭特效
			// （abw:5961 的 dousing_entity 为 null，故这里只有 nn:267 这一处 quench）。
			MiteEntityFX.steamWithHiss(serverLevel, entity);
		}
	}

	/** canonical {@code abw:2899-2921}：AABB 覆盖的每一格，命中火方块即熄灭，任一命中返回 true。 */
	public static boolean extinguishAllFireBlocksInBoundingBox(ServerLevel level, Entity entity) {
		AABB box = entity.getBoundingBox();
		int minX = Mth.floor(box.minX);
		int maxX = Mth.floor(box.maxX);
		int minY = Mth.floor(box.minY);
		int maxY = Mth.floor(box.maxY);
		int minZ = Mth.floor(box.minZ);
		int maxZ = Mth.floor(box.maxZ);
		boolean result = false;

		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					BlockPos pos = new BlockPos(x, y, z);

					if (level.getBlockState(pos).is(Blocks.FIRE)) {
						// canonical abw:5954-5964 douseFire(x, y, z, null)：smoke_and_steam → setBlockToAir。
						MiteAncientMetalBucket.douseFire(level, pos, null);
						result = true;
					}
				}
			}
		}

		return result;
	}

	/**
	 * canonical {@code nn:1319-1320 canDouseFire()}：{@code hasModelItem() ? getModelItem().canDouseFire() : false}。
	 *
	 * <p>A-251：{@code EntityGelatinousCube:460-463 canDouseFire()} 恒 {@code true}，而 {@code ts}（普通史莱姆）
	 * 与所有自定义凝胶都继承它 ⇒ 整个凝胶族（岩浆怪 {@code tl} 不继承，另算）无条件通过此门，与主手物品无关。
	 * 这正是 canonical 与「只看手持物」的唯一分歧点。
	 */
	private static boolean canDouseFire(Entity entity) {
		if (entity instanceof net.minecraft.world.entity.monster.cubemob.Slime
				&& !(entity instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube)) {
			return true; // EntityGelatinousCube:460-463
		}

		if (entity instanceof LivingEntity living) {
			return MiteItemDissolve.canContentsDouseFire(living.getMainHandItem());
		}

		return false; // nn:2791 getModelItem() 默认 null
	}

	/** canonical {@code nn:2795-2797 getFireResistance()}：恒为 1（全 canon 无覆写）。 */
	private static final int FIRE_RESISTANCE = 1;

	/**
	 * canonical {@code nn:301-306} 的后半段（NF-015）：
	 *
	 * <pre>
	 * if (this.G() &amp;&amp; this.d &gt; 0) {   // :301
	 *    this.d = -this.getFireResistance();  // :302
	 *    this.causeQuenchEffect();            // :303
	 * }
	 * </pre>
	 *
	 * <p>门对应关系：{@code !q.I} → 非得是服务端（{@code level instanceof ServerLevel}）；
	 * {@code this.d > 0} → {@code getRemainingFireTicks() > 0}；{@code this.G()} → 材质水判定
	 * （{@code MiteWetTicks.isWet}，<b>不是</b>宿主 {@code isInWater()} 的流体态口径）。
	 *
	 * <p>已知差异：canonical 置 {@code -1}（{@code getFireResistance()} 恒 1），宿主默认置
	 * {@code -getFireImmuneTicks()}（{@code Entity.java:3781} 默认 0）；本方法按 canonical 置 -1，
	 * 即灭火后再点燃会多 1 tick 免疫，与 R3 登记一致。
	 *
	 * <p>只发特效/音效，不改血量（{@code causeQuenchEffect} = {@code nn:1231-1233}
	 * {@code entityFX(steam_with_hiss)}），不与 {@code e(int)} 的伤害重复。
	 */
	public static void quenchIfWet(Entity entity) {
		if (!(entity.level() instanceof ServerLevel serverLevel)) {
			return; // canonical nn:302 所在分支的 !q.I 门
		}

		if (entity.getRemainingFireTicks() <= 0) {
			return; // canonical nn:301 的 this.d > 0
		}

		if (!MiteWetTicks.isWet(entity)) {
			return; // canonical nn:301 的 this.G()
		}

		entity.setRemainingFireTicks(-FIRE_RESISTANCE);
		MiteEntityFX.steamWithHiss(serverLevel, entity);
	}
}
