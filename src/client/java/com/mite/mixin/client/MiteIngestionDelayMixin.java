package com.mite.mixin.client;

import com.mite.client.MiteUseButtonDelay;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code bdi.n():326-336}（客户端玩家「完成使用物品」）：
 *
 * <pre>
 * EnumItemInUseAction action = this.f.getItemInUseAction(this);      // f = use_item
 * if (action == EAT || action == DRINK) this.d.c.setIngestionDelay(); // 1000ms
 * this.d.c.setUseButtonDelay();                                       // 500ms
 * super.n();
 * </pre>
 *
 * <p>现代等价：{@code LivingEntity.completeUsingItem()}（{@code LivingEntity.java:3568-3584}，由
 * {@code updateUsingItem} 在 {@code --useItemRemaining == 0} 时调用）。本 mixin 注入 **HEAD**，
 * 在 {@code finishUsingItem} 消耗物品前读取 {@code getUseItem()} 的 {@code Consumable.animation()}；
 * 仅对 {@link LocalPlayer}（对应 R196 {@code bdi} 客户端玩家）置门，服务端不再重复。
 *
 * <p><b>合并（在物理客户端 JVM）</b>：Fabric {@code client} mixinset 与集成服务器同 JVM，故 {@code instanceof LocalPlayer} 门
 * 是唯一区分客户端/服务端玩家之处（{@code LocalPlayer} 仅存在于客户端）。
 *
 * <p><b>登记（适配）</b>：R196 另置 {@code setUseButtonDelay(500ms)}，端口该 500ms 已由
 * {@code MiteUseButtonDelayMixin} 的 {@code rightClickDelay=10} 承载（见 {@link MiteUseButtonDelay} 类注释）。
 */
@Mixin(LivingEntity.class)
public class MiteIngestionDelayMixin {
	@Inject(method = "completeUsingItem", at = @At("HEAD"))
	private void mite$r196IngestionDelay(CallbackInfo ci) {
		if (!((Object) this instanceof LocalPlayer player)) {
			return;
		}

		ItemStack useItem = player.getUseItem();
		Consumable consumable = useItem.get(DataComponents.CONSUMABLE);

		if (consumable == null) {
			return;
		}

		ItemUseAnimation animation = consumable.animation();

		if (animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK) {
			MiteUseButtonDelay.setIngestionDelay();
		}
	}
}
