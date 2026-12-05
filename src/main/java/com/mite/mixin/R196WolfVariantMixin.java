package com.mite.mixin;

import com.mite.content.MiteEntities;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfVariant;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 **狼族单一体型/贴图**（canonical {@code sf} 无变种概念）。贴图**只取 R196 原包**
 * （`MITE Resource Pack 1.6.4.zip` 的 {@code entity/dire_wolf/*}、{@code entity/hellhound/*}；
 * 普通狼取 1.6.4 客户端 jar 的 {@code entity/wolf/*}）——**均为 64x32**，与现代狼模型 UV 布局
 * **0% 不一致像素**（实核：64x32 逐像素比较 alpha 布局）⇒ 可直接套用，**无需移植 1.6.4 狼模型**。
 *
 * <p>现代 {@code Wolf.getVariant()}（{@code Wolf:162-164}）读同步数据 {@code DATA_VARIANT_ID}，由**群系/随机**
 * 在生成期与繁殖期赋值（{@code WolfVariants} 9 种）⇒ 同种狼外观随群系变化。本 mixin 按实体类型**恒返回** R196 变体：
 * {@code WOLF → mite:r196_wolf}、{@code DIRE_WOLF → mite:dire_wolf}、{@code HELLHOUND → mite:hellhound}
 * （{@code data/mite/wolf_variant/*.json}）。凶/驯服贴图由 {@code Wolf.getTexture()} → {@code assetInfo(isBaby)}
 * 选取，故一并 R196 化。
 *
 * <p>项圈：现代 {@code WolfCollarLayer.WOLF_COLLAR_LOCATION} 硬编码
 * {@code minecraft:textures/entity/wolf/wolf_collar.png} ⇒ 端口以 R196 原包字节覆盖
 * （{@code assets/minecraft/textures/entity/wolf/wolf_collar.png}，同 64x32 布局）✔；
 * **登记**：恐狼专属项圈贴图（{@code dire_wolf/collar.png}，原包已拷入 assets）无法经该硬编码层按类型选择。
 *
 * <p><b>登记</b>：幼体沿用现代 32x32 幼狼贴图（R196 **无**幼狼贴图，其幼体用成年贴图缩放渲染）；
 * 地狱犬的 {@code hellhound_glow.png} 自发光层现代狼渲染器无对应 ⇒ 未接（原包已拷入 assets）。
 */
@Mixin(Wolf.class)
public abstract class R196WolfVariantMixin {
	@Unique
	private Holder<WolfVariant> mite$r196WolfVariant;

	@ModifyReturnValue(method = "getVariant", at = @At("RETURN"))
	private Holder<WolfVariant> mite$r196SingleVariant(Holder<WolfVariant> original) {
		Wolf self = (Wolf) (Object) this;
		String path;

		if (self.getType() == EntityTypes.WOLF) {
			path = "r196_wolf";
		} else if (self.getType() == MiteEntities.DIRE_WOLF) {
			path = "dire_wolf";
		} else if (self.getType() == MiteEntities.HELLHOUND) {
			path = "hellhound";
		} else {
			return original;
		}

		Holder<WolfVariant> cached = this.mite$r196WolfVariant;

		if (cached == null) {
			cached = self.level().registryAccess().lookupOrThrow(Registries.WOLF_VARIANT)
					.get(Identifier.fromNamespaceAndPath("mite", path)).orElse(null);
			this.mite$r196WolfVariant = cached;
		}

		return cached != null ? cached : original;
	}
}
