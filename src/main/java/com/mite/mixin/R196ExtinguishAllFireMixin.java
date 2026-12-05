package com.mite.mixin;

import com.mite.content.MiteFireBlockDamage;
import com.mite.content.MiteFireDouse;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NF-012：canonical {@code nn.java:266} 的 {@code q.extinguishAllFireBlocksInBoundingBox(this.E)}（实现见
 * {@code abw.java:2899-2921}）在 26.3 没有对应物 —— 一条 {@code abw.*} 定义、一个调用点，逐格扫描实体
 * AABB 覆盖的火方块并熄灭（手持水/奶/冰/雪类物品时「穿火灭火」）。
 *
 * <p><b>调用点（A-258 修订，2026-11-05）</b>：canonical 的入口是
 * {@code nn.checkForContactWithFireAndLava():291-306 → if (this.isInFire()) this.spentTickInFire();}，
 * 而 {@code spentTickInFire():263-274} 里<b>先</b> {@code this.e(1)}（火焰伤，{@code :265}）、
 * <b>再</b>灭火（{@code :266}）。关键两点：
 * <ol>
 *   <li>门是 {@code isInFire()}（AABB 内真有火方块），<b>不是</b>「正在燃烧」——凝胶族
 *       {@code canCatchFire()==false}（{@code EntityGelatinousCube:465-468}）永不燃烧，却照样要灭火。</li>
 *   <li>次序必须是「先受火伤、后灭火」。</li>
 * </ol>
 *
 * <p>26.3 的对应位置是 {@code Entity.applyEffectsFromBlocks()V}
 * （{@code reference/mc-26.3-src/net/minecraft/world/entity/Entity.java:943-954}，由
 * {@code LivingEntity.aiStep:3131} 每 tick 调用一次，内部 {@code :953 → checkInsideBlocks → applyAndClear}
 * 把 {@code BaseFireBlock.entityInside} 交出的 {@code FIRE_IGNITE} 与
 * {@code hurt(inFire, fireDamage=1.0F)} 真正结算）。在它的 {@code TAIL} 上取一次
 * {@link MiteFireBlockDamage#isInFire(net.minecraft.world.level.Level, net.minecraft.world.entity.Entity)} 作门、
 * 再过 {@link MiteFireDouse#tickDouse(Entity)}，恰好得到「每 tick 一次、伤害已结算、按 isInFire 判定」的 canonical 次序。
 *
 * <p>早期实现曾挂在 {@code Entity.baseTick} 的 {@code remainingFireTicks > 0} 分支（并另外给凝胶族补了一条
 * {@code baseTick} TAIL），两者都在 {@code aiStep} 结算火伤<b>之前</b>灭火 ⇒ 冲刺进火的当 tick 会少受 1.0 火伤，
 * 且与 {@code isInFire} 语义不符（A-258）。已整条移除，统一由本注入承担。
 *
 * <p><b>门</b>全部在 {@link MiteFireDouse#tickDouse(Entity)} 内实现（canonical {@code :266} 的
 * {@code onServer() / (!(ss) || M) / canDouseFire()} 与 {@code :267 causeQuenchEffect}）。
 */
@Mixin(Entity.class)
public abstract class R196ExtinguishAllFireMixin {

	@Inject(method = "applyEffectsFromBlocks()V", at = @At("TAIL"))
	private void mite$extinguishAllFireBlocksInBoundingBox(CallbackInfo ci) {
		Entity self = (Entity) (Object) this;

		// canonical nn:295：isInFire() 才进 spentTickInFire()（含 :266 的灭火）。
		if (MiteFireBlockDamage.isInFire(self.level(), self)) {
			MiteFireDouse.tickDouse(self);
		}
	}

	/**
	 * NF-015：canonical {@code nn:301-306} 的「入水/雨灭火」。
	 *
	 * <p>挂在 {@code baseTick} 的 {@code @At("TAIL")}：canonical 的 {@code :295→:266} 灭火与本注入都要求
	 * 服务端、都按「湿/火」两个独立门判定，这里保持每 tick 一次、与 {@code spentTickInFire} 同频。
	 *
	 * <p>门与副作用全在 {@link MiteFireDouse#quenchIfWet(Entity)}：服务端门、{@code d > 0}、
	 * 材质水判定（{@code MiteWetTicks.isWet}），命中则把火刻置 {@code -1}
	 * （{@code nn:302} + {@code getFireResistance() = 1}，{@code nn:2795-2797}）并出一次蒸汽音
	 * （{@code :303 causeQuenchEffect()}）。<b>不发伤害</b>，也不触碰宿主 {@code clearFire()}。
	 */
	@Inject(method = "baseTick", at = @At("TAIL"))
	private void mite$quenchFireWhenWet(CallbackInfo ci) {
		MiteFireDouse.quenchIfWet((Entity) (Object) this);
	}
}
