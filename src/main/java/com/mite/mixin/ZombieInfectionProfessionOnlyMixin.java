package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.VillagerData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 僵尸感染村民：**只继承源职业**，不复制现代 type/level（S1-022，明确代码授权）。仅本感染回调。
 *
 * <p>canonical {@code tw.a(of):260}：{@code var2.setVillager(true, ((ub)target).bT())} —— 只取源村民的
 * **职业编号**（{@code ub.bT():186}）；{@code nn.j:2383-2385} 只复制位置/朝向；**无 type/level 概念**。
 *
 * <p>现代 {@code Zombie.convertVillagerToZombieVillager} 的回调把
 * {@code zombie.setVillagerData(villager.getVillagerData())}（{@code Zombie.java:242}）——**整份**接收源
 * {@code type+profession+level}。本类在**同一 {@code setVillagerData} 调用点**把实参替换为
 * {@code receiver.getVillagerData().withProfession(sourceData.profession())}：只取源职业，**保留接收者该点当前的
 * type/level**（不硬编码默认、不新建随机初始化、不删 Finalized 复制/finalizeSpawn）。
 *
 * <p><b>接收者该点数据非恒 PLAINS</b>（review S1-021 修正）：回调 {@code :238} 先复制源
 * {@code getVillagerDataFinalized()}，{@code :239} 调 {@code finalizeSpawn} → {@code ZombieVillager.finalizeSpawn:136}
 * → {@code VillagerDataHolder.finalizeVillagerType:15-20}：{@code Finalized==false} 时按 **biome** 设置 type 并置
 * {@code Finalized=true}；{@code ==true} 时跳过（保留初始 data）。故本实现取**当前值**而非恒定默认。
 *
 * <p><b>与 S1-015 组合</b>：{@code ZombieInfectionAttackerEquipmentMixin} 亦在同一 {@code setVillagerData} 调用点有
 * {@code @WrapOperation}（先清攻击者装备再 {@code original.call}）。MixinExtras 的
 * {@code MixinExtrasLateInjectionInfo} 实现 {@code LateApplyingInjectorInfo.wrap(...)}，多个 {@code @WrapOperation}
 * 在同一指令会**相互包裹**（顺序由注册/优先级决定，二者皆安全）：无论嵌套顺序，**清理仍在真正 setter 之前**、
 * **真正 setter 恰调用一次**，且最终实参均为本类替换后的 data。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionProfessionOnlyMixin {
	/**
	 * 感染回调内原 {@code ZombieVillager.setVillagerData(VillagerData)} 调用：只替换数据实参为
	 * 接收者当前数据 + 源职业；调用原 setter 一次（与 S1-015 同目标 WrapOperation 组合）。
	 */
	@WrapOperation(
			method = "lambda$convertVillagerToZombieVillager$0(Lnet/minecraft/world/entity/npc/villager/Villager;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;setVillagerData(Lnet/minecraft/world/entity/npc/villager/VillagerData;)V"
			)
	)
	private void mite$professionOnly(ZombieVillager receiver, VillagerData sourceData, Operation<Void> original) {
		// canonical 只继承职业；保留接收者该点已初始化的 type/level。
		original.call(receiver, receiver.getVillagerData().withProfession(sourceData.profession()));
	}
}
