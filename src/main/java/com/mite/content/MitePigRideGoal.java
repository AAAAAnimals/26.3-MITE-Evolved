package com.mite.content;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 猪的骑乘 goal（canonical {@code pl}，唯一使用点 {@code ry.java:9}：{@code this.c.a(2, this.bp = new pl(this, 0.3F));}），
 * O-243 第 1 条「pig_nibble 磨损」的**承载件**（{@code pl:119-124} 只是它 tick 的最后一段）。
 *
 * <pre>
 * pl:27-29   a()  = this.a.T() &amp;&amp; this.a.n != null &amp;&amp; this.a.n instanceof uf &amp;&amp; (this.d || this.a.by())
 *                   T() = !this.M（活着，nn:1959-1961）；a.n = 骑手；ry.by() = 骑手手持物 instanceof ws（食物）
 * pl:15-18   c()  = this.c = 0.0F                      （start）
 * pl:20-24   d()  = this.d = false; this.c = 0.0F      （stop）
 * pl:32-127  e()  = 每 tick：转向（±5° 限幅）+ 速度进度 c += (b-c)*0.01 + 加速段 + 方块/跳跃段 + 啃食段
 * pl:57-63       if (this.d) { if (this.e++ &gt; this.f) this.d = false;
 *                             var7 += var7 * 1.15F * sin(e/f * PI); }
 * pl:119-124     if (!rider.bG.d &amp;&amp; this.c &gt;= this.b * 0.5F &amp;&amp; this.a.aD().nextFloat() &lt; 0.006F &amp;&amp; !this.d) {
 *                   ye held = rider.getHeldItemStack();
 *                   if (held != null &amp;&amp; held.b() instanceof ws) held.tryDamageItem(nb.pig_nibble, 1, rider);
 *                }
 * pl:126         this.a.e(0.0F, var7);                  （legacy moveFlying/moveEntityWithHeading）
 * pl:142-153     f() = this.d; g() = { d = true; e = 0; f = a.aD().nextInt(841) + 140; }; h() = !f() &amp;&amp; c &gt; b*0.3F
 * </pre>
 *
 * <p><b>RNG 口径</b>：{@code this.a.aD().nextFloat()} = **猪自身 RNG**（{@code mob.getRandom()}），每 tick **至多 1 次**，
 * 且必须在 {@code !creative} → {@code c >= b*0.5F} → {@code !boosting} 之后（短路顺序照抄，见下方 tick 实现）。
 * {@code g()} 的 {@code nextInt(841)+140} 只在玩家触发加速时消耗。
 *
 * <p><b>与 O-290 的关系</b>：canonical {@code e()} 每 tick 跑；现代 {@code Goal.tick()} 也每 tick 跑 ⇒ 啃食段不受
 * 「goal 3 tick 扫描」影响（只有 {@code canUse()} 受门控）。本类**不**把 nibble 放进 {@code canUse}。
 *
 * <p><b>登记（近似 / 缺口，逐段给 canonical 行号）</b>：
 * <ol>
 *   <li>{@code pl:65-126} 的移动积分（{@code moveFlying} + {@code moveEntityWithHeading} + 摩擦 {@code cV}）在现代无等价
 *       API：本实现以 {@code mob.setSpeed(var7)} + {@code mob.zza = 1.0F} 表达「前进一档、速度 = var7」，
 *       **不是**逐像素等价，待上机对照（R196 的 0.16277136F 加速度常量未使用）；</li>
 *   <li>{@code pl:104-117} 的方块/跳跃段（{@code alg.a(...)} 三次包围盒碰撞 + {@code var2.j().a()} 起跳 + 台阶/半砖判定
 *       {@code func_98216_b:133-140}、{@code b:129-131}）未接 —— 需要复刻 R196 的 aabb 与半砖边界，现代 auto-jump 不等价；</li>
 *   <li>{@code pl:35-44} 的转向：canonical 直接改 {@code this.a.A}（yaw），本实现用 {@code setYRot}（语义相同）；
 *       {@code ls.g} = 角度回绕，本实现用 {@link Mth#wrapDegrees}；</li>
 *   <li>{@code pl:122} 的 {@code tryDamageItem(nb.pig_nibble, 1, rider)}：现代 {@link ItemStack#hurtAndBreak(int,
 *       net.minecraft.world.entity.LivingEntity, EquipmentSlot)} 不接受伤害源 ⇒ 耐久/损坏语义一致，但
 *       {@code nb.pig_nibble} 这个**来源标签**不进现代销毁事件（登记）；</li>
 *   <li>加速的外部触发 {@code pl:146-150 g()}：R196 由胡萝卜钓竿物品调用；端口
 *       {@code MiteCarrotOnAStickItem} 走现代 {@code ItemSteerable.boost()} ⇒ 两者的桥接未接（登记）。</li>
 * </ol>
 */
public class MitePigRideGoal extends Goal {
	/** canonical {@code pl:2 private final og a}。 */
	private final Mob mob;

	/** canonical {@code pl:3 private final float b}（{@code ry:9} 传 0.3F）。 */
	private final float maxSpeed;

	/** canonical {@code pl:4 private float c}：速度进度。 */
	private float speed;

	/** canonical {@code pl:5 private boolean d}：加速中。 */
	private boolean boosting;

	/** canonical {@code pl:6 private int e}：加速已持续 tick。 */
	private int boostTicks;

	/** canonical {@code pl:7 private int f}：本次加速总时长。 */
	private int boostDuration;

	public MitePigRideGoal(Mob mob, float maxSpeed) {
		this.mob = mob;
		this.maxSpeed = maxSpeed;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));   // canonical pl:12 `this.a(7)`
		BY_MOB.put(mob, this);
	}

	/** canonical {@code pl:27-29}。 */
	@Override
	public boolean canUse() {
		if (this.mob.isRemoved()) {                       // T() = !this.M（nn:1959-1961）
			return false;
		}

		if (!(this.mob.getControllingPassenger() instanceof Player rider)) {   // a.n != null && instanceof uf
			return false;
		}

		return this.boosting || isFood(rider.getMainHandItem());                // d || a.by()（ry:45-48）
	}

	/** canonical {@code pl:31-127}：本类只做「转向 + 速度进度 + 加速 + 啃食 + 前进一档」。 */
	@Override
	public void tick() {
		if (!(this.mob.getControllingPassenger() instanceof Player rider)) {
			return;
		}

		Level level = this.mob.level();

		// pl:35-44：ls.g(rider.A - this.a.A) * 0.5F，限幅 ±5°，再回绕写回
		float delta_yaw = Mth.wrapDegrees(rider.getYRot() - this.mob.getYRot()) * 0.5F;
		delta_yaw = Mth.clamp(delta_yaw, -5.0F, 5.0F);
		this.mob.setYRot(Mth.wrapDegrees(this.mob.getYRot() + delta_yaw));

		// pl:45-51：速度进度
		if (this.speed < this.maxSpeed) {
			this.speed = this.speed + (this.maxSpeed - this.speed) * 0.01F;
		}

		if (this.speed > this.maxSpeed) {
			this.speed = this.maxSpeed;
		}

		// pl:56-63：加速段
		float forward = this.speed;

		if (this.boosting) {
			if (this.boostTicks++ > this.boostDuration) {
				this.boosting = false;
			}

			forward += forward * 1.15F * Mth.sin((float) this.boostTicks / this.boostDuration * (float) Math.PI);
		}

		// pl:119-124：啃食（RNG 顺序：creative 门 → c 门 → nextFloat → boosting 门）
		if (!rider.isCreative()                       // !var1.bG.d（uc.d = instabuild / 创造）
				&& this.speed >= this.maxSpeed * 0.5F
				&& this.mob.getRandom().nextFloat() < 0.006F
				&& !this.boosting) {
			ItemStack held = rider.getMainHandItem();

			if (!held.isEmpty() && isFood(held)) {    // held.b() instanceof ws
				MiteCarrotOnAStickItem carrot = (MiteCarrotOnAStickItem) held.getItem();
				ItemStack result = carrot.damageAndConvert(held, 1, rider, EquipmentSlot.MAINHAND);
				if (result != held) rider.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, result);
			}
		}

		// pl:126：this.a.e(0.0F, var7) = moveFlying(strafe=0, forward=var7)。
		// legacy moveFlying：motionX += -forward*sin(yaw)、motionZ += forward*cos(yaw)（var7 即水平速度大小）。
		// 现代没有 moveFlying；等价落点是给实体加同样的水平速度（碰撞由 travel() 解算）。
		double yawRad = Math.toRadians(this.mob.getYRot());
// J5-10：of.e(0,var7):1700-1724 → nn.a(0,var7,accel):1446-1460；accel = 地面 bg()*0.16277136/f³（ry.bg()=0.25），空中 aR(0.02)。
		float accel;
		if (this.mob.onGround()) {
			float fr = 0.54600006F;
			float sl = level.getBlockState(this.mob.blockPosition().below()).getBlock().getFriction();
			if (sl > 0.0F) fr = sl * 0.91F;
			accel = 0.25F * (0.16277136F / (fr * fr * fr));
		} else {
			accel = 0.02F;
		}
		float mag = Math.abs(forward);
		double scaled = 0.0;
		if (forward * forward >= 1.0E-4F) {
			scaled = forward * (accel / Math.max(mag, 1.0F));
		}
		double vx = -Math.sin(yawRad) * scaled;
		double vz = Math.cos(yawRad) * scaled;
		this.mob.setDeltaMovement(this.mob.getDeltaMovement().add(vx, 0.0, vz));

		// pl:65-117：起跳探针（var8 摩擦 → var23 → var12..var16 → 三个 alg.a 位置检测）。
		if (this.mob.onGround()) {
			BlockPos here = this.mob.blockPosition();
			BlockState below = level.getBlockState(here.below());
			float friction = 0.54600006F;                                  // pl:66-67 在地方块基准
			float slip = below.getBlock().getFriction();                   // aqz.cV（默认 0.6F）
			if (slip > 0.0F) {
				friction = slip * 0.91F;                                    // pl:68-71
			}
			float var23 = 0.16277136F / (friction * friction * friction); // pl:74
			float var12 = 0.25F * var23; // ry.bg():193-194: ridden pig, never rider attribute // pl:77 var2.bg()
			float var13 = Math.max(forward, 1.0F);                         // pl:78
			float var14 = forward * (var12 / var13);                       // pl:79-80
			float var15 = -(var14 * (float) Math.sin(yawRad));             // pl:81
			float var16 = var14 * (float) Math.cos(yawRad);                // pl:82
			float halfWidth = this.mob.getBbWidth() / 2.0F;                // this.a.O / 2
			if (Math.abs(var15) > Math.abs(var16)) {                       // pl:83-102 墙体让位
				if (var15 < 0.0F) {
					var15 -= halfWidth;
				} else if (var15 > 0.0F) {
					var15 += halfWidth;
				}
				var16 = 0.0F;
			} else {
				var15 = 0.0F;
				if (var16 < 0.0F) {
					var16 -= halfWidth;
				} else if (var16 > 0.0F) {
					var16 += halfWidth;
				}
			}
			int nx = Mth.floor(this.mob.getX() + var15);                   // pl:104
			int nz = Mth.floor(this.mob.getZ() + var16);                   // pl:105
			if (nx != here.getX() || nz != here.getZ()) {                  // pl:107
				boolean stepLike = isStepLike(level.getBlockState(here))    // func_98216_b(var20,...)
						|| (level.getBlockState(here).isAir() && isStepLike(level.getBlockState(here.below())));
				BlockPos ahead = new BlockPos(nx, here.getY(), nz);
				// pl:111-116：alg.a(...)==0 表示目标格可被寻路穿过，==1 表示该格无阻挡（未触发 -1..-4 短路）。
				if (!stepLike
						&& mite$pathClear(level.getBlockState(ahead))          // alg.a(var17, y, var18) == 0
						&& mite$pathClear(level.getBlockState(here.above()))    // alg.a(var4, y+1, var6) == 1
						&& mite$pathClear(level.getBlockState(ahead.above()))) { // alg.a(var17, y+1, var18) == 1
					this.mob.getJumpControl().jump();                       // pl:115 var2.j().a()
				}
			}
		}
	}

	/**
	 * canonical {@code alg.a(nn, x, y, z, ale, ..., par7=true)} 的布尔近似：返回 {@code true} 当且仅当该格
	 * {@code canBePathedInto} 且材质不是岩浆（{@code alg:266-273} 对 {@code akc.i} 走非 0 分支），
	 * 且不是仙人掌/栅栏墙/关闭木门这类 0/-3/-4 短路块（由 {@link MiteBlockPathPredicates} 的 solid 表覆盖）。
	 */
	private static boolean mite$pathClear(BlockState state) {
		return !state.is(Blocks.LAVA) && MiteBlockPathPredicates.canBePathedInto(state);
	}

	/** canonical {@code pl:129-131 b(int)} 与 {@code pl:133-140 func_98216_b}：台阶/下半砖。 */
	private boolean isStepLike(BlockState state) {
		return state.is(BlockTags.STAIRS) || state.getBlock() instanceof SlabBlock
				&& state.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM;
	}

	/** canonical {@code pl:15-18 c()}：{@code this.c = 0.0F;}。 */
	@Override
	public void start() {
		this.speed = 0.0F;
	}

	/** canonical {@code pl:20-24 d()}：{@code this.d = false; this.c = 0.0F;}。 */
	@Override
	public void stop() {
		this.boosting = false;
		this.speed = 0.0F;
	}

	/** canonical {@code pl:142-144 f()}。 */
	public boolean isBoosting() {
		return this.boosting;
	}

	/** canonical {@code pl:146-150 g()}：{@code d = true; e = 0; f = a.aD().nextInt(841) + 140;}。 */
	public void startBoost() {
		this.boosting = true;
		this.boostTicks = 0;
		this.boostDuration = this.mob.getRandom().nextInt(841) + 140;
	}

	/** canonical {@code pl:152-153 h()}：{@code !f() && this.c > this.b * 0.3F}。 */
	public boolean canBoost() {
		return !this.isBoosting() && this.speed > this.maxSpeed * 0.3F;
	}

	/** canonical {@code ry:45-48 a.by()}：骑手手持物 {@code instanceof ws}，即 9 款胡萝卜钓竿，不是任意食物。 */
	private static boolean isFood(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() instanceof MiteCarrotOnAStickItem;
	}

	/** 端口侧索引：canonical 用 {@code ry.bU()} 直接取 goal 实例，现代需按实体反查。 */
	private static final java.util.Map<Mob, MitePigRideGoal> BY_MOB = new java.util.WeakHashMap<>();

	/** canonical {@code ry.bU()} 桥接：按猪实例取本 goal（不存在则 null）。 */
	public static MitePigRideGoal forMob(Mob mob) {
		return BY_MOB.get(mob);
	}
}
