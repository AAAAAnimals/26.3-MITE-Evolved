package com.mite.mixin;

import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 恐惧类诅咒：受诅咒玩家**无法攻击**对应生物（R196 在客户端 {@code atv:1086} 调
 * {@code target.canBeAttackedBy(player)}；此处以服务端 {@code Player.attack} 拦截等价实现）。
 *
 * <pre>
 * EntityArachnid:249  return this.ab.nextInt(4) &gt; 0 &amp;&amp; attacker.hasCurse(fear_of_spiders, true) ? false : super...
 * sf:612              return this.ab.nextInt(4) &gt; 0 &amp;&amp; attacker.hasCurse(fear_of_wolves, true)  ? false : super...
 * tf:210              return this.ab.nextInt(4) &gt; 0 &amp;&amp; attacker.hasCurse(fear_of_creepers, true)? false : super...
 * nn:2781             return !this.isEntityUndead() || this.ab.nextInt(4) &lt;= 0 || !attacker.hasCurse(fear_of_undead, true);
 * </pre>
 *
 * <p>随机抽取走**目标实体**的随机源（{@code this.ab}）且顺序与 R196 一致：蜘蛛/狼/苦力怕恒先抽 {@code nextInt(4)}；
 * 亡灵仅在 {@code isEntityUndead} 时抽取（`||` 短路）。
 */
@Mixin(Player.class)
public class R196CurseFearMixin {
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void mite$fearRefuseAttack(Entity target, CallbackInfo ci) {
		if (mite$refusesAttack((Player) (Object) this, target)) {
			ci.cancel();
		}
	}

	private static boolean mite$refusesAttack(Player player, Entity target) {
		if (!(target instanceof LivingEntity)) {
			return false;
		}

		MitePlayerData data = (MitePlayerData) player;
		RandomSource random = target.getRandom();

		if (target instanceof Spider) {
			return random.nextInt(4) > 0 && data.mite$hasCurse(MiteCurse.FEAR_OF_SPIDERS, true);
		}

		if (target instanceof Wolf) {
			return random.nextInt(4) > 0 && data.mite$hasCurse(MiteCurse.FEAR_OF_WOLVES, true);
		}

		if (target instanceof Creeper) {
			return random.nextInt(4) > 0 && data.mite$hasCurse(MiteCurse.FEAR_OF_CREEPERS, true);
		}

		if (target.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) {
			return random.nextInt(4) > 0 && data.mite$hasCurse(MiteCurse.FEAR_OF_UNDEAD, true);
		}

		return false;
	}
}
