package com.mite.mixin;

import com.mite.content.MiteAnimalWatcher;

import net.minecraft.world.entity.monster.zombie.Zombie;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 僵尸族 = R196 {@code tw extends EntityAnimalWatcher}。
 *
 * <p>AI-U11（2026-11-11）：挖掘**不再是 tick 注入**。状态/方法移入共享 {@link MiteAnimalWatcher}
 * （{@code EntityAnimalWatcher.java:1-332}），行为由 goal {@link com.mite.content.MiteWatchAnimalGoal}
 * （{@code EntityAIWatchAnimal}）在 {@code EntityAnimalWatcher.java:12} 的 priority 1 参与仲裁；
 * 登记点见 {@code R196ZombieGoalsMixin}（僵尸/revenant…）与 {@code MiteGhoul.registerGoals}。
 * 尸妖（{@code EntityWight extends tm}，非 watcher）{@link #mite$watcher()} 返回 null。
 */
@Mixin(Zombie.class)
public class ZombieDigMixin implements com.mite.content.MiteDigger, com.mite.content.MiteZombieSmart {
	/** canonical {@code tw:10/32/97/236}：is_smart（创建时掷一次、被玩家伤害置真、写 NBT）。 */
	@Unique
	private boolean mite$isSmart;

	@Unique
	private boolean mite$smartRolled;

	@Unique
	private MiteAnimalWatcher mite$watcherState;

	@Override
	public boolean mite$isSmart() {
		return this.mite$isSmart;
	}

	@Override
	public void mite$setSmart(boolean value) {
		this.mite$isSmart = value;
		this.mite$smartRolled = true;
	}

	/**
	 * canonical {@code tw:32}：{@code is_smart = isRevenant() || ab.nextInt(8) == 0}（构造器内掷一次）。
	 * 两个构造器均会 TAIL 注入；{@code mite$smartRolled} 幂等门保证只消费一次 {@code nextInt(8)}。
	 */
	@Inject(method = "<init>", at = @At("TAIL"))
	private void mite$rollSmartOnConstruction(CallbackInfo ci) {
		mite$rollSmart();
	}

	@Unique
	private void mite$rollSmart() {
		if (this.mite$smartRolled) {
			return;
		}

		this.mite$smartRolled = true;
		Zombie self = (Zombie) (Object) this;
		this.mite$isSmart = self instanceof com.mite.content.MiteRevenant || self.getRandom().nextInt(8) == 0;
	}

	@Override
	public MiteAnimalWatcher mite$watcher() {
		Zombie self = (Zombie) (Object) this;

		if (self instanceof com.mite.content.MiteWight) { // AI-U12：EntityWight extends tm（非 watcher）
			return null;
		}

		if (this.mite$watcherState == null) {
			this.mite$watcherState = new MiteAnimalWatcher(self);
		}

		return this.mite$watcherState;
	}

	/** canonical tw.java:389-395 isDiggingEnabled：持阻止挖掘物 ⇒ false；否则 is_smart || frenzied || 持 xj 工具。 */
	@Override
	public boolean mite$isDiggingEnabled() {
		Zombie self = (Zombie) (Object) this;
		MiteAnimalWatcher w = this.mite$watcher();

		if (w == null) {
			return false;
		}

		if (w.isHoldingItemThatPreventsDigging()) { // tw:390
			return false;
		}

		// R196 EntityGhoul extends EntityAnimalWatcher directly, not tw.
		if (self instanceof com.mite.content.MiteGhoul) {
			return true;
		}

		return this.mite$isSmart || com.mite.content.MiteFrenzy.isFrenzied(self)
				|| com.mite.content.MiteToolStats.of(self.getMainHandItem()) != null;
	}

	/** canonical {@code EntityAnimalWatcher.l_():285-299}：先 watcher 逻辑，再 super.l_()（故 HEAD）。 */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$watcherTick(CallbackInfo ci) {
		Zombie self = (Zombie) (Object) this;

		if (self.level().isClientSide()) {
			return;
		}

		MiteAnimalWatcher w = this.mite$watcher();

		if (w != null) {
			w.entityTick();
		}

		// tw:96-97：被玩家伤害 ⇒ is_smart = true（保留原端口挂点）。
		if (!this.mite$isSmart && self.getLastHurtByMob() instanceof net.minecraft.world.entity.player.Player) {
			this.mite$isSmart = true;
		}
	}
}
