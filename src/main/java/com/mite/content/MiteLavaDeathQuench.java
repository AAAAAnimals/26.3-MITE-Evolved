package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code nn.spentTickInLava():276-289} 的死亡分支 {@code :279-285}（NF-016）。
 *
 * <p><b>canonical 原文</b>（{@code nn.java:276-289}）：
 * <pre>
 * if (!this.M) {
 *    this.A();                                        // :278 岩浆 4.0F 伤害（NF-003 已覆盖）
 *    if (this.M &amp;&amp; !this.q.I) {                   // :279 只在「被这次岩浆伤害打死」时
 *       if (this.canDouseFire()) { this.causeQuenchEffect(); }   // :280-282 手持水桶 → 蒸汽
 *       this.entityFX(EnumEntityFX.burned_up_in_lava);            // :284 冒烟 + 熄火音
 *    }
 *    this.T *= 0.5F;                                  // :287 = 宿主 Entity.java:575
 * }
 * </pre>
 *
 * <p><b>为什么用 {@code die(DamageSource)} + 伤害源判定</b>：canonical 的 {@code :279}
 * 只在「这次 {@code A()} 调用把 {@code M} 置真」时才出 FX —— 若实体先被别的伤害打死再进岩浆，
 * {@code :277 if (!this.M)} 直接跳过 ⇒ 不出 FX。故端口以「死亡事件 + 伤害源是
 * {@code DamageTypes.LAVA}」表达这个语义，而不是「死亡时恰好站在岩浆里」。
 *
 * <p>已登记差异：
 * <ol>
 *   <li>{@code nn:1444 J()} 用「方块材质 = {@code akc.i}(lava)」判岩浆；端口沿用既有映射
 *       {@code getFluidState().is(FluidTags.LAVA)}（与 {@link MiteNavigatorFlags#isInsideLavaCells}
 *       同一口径，26.3 方块的 liquid 材质即其流体态）。</li>
 *   <li>{@code burned_up_in_lava} 走 canonical EnumEntityFX 载体
 *       {@link MiteR196EntityFxPayload}（NF-020 订正：不再服务端 sendParticles 近似，见
 *       {@link #burnedUpInLava}）。</li>
 *   <li>本类不加伤害、不改死亡流程、不触碰 {@code clearFire()}（canonical 该分支也无此动作）。</li>
 * </ol>
 */
public final class MiteLavaDeathQuench {

	private MiteLavaDeathQuench() {
	}

	/** canonical {@code nn:1444 J()}：包围盒收缩 (-0.1,-0.4,-0.1) 后与熔岩格相交。 */
	public static boolean isInLavaBlockCells(Entity entity) {
		var box = entity.getBoundingBox().inflate(-(double) 0.1F, -(double) 0.4F, -(double) 0.1F);
		for (int x = Mth.floor(box.minX); x < Mth.floor(box.maxX + 1.0D); x++) {
			for (int y = Mth.floor(box.minY); y < Mth.floor(box.maxY + 1.0D); y++) {
				for (int z = Mth.floor(box.minZ); z < Mth.floor(box.maxZ + 1.0D); z++) {
					BlockState state = entity.level().getBlockState(new BlockPos(x, y, z));
					if (state.getFluidState().is(FluidTags.LAVA)) {
						return true;
					}
				}
			}
		}

		return false;
	}

	/**
	 * canonical {@code nn:279-285}：被岩浆伤害打死时的 {@code causeQuenchEffect()} 与
	 * {@code burned_up_in_lava}。
	 */
	public static void onDeathInLava(LivingEntity self, DamageSource source) {
		if (!(self.level() instanceof ServerLevel serverLevel)) {
			return; // canonical :279 的 !this.q.I
		}

		if (!source.is(DamageTypes.LAVA)) {
			return; // canonical :279 只在「本次 A() 打死」时进入；别的伤害源打死时 :277 已跳过
		}

		if (!isInLavaBlockCells(self)) {
			return; // canonical :279 的前置是实体仍在岩浆中（J()）
		}

		if (MiteItemDissolve.canContentsDouseFire(self.getMainHandItem())) {
			MiteEntityFX.steamWithHiss(serverLevel, self); // canonical :280-282 causeQuenchEffect()
		}

		burnedUpInLava(serverLevel, self); // canonical :284 entityFX(burned_up_in_lava)
	}

	/**
	 * canonical {@code bcw.handleEntityFX:1787-1789} 的 {@code burned_up_in_lava}。
	 *
	 * <p>NF-020 审计订正：不再用服务端 {@code sendParticles}+{@code playSound} 近似 ——
	 * 九参 {@code sendParticles} 的 DEFAULT 随机化在客户端是每粒子 6 次 Gaussian（位置+速度），
	 * 而 canonical {@code nn.spawnParticles:669-684} 是每粒子 3 次 Gaussian 速度 + 3 次
	 * {@code nextFloat} 位置，分布与抽取序列都不同。改为广播
	 * {@link MiteR196EntityFxPayload}（kind={@code BURNED_UP_IN_LAVA}），复用
	 * {@code MiteR196EntityFxClientFX.receive} 的 canonical 客户端 FX 链
	 * （SMOKE×10 走 {@code nn:669-684} 抽取序列 + fizz 0.4F / {@code 2.0F+nextFloat()*0.4F}，
	 * {@code bcw:1793}），与其它 EnumEntityFX 端口同一载体。
	 */
	private static void burnedUpInLava(ServerLevel level, Entity entity) {
		MiteR196EntityFxPayload.send(level, entity, MiteR196EntityFxClientFX.BURNED_UP_IN_LAVA);
	}
}
