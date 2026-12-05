package com.mite.mixin;

import com.mite.content.MiteAttachments;
import com.mite.content.MiteSpawnBlockLifetime;
import com.mite.content.MiteWorldGenSpawning;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NF-001：R196 刷怪块寿命计数的**写入点**——{@code og.java:1507-1511}
 * （{@code EntityLivingBase.a(nb)} 的 EntityMob 覆写 {@code og.a(nb)}）：
 *
 * <pre>
 * 1509: if (this.aT &gt; 0 &amp;&amp; !this.q.I &amp;&amp; this.came_from_spawn_block) {
 * 1510:    api.incrementSpawnsKilled(this.q, this.spawn_block_x, this.spawn_block_y, this.spawn_block_z);
 * 1511: }
 * </pre>
 *
 * <ul>
 *   <li>{@code this.aT} = {@code of.java:840/846} 被玩家（或驯服狼主人）打中时置 {@code 100}、
 *       {@code of.java:231-232} 每 tick 递减的「最近被玩家伤害」计时器；26.3 的等价物是
 *       {@code LivingEntity.lastHurtByPlayerMemoryTime}（{@code LivingEntity.java:246}
 *       声明、{@code :484-487} 递减、{@code :1368/1371} 以 {@code 100} 重置）。本包以
 *       {@code @Shadow} 直接读同名语义字段（{@code > 0} ⇔ canonical {@code aT > 0}）。</li>
 *   <li>{@code !this.q.I} = 服务端；本包在 {@code die} 头只处理 {@code ServerLevel}。</li>
 *   <li>{@code came_from_spawn_block} = 由刷怪块生成（{@code og:1499-1505 setSpawnBlock} 同时
 *       置两个布尔并记录方块坐标）；端口以持久化附加数据
 *       {@link MiteAttachments#SPAWNER_ORIGIN}（{@code BlockPos}）承载，写入点
 *       {@code R196BlazeMixin.java:76}，非空即等价于 {@code came_from_spawn_block}。</li>
 *   <li>{@code api.incrementSpawnsKilled(world, x, y, z)} 的方块存在性/上限判断在
 *       {@link MiteSpawnBlockLifetime#incrementSpawnsKilled} 内实现（{@code api.java:24-31}）。</li>
 * </ul>
 *
 * <p>注入点说明：canonical 的覆写在 {@code og}（EntityMob）上，但 {@code die} 声明在
 * {@code LivingEntity.java:1458}（26.3 的 {@code Mob} 未覆写），故 {@code @Mixin} 目标取
 * {@code LivingEntity}，再用 {@code instanceof Mob} 把作用域精确收回到 canonical 的
 * EntityMob 范围（玩家不是 {@code Mob}，本来也没有 {@code came_from_spawn_block}）。</p>
 *
 * <p>时序：{@code die} 头先于掉落/经验/移除，且此时 {@code lastHurtByPlayerMemoryTime} 尚未
 * 被死亡流程清零（26.3 只在 tick 递减），与 canonical {@code og:1509} 在 {@code super.a(...)}
 * 之前的顺序一致。</p>
 */
@Mixin(LivingEntity.class)
public abstract class R196SpawnBlockKillCounterMixin {
	@Shadow
	protected int lastHurtByPlayerMemoryTime;

	@Inject(method = "die", at = @At("HEAD"))
	private void mite$r196CountSpawnBlockKill(DamageSource source, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (!(self instanceof Mob mob) || !MiteWorldGenSpawning.countsForR196SpawnerLifetime(mob)) {
			return; // MITE 15-kill lifetime tracks hostile EntityMob carriers, not passive animals.
		}
		if (!(self.level() instanceof ServerLevel level)) {
			return; // og:1509 !this.q.I
		}
		BlockPos origin = self.getAttached(MiteAttachments.SPAWNER_ORIGIN);
		if (origin == null) {
			return; // og:1509 this.came_from_spawn_block
		}
		if (this.lastHurtByPlayerMemoryTime <= 0) {
			return; // og:1509 this.aT > 0（= of:840/846 的 100 tick 计时）
		}
		MiteSpawnBlockLifetime.incrementSpawnsKilled(level, origin); // og:1510
	}
}
