package com.mite.content;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAISeekFiringPosition}（{@code EntityAISeekFiringPosition.java:1-102}）逐行移植。
 *
 * <p><b>语义</b>：骷髅持弓时（`tr:244-253` 的 {@code bT()}）在 **priority 3** 装上本 AI —— 当它**看不见**
 * 任何 30 格内的玩家时，找一个"能看见玩家"的射击位并走过去（而不是躲在掩体后）。
 *
 * <p><b>RNG（红线：次数与顺序）</b>
 * <ul>
 *   <li>{@code canUse}：{@code chanceIn16[++idx]} 一次；</li>
 *   <li>{@code getMovementPath}：每候选每尝试 **dx→dy→dz 各一次**（{@code intMax} / {@code int7Minus3} / {@code intMax}）；
 *       最多 **4 次尝试 × 16 候选**；</li>
 *   <li>{@code canContinueToUse}：{@code chanceIn16[++idx]} 一次（命中才逐候选查可见性）。</li>
 * </ul>
 * 索引是**本 AI 实例**的 {@code randomNumberIndex}（基类构造时 `mob.getRandom().nextInt()`），与 canonical
 * `EntityAIMovementTask` 一致；**不用**局部索引（与该 AI 的 canonical 原文对齐）。
 *
 * <p><b>登记（映射）</b>：{@code task_owner.l().a(player)}（"我能否看见玩家"）⇒
 * {@link MiteRaycast#canEntityBeSeenFrom}（从骷髅眼睛朝玩家）；{@code target.canEntityBeSeenFrom(x,y,z,900)}
 * ⇒ 同一 helper（从候选点朝玩家，rangeSq = 900）。{@code isAirOrPassableBlock(...,false)} /
 * {@code occupiedByLivingEntity} ⇒ {@link MiteAiWorld}。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteSeekFiringPositionGoal extends MiteMovementGoal {
	/** canonical {@code EntityAISeekFiringPosition:2} {@code max_path_length = 16}。 */
	private static final int MAX_PATH_LENGTH = 16;

	/** canonical {@code :3} {@code candidate_players = new uf[16]}。 */
	private static final int MAX_CANDIDATES = 16;

	/** canonical {@code a():33-34} {@code task_owner.e(player) > 900.0} ⇒ 30 格（平方）。 */
	private static final double CANDIDATE_RANGE_SQ = 900.0;

	private final Player[] candidates = new Player[MAX_CANDIDATES];
	private int numCandidates;

	public MiteSeekFiringPositionGoal(PathfinderMob mob, float movementSpeed, boolean swimIfNecessary) {
		super(mob, movementSpeed, swimIfNecessary);
	}

	/** canonical {@code a():13-40}。 */
	@Override
	public boolean canUse() {
		if (this.mob.getTarget() != null) {
			return false; // task_owner.m() != null
		}

		Level level = this.mob.level();
		MiteRngTables rng = MiteRngTables.shared(level);

		if (!rng.chanceIn16[++this.randomNumberIndex & 32767]) {
			return false;
		}

		this.numCandidates = 0;
		List<? extends Player> players = level.players();

		for (int i = 0; i < players.size() && this.numCandidates < MAX_CANDIDATES; i++) {
			Player player = players.get(i);

			if (this.mob.distanceToSqr(player) > CANDIDATE_RANGE_SQ) {
				continue;
			}

			// canonical a():31-33：**任一**候选玩家当前可见 ⇒ 整个 canUse 为 false（不是 continue）
			if (this.mite$canSee(player)) {
				return false;
			}

			this.candidates[this.numCandidates++] = player;
		}

		return this.numCandidates > 0;
	}

	/** canonical {@code task_owner.l().a(player)}：从骷髅眼睛能否看见该玩家。 */
	private boolean mite$canSee(Player player) {
		return MiteRaycast.canEntityBeSeenFrom(this.mob.level(), player, this.mob.getX(), this.mob.getEyeY(),
				this.mob.getZ(), Double.MAX_VALUE, false);
	}

	/** canonical {@code getMovementPath():42-92}。 */
	@Override
	protected Path getMovementPath() {
		Level level = this.mob.level();
		MiteRngTables rng = MiteRngTables.shared(level);
		int originX = Mth.floor(this.mob.getX());
		int originY = Mth.floor(this.mob.getY());
		int originZ = Mth.floor(this.mob.getZ());
		int domainSize = MAX_PATH_LENGTH * 2 + 1;
		float eyeHeight = this.mob.getEyeHeight();

		for (int candidateIndex = 0; candidateIndex < this.numCandidates; candidateIndex++) {
			Player target = this.candidates[candidateIndex];

			if (target == null) {
				continue;
			}

			// canonical getMovementPath():50 —— 每候选最多 4 次尝试
			for (int attempt = 0; attempt < 4; attempt++) {
				int dx = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
				int dy = rng.int7Minus3[++this.randomNumberIndex & 32767];
				int dz = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
				int trialX = originX + dx;
				int trialY = originY + dy;
				int trialZ = originZ + dz;

				for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, false); i++) {
					trialY--;
				}

				for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false); i++) {
					trialY++;
				}

				if (!MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false)
						|| MiteAiWorld.occupiedByLivingEntity(level, trialX, trialY, trialZ)
						|| !MiteRaycast.canEntityBeSeenFrom(level, target, trialX + 0.5, trialY + eyeHeight, trialZ + 0.5,
								CANDIDATE_RANGE_SQ, false)) {
					continue;
				}

				Path path = this.mob.getNavigation().createPath(new BlockPos(trialX, trialY, trialZ), MAX_PATH_LENGTH);

				if (path == null) {
					continue;
				}

				Node end = path.getEndNode();

				// canonical getMovementPath():76-80 —— 终点同样校验"可见 + 未被占"
				if (end != null
						&& MiteRaycast.canEntityBeSeenFrom(level, target, end.x + 0.5, end.y + eyeHeight, end.z + 0.5,
								CANDIDATE_RANGE_SQ, false)
						&& !MiteAiWorld.occupiedByLivingEntity(level, end.x, end.y, end.z)) {
					return path;
				}
			}
		}

		return null;
	}

	/** canonical {@code b():94-108}。 */
	@Override
	public boolean canContinueToUse() {
		if (this.mob.getTarget() != null) {
			return false;
		}

		Level level = this.mob.level();
		MiteRngTables rng = MiteRngTables.shared(level);

		if (rng.chanceIn16[++this.randomNumberIndex & 32767]) {
			for (int i = 0; i < this.numCandidates; i++) {
				Player player = this.candidates[i];

				if (player != null && this.mite$canSee(player)) {
					return false;
				}
			}
		}

		return super.canContinueToUse();
	}

	/** canonical {@code d():110-113}。 */
	@Override
	public void stop() {
		super.stop();
		this.numCandidates = 0;
	}
}
