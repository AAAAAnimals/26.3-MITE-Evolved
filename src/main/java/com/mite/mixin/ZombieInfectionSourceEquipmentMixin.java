package com.mite.mixin;

import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * R196 僵尸感染村民：**不继承源村民装备（S1-019）且不继承源拾取标志（S1-040）**。仅此感染方法。
 *
 * <p>canonical {@code tw.a(of):251-266} + {@code nn.j:2383-2385}：攻击感染时新建 {@code tw var2}，
 * {@code var2.j(target)} 仅复制位置/朝向；新僵尸由 {@code var2.a((oi)null):254} 走自身 {@code tw.a(oi):271-274}
 * 初始化（{@code h(true)} 写自身 {@code bs}）。**没有**从源村民复制装备，也**没有**从源村民复制拾取标志。
 *
 * <p>现代 {@code Zombie.convertVillagerToZombieVillager:233-236} 调用
 * {@code ConversionParams.single(villager, true, true)}（字节码 {@code 5: iconst_1; 6: iconst_1; 7: invokestatic ConversionParams.single:(LMob;ZZ)LConversionParams;}；
 * 全方法仅此一处该调用）：
 * <ul>
 *   <li>{@code keepEquipment}（实参 index=1）= {@code true} → {@code ConversionType.SINGLE.convert} 因之把源村民各槽
 *       {@code copyAndClear} 到新实体并写掉落率（canonical 无此转移）→ S1-019 置 false。</li>
 *   <li>{@code preserveCanPickUpLoot}（实参 index=2）= {@code true} → {@code ConversionType.convertCommon:168-183}
 *       仅在该门为 true 时把 {@code from.canPickUpLoot()} 写入 {@code to.setCanPickUpLoot(...)}（canonical 无此源继承）→ S1-040 置 false。</li>
 * </ul>
 *
 * <p><b>本 Mixin 仅把该调用两处实参置 false</b>：
 * <ul>
 *   <li>S1-019：{@code keepEquipment}（index=1）→ {@code false}，关闭源装备继承。</li>
 *   <li>S1-040：{@code preserveCanPickUpLoot}（index=2）→ {@code false}，关闭源拾取标志继承。</li>
 * </ul>
 * <b>不改</b>全局 {@code ConversionParams.single}/{@code ConversionType}，不用共享 scope，不新增全局状态；
 * 接收者自身拾取值在感染回调 HEAD 按 canonical tw:274 初始化为 true，不读取源值；
 * 不改 {@code Zombie.finalizeSpawn} 随机/概率；不把源装备转为掉落实体；不清新实体 finalizeSpawn 生成的装备；
 * 不改 S1-015 攻击者五槽清理；discard 生命周期保持。其它 {@code convertTo} 调用（含 ZombieVillager 治愈）不受影响。
 *
 * <p><b>接收者拾取标志实际取值（本路径）</b>：感染回调 {@code lambda$convertVillagerToZombieVillager$0} 以
 * {@code EntitySpawnReason.CONVERSION} 调用 {@code ZombieVillager.finalizeSpawn}；{@code ZombieVillager.finalizeSpawn}
 * 仅调 {@code finalizeVillagerType} + {@code super.finalizeSpawn}（自身类无 {@code setCanPickUpLoot} 写入）。
 * {@code Zombie.finalizeSpawn:25-57} 的 {@code setCanPickUpLoot(random.nextFloat() < 0.55F * difficultyModifier)}
 * 只在 {@code spawnReason != CONVERSION} 时执行（{@code if_acmpeq 58}），故本感染路径**跳过**该随机写入——
 * 关闭 index=2 后由本类回调 HEAD 初始化接收者为 true，不被源值覆盖，也不由该随机覆盖。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionSourceEquipmentMixin {
	/**
	 * S1-019：仅改 {@code convertVillagerToZombieVillager} 内 {@code ConversionParams.single(villager, keepEquipment, preserveCanPickUpLoot)}
	 * 的 {@code keepEquipment} 实参（index=1）为 {@code false}。
	 */
	@ModifyArg(
			method = "convertVillagerToZombieVillager(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/ConversionParams;single(Lnet/minecraft/world/entity/Mob;ZZ)Lnet/minecraft/world/entity/ConversionParams;"
			),
			index = 1
	)
	private boolean mite$disableSourceEquipmentTransfer(boolean keepEquipment) {
		return false; // canonical 无源装备转移
	}

	/**
	 * S1-040：仅改同一调用的 {@code preserveCanPickUpLoot} 实参（index=2）为 {@code false}，关闭
	 * {@code ConversionType.convertCommon:168-183} 的源拾取标志复制。接收者由独立初始化写 true（tw:274）、不改 finalizeSpawn 随机。
	 */
	@ModifyArg(
			method = "convertVillagerToZombieVillager(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/ConversionParams;single(Lnet/minecraft/world/entity/Mob;ZZ)Lnet/minecraft/world/entity/ConversionParams;"
			),
			index = 2
	)
	private boolean mite$disableSourceLootTransfer(boolean preserveCanPickUpLoot) {
		return false; // canonical 无源拾取标志继承
	}

	/** tw.a(oi):274 initializes the new zombie's own pickup flag unconditionally. */
	@Inject(method = "lambda$convertVillagerToZombieVillager$0(Lnet/minecraft/world/entity/npc/villager/Villager;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;)V", at = @At("HEAD"))
	private void mite$initializeReceiverPickup(Villager source, ServerLevel level, ZombieVillager receiver, CallbackInfo ci) {
		receiver.setCanPickUpLoot(true);
	}
}
