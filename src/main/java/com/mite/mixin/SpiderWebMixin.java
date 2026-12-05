package com.mite.mixin;

import com.mite.content.MiteAttachments;
import com.mite.content.MiteDemonSpider;
import com.mite.content.MiteProjectileFlight;
import com.mite.content.MiteRaycast;
import com.mite.content.MiteRaycastCollision;
import com.mite.content.MiteRaycastPolicies;
import com.mite.content.MiteThrownWeb;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R178.4：蜘蛛会时不时向附近对手投掷蜘蛛网。出处：{@code EntityArachnid.java}。
 *
 * <ul>
 *   <li>新生蜘蛛携带 {@code nextInt(4)} 张网；普通蜘蛛再减 1；相位蜘蛛不携带网（EntityArachnid.java:7）。</li>
 *   <li>剩余网数通过 Fabric 附加数据持久化（EntityArachnid.java:28-36 的 num_webs 存档）。</li>
 *   <li>仅洞穴蜘蛛与恶魔蜘蛛为 200 tick，其余 500 tick（EntityArachnid.java:54-55）。</li>
 *   <li>恶魔蜘蛛或着火的蜘蛛投出的网本身着火 10 秒（EntityArachnid.java:103-104）。</li>
 * </ul>
 */
@Mixin(Spider.class)
public class SpiderWebMixin {
	/**
	 * R196 {@code EntityArachnid:7-12}：网数在**构造期**（仅服务端）抽取 {@code nextInt(4)}——
	 * 此前端口按需（首次访问附加数据时）抽取，随机序列位置与 R196 不同。
	 */
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
	private void mite$initWebs(CallbackInfo ci) {
		Spider self = (Spider) (Object) this;

		if (!self.level().isClientSide()) {
			self.setAttached(MiteAttachments.NUM_WEBS, mite$initialWebs(self));
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$throwWeb(CallbackInfo ci) {
		Spider self = (Spider) (Object) this;

		if (self.level().isClientSide()) {
			return;
		}

		int numWebs = self.getAttachedOrCreate(MiteAttachments.NUM_WEBS, () -> mite$initialWebs(self));

		if (numWebs <= 0) {
			return;
		}

		int interval = mite$fastThrower(self) ? 200 : 500;

		if ((self.tickCount + self.getId() * 47) % interval != 0) {
			return;
		}

		LivingEntity target = self.getTarget();

		if (target == null || self.distanceTo(target) > 8.0F) {
			return;
		}

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		// R196 EntityArachnid:67-89：眼 → 目标眼 方块射线（`setForThrownWeb(null)` = for_selection_hit_liquids）；
		// 若被方块挡下，则以「目标脚 + 0.25 高度」为终点重试；仍无方块碰撞 → 实体射线（originator = self）
		// 取最近命中，仅当命中实体 == 目标才投网。
		Vec3 eye = self.getEyePosition();
		Vec3 targetEye = target.getEyePosition();
		MiteRaycastCollision blockHit = MiteRaycast.performVsBlocks(level, eye, targetEye,
				MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS, null);
		Vec3 limit = targetEye;

		if (blockHit != null) {
			limit = MiteRaycast.footPosPlusFractionOfHeight(target, 0.25F);
			blockHit = MiteRaycast.performVsBlocks(level, eye, limit, MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS,
					null);
		}

		if (blockHit != null) {
			return;
		}

		MiteRaycastCollision entityHit = MiteRaycast.nearestEntityCollision(level, self, eye, limit,
				MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS);

		if (entityHit == null || entityHit.entityHit() != target) {
			return;
		}

		MiteThrownWeb web = new MiteThrownWeb(self.level(), self);

		// R196 uq(world,owner) 构造器（uq:40-42 + :60）：初速 = 投掷者视线 ×0.8，散布 nextGaussian*0.0075*wander
		// （`c(this.x,this.y,this.z,0.8F,wander)`，**消费 3 次高斯**；随后被 EntityArachnid:100 的 c(...) 覆盖）。
		MiteProjectileFlight.r196Launch(web, self.getViewVector(1.0F), 0.8F,
				MiteProjectileFlight.r196ThrowerWander(self));

		float lead = 10.0F;
		double dx = com.mite.content.MiteR196Prediction.predictedX(target, lead) - self.getX();
		// R196 EntityArachnid:97：var6 = target.v + target.f() - 1.1F - var3.v（var3.v = 投掷者 eyeY - 0.1）。
		double dy = target.getEyeY() - 1.1 - (self.getEyeY() - 0.1);
		double dz = com.mite.content.MiteR196Prediction.predictedZ(target, lead) - self.getZ();
		double horizontal = Math.sqrt(dx * dx + dz * dz);

		// R196 EntityArachnid:100 var3.c(var4, var6+var10, var8, 0.8F, 0.0F)：归一 + 3× nextGaussian*0.0075*0（仍消费）×0.8。
		MiteProjectileFlight.r196Launch(web, new Vec3(dx, dy + horizontal * 0.2, dz), 0.8F, 0.0F);

		if (self instanceof MiteDemonSpider || self.isOnFire()) {
			// EntityArachnid.java:104 —— 网本身着火 10 秒（标准着火状态，随实体存档/同步）。
			web.igniteForSeconds(10.0F);
		}

		self.level().addFreshEntity(web);
		// R196 EntityArachnid:101：`random.bow`（弓射击音），音量 1、音调 1/(rand*0.4+0.8)。
		self.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (self.getRandom().nextFloat() * 0.4F + 0.8F));
		self.setAttached(MiteAttachments.NUM_WEBS, numWebs - 1);
	}

	/** EntityArachnid.java:7-12。 */
	private static int mite$initialWebs(Spider self) {
		return com.mite.content.MiteSpiderWebs.initialWebs(self);
	}

	/** EntityArachnid.java:54-55（实现移至 com.mite.content.MiteSpiderWebs）。 */
	private static boolean mite$fastThrower(Spider self) {
		return com.mite.content.MiteSpiderWebs.fastThrower(self);
	}

}
