package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 僵尸感染村民成功时「清空攻击者装备」（S1-015，明确代码授权）。
 *
 * <p>canonical {@code tw.a(of):239-268}（击杀实体回调，感染成功分支）：
 * <pre>
 * tw var2 = new tw(this.q);                       // 251 新僵尸
 * var2.j(par1EntityLivingBase);                   // 252 定位
 * this.q.e(par1EntityLivingBase);                 // 253 移除村民
 * var2.a((oi)null);                               // 254 新僵尸 finalizeSpawn（LivingData）
 * for (int i = 0; i &lt; 5; i++) {                    // 256
 *    this.c(i, null);                             // 257 ← 清空「攻击者 this」br[0..4]
 * }
 * var2.setVillager(true, ((ub)par1EntityLivingBase).bT());  // 260 新僵尸职业赋值
 * ...
 * </pre>
 * 原 JAR 字节码证据（{@code 1.6.4-MITE.jar}，{@code javap -p -c tw}）：
 * <pre>
 *  97: aload_0                                    // ← 接收者 = this（攻击者），非 var2(aload_2)
 *  98: iload_3                                    // i
 *  99: aconst_null
 * 100: invokevirtual c:(ILye;)V                    // this.c(i, null)
 * </pre>
 * {@code og.c:955-956} = {@code br[par1] = par2ItemStack}；{@code og:936-951} 确认
 * {@code br[0]}=手持、{@code o(int)=br[par1+1]}（护甲 0..3）。故清理 <b>攻击者主手 + 四护甲</b>，无掉落。
 *
 * <p><b>现代等价点</b>：{@code Zombie.convertVillagerToZombieVillager:233-252} 的
 * {@code villager.convertTo(...)} 回调（synthetic {@code lambda$convertVillagerToZombieVillager$0(Villager,ServerLevel,ZombieVillager)}，
 * {@code this}=攻击者）内：先 {@code zombie.finalizeSpawn(...)}（等价 254），随后 {@code zombie.setVillagerData(...)}（等价 260 职业）。
 * 在 {@code setVillagerData} 调用点用 {@link WrapOperation} 包裹：<b>先清空攻击者、再执行原职业赋值</b>——
 * 顺序等价 canonical「finalizeSpawn 后、职业赋值前」。该方法仅被 {@code Zombie.killedEntity:407} 调用（全量检索确认唯一调用者），
 * 故范围限于击杀感染路径。转换失败时不进入回调 → 不清理。
 *
 * <p><b>范围限定</b>：只清攻击者 {@code MAINHAND}+{@code FEET/LEGS/CHEST/HEAD}；<b>不清</b> OFFHAND/BODY/SADDLE，
 * <b>不清</b>新僵尸村民装备，<b>不产生掉落</b>，不改工具门/难度概率/随机。
 *
 * <p><b>S1-015-R1</b>：清理改用 {@code EntityEquipment.set} 直接写容器（经 {@link LivingEntityEquipmentAccessor} 访问
 * {@code protected equipment}），避免 {@code LivingEntity.setItemSlot:2277-2278 → onEquipItem:692-716} 的
 * {@code GameEvent.UNEQUIP} 副作用；注入点、五槽顺序、工具门/概率不变。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionAttackerEquipmentMixin {
	/**
	 * canonical {@code tw.a:256-258}：感染成功、新僵尸 finalizeSpawn 之后、职业赋值之前，清空攻击者五槽。
	 */
	@WrapOperation(
			method = "lambda$convertVillagerToZombieVillager$0(Lnet/minecraft/world/entity/npc/villager/Villager;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;setVillagerData(Lnet/minecraft/world/entity/npc/villager/VillagerData;)V"
			)
	)
	private void mite$clearAttackerEquipmentBeforeProfession(ZombieVillager zombieVillager, VillagerData villagerData, Operation<Void> original) {
		// canonical 257：this.c(i, null)（this = 攻击者；此 lambda 的 aload_0 即攻击者）
		mite$clearAttackerEquipment((Zombie) (Object) this);
		// 之后执行原职业赋值（canonical 260），保持顺序。
		original.call(zombieVillager, villagerData);
	}

	/**
	 * canonical {@code og.c:955-956} {@code br[par1] = null} 的现代等价：攻击者主手 + 四护甲清空。
	 *
	 * <p>S1-015-R1：改用 {@link EntityEquipment#set} 经 {@link LivingEntityEquipmentAccessor} **直接写容器**
	 * （{@code EntityEquipment.set:31-33} 仅 {@code Map.put}），避免
	 * {@code LivingEntity.setItemSlot:2277-2278 → onEquipItem:692-716} 的副作用
	 * （服务端非首次 tick、旧新不同且 {@code doesEmitEquipEvent} 默认 true 时发 {@code GameEvent.UNEQUIP}）。
	 * 容器直接改动仍由 {@code detectEquipmentUpdates:2934}（{@code tick:2779} 调用）差异检测
	 * 完成客户端同步（{@code ClientboundSetEquipmentPacket}）与属性更新。不含副手/其它现代槽、无掉落。
	 */
	private static void mite$clearAttackerEquipment(Zombie attacker) {
		EntityEquipment equipment = ((LivingEntityEquipmentAccessor) attacker).mite$getEquipment();
		equipment.set(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // canonical br[0]（手持）
		equipment.set(EquipmentSlot.FEET, ItemStack.EMPTY);     // canonical br[1]（护甲 0）
		equipment.set(EquipmentSlot.LEGS, ItemStack.EMPTY);     // canonical br[2]（护甲 1）
		equipment.set(EquipmentSlot.CHEST, ItemStack.EMPTY);    // canonical br[3]（护甲 2）
		equipment.set(EquipmentSlot.HEAD, ItemStack.EMPTY);     // canonical br[4]（护甲 3）
	}
}
