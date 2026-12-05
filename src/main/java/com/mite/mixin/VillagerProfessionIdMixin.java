package com.mite.mixin;

import com.mite.content.MiteProfessionHolder;
import com.mite.content.MiteProfessionMap;

import java.util.OptionalInt;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 原始职业编号在 {@code Villager} 上的可选元数据（S1-024）。**不驱动**现代 Holder/交易/生成。
 *
 * <p>存在性独立（{@code boolean+int}，无 int 哨兵）；NBT 键 {@code "MiteProfession"}（适配字段，**非**
 * canonical {@code "Profession"} 的自动旧存档导入）。写：已知写 int，未知 {@code output.discard(...)} 防残留。
 * 读：先清旧状态，仅当 {@code input.getInt} 存在（API 认可的数值）才写。
 */
@Mixin(Villager.class)
public abstract class VillagerProfessionIdMixin implements MiteProfessionHolder {
	@Unique
	private boolean mite$hasProfessionId;

	@Unique
	private int mite$professionId;

	@Unique private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> MITE_RAW_PROFESSION =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Villager.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	@Unique private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> MITE_HAS_PROFESSION =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Villager.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineProfession(net.minecraft.network.syncher.SynchedEntityData.Builder builder, CallbackInfo ci) {
		builder.define(MITE_RAW_PROFESSION, 0);
		builder.define(MITE_HAS_PROFESSION, false);
	}

	/** Canonical DATA16 remains authoritative when a modern work-site behavior submits VillagerData. */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "setVillagerData", at = @At("HEAD"), argsOnly = true)
	private net.minecraft.world.entity.npc.villager.VillagerData mite$projectProfession(net.minecraft.world.entity.npc.villager.VillagerData data) {
		if (!this.mite$hasProfessionId) return data;
		// canonical 只有 raw int 编号（ub.java:182-186 / 134 / 144；ub.q(int):314-409 五分支 case 0..4）。
		// 编号→现代职业键的映射**统一**由 MiteProfessionMap 提供，与治愈路径（tw.java:342）同源，
		// 禁止在此另写一份 switch（否则 Holder/raw 双轨不同源，即主线 11 P2-2）。
		return data.withProfession(((Villager) (Object) this).registryAccess(),
				MiteProfessionMap.keyForRaw(this.mite$professionId));
	}

	@Override
	public OptionalInt mite$getProfessionId() {
		var data = ((Villager) (Object) this).getEntityData();
		return data.get(MITE_HAS_PROFESSION) ? OptionalInt.of(data.get(MITE_RAW_PROFESSION)) : OptionalInt.empty();
	}

	@Override
	public void mite$setProfessionId(int value) {
		this.mite$professionId = value;
		this.mite$hasProfessionId = true;
		Villager self = (Villager) (Object) this;
		self.getEntityData().set(MITE_RAW_PROFESSION, value);
		self.getEntityData().set(MITE_HAS_PROFESSION, true);
		self.setVillagerData(this.mite$projectProfession(self.getVillagerData()));
	}

	@Override
	public void mite$clearProfessionId() {
		this.mite$hasProfessionId = false;
		this.mite$professionId = 0;
		Villager self = (Villager) (Object) this;
		self.getEntityData().set(MITE_RAW_PROFESSION, 0);
		self.getEntityData().set(MITE_HAS_PROFESSION, false);
	}

	@Inject(method = "addAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("TAIL"))
	private void mite$saveProfessionId(ValueOutput output, CallbackInfo ci) {
		if (this.mite$hasProfessionId) {
			output.putInt("MiteProfession", this.mite$professionId);
		} else {
			// 未知：不写字段；若输出对象复用旧键则显式移除，确保不残留。
			output.discard("MiteProfession");
		}
	}

	@Inject(method = "readAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("HEAD"))
	private void mite$readProfessionId(ValueInput input, CallbackInfo ci) {
		// canonical {@code ub.b(nbt)}：只有存在 "Profession" 键时才覆盖，缺失保留当前值。
		// 不得先清空——/summon 走 finalizeSpawn({@code ub.a(oi):506}) 赋的随机编号后还会读一次无键 NBT，
		// 清空会让所有命令生成/复制的村民退化成「无职业」。
		input.getInt("MiteProfession").ifPresent(this::mite$setProfessionId);
	}
}
