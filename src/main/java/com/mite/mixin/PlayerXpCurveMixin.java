package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteLevel;

import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 每级所需经验：{@code uf:2853-2862} 静态表 {@code experience_for_level[n]=5n²+15n}，
 * 故从等级 L 升到 L+1 需要 {@code experience_for_level[L+1]-experience_for_level[L] = 10L+20}；
 * 现代 {@code Player.getXpNeededForNextLevel:1563-1569} 用原版三段曲线。此处替换为 R196 曲线。
 *
 * <p>效果：{@code Player.giveExperiencePoints:1510-1531} 的 {@code experienceProgress} 与升级阈值改用 R196，
 * 正常点数变动结束时按整数总经验重算 `experienceLevel`，消除现代浮点累积误差；
 * XP 条比例按 R196 `uf:606-607` 的 `(bJ - req(L)) / (req(L+1) - req(L))` 计算。
 *
 * <p>边界：负等级增量 {@code req(L+1)-req(L)=20}（{@code uf:580-582} `level<0 ? level*20`）；
 * 200 级为上限，增量 = {@code MAX - req(200)}（哨兵，条不可填满）。等级 &gt; 200 时回退现代原值。
 *
 * <p><b>存档语义（O-142）</b>：R196 只把 **`XpTotal`（`bJ`）** 存档（{@code uf:964-965}），
 * 等级与经验条**由曲线推导**（{@code uf:606-607}），载入后总经验下限
 * {@code getExperienceRequired(-40) = -800}（{@code uf:1801-1802}）。现代读 {@code XpLevel}/{@code XpP}/{@code XpTotal}
 * 三键（现代三段曲线下写入的值）⇒ 与 R196 曲线**天然不一致**；端口在 {@code readAdditionalSaveData} 尾部
 * **丢弃** level/progress 并据 {@code XpTotal} 重算（见 {@link #mite$r196NormalizeOnLoad}）。
 */
@Mixin(value = Player.class, priority = 1100)
public class PlayerXpCurveMixin {
	@Unique private int mite$totalBefore;

	@Inject(method = "giveExperiencePoints", at = @At("HEAD"))
	private void mite$rememberTotal(int amount, CallbackInfo ci) {
		this.mite$totalBefore = ((Player) (Object) this).totalExperience;
	}

	/** Integer endpoint calculation owns progress; never enter vanilla's floating-point level loops. */
	@Redirect(method = "giveExperiencePoints", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/entity/player/Player;experienceProgress:F", opcode = 181))
	private static void mite$deferProgress(Player owner, float value, int amount) {
		owner.experienceProgress = 0.0F;
	}

	/**
	 * canonical {@code uf.addExperience:1787-1796}：计分 {@code this.p(amount)} 只在 {@code amount > 0} 分支内；
	 * 负量（铸币扣经验、被吸精等）**不计分**；而现代 {@code Player.giveExperiencePoints:1511} 无条件 {@code increaseScore}。
	 */
	@Redirect(method = "giveExperiencePoints", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;increaseScore(I)V"))
	private void mite$scoreOnlyForPositiveAmount(Player player, int amount) {
		if (amount > 0) {
			player.increaseScore(amount);
		}
	}

	@Inject(method = "giveExperiencePoints", at = @At("TAIL"))
	private void mite$exactCurve(int amount, CallbackInfo ci) {
		Player player = (Player) (Object) this;
		// uf:1800–1803: total points are authoritative for normal awards, including negative XP.
		player.totalExperience = Math.max(this.mite$totalBefore + amount, MiteLevel.experienceRequired(-40));
		player.experienceLevel = MiteLevel.experienceLevel(player.totalExperience, player.isCreative());
		int low = MiteLevel.experienceRequired(player.experienceLevel);
		int high = MiteLevel.experienceRequired(player.experienceLevel + 1);
		player.experienceProgress = (float) (player.totalExperience - low) / (high - low);
		int previousLevel = MiteLevel.experienceLevel(this.mite$totalBefore, player.isCreative());
		if (player.experienceLevel != previousLevel) {
			com.mite.content.MiteTabListLevelSync.syncDisplayName(player);
		}
	}

	/** Commands and other callers may change the visible level directly without awarding points. */
	@Inject(method = "giveExperienceLevels", at = @At("TAIL"))
	private void mite$syncDirectLevelChange(int amount, CallbackInfo ci) {
		com.mite.content.MiteTabListLevelSync.syncDisplayName((Player) (Object) this);
	}

	@ModifyReturnValue(method = "getXpNeededForNextLevel", at = @At("RETURN"))
	private int mite$r196XpPerLevel(int original) {
		Player self = (Player) (Object) this;
		int level = self.experienceLevel;
		int low = MiteLevel.experienceRequired(level);
		int high = MiteLevel.experienceRequired(level + 1);

		if (high <= low) {
			return original; // 哨兵：level > 200（R196 getExperienceRequired 返回 MAX）
		}

		return high - low;
	}

	/**
	 * R196 存档语义（{@code uf:964-965} 只读 {@code XpTotal} ＋ {@code uf:1801-1802} 下限 ＋
	 * {@code uf:606-607} 经验条）：**等级与经验条不来自存档**，一律由总经验按 R196 曲线推导。
	 *
	 * <p><b>「与原存档不兼容」具体指</b>：现代 {@code readAdditionalSaveData} 读 {@code XpLevel}/{@code XpP}/
	 * {@code XpTotal} 三键，其中 level/progress 是现代三段曲线下的值；同一 {@code XpTotal} 在两个曲线下的**等级不同**
	 * （例如 {@code XpTotal=1000}：现代曲线给 30 级上下，R196 曲线 {@code 5L²+15L<=1000} 给 L=12）。
	 * <p><b>现在的处理</b>：载入尾部**丢弃** level/progress 两个存档值，用 {@code XpTotal} 重算，并把总经验夹到
	 * R196 下限 {@code -800}（= 等级 -40）。旧存档（键缺失）取现代默认 0 ⇒ 等级 0 / 进度 0，**不抛异常**；
	 * 存档中越界（level &gt; 200 或负）的值**不再参与**，故越界不可能传播。
	 */
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$r196NormalizeOnLoad(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		Player player = (Player) (Object) this;
		player.totalExperience = Math.max(player.totalExperience, MiteLevel.experienceRequired(-40));   // uf:1801-1802
		player.experienceLevel = MiteLevel.experienceLevel(player.totalExperience, player.isCreative());
		int low = MiteLevel.experienceRequired(player.experienceLevel);
		int high = MiteLevel.experienceRequired(player.experienceLevel + 1);
		player.experienceProgress = (float) (player.totalExperience - low) / (high - low);              // uf:606-607
	}
}
