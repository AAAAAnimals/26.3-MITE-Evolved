package com.mite.mixin;

import com.mite.content.MiteProfessionHolder;

import java.util.OptionalInt;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 原始职业编号在 {@code ZombieVillager} 上的可选元数据（S1-024）及**治愈传播**。
 *
 * <p>字段/存取与 {@link VillagerProfessionIdMixin} 一致（存在性独立、无 int 哨兵、NBT {@code "MiteProfession"}）。
 * 治愈：在 finalizeSpawn（含世界 nextInt(5)）之后恢复来源 raw 编号（含 -1/MIN/MAX）；
 * 未知来源保留本次初始化值。对应 tw:341 初始化再 tw:342 恢复。
 * **不**改现代 Holder/交易；**不**从 Holder 反推。
 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerProfessionIdMixin implements MiteProfessionHolder {
	@Unique
	private boolean mite$hasProfessionId;

	@Unique
	private int mite$professionId;

	@Override
	public OptionalInt mite$getProfessionId() {
		return this.mite$hasProfessionId ? OptionalInt.of(this.mite$professionId) : OptionalInt.empty();
	}

	@Override
	public void mite$setProfessionId(int value) {
		this.mite$professionId = value;
		this.mite$hasProfessionId = true;
	}

	@Override
	public void mite$clearProfessionId() {
		this.mite$hasProfessionId = false;
		this.mite$professionId = 0;
	}

	@Inject(method = "addAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("TAIL"))
	private void mite$saveProfessionId(ValueOutput output, CallbackInfo ci) {
		if (this.mite$hasProfessionId) {
			output.putInt("MiteProfession", this.mite$professionId);
		} else {
			output.discard("MiteProfession");
		}
	}

	@Inject(method = "readAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("HEAD"))
	private void mite$readProfessionId(ValueInput input, CallbackInfo ci) {
		// canonical 同 ub.b(nbt)：缺失键不覆盖已有值（finalizeSpawn 赋的随机编号必须保留）。
		input.getInt("MiteProfession").ifPresent(this::mite$setProfessionId);
	}

	/** tw:341-342：先初始化再恢复已知来源编号。 */
	@Inject(
			method = "lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;",
					shift = At.Shift.AFTER)
	)
	private void mite$propagateProfessionIdOnCure(ServerLevel level, Villager villager, CallbackInfo ci) {
		MiteProfessionHolder target = (MiteProfessionHolder) villager;
		OptionalInt id = this.mite$getProfessionId();

		if (id.isPresent()) {
			target.mite$setProfessionId(id.getAsInt());
		}
		// Unknown source retains the initialization draw, as before this change.
	}
}
