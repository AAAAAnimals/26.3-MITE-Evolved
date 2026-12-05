package com.mite.mixin;

import com.mite.content.R196PushOutOfBlocks;
import com.mite.player.MiteXpOwner;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * MITE R196 经验球（oa.java = EntityXPOrb）语义还原。
 *
 * <p>承载三处 canonical 合同：
 * <ul>
 * <li>归属：玩家死亡掉落的经验球只归该玩家（oa.java:200-203、of.java:271-275），归属名存盘键为 canonical 的
 * {@code player_this_belongs_to}（oa.java:172-173 / 186-187）；</li>
 * <li>磁吸：竖直锚点 playerY + uf.f()（潜行 -0.1185 / 否则 0.12）、归一化向量与 (1-len)^2 衰减
 * （oa.java:100-112）、扫描门 {@code g < a - 20 + entityId%100} 与主人名优先目标查找（oa.java:84-98）；</li>
 * <li>物理：重力/满岩浆/移动/摩擦/落地/寿命整段按 oa.java:66-136 顺序执行，替换 26.3 的现代经验球物理
 * （水中浮力、岩浆 4 次随机数、每 tick 重选目标、合并扫描、眼高/2、落地 -fallSpeed*0.4 反弹）。</li>
 * </ul>
 */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbOwnerMixin {
	/** R196 oa.player_this_belongs_to：归属玩家名（存盘）。 */
	@Unique
	private String mite$ownerName;

	/** R196 oa.f：当前磁吸目标（不存盘）。 */
	@Unique
	private Player mite$magnetTarget;

	/** R196 oa.a：本实体已完成的 tick 计数（不存盘，仅用于扫描相位）。 */
	@Unique
	private int mite$tickCounter;

	/** R196 oa.g：上次选目标时的 oa.a（不存盘）。 */
	@Unique
	private int mite$scanTick;

	/** R196 oa.c：拾取延迟（不存盘；R196 全链路只在 l_ 递减，恒为 0）。 */
	@Unique
	private int mite$pickupDelay;

	/** 26.3 对应 oa.b（Age，存盘；由宿主 NBT 读写）。 */
	@Shadow
	private int age;

	@Inject(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;I)V", at = @At("RETURN"))
	private void mite$tagNewDeathOrb(Level level, Vec3 pos, Vec3 roughly, int value, CallbackInfo ci) {
		UUID owner = MiteXpOwner.CURRENT.get();
		if (owner == null) return;
		Player ownerPlayer = level.getPlayerByUUID(owner);
		if (ownerPlayer == null) return;
		// of:271-275: only this newly created death orb, never nearby existing orbs.
		this.mite$ownerName = ownerPlayer.getScoreboardName();
		this.age = -18000; // normal expiry at 6000 => 24000 remaining ticks.
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveOwner(ValueOutput output, CallbackInfo ci) {
		// oa.java:172-173：player_this_belongs_to 仅在非 null 时写入。
		if (this.mite$ownerName != null) {
			output.putString("player_this_belongs_to", this.mite$ownerName);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadOwner(ValueInput input, CallbackInfo ci) {
		// oa:186-187 loads directly: missing => null; an explicitly stored empty string stays empty.
		this.mite$ownerName = input.getString("player_this_belongs_to").orElse(null);
	}

	/**
	 * oa.l_()（oa.java:66-136）整段替换。
	 *
	 * <p>注入点取 {@code super.tick()} 之后：宿主 tick 的第一段（oa 无对应物的 baseTick：传送门、虚空、
	 * 着火计时、首 tick 标记）照旧执行，物理段整体由本方法接管。
	 */
	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V", shift = At.Shift.AFTER), cancellable = true)
	private void mite$r196Tick(CallbackInfo ci) {
		ExperienceOrb self = (ExperienceOrb) (Object) this;
		Level level = self.level();

		// oa.java:69-71：if (c > 0) c--。
		if (this.mite$pickupDelay > 0) {
			this.mite$pickupDelay--;
		}

		// oa.java:76：motionY -= 0.03F（R196 经验球无水中浮力分支）。
		Vec3 motion = self.getDeltaMovement();
		double mvx = motion.x;
		double mvy = motion.y - 0.03F;
		double mvz = motion.z;

		// oa.java:77-81：足部方块为「满岩浆」时 my=0、mx/mz*=0.95F。
		// 26.3 映射：apc.java:426-432 的 metadata==0 整格岩浆 == FluidState.isFull()
		// （FluidState.java:68-70，amount==8）；1.6.4 流动岩浆 metadata 非 0 属半格，同样排除。
		BlockPos feet = BlockPos.containing(self.getX(), self.getY(), self.getZ());
		FluidState feetFluid = level.getFluidState(feet);

		if (feetFluid.is(FluidTags.LAVA) && feetFluid.isFull()) {
			mvy = 0.0;
			mvx *= 0.95F;
			mvz *= 0.95F;
		}

		// oa.java:83：pushOutOfBlocks()。26.3 宿主无对应实现（Entity 仅 isInWall，语义不同），
		// 由 R196PushOutOfBlocks.push 逐条移植 canonical nn:2231-2322：nn:2280 先取一次
		// Math.random 作索引起点（不消耗 world.random），nn:2283-2289 每轮 range += 0.001F
		// 后连续抽 3 个 RNG.double_1[++index & 32767]，抽取顺序与 canonical 一致；
		// canonical oa.l_ 忽略返回值，这里同样只调用。
		R196PushOutOfBlocks.push(self);

		// oa.java:84-98：目标重选门与主人名优先。
		double magnetRange = 8.0;

		if (this.mite$scanTick < this.mite$tickCounter - 20 + self.getId() % 100) {
			if (this.mite$ownerName != null) {
				for (Player candidate : level.players()) {
					if (this.mite$ownerName.equals(candidate.getScoreboardName())) {
						this.mite$magnetTarget = candidate;
						break;
					}
				}
			} else if (this.mite$magnetTarget == null
					|| this.mite$magnetTarget.distanceToSqr(self) > magnetRange * magnetRange) {
				this.mite$magnetTarget = mite$closestPlayer(level, self, magnetRange);
			}

			this.mite$scanTick = this.mite$tickCounter;
		}

		// oa.java:100-112：竖直锚点为玩家 y + uf.f()（1.6.4 EntityPlayer.getEyeHeight，
		// uf.java:1038-1040 = 潜行时 -0.1185F，否则 0.12F —— 注意这不是 1.62 的视高，
		// 26.3 的 getEyeHeight()/2.0 是错锚点）；归一化 + (1-len)^2 * 0.1 衰减。
		Player target = this.mite$magnetTarget;

		if (target != null) {
			double dx = (target.getX() - self.getX()) / magnetRange;
			double dy = (target.getY() + (target.isShiftKeyDown() ? -0.1185F : 0.12F) - self.getY()) / magnetRange;
			double dz = (target.getZ() - self.getZ()) / magnetRange;
			double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
			double power = 1.0 - len;

			if (power > 0.0) {
				power *= power;
				mvx += dx / len * power * 0.1;
				mvy += dy / len * power * 0.1;
				mvz += dz / len * power * 0.1;
			}
		}

		// oa.java:114：nn.d(motion)。nn.java:1151-1158 对「被裁剪轴」把该轴速度清零，与 26.3
		// Entity.move 在 restitution=0 时把碰撞轴速度置 0 等价（Entity.java:841-883）。
		self.setDeltaMovement(mvx, mvy, mvz);
		self.move(MoverType.SELF, self.getDeltaMovement());

		// oa.java:115-128：摩擦与落地回弹。
		Vec3 moved = self.getDeltaMovement();
		double rvx = moved.x;
		double rvy = moved.y;
		double rvz = moved.z;
		float friction = 0.98F;

		if (self.onGround()) {
			friction = 0.58800006F;
			// oa.java:118：下方块取 (floor(u), floor(bb.minY)-1, floor(w))。
			BlockState groundState = level.getBlockState(
					BlockPos.containing(self.getX(), self.getBoundingBox().minY - 1.0, self.getZ()));

			if (!groundState.isAir()) {
				friction = groundState.getBlock().getFriction() * 0.98F;
			}
		}

		rvx *= friction;
		rvy *= 0.98F;
		rvz *= friction;

		if (self.onGround()) {
			rvy *= -0.9F;
		}

		self.setDeltaMovement(rvx, rvy, rvz);

		// oa.java:131-135：a++ / b++ / 寿命 6000。
		this.mite$tickCounter++;
		this.age++;

		if (this.age >= 6000) {
			self.discard();
		}

		ci.cancel();
	}

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void mite$restrictPickup(Player player, CallbackInfo ci) {
		ExperienceOrb self = (ExperienceOrb) (Object) this;

		// R196 oa.b_:196：拾取前先做 for_physical_reach_narrow 窄射线（球心 → 玩家 0.25/0.5/0.75 高度）。
		if (self.level() instanceof ServerLevel level
				&& !com.mite.content.MiteRaycast.canRaycastToEntityNarrow(level, self.getBoundingBox().getCenter(),
						player)) {
			ci.cancel();
			return;
		}

		// oa.java:200：c == 0 才可拾取。
		if (this.mite$pickupDelay != 0) {
			ci.cancel();
			return;
		}

		// oa.java:201：归属名不符则不可拾取。
		if (this.mite$ownerName != null && !this.mite$ownerName.equals(player.getScoreboardName())) {
			ci.cancel();
		}
	}

	/** abw.java:4927-4945 getClosestPlayer(x,y,z,8.0,must_be_alive=true) 的忠实移植。 */
	@Unique
	private static Player mite$closestPlayer(Level level, ExperienceOrb self, double maxDistance) {
		double bestDistanceSqr = -1.0;
		Player best = null;

		for (Player candidate : level.players()) {
			// R196 只排除幽灵/Dedicated_Server 与竞技场玩家；26.3 无对应物，改由存活判定承担。
			if (candidate.isSpectator() || candidate.isDeadOrDying() || candidate.getHealth() <= 0.0F) {
				continue;
			}

			double distanceSqr = candidate.distanceToSqr(self.getX(), self.getY(), self.getZ());

			if ((maxDistance < 0.0 || distanceSqr < maxDistance * maxDistance)
					&& (bestDistanceSqr == -1.0 || distanceSqr < bestDistanceSqr)) {
				bestDistanceSqr = distanceSqr;
				best = candidate;
			}
		}

		return best;
	}
}
