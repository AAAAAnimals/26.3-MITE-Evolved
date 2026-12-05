package com.mite.content;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 goal {@code po}（O-243 第 3 条）：**10 次递增半径采样**的游荡目标。
 *
 * <pre>
 * po:18-45   a()  = world.v()（白天，abw:1681-1684） &amp;&amp; this.a.af()（着火的生物） &amp;&amp; world.l(x, footY, z)
 *                   &amp;&amp; !(this.a instanceof tr &amp;&amp; !((tr)this.a).avoidsSunlight()) &amp;&amp; f() != null
 * po:47-50   b()  = !this.a.k().g()（导航未结束）
 * po:52-55   c()  = this.a.k().a(b, c, d, e)（按坐标 + 速度移动）
 * po:57-105  f()  = 10 次采样：
 *               for (attempt = 0; attempt &lt; 10; attempt++) {
 *                  dx = random.nextInt(3 + attempt*2) - (1 + attempt);
 *                  dy = random.nextInt(7) - 3;
 *                  dz = random.nextInt(3 + attempt*2) - (1 + attempt);
 *                  … 见下方逐行注释 …
 *               }
 *               return null;
 * </pre>
 *
 * <p><b>RNG（最敏感）</b>：每次 attempt **固定 3 次** {@code nextInt}，顺序 dx → dy → dz；半径随 attempt **线性递增**
 * （attempt=0 ⇒ [-1,1]，attempt=9 ⇒ [-10,10]）；dy 恒 [-3,3]；最多 30 次，**提前 return 会截断后续调用**。
 * 随机源 = 生物自身 RNG（{@code this.a.aD()} ⇒ {@code mob.getRandom()}）。
 *
 * <p><b>消费方（canonical）</b>：{@code EntityShadow:6}（优先位 3）、{@code tr:15}（骷髅，优先位 3）、
 * {@code tw:82}（转村民的亡灵，优先位 2）。
 *
 * <p><b>逐边界对照（canonical → 端口，全部闭合）</b>：
 * <ol>
 *   <li>{@code world.v()}（{@code abw:1681-1684}）= {@code adjusted = (timeOfDay+6000)%24000; adjusted > 5000 && adjusted < 19000}
 *       ⇒ {@link MiteMoon#isDaytime(Level)}（{@code MiteMoon:167-172} 逐字同式，sunrise 5000 / sunset 19000，
 *       {@code abw:1647-1652/1667-1669}）；**不**用现代 {@code level.isDay()}（按 sky darken/固定时间，边界不同）。</li>
 *   <li>{@code this.a.af()}（{@code nn:2155-2157}：{@code canCatchFire() && (fireTicks > 0 || f(0))}）
 *       ⇒ {@code !mob.fireImmune() && mob.isOnFire()}：{@code !fireImmune()} 即 {@code canCatchFire()}（canonical 由
 *       {@code getModelItem().canCatchFire()} 提供，{@code nn:1323-1330}），{@code isOnFire()} =
 *       {@code remainingFireTicks > 0} = {@code this.d > 0}（{@code nn:618-627}；数据位 {@code f(0)} 在现代由同一 tick 派生）。</li>
 *   <li>{@code world.l(x, y, z)}（{@code abw:1350-1352} → {@code adr.d(x&15, y, z&15):1313-1315} =
 *       {@code y >= heightMap[z<<4|x]}，即「该 y 见天」）⇒ 现代 {@code level.canSeeSky(pos)}（同一 heightmap 判定）。
 *       唯一边界差：canonical 在 {@code chunk.is_empty} 时返回 false，现代空区块 heightmap = minY ⇒ 返回 true；
 *       空区块无落脚方块，{@code canUse} 的首道 {@code canSeeSky(feet)} 与采样都落不到那里，故不影响可达行为。</li>
 *   <li>{@code a.getFootBlockPosY()}（{@code of:2309-2311} = {@code floor(getFootPosY() + 1e-4)}，{@code of:2305-2307}
 *       {@code getFootPosY() = this.v}）⇒ {@code Mth.floor(mob.getY() + 1.0E-4F)}（现代 {@code Entity.getY()} 即脚部 Y）。</li>
 *   <li>{@code isAlwaysSolidStandardFormCube} ⇒ {@code state.isSolidRender()}；{@code isNeverSolid} ⇒
 *       {@code state.getCollisionShape(level,pos).isEmpty()}；{@code isAirOrPassableBlock} 复用
 *       {@link MiteAiWorld#isAirOrPassableBlock}；{@code getBlock() == null}（{@code adr.e:1321-1328} 对无方块实体返回 null）
 *       ⇒ {@code state.isAir()}。</li>
 *   <li>{@code a.isHarmedByLava()/isHarmedByFire()} 按实体材质（MITE model item）；端口用 {@code !mob.fireImmune()}。
 *       本 goal 的全部消费方（{@code EntityShadow} / {@code tr} / {@code tw}）两者同为 true；免疫族因 {@code af()} 首道门
 *       根本进不来，故该处不产生可达差异。</li>
 *   <li>{@code this.a instanceof tr && !avoidsSunlight()}：端口用 {@code MiteEntityIdentity.isR196Tr} + 同构条件
 *       （{@code tr:388-401}：戴头盔 或 有活目标且主手非弓 ⇒ avoidsSunlight），在**首次采样前**求值（{@code po:32-36}）。</li>
 * </ol>
 */
public class MiteRandomWanderGoal extends Goal {
	/** canonical {@code po:11-16}：{@code a} = 生物、{@code e} = 速度。 */
	private final Mob mob;

	/** canonical {@code po:13} {@code this.e = par2}。 */
	private final double speedModifier;

	/** canonical {@code po:8-10} {@code this.b/c/d}：采样得到的落点。 */
	private double targetX;
	private double targetY;
	private double targetZ;

	public MiteRandomWanderGoal(Mob mob, double speedModifier) {
		this.mob = mob;
		this.speedModifier = speedModifier;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));   // canonical po:15 `this.a(1)`
	}

	/** canonical {@code po:18-45}。 */
	@Override
	public boolean canUse() {
		Level level = this.mob.level();

		if (!MiteMoon.isDaytime(level)) {             // world.v()：白天（abw:1681-1684，纯时间）
			return false;
		}

		if (this.mob.fireImmune() || !this.mob.isOnFire()) {   // a.af() = canCatchFire() && (fireTicks>0 || f(0))
			return false;
		}

		BlockPos feet = this.mob.blockPosition();

		if (!level.canSeeSky(feet)) {               // world.l(x, footY, z) = adr.d(x&15,y,z&15) 的「见天」判定
			return false;
		}

		// po:32-34 and tr.avoidsSunlight:388-401, evaluated before the first sample draw.
		if (MiteEntityIdentity.isR196Tr(this.mob)) {
			boolean helmet = !this.mob.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty();
			var target = this.mob.getTarget();
			boolean livingTarget = target != null && target.isAlive();
			if (helmet || (livingTarget && !(this.mob.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem))) {
				return false;
			}
		}
		BlockPos sample = this.sample();

		if (sample == null) {
			return false;
		}

		this.targetX = sample.getX();
		this.targetY = sample.getY();
		this.targetZ = sample.getZ();
		return true;
	}

	/** canonical {@code po:47-50}。 */
	@Override
	public boolean canContinueToUse() {
		return !this.mob.getNavigation().isDone();
	}

	/** canonical {@code po:52-55}：{@code this.a.k().a(this.b, this.c, this.d, this.e)}。 */
	@Override
	public void start() {
		this.mob.getNavigation().moveTo(this.targetX, this.targetY, this.targetZ, this.speedModifier);
	}

	/** canonical {@code po:57-105}。 */
	private BlockPos sample() {
		RandomSource random = this.mob.getRandom();          // canonical `this.a.aD()`
		int originX = Mth.floor(this.mob.getX());            // getBlockPosX()
		int originY = Mth.floor(this.mob.getY() + 1.0E-4F); // of.getFootBlockPosY:2310
		int originZ = Mth.floor(this.mob.getZ());            // getBlockPosZ()
		Level level = this.mob.level();
		boolean harmedByLava = !this.mob.fireImmune();       // a.isHarmedByLava()（登记 4）
		boolean harmedByFire = !this.mob.fireImmune();       // a.isHarmedByFire()（登记 4）

		for (int attempt = 0; attempt < 10; attempt++) {
			int dx = random.nextInt(3 + attempt * 2) - (1 + attempt);   // po:64
			int dy = random.nextInt(7) - 3;                             // po:65
			int dz = random.nextInt(3 + attempt * 2) - (1 + attempt);   // po:66

			int x = originX + dx;
			int y = originY + dy;
			int z = originZ + dz;
			BlockPos pos = new BlockPos(x, y, z);
			BlockState state = level.getBlockState(pos);

			if (!state.isAir()) {
				if (state.isSolidRender()) {                  // po:72 isAlwaysSolidStandardFormCube
					continue;
				}

				// po:76-78：水 + 上方可通行 ⇒ 选它
				if (state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)
						&& MiteAiWorld.isAirOrPassableBlock(level, x, y + 1, z, true)) {
					return pos;
				}

				// po:80-82：岩浆/火（且该生物会被其伤害）⇒ 跳过
				if ((state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) && harmedByLava)
						|| (state.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock && harmedByFire)) {
					continue;
				}
			}

			// po:85：空/可穿过，且 y+1 **不露天**（world.l = canSeeSky；燃烧中的亡灵要找遮蔽点）
			if ((state.isAir() || state.getCollisionShape(level, pos).isEmpty()
					|| MiteAiWorld.isAirOrPassableBlock(level, x, y, z, false))
					&& !level.canSeeSky(pos.above())) {
				BlockState below = level.getBlockState(pos.below());

				// po:87
				if ((!below.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) || !harmedByLava)
						&& (!(below.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) || !harmedByFire)) {
					// po:88-90：矮生物（height <= 1.0）⇒ 直接选
					if (this.mob.getBbHeight() <= 1.0F) {
						return pos;
					}

					// po:92-99：高生物要求在 y+1 也可站立
					BlockState above = level.getBlockState(pos.above());

					if (above.isAir() || (!above.isSolidRender()
							&& (above.getCollisionShape(level, pos.above()).isEmpty()
									|| MiteAiWorld.isAirOrPassableBlock(level, x, y + 1, z, false)))) {
						return pos;
					}
				}
			}
		}

		return null;                                                  // po:104
	}
}
