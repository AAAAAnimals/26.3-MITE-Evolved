package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteProfessionHolder;
import com.mite.content.MiteProfessionMap;

import java.util.OptionalInt;

import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 僵尸村民治愈：**只继承源职业，不继承源 type/level/Finalized**（S1-034，明确代码授权）。仅此治愈回调。
 *
 * <p>canonical {@code tw.bW():338-351}：全新 {@code new ub(this.q)} → {@code var1.j(this)} → {@code var1.a((oi)null)}
 * → {@code var1.p(this.profession)}（**仅恢复职业**）→ {@code var1.bX()}。canonical 无 type/level/Finalized 概念。
 *
 * <p>现代 {@code ZombieVillager.finishConversion} 的回调 {@code lambda$finishConversion$0}（javap 实证，各**恰一次**）：
 * {@code 78: #690 Villager.setVillagerDataFinalized:(Z)V}（源 {@code this.getVillagerDataFinalized()}）与
 * {@code 86: #691 Villager.setVillagerData:(Lnet/minecraft/world/entity/npc/villager/VillagerData;)V}
 * （源 {@code this.getVillagerData()} **整份** type+profession+level）。接收者均为 {@code aload_2}（新村民）。
 *
 * <p><b>本类</b>只改这两处：
 * <ol>
 *   <li>{@link WrapOperation} 于 {@code setVillagerData}（instr 86）：{@code original} **恰调用一次**，实参替换为
 *       {@code receiver.getVillagerData().withProfession(sourceData.profession())} —— **只取源 profession Holder**，
 *       **保持该赋值点接收者自身的 type/level**（不硬编码、不自行构造随机职业）。</li>
 *   <li>{@link Redirect} 于 {@code setVillagerDataFinalized}（instr 78）→ **no-op**：**不写 false**，不复制源值；
 *       接收者自身 Finalized 值保留，随后原 {@code finalizeSpawn} → {@code VillagerDataHolder.finalizeVillagerType:15-20}
 *       按**自身**值决定是否改为生物群系 type。</li>
 * </ol>
 *
 * <p><b>不改</b>：接口内部初始化（{@code finalizeVillagerType} 内 {@code setVillagerDataFinalized(true)} 不在本回调）、
 * {@code finalizeSpawn}/{@code refreshBrain}/RNG；<b>保持</b>原调用位置；<b>保持</b> S1-024 raw int 传播（
 * {@code ZombieVillagerProfessionIdMixin} {@code @At("HEAD")}，独立字段）、S1-032 三写回抑制、S1-031 声望抑制、
 * S1-029 装备抑制、反胃 200/0→音效。
 *
 * <p><b>不声称</b>原初始化后恢复职业的顺序已还原；完整初始化先后、RNG 语义、Holder↔canonical 编号映射仍未完成。
 *
 * <p><b>边界</b>：源 type/level 不同仍不覆盖接收者；源 Finalized 真/假都不写入；接收者 Finalized 真/假依其自身分支处理；
 * 初始化后 type 可随生物群系变化（不恒 PLAINS）；Holder 只取源参数一次（不读 raw int 替代）；原 int 缺值/{-1}/极值传播独立；
 * 转换 {@code null} 不进回调；异常按位置传播（无 catch/finally/回滚）。
 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerCureProfessionOnlyMixin {
	private static final String CURE_CALLBACK =
			"lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V";

	/**
	 * 治愈回调内 {@code Villager.setVillagerData(VillagerData)}（instr 86）：只把实参换成"接收者当前 data + 源职业"。
	 * {@code original} 恰调用一次；不硬编码默认、不构造随机职业、不动 type/level。
	 */
	@WrapOperation(
			method = CURE_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;setVillagerData(Lnet/minecraft/world/entity/npc/villager/VillagerData;)V"
			)
	)
	private void mite$professionOnly(Villager receiver, VillagerData sourceData, Operation<Void> original) {
		// canonical tw.java:342 `var1.p(this.profession)`：治愈**只**继承来源的 raw int 编号（tw.java:11 字段、
		// tw.java:214/229 NBT）。raw 存在时必须在**同一张表**上投影（MiteProfessionMap，与 VillagerProfessionIdMixin
		// 的 setVillagerData 投影同源，主线 11 P2-2：禁止 Holder/raw 双轨不同源）；
		// 只有来源 raw 缺失（未传播/旧实体）才回退来源 Holder，避免退化为 NONE。
		MiteProfessionHolder source = (MiteProfessionHolder) (Object) this;
		VillagerData base = receiver.getVillagerData();
		OptionalInt raw = source.mite$getProfessionId();
		VillagerData projected = raw.isPresent()
				? base.withProfession(receiver.registryAccess(), MiteProfessionMap.keyForRaw(raw.getAsInt()))
				: base.withProfession(sourceData.profession());
		original.call(receiver, projected);
	}

	/**
	 * 治愈回调内 {@code Villager.setVillagerDataFinalized(Z)}（instr 78）：no-op（不写 false、不复制源值）。
	 */
	@Redirect(
			method = CURE_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;setVillagerDataFinalized(Z)V"
			)
	)
	private void mite$noSourceFinalized(Villager receiver, boolean sourceFinalized) {
		// 不写回（保留接收者自身 Finalized；canonical 无 Finalized 源继承）
	}
}
