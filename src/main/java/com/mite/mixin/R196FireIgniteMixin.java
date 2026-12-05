package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BaseFireBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-295/A-296 (2026-11-07): sphere ItemEntity exits this host effect and is processed before movement by
 * {@link com.mite.content.MiteFireBlockDamage#tickSphereItemContact(Entity)}. Historical notes below
 * describe the unchanged non-sphere implementation, whose broader remaining-fire rule is outside this fix.
 *
 * F-0704 火链最后一段非 canonical 的随机抽取：宿主 {@code BaseFireBlock.fireIgnite}
 * 对 {@code ServerPlayer} 额外抽 {@code level().getRandom().nextInt(1, 3)}。
 *
 * <p>canonical 队友：{@code nn.spentTickInFire():263-274} 的
 * {@code if (!this.G() && this.canCatchFire() && ++this.d == 0) this.d(8);}（{@code nn:270}）：
 * 站在火里每 tick 只做「燃烧计时器 {@code d} 自增」与「跨过 0 时点火 8 秒」
 * （{@code nn:618-627 d(int)}：{@code ticks = seconds*20 + 10}，且仅当更大才写入），
 * <b>整条链没有任何随机抽取</b>；{@code nb.b}（onFire）的每 20 tick 伤害由宿主
 * {@code Entity.java:563-565} 等价承担。
 *
 * <p>宿主原实现（{@code BaseFireBlock.java:136-149}，调用点 {@code entityInside:128-133} 的
 * {@code InsideBlockEffectType.FIRE_IGNITE}，方法引用见 {@code InsideBlockEffectType.java:14}）：
 * <pre>
 * if (!entity.fireImmune()) {
 *    if (entity.getRemainingFireTicks() &lt; 0) entity.setRemainingFireTicks(entity.getRemainingFireTicks() + 1);
 *    else if (entity instanceof ServerPlayer) entity.setRemainingFireTicks(+ level().getRandom().nextInt(1, 3));
 *    if (entity.getRemainingFireTicks() &gt;= 0) entity.igniteForSeconds(8.0F);
 * }
 * </pre>
 * 中间那支是 26.3 新增的「玩家站在火里额外延长 1–2 tick」规则，canonical 没有，
 * 并且会从<b>世界随机源</b>抽数（玩家站火里每 tick 污染一次世界 RNG）。
 * 本 mixin 只删掉这一支，其余逐句保留：
 * <ul>
 *   <li>{@code remaining < 0} ⇒ {@code +1}：对应 canonical {@code ++this.d}（负数是防火计时）；</li>
 *   <li>{@code remaining >= 0} ⇒ {@code igniteForSeconds(8.0F)}：对应 {@code ++this.d == 0} 时的
 *       {@code d(8)}；{@code igniteForTicks} 只在更大时写入，故与 canonical 的
 *       {@code if (d &lt; ticks) d = ticks} 同语义；秒入口的 {@code +10} 与防火减时由
 *       {@code EntityFireProtectionMixin} 统一承担，不要在这里手写刻数。</li>
 * </ul>
 *
 * <p><b>需主窗把本类登记进 {@code mite.mixins.json}（注册不由本窗口做）。</b>
 *
 * <p><b>维护警告</b>：本类用「HEAD cancellable + 手写等价体」整体替换了
 * {@code BaseFireBlock.fireIgnite} 的整个方法体，因此<b>任何</b>将来挂在
 * {@code fireIgnite} 内部（{@code At.Shift.BEFORE/AFTER}、{@code INVOKE} 定位、
 * {@code ModifyVariable} 等）的注入都会变成死注入 —— 若要再改这条链，请直接改本类的手写体，
 * 或先撤掉本类。同理，{@code R196FireBlockDamageMixin}（NF-014）与
 * {@code R196ExtinguishAllFireMixin}（NF-012）挂的是 {@code Entity.baseTick}，与本类不冲突。
 */
@Mixin(BaseFireBlock.class)
public class R196FireIgniteMixin {
	@Inject(method = "fireIgnite", at = @At("HEAD"), cancellable = true)
	private static void mite$r196FireIgnite(Entity entity, CallbackInfo ci) {
		ci.cancel();

		// A-295/A-296: sphere ItemEntity contact is handled once before movement in Entity.baseTick.
		// Do not refresh or increment it again from the host's post-movement FIRE_IGNITE effect.
		if (com.mite.content.MiteFireBlockDamage.isSphereItem(entity)) {
			return;
		}

		if (entity.fireImmune()) {
			return; // canonical of:2531 canCatchFire false
		}

		// nn:270 checks canCatchFire before ++d. It is false for the entire
		// gelatinous family, including MiteGelatinousCube (a Slime subclass).
		// MagmaCube is a separate AbstractCubeMob subclass in 26.3.
		if (entity instanceof net.minecraft.world.entity.monster.cubemob.Slime) {
			return;
		}

		if (entity.getRemainingFireTicks() < 0) {
			entity.setRemainingFireTicks(entity.getRemainingFireTicks() + 1); // ++this.d
		}

		if (entity.getRemainingFireTicks() >= 0) {
			entity.igniteForSeconds(8.0F); // ++this.d == 0 ⇒ this.d(8)
		}
	}
}
