package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NF-003：R196 的岩浆每 tick 处理（{@code nn.java:276-289} 的 {@code spentTickInLava} 调 {@code nn.java:606-616} 的
 * {@code A()}）与现代 {@code Entity.lavaIgnite}/{@code Entity.lavaHurt} 逐项对齐。
 *
 * <p><b>canonical 原文（{@code nn.java:606-616}）</b>：
 * <pre>
 * protected void A() {
 *    if (!this.q.I) {                             // 只在服务端
 *       if (this.isHarmedByLava()) {
 *          this.attackEntityFrom(new Damage(nb.c, 4.0F));   // nb.c = new nb("lava").setLavaDamage()
 *       }
 *       if (this.canCatchFire()) {
 *          this.d(15);                            // nn:618-627 → 15*20+10 刻，再经 abg.a 火保减时，取 max
 *       }
 *    }
 * }
 * </pre>
 *
 * <p><b>现代对照（{@code reference/mc-26.3-src/net/minecraft/world/entity/Entity.java}）</b>：
 * {@code :632-636 lavaIgnite()} = {@code if (!fireImmune()) igniteForSeconds(15.0F)}；
 * {@code :638-649 lavaHurt()} = {@code if (!fireImmune()) { if (serverLevel && hurtServer(serverLevel, damageSources().lava(), 4.0F) && shouldPlayLavaHurtSound() && !isSilent()) playSound(null, x, y, z, SoundEvents.GENERIC_BURN, soundSource, 0.4F, 2.0F + this.random.nextFloat() * 0.4F); }}。
 * 两者由 {@code InsideBlockEffectType.LAVA_IGNITE}（{@code InsideBlockEffectType.java:15}）经
 * {@code Entity.applyEffectsFromBlocks}（{@code Entity.java:989-1015}）施加，而该入口**没有客户端门**
 * （只有 {@code :1011} 的负火刻重置带 {@code !isClientSide()}）。
 *
 * <p><b>已与 canonical 一致、本类不动的部分</b>：15 秒与 4.0F 两个数值；秒→刻的 {@code *20+10} 与火保减时由
 * 既有 {@code EntityFireProtectionMixin}（{@code mite.mixins.json:443} 已注册）在 {@code igniteForSeconds} /
 * {@code igniteForTicks} 上承担，与 {@code nn.java:618-627} + {@code abg.java:146-153} 同式；
 * {@code igniteForTicks} 自身的 {@code if (remainingFireTicks &lt; ticks)} 与 canonical {@code if (d &lt; var2)} 同义；
 * {@code damageSources().lava()} 即 {@code nb.c}（{@code nb.java:4}）；
 * 门用 {@code !fireImmune()}，与端口既有登记一致（{@code MiteDamageImmunity} 类注释：R196「不燃且不受火/熔岩伤害」
 * 由实体注册 {@code .fireImmune()} 承载；{@code MiteRandomWanderGoal} 亦按 {@code !fireImmune()} 代理
 * {@code canCatchFire()}/{@code isHarmedByLava()}）。
 *
 * <p><b>本类修掉的两处真实差异</b>：
 * <ol>
 *   <li>{@code lavaHurt} 在现代版里多播一次 {@code GENERIC_BURN} 音，且音高取
 *       {@code 2.0F + this.random.nextFloat() * 0.4F} —— <b>多消耗一次实体随机数</b>；canonical {@code A()}
 *       完全不发声、不取随机（伤口音由 {@code attackEntityFrom} 自身的受伤音承担）。按「随机调用顺序不得变」红线，
 *       这里取消原实现并按 canonical 只做伤害。</li>
 *   <li>{@code lavaIgnite} 在现代版客户端也会执行（{@code applyEffectsFromBlocks} 无客户端门），而 canonical
 *       {@code A()} 有 {@code !this.q.I} 门 ⇒ 客户端不得点火。这里加服务端门。</li>
 * </ol>
 *
 * <p><b>登记（不改）</b>：{@code LAVA_IGNITE} 的施加顺序先于 {@code lavaHurt}（{@code LavaFluid.java:123}
 * {@code effectApplier.runAfter(InsideBlockEffectType.LAVA_IGNITE, Entity::lavaHurt)}），canonical 则是先伤害后点火；
 * 两者互不读取对方状态（伤害不看清火刻数、点火不看生命值），观测等价，故不为此另造派发器。
 * 物品侧另由 {@code ss.java:279-304} 的分支承载（W08 已做），本类对所有实体统一只做「伤害 + 服务端点火」，不接管物品判定。
 */
@Mixin(Entity.class)
public class R196EntityLavaIgniteMixin {
	/** canonical {@code nn.java:608-610}：服务端、{@code !fireImmune()} 时受 4.0F 熔岩伤害；不发声、不取随机。 */
	@Inject(method = "lavaHurt", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalLavaHurt(CallbackInfo ci) {
		ci.cancel();
		Entity self = (Entity) (Object) this;
		if (self.fireImmune()) {
			return;
		}

		if (self.level() instanceof ServerLevel serverLevel) {
			self.hurtServer(serverLevel, self.damageSources().lava(), 4.0F);
		}
	}

	/** canonical {@code nn.java:612-614}：仅服务端、{@code !fireImmune()} 时点燃 15 秒（后续 *20+10 与火保减时保持不变）。 */
	@Inject(method = "lavaIgnite", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalLavaIgnite(CallbackInfo ci) {
		ci.cancel();
		Entity self = (Entity) (Object) this;
		if (self.level().isClientSide() || self.fireImmune()) {
			return;
		}

		self.igniteForSeconds(15.0F);
	}
}
