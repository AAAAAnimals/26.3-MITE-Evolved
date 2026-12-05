package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 普通骷髅 {@code tr.az():28-32}（{@code extends tm}；{@code tm:237-240} = followRange 32、attackDamage 2）：
 * maxHealth 6、movementSpeed 0.3、attackDamage 4。
 * R196 无护甲属性 → {@code ARMOR 0}。
 *
 * <p>亡骨 {@code EntityLongdead}（12/40/0.29/6）为独立实体 {@link com.mite.content.MiteLongdead}，
 * 不再共用本 mixin。端口 MITE 骨王系（`MiteSkeletonLord`/`MiteAncientSkeletonLord`）在此基值之上覆写自身 R196 值。
 *
 * <p><b>2026-10-16 roll14b（红线 1 收窄取证结论：此点**不可加门**）</b>：目标
 * {@code AbstractSkeleton.createAttributes()} 是 **static** 属性供应商（{@code mc-26.3-src/.../AbstractSkeleton.java:89}），
 * 无实体实例 ⇒ **无法用 {@code instanceof} 门限定**（与其它 4 点不同）。
 * 供应商共享面（{@code DefaultAttributes.java}）：{@code EntityTypes.SKELETON}:162、
 * {@code STRAY}:169、{@code WITHER_SKELETON}:182 均取 {@code AbstractSkeleton.createAttributes()}；
 * {@code BOGGED}:104/{@code PARCHED}:146 取自身（=AbstractSkeleton 再叠值）。
 * 端口 {@code mite/remove_entities.txt} **已移除** {@code stray}/{@code bogged}/{@code parched}；
 * **仅 {@code minecraft:wither_skeleton} 尚存**（R196 无该生物；且 R196 {@code tr} 的「下界型 1」在现代无等价类，
 * 见 {@link R196LongdeadEquipmentMixin} 登记）⇒ 本 mixin 的 R196 数值**在实践上只影响 ≡ 已移除生物 + wither_skeleton**。
 * **最小续接点**：{@code wither_skeleton} 的归属（应否随「非 R196 生物移除」核销，抑或视为 R196 下界型映射）
 * 属审计项（C/A 域），**不在本窗单侧改动**。
 */
@Mixin(AbstractSkeleton.class)
public class R196SkeletonAttributesMixin {
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196SkeletonAttributes(AttributeSupplier.Builder original) {
		return original
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3F)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
