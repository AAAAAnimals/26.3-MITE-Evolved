package com.mite.mixin;

import java.util.UUID;

import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * R196 金苹果治愈「开始」规则（S1-011，明确代码授权）。
 *
 * <p>canonical {@code xy.tryEntityInteraction:42-63}（金苹果食物类 {@code xy}）：
 * <pre>
 * if (entity instanceof tw) {
 *    if (player.onClient())                       // 客户端预测
 *       return zombie.bT() &amp;&amp; !zombie.bV();       // 是僵尸村民且未转换；不查虚弱/不扣物品/不消耗随机
 *    if (zombie.bT() &amp;&amp; !zombie.bV() &amp;&amp; zombie.a(ni.t)) {   // 服务端：僵尸村民、未转换、有虚弱
 *       if (player.onServer())
 *          zombie.a(subtype == 1 ? 1 : zombie.ab.nextInt(2401) + 3600);  // 附魔=1(无随机)；普通=nextInt(2401)+3600
 *          if (!player.inCreativeMode()) player.convertOneOfHeldItem(null);  // 先开始转换，再非创造扣 1
 *       return true;
 *    }
 * }
 * return false;                                    // 其余返回 false：不接管（现代回退；是否进食非本规则，不保证食用）
 * </pre>
 * 开始状态由 {@code tw.a(int):308-314}（时间/转换标记/移除虚弱/力量时长与放大器 {@code min(difficulty-1,0)}/转换事件）定义；
 * 现代 {@code ZombieVillager.startConverting(UUID,int)} 已有对应核心，故 {@code @Shadow} 复用，**不重复调用**。
 *
 * <p>本 Mixin 在 {@code mobInteract} HEAD 拦截，替换现代 {@code ZombieVillager.mobInteract:164-178} 的差异：
 * <ul>
 *   <li>现代只认普通金苹果、无 {@code isConverting} 门槛、服务端固定随机时间、无客户端预测；</li>
 *   <li>本 Mixin 同时处理普通与附魔金苹果、加 {@code !isConverting} 门槛（**转换中不重启、不再扣**）、附魔时间 1 无随机、
 *       客户端按 canonical 预测（**只判 !isConverting，不查虚弱**）。</li>
 *   <li>非金苹果：不取消，回退原 {@code mobInteract}（→ {@code super} 等）。返回 {@code PASS} 仅表示「本次不因治愈扣除/不接管」，
 *       <b>不保证进食</b>：客户端未转换（无论虚弱）瞄准僵尸村民时按 canonical 亦可能接管；服务端无虚弱/转换中不开始、不因治疗扣除；
 *       {@code PASS} 之后的现代回退是否进食不由本 Mixin 规定（不扩大到进食全局）。</li>
 * </ul>
 * 不改治愈推进扫描、职业/交易/gossip、生成概率、感染工具门槛、声效、其它动物、名单。
 * 附魔/普通映射：现代 {@code Items.ENCHANTED_GOLDEN_APPLE} ↔ R196 subtype 1；{@code Items.GOLDEN_APPLE} ↔ 普通。
 *
 * <p>S1-012：事件 16 治愈开始音效坐标按 canonical {@code tw.handleHealthUpdate:316-323}
 * （{@code u+0.5, v+0.5, w+0.5}）修正为 {@code getX()+0.5, getY()+0.5, getZ()+0.5}
 * （现代 {@code ZombieVillager.handleEntityEvent:211-224} 原为 {@code x, getEyeY(), z}）。
 * 仅在 {@code handleEntityEvent} 的 {@code playLocalSound} 调用点 {@code @ModifyArgs} 改前三参（double）：
 * <b>不 floor、不加眼高</b>；保留音量 {@code 1.0F+nextFloat()}、音高 {@code nextFloat()*0.7F+0.3F}、两次随机调用顺序、
 * {@code delay=false}、当前 sound 映射及 {@code isSilent} 守卫与其它事件的 {@code super} 路径。
 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerCureStartMixin {
	/** 复用现代 startConverting 核心（时间/转换标记/移除虚弱/力量/事件）。 */
	@Shadow
	private void startConverting(UUID player, int time) {
		throw new AssertionError("shadow");
	}

	@Inject(
			method = "mobInteract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"),
			cancellable = true
	)
	private void mite$cureStart(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		ItemStack stack = player.getItemInHand(hand);
		boolean normal = stack.is(Items.GOLDEN_APPLE);
		boolean enchanted = stack.is(Items.ENCHANTED_GOLDEN_APPLE);

		if (!normal && !enchanted) {
			return; // 非金苹果：不取消，回退原 mobInteract
		}

		ZombieVillager self = (ZombieVillager) (Object) this;

		// canonical xy.java:46-48：客户端预测 bT() && !bV() —— 只判「未转换」，**不查虚弱**、不扣物品、不消耗随机。
		// 本实体即僵尸村民（bT() 视为恒真）。与 uf 交互链一致：uf.checkForEntityInteraction:2470-2475 在物品交互
		// true 时返回 true，uf.onPlayerRightClick:2511-2512 随即 return filter.setExclusive(2)（排在后续进食之前）。
		// 即客户端在「未转换」时一律预测交互被接管；服务端条件（含虚弱）另行裁决，二者不一致属原版事实，不由本 Mixin 抹平。
		if (self.level().isClientSide()) {
			boolean predictStart = !self.isConverting();   // canonical：不查虚弱
			cir.setReturnValue(predictStart ? InteractionResult.SUCCESS : InteractionResult.PASS);
			return;
		}

		// canonical xy.java:50-58：服务端需 僵尸村民(本体) 且 !bV() 且有虚弱
		if (!self.isConverting() && self.hasEffect(MobEffects.WEAKNESS)) {
			// canonical xy.java:52：附魔(subtype 1)=1（不调用随机）；普通=nextInt(2401)+3600
			int time = enchanted ? 1 : self.getRandom().nextInt(2401) + 3600;
			// canonical tw.java:308-314：先开始转换（复用现代核心，避免二次调用）
			this.startConverting(player.getUUID(), time);
			// canonical xy.java:53-55：先开始，再非创造扣 1（hasInfiniteMaterials≈创造；consume 自身亦跳过创造）
			if (!player.hasInfiniteMaterials()) {
				stack.consume(1, player);
			}
			cir.setReturnValue(InteractionResult.SUCCESS_SERVER);
			return;
		}

		// 无虚弱 或 转换中：canonical 返回 false -> 返回 PASS（本次不因治愈扣除/不接管；是否进食非本规则）
		cir.setReturnValue(InteractionResult.PASS);
	}

	/**
	 * S1-012：治愈开始（事件 16）音效坐标。
	 * canonical {@code tw.handleHealthUpdate:316-323} 用 {@code u+0.5, v+0.5, w+0.5}；
	 * 现代 {@code ZombieVillager.handleEntityEvent:211-224} 用 {@code x, getEyeY(), z}。
	 * 仅在该 {@code playLocalSound(D,D,D,…)} 调用点修改前三参为 {@code getX()+0.5, getY()+0.5, getZ()+0.5}，
	 * 保留其余参数（sound/source/volume/pitch/delay）；原调用参数（含两次 {@code nextFloat()}）的求值顺序不变。
	 */
	@ModifyArgs(
			method = "handleEntityEvent(B)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/Level;playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"
			)
	)
	private void mite$cureSoundPosition(Args args) {
		ZombieVillager self = (ZombieVillager) (Object) this;
		args.set(0, self.getX() + 0.5);   // canonical u + 0.5（原 getX()）
		args.set(1, self.getY() + 0.5);   // canonical v + 0.5（原 getEyeY()）
		args.set(2, self.getZ() + 0.5);   // canonical w + 0.5（原 getZ()）
	}

	/**
	 * S1-013：治愈加速的固定方块判定。
	 * canonical {@code tw.bX:354-375} 仅比较固定方块 {@code aqz.bu}(iron_bars) 与 {@code aqz.X}(bed，单一床)：
	 * {@code if (var6 == aqz.bu.cF || var6 == aqz.X.cF)}。现代 {@code ZombieVillager.getConversionProgress:289}
	 * 用**可变标签** {@code BlockTags.SPEEDS_UP_ZOMBIE_VILLAGER_CURING}（= iron_bars + #beds）——数据包可增删集合，非 canonical 等价。
	 *
	 * <p>将 {@code getConversionProgress} 内该 {@code BlockState.is(TagKey)} 调用点 Redirect 为固定**对象**匹配：
	 * {@code Blocks.IRON_BARS} 或红床 {@code Blocks.BED.red()}（现代床为 {@code ColorCollection<Block>}，RED 访问器为 {@code red()}；
	 * 本项目名单仅保留 red_bed，删除其它 15 色床与 straw_bed）。
	 * <b>不改变扫描算法任何数值</b>：初始 1、{@code nextFloat()<0.01F} 门、每轴 {@code (int)坐标-4} 至 {@code (int)坐标+4} 排他（8³）、
	 * x/y/z 遍历顺序、匹配上限 14、每命中一次 {@code nextFloat()<0.3F} 决定 +1 且无论成败均累计匹配数；
	 * 仅“匹配判定”由可变标签改为固定对象。未改名单，未加随机。
	 */
	@Redirect(
			method = "getConversionProgress()I",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"
			)
	)
	private boolean mite$cureAccelFixedBlocks(BlockState state, TagKey<Block> tag) {
		// canonical tw.bX:363：var6 == aqz.bu.cF || var6 == aqz.X.cF（iron_bars 或 单一 bed）
		return state.is(Blocks.IRON_BARS) || state.is(Blocks.BED.red());
	}
}
