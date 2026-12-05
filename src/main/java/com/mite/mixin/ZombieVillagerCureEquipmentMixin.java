package com.mite.mixin;

import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 治愈**不触发源装备掉落、也不复制源装备**（S1-029，明确代码授权）。仅本治愈回调。
 *
 * <p>canonical {@code tw.bW():338-351}：新建 {@code ub} 仅位置/朝向/职业，{@code this.q.e(this)} → {@code abw.e → nn.x()}
 * **只置死移除**；装备掉落仅在死亡路径（{@code of.onDeath:880-897 → og.a(boolean,int):965-999}）。故治愈**无掉落、无复制**。
 *
 * <p>现代 {@code ZombieVillager.finishConversion:236-243} 在治愈回调内额外执行独立路径：
 * {@code this.dropPreservedEquipment(level, stack -> !EnchantmentHelper.has(stack, PREVENT_ARMOR_CHANGE))} 返回未掉落槽集合，
 * 再经 {@code villager.getSlot(getIndex()+300)} → {@code SlotAccess.set} 复制到村民背包。
 * {@code Mob.dropPreservedEquipment:922-938}：谓词 false → 加入返回集合；否则 {@code dropChances.isPreserved(slot)}（>1.0F）→
 * {@code setItemSlot(EMPTY)} + {@code spawnAtLocation}（主动掉落）。→ 现代治愈额外掉落 + 绑定装备背包转移。
 *
 * <p><b>本 Mixin</b>仅在该回调内把 {@code dropPreservedEquipment} 调用 {@code @Redirect} 为返回 {@code Set.of()}：
 * **不调用原方法、不执行谓词、不读取/清空源装备、不生成掉落**；空集合使后续复制循环不执行。源装备保持在被移除的源对象上。
 *
 * <p>字节码（javap -v 实证）：{@code #658 = ZombieVillager.dropPreservedEquipment:
 * (Lnet/minecraft/server/level/ServerLevel;Ljava/util/function/Predicate;)Ljava/util/Set;}（治愈 lambda 指令 7）。
 *
 * <p><b>不改</b>全局 drop 方法/其它死亡掉落/{@code SlotAccess}/{@code PREVENT_ARMOR_CHANGE} 全局行为；保留新实体初始化、
 * S1-024 编号传播、S1-026/027 事件与反胃；创建失败不进入回调、异常传播保持。移除生命周期仍**未完成**。
 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerCureEquipmentMixin {
	/**
	 * 仅治愈回调 {@code lambda$finishConversion$0} 内的 {@code dropPreservedEquipment}：返回空集合（不调用原方法/谓词）。
	 */
	@Redirect(
			method = "lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;dropPreservedEquipment(Lnet/minecraft/server/level/ServerLevel;Ljava/util/function/Predicate;)Ljava/util/Set;"
			)
	)
	private Set<EquipmentSlot> mite$suppressCureEquipmentTransfer(ZombieVillager self, ServerLevel level, Predicate<ItemStack> shouldDrop) {
		// canonical 治愈无源装备掉落/复制；不调用原方法、不执行谓词、不读/清源装备。
		return Set.of();
	}
}
