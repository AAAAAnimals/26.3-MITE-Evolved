package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * MITE 相位蜘蛛（R196 {@code EntityPhaseSpider extends EntityWoodSpider}）。
 *
 * <ul>
 *   <li>{@code :5-10} {@code max_num_evasions = num_evasions = nextInt(3)+2}（2..4），NBT 持久（byte）。</li>
 *   <li>{@code c():33-55}：每 100 tick 若 {@code num < max} 则 +1；移动且有目标时每 10 tick 1/3 概率沿路径瞬移
 *       （路径点 +1..4、距离²>3）。</li>
 *   <li>{@code tryTeleportTo:57-106}：目标点为空气 → 向下找实心面 → 上方非实心非液体 → 包围盒无碰撞无液体 →
 *       粒子 + {@code mob.endermen.portal} + 位移。实心判定 canonical = {@code abw.isBlockSolid:6160-6161}
 *       → {@code aqz.isBlockSolid:2226-2232} → {@code block.isSolid(access,x,y,z)}（{@code aqz:2234-2240}）
 *       ⇒ 已统一走 {@link MiteBlockSolidity}（B01 底座，替代现代 {@code BlockState.isSolid()}）。</li>
 *   <li>{@code attackEntityFrom:157-177}：非 掉落/火/毒 伤害且 {@code num_evasions > 0} → 减一并尝试远离攻击者 3.0 瞬移，
 *       成功则**不受伤害**。</li>
 *   <li>{@code getExperienceValue} ×2。{@code az():13-16} attackDamage 3。</li>
 * </ul>
 *
 * <p><b>登记（未完成）</b>：R196 沿路径瞬移用其自研 {@code alf} 路径；端口以现代 {@code Path} 节点近似；
 * {@code blockFX(particle_trail)} 以现代
 * {@code ParticleTypes.PORTAL} 近似。（毒判定已按其自身伤害类型接入：{@code :254} 用
 * {@link MiteDamageSources#isPoison(net.minecraft.world.damagesource.DamageSource)}，对应 canonical
 * {@code nb.java:18} 的 unblockable poison，不再以 {@code DamageTypes.MAGIC} 近似。）
 */
public class MitePhaseSpider extends MiteWoodSpider {
	private int maxNumEvasions;
	private int numEvasions;

	public MitePhaseSpider(EntityType<? extends Spider> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196

		if (level != null && !level.isClientSide()) {
			this.maxNumEvasions = this.numEvasions = this.getRandom().nextInt(3) + 2;
		}
	}

	@Override
	public EntityType<? extends Spider> getType() {
		return MiteEntities.PHASE_SPIDER;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityPhaseSpider extends EntityWoodSpider.az()：仅 attackDamage 3（maxHealth 6/speed 0.8/followRange 28 承木蜘蛛）。
		return Spider.createAttributes()
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 0.8)
				.add(Attributes.ATTACK_DAMAGE, 3.0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putByte("max_num_evasions", (byte) this.maxNumEvasions);
		output.putByte("num_evasions", (byte) this.numEvasions);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.maxNumEvasions = input.getByteOr("max_num_evasions", (byte) 0);
		this.numEvasions = input.getByteOr("num_evasions", (byte) 0);
	}

	@Override
	public void aiStep() {
		super.aiStep();

		if (!(this.level() instanceof ServerLevel level) || this.getHealth() <= 0.0F) {
			return;
		}

		// R196 c():36 ticks = getTicksExistedWithOffset() = ticksExisted + entityId*47（nn:308-310）。
		int ticks = this.tickCount + this.getId() * 47;

		// R196 c():37-39 每 100 tick 回复一次闪避次数。
		if (this.numEvasions < this.maxNumEvasions && ticks % 100 == 0) {
			this.numEvasions++;
		}

		// R196 c():41-53：`bM() && (getTarget()!=null || fleeing) && ticks%10==0 && nextInt(3)==0`。
		// 端口以「有路径」近似 bM()，并保持 nextInt(3) 的消费位置（无路径时不消耗）。登记：fleeing（无目标逃跑）未建模。
		Path path = this.getNavigation().getPath();

		// AI-A15：fleeing 取自旧 AI goal（of.fleeing，on.bl:42-56 置位）。
		MiteArachnidLegacyAiGoal legacy = this instanceof MiteArachnidAi ai ? ai.mite$arachnidAi() : null;
		boolean fleeing = legacy != null && legacy.isFleeing();

		if (path != null && (this.getTarget() != null || fleeing) && ticks % 10 == 0 && this.getRandom().nextInt(3) == 0) {
			int remaining = path.getNodeCount() - path.getNextNodeIndex();

			if (remaining > 1) {
				int advance = Mth.clamp(this.getRandom().nextInt(remaining), 1, 4);
				Node node = path.getNode(path.getNextNodeIndex() + advance - 1);

				if (node != null && mite$centerDistanceSq(node) > 3.0
						&& this.tryTeleportTo(node.x + 0.5, node.y, node.z + 0.5)) {
					// R196 c():49 path.c(path.e() + advance - 1)：索引前进 advance-1（非固定 +1）。
					for (int i = 0; i < advance - 1 && path.getNextNodeIndex() < path.getNodeCount(); i++) {
						path.advance();
					}
				}
			}
		}
	}

	/** R196 {@code ale.distanceSqTo(entity)}：路径点中心到实体中心的距离平方。 */
	private double mite$centerDistanceSq(Node node) {
		double dx = node.x + 0.5 - this.getX();
		double dy = node.y - this.getY();
		double dz = node.z + 0.5 - this.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	/** R196 {@code tryTeleportTo:57-106}。 */
	public boolean tryTeleportTo(double posX, double posY, double posZ) {
		if (!this.isAlive()) {
			return false;
		}

		ServerLevel level = (ServerLevel) this.level();
		int x = Mth.floor(posX);
		int y = Mth.floor(posY);
		int z = Mth.floor(posZ);

		if (y < 1 || !level.isEmptyBlock(new BlockPos(x, y, z))) {
			return false;
		}

		while (!MiteBlockSolidity.isSolid(level.getBlockState(new BlockPos(x, --y, z)))) {
			if (y < 1) {
				return false;
			}

			posY--;
		}

		y++;

		if (MiteBlockSolidity.isSolid(level.getBlockState(new BlockPos(x, y, z)))
				|| !level.getFluidState(new BlockPos(x, y, z)).isEmpty()) {
			return false;
		}

		AABB box = this.getBoundingBox().move(posX - this.getX(), posY - this.getY(), posZ - this.getZ());

		if (!level.noCollision(this, box) || level.containsAnyLiquid(box)) {
			return false;
		}

		double distance = Math.sqrt((posX - this.getX()) * (posX - this.getX())
				+ (posY - this.getY()) * (posY - this.getY()) + (posZ - this.getZ()) * (posZ - this.getZ()));
		// R196 EntityPhaseSpider:79-89：`blockFX(particle_trail, x, y, z, setByte(runegate).setShort((int)(16.0*distance))
		//   .setApproxPosition(this.u, this.v, this.w))` ⇒ 客户端 `bcw:1726-1735` 沿「实体位置 → 目标方块」撒 count 个 runegate 粒子。
		// 端口以现代 `sendParticles`（矩形散布）近似 line 分布（逐粒子线段分布无法用该 API 表达，登记）。
		double halfX = (posX - this.getX()) / 2.0;
		double halfY = (posY - this.getY()) / 2.0;
		double halfZ = (posZ - this.getZ()) / 2.0;
		level.sendParticles(MiteParticles.RUNEGATE, this.getX() + halfX, this.getY() + halfY,
				this.getZ() + halfZ, (int) (16.0 * distance), Math.abs(halfX), Math.abs(halfY), Math.abs(halfZ),
				0.1);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENDERMAN_TELEPORT,
				SoundSource.HOSTILE, 1.0F, 1.0F);
		this.teleportTo(posX, posY, posZ);
		return true;
	}

	/** R196 {@code tryTeleportAwayFrom:108-155}：64 次尝试，水平偏移 ±5、垂直 ±4，|dx|≥3 或 |dz|≥3，与威胁距离 ≥ min。 */
	public boolean tryTeleportAwayFrom(Entity threat, double minDistance) {
		if (!this.isAlive()) {
			return false;
		}

		ServerLevel level = (ServerLevel) this.level();
		double minDistanceSq = minDistance * minDistance;
		int x = this.blockPosition().getX();
		int y = this.blockPosition().getY();
		int z = this.blockPosition().getZ();
		double threatX = threat == null ? this.getX() : threat.getX();
		double threatZ = threat == null ? this.getZ() : threat.getZ();

		for (int attempts = 0; attempts < 64; attempts++) {
			int dx = this.getRandom().nextInt(11) - 5;
			int dy = this.getRandom().nextInt(9) - 4;
			int dz = this.getRandom().nextInt(11) - 5;

			if (Math.abs(dx) < 3 && Math.abs(dz) < 3) {
				continue;
			}

			int tryX = x + dx;
			int tryY = y + dy;
			int tryZ = z + dz;
			double tryPosX = tryX + 0.5;
			double tryPosZ = tryZ + 0.5;

			if ((tryPosX - threatX) * (tryPosX - threatX) + (tryPosZ - threatZ) * (tryPosZ - threatZ) < minDistanceSq
					|| tryY < 1 || !level.isEmptyBlock(new BlockPos(tryX, tryY, tryZ))) {
				continue;
			}

			do {
				tryY--;
			} while (!MiteBlockSolidity.isSolid(level.getBlockState(new BlockPos(tryX, tryY, tryZ))) && tryY >= 1);

			if (tryY >= 1) {
				tryY++;

				if (!MiteBlockSolidity.isSolid(level.getBlockState(new BlockPos(tryX, tryY, tryZ)))
						&& level.getFluidState(new BlockPos(tryX, tryY, tryZ)).isEmpty()
						&& this.tryTeleportTo(tryPosX, tryY, tryPosZ)) {
					// R196 tryTeleportAwayFrom:139-142：成功后 findPlayerToAttack(min(range,24)) 重锁目标。
					// findPlayerToAttack（og:1539-1545）最终是 getClosestVulnerablePlayer ⇒ 只接受活体玩家；
					// EntityGetter.getNearestPlayer 的谓词形参在 26.3 是 Predicate<Entity>，故先按 Player 模式匹配。
					double range = Math.min(this.mite$maxTargettingRange(), 24.0);
					net.minecraft.world.entity.player.Player nearest = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), range,
							entity -> entity instanceof net.minecraft.world.entity.player.Player player
									&& !player.isCreative() && !player.isSpectator() && player.isAlive()
									&& this.canAttack(player) && this.getSensing().hasLineOfSight(player));

					if (nearest != null && nearest != this.getTarget()) {
						this.setTarget(nearest);
					}

					return true;
				}
			}
		}

		return false;
	}

	/** R196 {@code attackEntityFrom:157-177}：非 掉落/火/毒 且仍有闪避 → 远离瞬移，成功则免伤。 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean canEvade = !source.is(DamageTypes.FALL) && !MiteArmorProtection.isFireDamage(source)
				&& !MiteDamageSources.isPoison(source);

		if (canEvade && this.numEvasions > 0) {
			this.numEvasions--;
			Entity attacker = source.getDirectEntity() != null ? source.getDirectEntity() : source.getEntity();

			if (this.tryTeleportAwayFrom(attacker, 3.0)) {
				return false; // R196 返回 null → 不受伤害
			}
		}

		return super.hurtServer(level, source, amount);
	}
}
