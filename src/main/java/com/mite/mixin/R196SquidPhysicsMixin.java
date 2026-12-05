package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.mite.content.MiteFluidQuery;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 鱿鱼触手相位状态机与随机游动（SF-0065 / SF-0066）。
 *
 * <p>canonical {@code sc.java} 的关键差异（逐行对照 {@code Squid.java}）：
 *
 * <ul>
 *   <li>{@code sc:73-127} {@code c()}：相位 {@code bt += by}，**两侧都** wrap（{@code bt -= 2π} 且
 *       {@code nextInt(10)==0} 重掷 {@code by}）——现代只在服务端 wrap，客户端截断到 2π 并靠实体事件 19 重置；</li>
 *   <li>{@code sc:87-89} 水检测用 **包围盒顶部 20% 薄带**（{@code bb.b = bb.b*0.2 + bb.e*0.8}）而不是整盒
 *       {@code isInWater()}；</li>
 *   <li>{@code sc:105-109} 水中**每 tick 用 {@code (bA,bB,bC) * bx} 重写速度**（现代只在相位 &gt;0.75 时拷贝一次
 *       {@code movementVector} 并在 &gt;π 时把速度乘 0.9）；{@code sc:96-98} 相位 &lt;0.75 时只缩放 {@code bz}，
 *       {@code bx} 保持；{@code sc:99-103} 相位 ≥π 时 {@code bv=0}、{@code bx*=0.9}、{@code bz*=0.99}；</li>
 *   <li>{@code sc:116-126} 离水：{@code bv = |sin(bt)| * π * 0.25}、服务端 {@code x=0,z=0,y=(y-0.08)*0.98}、
 *       {@code bp → -90}（现代用重力 + 空气阻力）；</li>
 *   <li>{@code sc:112-115} 偏航/俯仰/滚转公式与现代相同（{@code atan2} 顺序一致）。</li>
 * </ul>
 *
 * <p>SF-0065：canonical 没有 {@code SquidRandomMovementGoal}/{@code SquidFleeGoal}，也没有
 * {@code noActionTime>100} 清零（现代随机游动 goal 的 {@code tick} 里有该分支）；随机门是
 * {@code ab.nextInt(50)==0}（概率门，消费一次 RNG），不是 {@code tickCount % 50 == 0}。
 * 见 {@link R196SquidGoalsMixin} 的清空 + 仅保留捕食 goal。
 */
@Mixin(Squid.class)
public abstract class R196SquidPhysicsMixin extends AgeableWaterCreature implements com.mite.content.MiteSquidPrey {
	/** canonical {@code sc.bx}：触手速度倍率（初始 0，首次进入相位 &gt;0.75 置 1）。 */
	@Unique
	private float mite$tentacleScale;

	protected R196SquidPhysicsMixin(net.minecraft.world.entity.EntityType<? extends AgeableWaterCreature> type, Level level) {
		super(type, level);
	}

	/** canonical {@code by}：相位速度（现代 {@code tentacleSpeed} 同名同义）。 */
	@Shadow
	private float tentacleSpeed;

	/** canonical {@code bz}：滚转速度（现代 {@code rotateSpeed} 同名同义）。 */
	@Shadow
	private float rotateSpeed;

	/** canonical {@code bA/bB/bC}：期望速度分量（现代 {@code movementVector}）。 */
	@Shadow
	private Vec3 movementVector;

	@Override
	public Vec3 mite$getMovementVector() { return this.movementVector; }

	@Override
	public void mite$setMovementVector(Vec3 movement) { this.movementVector = movement; }

	@Override
	public boolean mite$getCachedWater() { return this.mite$r196InWater; }

	/** canonical {@code sc.ae}（{@link #mite$r196InWater}）的缓存：由 {@code nn.I()} 每 tick 刷新。 */
	@Unique
	private boolean mite$r196InWater;

	/**
	 * canonical {@code nn.java:1388-1408 I()}（F-0495）：每 tick 用 <b>skewed 盒</b>判「在水中」——
	 * <pre>
	 * double expansion_y = -0.4;
	 * if (this.E.e - this.E.b &lt; 0.4) expansion_y = (this.E.e - this.E.b) * -0.5;   // :1389-1392
	 * this.q.a(this.E.b(0.0, expansion_y, 0.0).e(0.001, 0.001, 0.001), akc.h, this)   // :1394 三参=带推流
	 * </pre>
	 * 命中时 {@code this.T = 0.0F}（坠落距离清零，:1399）、{@code this.ae = true}、{@code B()}、
	 * {@code ticks_since_last_wet = 0}；未命中 {@code ae = false}（:1403-1405）。盒与三参扫描分别由
	 * {@link MiteFluidQuery#skewedWaterBox} 与 {@link MiteFluidQuery#scanWater} 承载（后者已含
	 * {@code abw:2938-2941} 的液面判定与 {@code :2962-2968} 的 0.014 推流）。
	 */
	@Unique
	private boolean mite$r196UpdateInWater() {
		Squid self = (Squid) (Object) this;
		boolean wasWet = this.mite$r196InWater;
		boolean wet = MiteFluidQuery.scanWater(MiteFluidQuery.skewedWaterBox(self), self, self.level(), true);

		if (wet) {
			// nn:1395-1397 `if (!this.ae && !this.e && !this.q.I) this.entityFX(EnumEntityFX.splash);`
			// 进入水面的瞬间发包；客户端由 bcw:1817-1818 -> nn.spawnSplashParticles:1372-1386 复现
			// （粒子与音量/音高的 RNG 全在客户端，见 MiteR196EntityFxClientFX.SPLASH）。
			if (!wasWet && !self.isRemoved() && !self.level().isClientSide()
					&& self.level() instanceof net.minecraft.server.level.ServerLevel splashLevel) {
				com.mite.content.MiteR196EntityFxPayload.send(splashLevel, self,
						com.mite.content.MiteR196EntityFxClientFX.SPLASH);
			}

			self.resetFallDistance(); // nn:1399 this.T = 0.0F

			// canonical B()(:637-639) -> extinguish(false)(:629-635)：燃烧中且湿则 causeQuenchEffect()
			// (:1231-1233 = entityFX(steam_with_hiss)，kind 0，客户端已支持)，随后 this.d = -fireResistance。
			if (self.getRemainingFireTicks() > 0 && self.level() instanceof net.minecraft.server.level.ServerLevel fireLevel) {
				com.mite.content.MiteR196EntityFxPayload.send(fireLevel, self,
						com.mite.content.MiteR196EntityFxClientFX.STEAM_WITH_HISS);
			}
			self.clearFire(); // 现代等价：setRemainingFireTicks(min(0, remaining))，即「不再燃烧」

			// nn:1402 this.ticks_since_last_wet = 0 —— 该字段属共享 Entity（og:603 消费），
			// 由 results-018 的 PROPOSAL 项承接，不在本 mixin 内私建。
		}

		this.mite$r196InWater = wet;
		return wet;
	}

	/**
	 * 接管现代 {@code Entity.updateFluidInteraction()}（{@code Entity.java:1692-1716}）对
	 * {@code wasTouchingWater} 的写入：该方法用 union 盒 + {@code fluidInteraction} 判「在水中」，
	 * 与 canonical 的 skewed 盒判定不同。改为在 RETURN 处用 canonical {@code I()} 结果覆盖，
	 * 使 {@code isInWater()} 之外的现代消费者（浮力/游泳/eye 判定的 {@code wasTouchingWater} 来源）
	 * 与本条 canonical 语义一致。
	 */
	// Squid inherits Entity.updateFluidInteraction; add an override instead of injecting into a missing declaration.
	@Override
	protected boolean updateFluidInteraction() {
		boolean result = super.updateFluidInteraction();
		this.mite$r196UpdateInWater();
		this.wasTouchingWater = this.mite$r196InWater;
		return result;
	}

	@Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
	private void mite$r196AiStep(CallbackInfo ci) {
		super.aiStep(); // canonical sc:74 super.c()

		Squid self = (Squid) (Object) this;
		boolean client = self.level().isClientSide();

		// sc:75-78 相位/角度影子值
		self.xBodyRotO = self.xBodyRot;
		self.zBodyRotO = self.zBodyRot;
		self.oldTentacleMovement = self.tentacleMovement;
		self.oldTentacleAngle = self.tentacleAngle;

		// sc:79-85 相位推进 + 两端 wrap + 概率重掷
		self.tentacleMovement += this.tentacleSpeed;

		if (self.tentacleMovement > (float) (Math.PI * 2)) {
			self.tentacleMovement -= (float) (Math.PI * 2);

			if (self.getRandom().nextInt(10) == 0) {
				this.tentacleSpeed = 1.0F / (self.getRandom().nextFloat() + 1.0F) * 0.2F;
			}
		}

		// sc:87-89 顶部 20% 薄带水检测
		AABB box = self.getBoundingBox();
		AABB band = new AABB(box.minX, box.minY * 0.2 + box.maxY * 0.8, box.minZ, box.maxX, box.maxY, box.maxZ);
		boolean inWaterBand = mite$isWaterIn(band, self.level());

		if (inWaterBand) {
			if (self.tentacleMovement < (float) Math.PI) {
				float phase = self.tentacleMovement / (float) Math.PI;
				self.tentacleAngle = Mth.sin(phase * phase * (float) Math.PI) * (float) Math.PI * 0.25F;

				if (phase > 0.75F) { // sc:93-95
					this.mite$tentacleScale = 1.0F;
					this.rotateSpeed = 1.0F;
				} else { // sc:96-98
					this.rotateSpeed *= 0.8F;
				}
			} else { // sc:99-103
				self.tentacleAngle = 0.0F;
				this.mite$tentacleScale *= 0.9F;
				this.rotateSpeed *= 0.99F;
			}

			if (!client) { // sc:105-109 每 tick 重写速度
				self.setDeltaMovement((float) this.movementVector.x * this.mite$tentacleScale,
						(float) this.movementVector.y * this.mite$tentacleScale,
						(float) this.movementVector.z * this.mite$tentacleScale);
			}

			Vec3 motion = self.getDeltaMovement();
			float horizontal = (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
			self.yBodyRot = self.yBodyRot
				+ (-((float) Math.atan2(motion.x, motion.z)) * 180.0F / (float) Math.PI - self.yBodyRot) * 0.1F;
			self.setYRot(self.yBodyRot);
			self.zBodyRot = self.zBodyRot + (float) Math.PI * this.rotateSpeed * 1.5F;
			self.xBodyRot = self.xBodyRot
				+ (-((float) Math.atan2(horizontal, motion.y)) * 180.0F / (float) Math.PI - self.xBodyRot) * 0.1F;
		} else {
			self.tentacleAngle = Math.abs(Mth.sin(self.tentacleMovement)) * (float) Math.PI * 0.25F; // sc:117

			if (!client) { // sc:118-123
				double dy = self.getDeltaMovement().y;
				self.setDeltaMovement(0.0, (dy - 0.08) * 0.98F, 0.0);
			}

			self.xBodyRot = (float) (self.xBodyRot + (-90.0F - self.xBodyRot) * 0.02); // sc:125
		}

		ci.cancel();
	}

	/**
	 * canonical {@code sc:67-70} 覆写 {@code H()}：水查询盒为整盒下移 {@code -0.6}（露头呼吸判定）；推流随该次查询发生
	 * （{@code abw:2962-2968}），不人为限制每 tick 的调用次数或仅限服务端。
	 *
	 * <p><b>为何写成「新增覆盖方法」而非 {@code @Inject}</b>（2026-10-25 实测崩溃后修）：26.3 的
	 * {@code isInWater()} 只在 {@code Entity} 声明（{@code Entity.java:1639}），{@code Squid} 自身未覆盖
	 * ⇒ Mixin 在目标类里找不到注入点，启动期即
	 * {@code InvalidInjectionException: ... could not find any targets matching 'isInWater' in ... Squid}。
	 * 直接把方法体合并进 {@code Squid} 后它就覆盖了 {@code Entity.isInWater}，与 canonical
	 * 「Squid 覆写 H()=/isInWater」的结构一致。
	 */
	public boolean isInWater() {
		Squid self = (Squid) (Object) this;
		return MiteFluidQuery.scanWater(MiteFluidQuery.squidAirBox(self), self, self.level(), true);
	}

	/** 实体事件 19（现代“相位重置”）在 R196 不存在（客户端不截断相位）。 */
	@Inject(method = "handleEntityEvent", at = @At("HEAD"), cancellable = true)
	private void mite$r196EntityEvent(byte id, CallbackInfo ci) {
		if (id == 19) {
			ci.cancel();
		}
	}

	/** sc:89 -> abw.b:2995-3022: candidate water surface must reach the band's lower Y. */
	@Unique
	private static boolean mite$isWaterIn(AABB box, Level level) {
		int minX = Mth.floor(box.minX), maxX = Mth.floor(box.maxX + 1.0);
		int minY = Mth.floor(box.minY), maxY = Mth.floor(box.maxY + 1.0);
		int minZ = Mth.floor(box.minZ), maxZ = Mth.floor(box.maxZ + 1.0);
		for (int x = minX; x < maxX; x++) {
			for (int y = minY; y < maxY; y++) {
				for (int z = minZ; z < maxZ; z++) {
					var state = level.getBlockState(new BlockPos(x, y, z));
					if (state.is(net.minecraft.world.level.block.Blocks.WATER)) {
						int metadata = state.getValue(net.minecraft.world.level.block.LiquidBlock.LEVEL);
						double surface = y + 1;
						if (metadata < 8) surface = y + 1 - metadata / 8.0;
						if (surface >= box.minY) return true;
					}
				}
			}
		}
		return false;
	}

	/** 供 goals mixin 清空现代 goal 表用。 */
	@Unique
	private static void mite$clearGoals(GoalSelector selector) {
		selector.getAvailableGoals().clear();
	}
}
