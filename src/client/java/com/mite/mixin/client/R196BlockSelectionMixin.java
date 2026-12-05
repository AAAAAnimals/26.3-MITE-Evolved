package com.mite.mixin.client;

import com.mite.content.MiteRaycast;
import com.mite.content.MiteRaycastCollision;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #40 客户端视觉 · **方块选择 UI 主链**（canonical {@code uf.getSelectedObject:2188-2206}）。
 *
 * <p>R196 每帧选择射线 = {@code new Raycast(player, partial_tick, 16.0).setPolicies(for_selection(hit_liquids))
 * .setForPlayerSelection().performVsBlocksAndEntities()}，**射线长度恒 16.0**，reach 由
 * {@code getNearestCollisionReachableByObserver} / {@code canReachEntity} 的 {@code getReach(context, entityHit)}
 * **逐命中**过滤。现代 {@code Entity.pick(range, partialTick, withLiquids):2058-2063} 用
 * {@code Level.clip(ClipContext.Block.OUTLINE, Fluid.NONE)}，长度 = {@code blockInteractionRange}（**属性**，与 R196 不同源）。
 *
 * <p>本注入在 {@code LocalPlayer.pick(Entity,double,double,float)} **整段取代**现代的两段式选择：用 R196 的
 * 同一条 {@code for_selection} 16.0 射线跑方块段 + 实体段，再经 {@code MiteRaycast.nearestCollision}
 * （= R196 {@code getNearestCollision:472-490}，**含 {@code calcEntityBiasMethod2:458-470} 偏置**）取整体最近，
 * 最后复刻现代 {@code filterHitResult} 用 {@code blockInteractionRange}/{@code entityInteractionRange}（**IGNORE_LIQUIDS**、
 * 眼位按 {@code partial_tick} 插值）裁剪 —— 而 {@code PlayerReachMixin} 已把这两个 range 映射为 R196
 * {@code 2.75 + 加成}（创造 5.0）⇒ **reach 裁剪与 R196 同源**，未被绕过。
 *
 * <p><b>实参依据（三条独立路径互证 {@code hit_liquids=false}）</b>：{@code bfe.a(float):220}（每帧悬停，
 * {@code getSelectedObject(partial_tick, false)}）/ {@code bfl.a(...):325}（高亮）/ {@code ka:873}（服务端权威右击校验
 * {@code getSelectedObject(packet.partial_tick, false, false, null)}）。**注**：`atv:1131/1601` 是**开发模式/调试键**
 * 路径（非主链），不可作依据（见 `tasks/40-BLOCK-SELECTION-UI-EVIDENCE-20261014.md` §6）。
 *
 * <p><b>登记（差异）</b>：
 * <ul>
 *   <li>R196 门 {@code isZevimrgvInTournament()}（{@code uf:2727-2729} = {@code is.isTournament() && isZevimrgv()}）
 *       = **比赛系统**（#42 禁移植）⇒ 端口恒 false，无需门（登记）；</li>
 *   <li>β 级差：R196 逐上下文 {@code getReach} 与端口 {@code filterHitResult} 的度量（射线→命中点 vs 眼→AABB）不同（既有登记）。</li>
 * </ul>
 */
@Mixin(LocalPlayer.class)
public class R196BlockSelectionMixin {
	/** canonical {@code uf:2201}：{@code reach_distance_limit = 16.0}（常量，非属性/非配置）。 */
	private static final double R196_SELECTION_REACH = 16.0;

	/**
	 * canonical {@code uf:2195}：{@code !inBed() && !isGhost() && !isZevimrgvInTournament()} 才做选择射线，
	 * 否则 {@code getSelectedObject} 返回 {@code null}（方块与实体**都**无目标）。
	 *
	 * <p>注入点 = 现代 {@code Minecraft.objectMouseOver} 的唯一生产者
	 * {@code LocalPlayer.raycastHitResult(float,Entity)}（{@code mc-26.3-src LocalPlayer.java:1229-1247}；
	 * 调用点 {@code Minecraft.java:3104 this.hitResult = this.player.raycastHitResult(partialTicks, cameraEntity)}）
	 * ⇒ 在**外**层门住，连物品 {@code ATTACK_RANGE} 分支（{@code :1234-1238}）一并抑制（R196 是整条选择链为 null）。
	 *
	 * <p>映射：{@code inBed()}（{@code uf:1523-1525} = 床位存在且为床方块）↔ 现代 {@code Player.isSleeping()}；
	 * {@code isGhost()}（{@code uf:2253-2260} = 用户名等于 {@code "Dedicated_Server"}，一次性缓存）
	 * ↔ {@code getGameProfile().name()} 同名比较（忠实保留该 dev 伪玩家门）。
	 */
	@Inject(method = "raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196SelectionGate(float partialTicks, Entity cameraEntity, CallbackInfoReturnable<HitResult> cir) {
		LocalPlayer self = (LocalPlayer) (Object) this;

		if (self.isSleeping() || mite$r196IsGhost(self)) {
			cir.setReturnValue(BlockHitResult.miss(self.getEyePosition(partialTicks), Direction.UP, self.blockPosition()));
		}
	}

	/** canonical {@code uf.isGhost():2253-2260}：{@code username == "Dedicated_Server"}（{@code uf.bu} = 用户名）。 */
	private static boolean mite$r196IsGhost(Player player) {
		return "Dedicated_Server".equals(player.getGameProfile().name());
	}

	/**
	 * canonical {@code uf.getSelectedObject:2188-2206} + {@code Raycast.getNearestCollision:472-490}：
	 * R196 方块与实体是**同一条** 16.0 {@code performVsBlocksAndEntities} 射线，整体最近由
	 * 「方块/实体最近 + {@code calcEntityBiasMethod2:458-470} 偏置」决定，再按观察者伸手裁剪。
	 *
	 * <p>现代 {@code LocalPlayer.pick:1249-1268} 把方块段（{@code Entity.pick}）与实体段
	 * （{@code ProjectileUtil.getEntityHitResult}，搜索盒 {@code inflate(1,1,1)}、距离 = reach 属性、**按原始距离**比较）
	 * 拆成两段且**不带** R196 实体偏置 ⇒ 本注入在 {@code pick} **整段取代**（HEAD + cancel）：
	 * <ol>
	 *   <li>方块段 = {@code MiteRaycast.forBlockSelection(..., false)}（R196 {@code for_selection} 射线，长 16.0、眼位按 {@code partialTicks} 插值）；</li>
	 *   <li>实体段 = {@code MiteRaycast.nearestEntityCollision(..., forSelection(false))}（**同一条 16.0 射线**，R196 最近实体，命中点取 {@code intercept}）；</li>
	 *   <li>整体最近 = {@code MiteRaycast.nearestCollision(...)}（R196 {@code getNearestCollision:472-490}，**含 {@code calcEntityBiasMethod2} 偏置** —— 修正旧残留）；</li>
	 *   <li>reach 裁剪 = 复刻现代 {@code filterHitResult:1270-1279}（逐上下文 {@code blockInteractionRange}/{@code entityInteractionRange}，由 {@code PlayerReachMixin} 映射为 R196 值）。</li>
	 * </ol>
	 *
	 * <p><b>登记</b>：{@code partialTicks} 用于眼位/视向量插值（R196 同）；R196 逐上下文 {@code getReach} 与端口 {@code filterHitResult} 度量不同（既有 β 级差）。
	 */
	@Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
			at = @At("HEAD"), cancellable = true)
	private static void mite$r196SelectionPick(Entity cameraEntity, double blockInteractionRange,
			double entityInteractionRange, float partialTicks, CallbackInfoReturnable<HitResult> cir) {
		Vec3 from = cameraEntity.getEyePosition(partialTicks);
		Vec3 to = from.add(cameraEntity.getViewVector(partialTicks).scale(R196_SELECTION_REACH));   // uf:2201：reach_distance_limit = 16.0
		MiteRaycastCollision blockCollision = MiteRaycast.forBlockSelection(cameraEntity.level(), from, to, false);
		MiteRaycastCollision entityCollision = MiteRaycast.nearestEntityCollision(cameraEntity.level(), cameraEntity,
				from, to, MiteRaycastPolicies.forSelection(false)); // canonical hit_liquids=false
		MiteRaycastCollision nearest = MiteRaycast.nearestCollision(cameraEntity.level(), cameraEntity, from, to,
				blockCollision, entityCollision);                    // Raycast:472-490（含 calcEntityBiasMethod2）

		nearest = MiteRaycast.getNearestCollisionReachableByObserver(cameraEntity.level(), cameraEntity, from, to,
				nearest, null, partialTicks);
		if (nearest != null && nearest.entityHit() != null) {
			cir.setReturnValue(new EntityHitResult(nearest.entityHit(), nearest.positionHit()));
		} else if (nearest != null && nearest.blockHit() != null) {
			Direction face = nearest.faceHit() != null ? nearest.faceHit()
					: Direction.getApproximateNearest(from.x - to.x, from.y - to.y, from.z - to.z);
			cir.setReturnValue(new BlockHitResult(nearest.positionHit(), face, nearest.blockHit(), false));
		} else {
			cir.setReturnValue(BlockHitResult.miss(to,
					Direction.getApproximateNearest(to.x - from.x, to.y - from.y, to.z - from.z), BlockPos.containing(to)));
		}
	}

	// （R196 实体段 + 整体最近仲裁已并入上面的 mite$r196SelectionPick —— Raycast:472-490 calcEntityBiasMethod2 偏置已接。）
}
