package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ReputationEventHandler;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 关闭治愈**现代声望新增**（S1-031，明确代码授权）。仅本治愈回调。
 *
 * <p>canonical 治愈奖励为 `tw.bW → ub.bX()` 置 `bz` → `ub.bk` 延后修改**村庄声望表已有键**：
 * `rj.b(5):391-395`（只遍历 `rj.j` 现有键）→ `rj.a(String,int):304-309`（int 加 5 后 clamp [-30,10]）；
 * **不是**现代启动者 gossip（`+20`/`+25`）。原村庄 +5 奖励在现代**仍缺等价载体**（未完成）。
 *
 * <p>现代 `ZombieVillager.finishConversion:258-263` 在启动者非空时调用
 * `level.onReputationEvent(ReputationEventType.ZOMBIE_VILLAGER_CURED, player, villager)`
 * → `ServerLevel.onReputationEvent:1697-1698` → `Villager.onReputationEventFrom:865-881`
 * → `gossips.add(player, MAJOR_POSITIVE, 20)` + `MINOR_POSITIVE, 25`。
 *
 * <p><b>本 Mixin</b>仅在该回调内把该调用 `@Redirect` 为**空操作**：不调用原方法、不改全局事件处理、
 * **不清历史 gossip**、**不替换为假 +5**、**不读写 `conversionStarter`**。保留 `CURED_ZOMBIE_VILLAGER` 进度触发、
 * 其它 `TRADE`/`VILLAGER_HURT`/`VILLAGER_KILLED` 声望事件、初始化/元数据/装备抑制/反胃与音效。
 *
 * <p>字节码（javap 实证）：治愈 lambda `lambda$finishConversion$0(ServerLevel,Villager)V` 内**恰一次**
 * `198: invokevirtual #744 // ServerLevel.onReputationEvent:(Lnet/minecraft/world/entity/ai/village/ReputationEventType;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/ReputationEventHandler;)V`。
 *
 * <p><b>边界</b>：在线启动者成功治愈不再新增 20/25 与本次即时价格刷新；离线/无启动者原本门不变；创建 `null` 不进入回调；
 * 异常按发生位置传播（本 Mixin 不新增 catch/finally/回滚）；已有 gossip 保留，其它来源仍可影响价格。
 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerCureReputationMixin {
	/**
	 * 仅治愈回调内的 `ServerLevel.onReputationEvent(...)`：空操作（不新增现代声望）。
	 */
	@Redirect(
			method = "lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerLevel;onReputationEvent(Lnet/minecraft/world/entity/ai/village/ReputationEventType;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/ReputationEventHandler;)V"
			)
	)
	private void mite$suppressCureModernReputation(ServerLevel self, ReputationEventType type, Entity source, ReputationEventHandler target) {
		// 不调用原方法、不改全局、不清历史 gossip、不替换假 +5、不读写 conversionStarter。
	}
}
