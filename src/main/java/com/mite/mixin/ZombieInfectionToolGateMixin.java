package com.mite.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mite.content.MiteTools;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 僵尸「手持工具则不感染村民」（S1-014，明确代码授权）。
 *
 * <p>canonical {@code tw.a(of):239-268}（击杀实体回调）：
 * <pre>
 * public void a(of par1EntityLivingBase) {
 *    super.a(par1EntityLivingBase);                       // 242 先执行父类击杀回调
 *    if (this.q.r &gt;= 2 &amp;&amp; par1EntityLivingBase instanceof ub) {   // 243 难度&gt;=2 且目标为村民
 *       if (this.getHeldItem() instanceof xj) return;     // 244 手持 xj 直接返回（不抽随机、不转换）
 *       if (this.q.r == 2 &amp;&amp; this.ab.nextBoolean()) return;        // 245 普通难度才抽随机
 *       ... 生成僵尸村民 ...
 *    }
 * }
 * </pre>
 * 本 Mixin <b>只补手持工具拒绝门</b>，不改现代转换职业/装备流程。
 *
 * <p>现代 {@code Zombie.killedEntity(ServerLevel,LivingEntity,DamageSource):Z}（字节码）：
 * <pre>
 *   0-4  invokespecial Monster.killedEntity(...)Z   // 父类先执行
 *   7    istore 4                                    // perished = 父类结果
 *   9-26 难度判定（三次 ServerLevel.getDifficulty）   // 243 等价
 *   29-40 instanceof Villager
 *   42-56 难度!=HARD &amp;&amp; random.nextBoolean()          // 245 等价
 *   67-78 convertVillagerToZombieVillager
 * </pre>
 *
 * <p><b>注入点</b>：第一次 {@code ServerLevel.getDifficulty()} 调用（父类之后、任何随机之前），
 * 以 {@link Local} 取回父类返回值 {@code perished}（局部变量槽 4），命中门槛时
 * {@code cir.setReturnValue(perished)} 直接返回——与 canonical 的「super 之后、普通难度随机之前 return」一致：
 * <b>不消耗普通难度随机、不转换、返回值与父类一致</b>。未在 HEAD cancel（不跳过父类），
 * 也未只在 {@code convertVillagerToZombieVillager} 处拦截（那样会先消耗随机）。
 *
 * <p><b>xj 映射依据</b>（S1-014-R1 修正：现代已存原版工具对象）：
 * canonical {@code yc.java} 把以下原版材质工具注册为 {@code xj} 子类，逐项核对：
 * <ul>
 *   <li>铁：{@code yc:13 ItemShovel(0, akc.f) "shovelIron"}、{@code yc:14 yn(1, akc.f) "pickaxeIron"}、
 *       {@code yc:15 ya(2, akc.f) "axeIron"}、{@code yc:23 zl(11, akc.f) "swordIron"}、
 *       {@code yc:38 yb(36, akc.f) "hoeIron"}</li>
 *   <li>木：{@code yc:24 ItemShovel(13, akc.d) "shovelWood"}（R196 仅注册木锹；无木镐/斧/剑/锄）</li>
 *   <li>金：{@code yc:31 zl(27, akc.gold) "swordGold"}、{@code yc:32 ItemShovel(28, akc.gold) "shovelGold"}、
 *       {@code yc:33 yn(29, akc.gold) "pickaxeGold"}、{@code yc:34 ya(30, akc.gold) "axeGold"}、
 *       {@code yc:39 yb(38, akc.gold) "hoeGold"}</li>
 *   <li>剪刀：{@code yc:100 yx(103, akc.f) "shears"}（{@code yx extends xj}）</li>
 * </ul>
 * 本项目 MITE 工具（{@code mite:&lt;material&gt;_&lt;type&gt;} 的 10 类 pickaxe/axe/shovel/hoe/sword/knife/dagger/
 * battleaxe/warhammer/scythe）以 {@link MiteTools#TOOLS} 已注册**对象成员**判定（登记值均为已核 {@code xj} 映射），
 * 不再用 ID/名称解析。
 * <p><b>不是 {@code xj}（不计入）</b>：{@code wp}(弓 extends yc)、{@code xv}(钓竿 extends yc)。
 * <p><b>未知/排除（不猜 {@code xj}）</b>：现代 {@code IRON_SPEAR}（僵尸自然装备之一，R196 无长矛）、
 * {@code STONE_*}/{@code DIAMOND_*}/{@code NETHERITE_*} 工具（R196 未注册对应 {@code xj} 工具）、
 * 木镐/木斧/木剑/木锄（R196 仅注册木锹）。{@code ItemCudgel}(木棒)、{@code ItemHatchet}(手斧)、{@code yy}
 * 属 {@code xj} 但本项目未注册对应物品 → 未覆盖。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionToolGateMixin {
	/**
	 * canonical {@code tw.a:243-244}：{@code this.q.r >= 2 && target instanceof ub} 时，
	 * {@code getHeldItem() instanceof xj} 则 return（返回父类结果）。
	 */
	@Inject(
			method = "killedEntity(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerLevel;getDifficulty()Lnet/minecraft/world/Difficulty;",
					ordinal = 0
			),
			cancellable = true
	)
	private void mite$infectionToolGate(ServerLevel level, LivingEntity entity, DamageSource source, CallbackInfoReturnable<Boolean> cir, @Local(ordinal = 0) boolean perished) {
		// 难度 >= 2（NORMAL/HARD）且目标为村民：canonical 条件（this.q.r >= 2 && instanceof ub）。
		if ((level.getDifficulty() == Difficulty.NORMAL || level.getDifficulty() == Difficulty.HARD)
				&& entity instanceof Villager
				&& mite$holdsXjTool((Zombie) (Object) this)) {
			// canonical 244：手持 xj 直接返回，返回父类击杀回调的结果（不猜固定 true/false）。
			cir.setReturnValue(perished);
		}
	}

	/**
	 * canonical {@code getHeldItem() instanceof xj} 的现代等价：
	 * ① 本项目 MITE 工具（{@link MiteTools#TOOLS} 已注册对象成员，10 类均继承 {@code xj}）；
	 * ② R196 {@code yc.java} 注册为 {@code xj} 子类的原版材质工具（见 {@link #mite$isVanillaXjTool}）。
	 * 不使用 TOOL 组件/名称包含/可变标签等宽泛启发式。
	 */
	private static boolean mite$holdsXjTool(Zombie zombie) {
		ItemStack held = zombie.getMainHandItem();
		return !held.isEmpty()
				&& (MiteTools.isXjTool(held.getItem()) || mite$isVanillaXjTool(held.getItem()));
	}

	/**
	 * R196 {@code yc.java} 中注册为 {@code xj} 子类的原版材质工具（逐项核对，不按材质机械扩张）。
	 * 每项注释给出 canonical 注册行与类。弓/钓竿（{@code wp}/{@code xv} extends yc）不计入；
	 * 现代长矛/{@code stone}/{@code diamond}/{@code netherite} 工具及木镐斧剑锄在 R196 无对应 {@code xj} 注册 → 排除。
	 */
	private static boolean mite$isVanillaXjTool(Item item) {
		return item == Items.IRON_SHOVEL       // yc:13 ItemShovel(0, akc.f) "shovelIron"
				|| item == Items.IRON_PICKAXE  // yc:14 yn(1, akc.f) "pickaxeIron"
				|| item == Items.IRON_AXE      // yc:15 ya(2, akc.f) "axeIron"
				|| item == Items.IRON_SWORD    // yc:23 zl(11, akc.f) "swordIron"
				|| item == Items.IRON_HOE      // yc:38 yb(36, akc.f) "hoeIron"
				|| item == Items.WOODEN_SHOVEL // yc:24 ItemShovel(13, akc.d) "shovelWood"（R196 仅木锹）
				|| item == Items.GOLDEN_SWORD  // yc:31 zl(27, akc.gold) "swordGold"
				|| item == Items.GOLDEN_SHOVEL // yc:32 ItemShovel(28, akc.gold) "shovelGold"
				|| item == Items.GOLDEN_PICKAXE// yc:33 yn(29, akc.gold) "pickaxeGold"
				|| item == Items.GOLDEN_AXE    // yc:34 ya(30, akc.gold) "axeGold"
				|| item == Items.GOLDEN_HOE    // yc:39 yb(38, akc.gold) "hoeGold"
				|| item == Items.SHEARS;       // yc:100 yx(103, akc.f) "shears"
	}
}
