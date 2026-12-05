package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteEntityIdentity;
import com.mite.content.MiteLevel;
import com.mite.content.MiteSkill;
import com.mite.content.MiteSkillSettings;
import com.mite.player.MitePlayerData;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * MITE 玩家近战武器增伤，均在**同一次攻击的伤害计算内乘算**，不额外打一击（不影响无敌帧）。
 *
 * <p>出处：{@code uf.java:1164-1175}（{@code calcRawMeleeDamageVs}）：
 * <ul>
 *   <li>等级近战加成 {@code uf:1160-1162}：{@code mod<0 || !skillsEnabled || hasSkill(FIGHTING)} →
 *       {@code damage *= 1 + getLevelModifier(MELEE_DAMAGE)}（{@code level*0.005}，负等级走 {@code level*0.02}）；</li>
 *   <li>银材质武器攻击 R196 亡灵（{@code uf:1166-1168} 的 {@code target.aM()} ⇒ {@link MiteEntityIdentity#isR196Undead}，
 *       不用现代 {@code isInvertedHealAndHarm()}：后者基于 {@code #minecraft:undead}，含 R196 无对应的 phantom 等）→
 *       {@code damage *= 1.25F}；</li>
 *   <li>战锤/木棒/木棍棒（{@code ItemWarHammer}/{@code ItemCudgel}，{@code ItemClub extends ItemCudgel}）攻击骷髅（{@code target instanceof tr}）
 *       → {@code damage *= 2.0F}（1170-1172）；</li>
 *   <li>其后才 {@code damage += 附魔修正}（1175）。</li>
 * </ul>
 *
 * <p><b>2026-10-16 roll14b（红线 1 收窄）</b>：{@code uf:1170-1172} 的目标判定是 **R196 {@code tr}**
 * （{@code nt:177 "Skeleton"}）⇒ 端口**不得**用 {@code AbstractSkeleton}（现代独有 wither_skeleton/stray/bogged
 * 在 R196 无对应 ⇒ 会给它们凭空授予 ×2）⇒ 已改用 {@link MiteEntityIdentity#isR196Tr(Entity)}。
 *
 * <p>挂在 {@code Player.attack} 的 {@code baseDamageScaleFactor()} 处，使基础伤害按原版顺序乘算。
 * 材质/武器以注册名识别（银 = {@code mite:silver_*}，战锤 = {@code mite:*_warhammer}，
 * 木棒/棍棒 = {@code mite:wood_cudgel}/{@code mite:wood_club}，canonical {@code uf:1170} =
 * {@code ItemCudgel || ItemWarHammer}）。
 */
@Mixin(Player.class)
public class PlayerWeaponBonusMixin {
	@ModifyExpressionValue(method = "attack",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/player/Player;baseDamageScaleFactor()F"))
	private float mite$weaponVsTargetBonus(float original, Entity target) {
		Player self = (Player) (Object) this;
		float multiplier = 1.0F;

		// R196 uf.java:1160-1162（calcRawMeleeDamageVs）：
		//   if (getLevelModifier(MELEE_DAMAGE) < 0.0F || !areSkillsEnabled() || hasSkill(FIGHTING))
		//      damage *= 1.0F + getLevelModifier(MELEE_DAMAGE);
		// 等级项与武器增伤同为乘项，且先于 `damage += enchantment_modifiers`（乘算与顺序无关，加项在别处）。
		if (this.mite$meleeLevelBonusApplies(self)) {
			multiplier *= 1.0F + MiteLevel.levelModifier(self, MiteLevel.Bonus.MELEE_DAMAGE);
		}

		ItemStack held = self.getMainHandItem();

		if (held.isEmpty() || !(target instanceof LivingEntity living)) {
			return multiplier == 1.0F ? original : original * multiplier;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(held.getItem());

		if (id == null || !"mite".equals(id.getNamespace())) {
			return multiplier == 1.0F ? original : original * multiplier;
		}

		String path = id.getPath();

		if (MiteEntityIdentity.isR196Undead(living) && path.startsWith("silver_")) {
			multiplier *= 1.25F;
		}

		if (com.mite.content.MiteEntityIdentity.isR196Tr(living) && (path.endsWith("_warhammer")
				|| path.endsWith("_cudgel") || path.endsWith("_club"))) {
			multiplier *= 2.0F;
		}

		return multiplier == 1.0F ? original : original * multiplier;
	}

	/** {@code uf.java:1160}：{@code modifier < 0 || !areSkillsEnabled() || hasSkill(FIGHTING)}。 */
	@Unique
	private boolean mite$meleeLevelBonusApplies(Player player) {
		float modifier = MiteLevel.levelModifier(player, MiteLevel.Bonus.MELEE_DAMAGE);

		if (modifier < 0.0F) {
			return true;
		}

		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}

		if (!MiteSkillSettings.of(level).skillsEnabled()) {
			return true;
		}

		return player instanceof MitePlayerData data && data.mite$hasSkill(MiteSkill.FIGHTING);
	}
}
