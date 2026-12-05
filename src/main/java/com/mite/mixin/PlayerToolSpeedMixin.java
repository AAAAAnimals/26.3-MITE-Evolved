package com.mite.mixin;

import com.mite.content.MiteLevel;
import com.mite.content.MiteToolStats;
import com.mite.food.MiteFoodData;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 **玩家层**采掘速度（{@code uf.getCurrentPlayerStrVsBlock:859-928}）。
 *
 * <p>现代 {@code Player.getDestroySpeed:583-608} 只读 ItemStack 值并乘算现代效果/属性，缺少 R196 玩家层语义。
 * 本 mixin 分段补齐：
 * <ol>
 *   <li>{@link #mite$zeroHardness}：硬度 0 → 直接返回 {@code 1.0F}（{@code uf:866-868}，绕过后续全部倍率）。</li>
 *   <li>{@link #mite$playerBaseSpeed}：工具层 {@code <1.0} 时按 {@code uf.java:875-893} 递归徒手判定
 *       （需工具→0，否则→1）；按 {@code uf.java:882-886} 对手持 {@code digging} 附魔加 {@code +lvl*lvl+1}
 *       （仅工具层 {@code >=1} 分支）；并按 {@code uf.java:896-905} 对蛛网（web）在非有效物品（shears/sword）时 {@code ×0.2}。</li>
 *   <li>{@link #mite$fatigueR196}：按 {@code uf.java:911-913} 将现代挖掘疲劳 {@code 0.3^(amp+1)} **替换**为 R196 {@code 1-(amp+1)*0.2}（非叠加）。</li>
 *   <li>{@link #mite$playerEnergyAndLevel}：方法 RETURN 处按 {@code uf.java:923-927} 施加
 *       食物能量 {@code !hasFoodEnergy → /=5} 与 HARVESTING {@code *= 1+level*0.02}。</li>
 * </ol>
 *
 * <p><b>不重复套用</b>现代已有分支（haste、离地）；采掘加成({@code uf:882-886})（R196 便携方块 {@code uf:873-874} 已由 {@code MitePortableBlocks} 覆盖）。
 * 水中÷5({@code uf:915-917}) **已覆盖**：{@link #mite$r196WaterSpeed} 就挂在现代 {@code getDestroySpeed} 的 {@code INVOKE onGround}
 * 之前，先按 {@code aaw.h(this)}（{@link #hasAquaAffinity}）判 {@code /= 5.0F}，顺序 = digSpeed/digSlow 之后、{@code !onGround} 之前。
 */
@Mixin(Player.class)
public class PlayerToolSpeedMixin {
	/**
	 * R196 {@code uf.getCurrentPlayerStrVsBlock:866-868}：{@code block_hardness == 0.0F} 时**直接返回 1.0F**，
	 * 发生在任何工具/效果/水中/离地/能量/等级判定之前。
	 *
	 * <p>现代 {@code Player.getDestroySpeed:583-608} 无此守卫。本项目已有玩家层回退 {@link #mite$playerBaseSpeed}
	 * 只会把“非需工具块”的工具层 {@code <1} 回退为 {@code 1}，但随后仍会被现代效果/离地以及本文
	 * {@link #mite$playerEnergyAndLevel} 的能量/等级倍率改写；R196 对硬度 0 固定返回 {@code 1.0}（绕过全部后续倍率）。
	 * 此处按原版在 HEAD 取消并返回 1.0F。
	 *
	 * <p>硬度取值共用状态映射，包含作物年龄和病害位；现代默认硬度仅为未映射方块的回退。
	 */
	@Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
	private void mite$zeroHardness(BlockState state, CallbackInfoReturnable<Float> cir) {
		if (com.mite.content.MiteStartingBlockHardness.of(state, state.getBlock().defaultDestroyTime()) == 0.0F) {
			cir.setReturnValue(1.0F);
		}
	}

	@Redirect(method = "getDestroySpeed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F"))
	private float mite$playerBaseSpeed(ItemStack stack, BlockState state) {
		// uf:873-874：便携方块绕过工具门，工具层基值 = 4×硬度（由 PlayerBlockProgressMixin 设置）。
		Float portableBase = com.mite.content.MitePortableBlocks.activePortableBase();

		if (portableBase != null) {
			return portableBase.floatValue();
		}

		float toolSpeed = stack.getDestroySpeed(state);
		// uf:887-893：空手也必须经过需工具判定。现代空栈默认速度1会绕过它。
		// yc.getStrVsBlock默认0；没有采掘组件的普通物品同样递归徒手，不能拿食物凿石。
		if (stack.isEmpty() || MiteToolStats.of(stack) == null
				&& !stack.has(net.minecraft.core.component.DataComponents.TOOL)
				&& !(stack.getItem() instanceof ShearsItem)) toolSpeed = 0.0F;
		float base;

		if (toolSpeed < 1.0F) {
			// 工具层 <1 → 徒手回退分支（uf:887-893），原版此路径不再加采掘加成。
			base = MiteToolStats.requiresTool(state) ? 0.0F : 1.0F;
		} else {
			base = toolSpeed;

			// R196 uf.java:882-886：手持物品有 digging 附魔（aau.r=aat）时 str += lvl*lvl+1（加法项，在蛛网之前）。
			int digging = mite$diggingLevel((Player) (Object) this, stack);
			if (digging > 0) {
				base += (float) (digging * digging + 1);
			}
		}

		// R196 uf.java:896-905：蛛网（aqz.ab=web）除非手持对 web 有效的物品（yx=shears、zl=sword，材质 akc.F），
		// 否则 str *= 0.2F。此处在工具/徒手结果处（现代效果之前）施加，顺序与 uf:896-905 一致。
		if (state.is(Blocks.COBWEB) && !mite$effectiveAgainstWeb(stack, state)) {
			base *= 0.2F;
		}

		return base;
	}

	/**
	 * R196 {@code aaw.c = a(aau.r.z, heldItem)}（{@code aaw.java:164-166}）：手持物品上 {@code digging} 附魔
	 * （{@code aau.r = aat}，id32，`aat.java:8`）的等级；`aau.getNumLevels()=5`。
	 */
	private static int mite$diggingLevel(Player player, ItemStack stack) {
		return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.get(Identifier.fromNamespaceAndPath("mite", "digging"))
				.map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack))
				.orElse(0);
	}

	/**
	 * R196 {@code uf:898/902} 的 {@code held_item.isTool() && getAsTool().isEffectiveAgainstBlock(web,0)}。
	 * 用**已建模 MITE 工具**判定：{@link MiteToolStats#of} 且 {@link MiteToolStats#isEffective}（`zl.java:4` 有效集含 `akc.F`(web)，
	 * 剑/匕首/小刀继承，故均豁免 ×0.2）；并保留 vanilla {@code ShearsItem} 兼容（对应 R196 `yx`）。
	 * 不使用 id 名称后缀启发式。
	 */
	private static boolean mite$effectiveAgainstWeb(ItemStack stack, BlockState state) {
		if (stack.isEmpty()) {
			return false;
		}

		if (stack.getItem() instanceof ShearsItem) {
			return true;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		return tool != null && MiteToolStats.isEffective(tool, state);
	}

	/**
	 * R196 {@code uf.getCurrentPlayerStrVsBlock:911-913}：挖掘疲劳 {@code str *= 1.0F - (amp+1)*0.2F}
	 * （{@code ni.f} = {@code potion.digSlowDown}）。
	 *
	 * <p>现代 {@code Player.getDestroySpeed:593-597} 用 {@code Math.pow(0.3, amp+1)}，与 R196 数值不同。
	 * 此处**替换**（非叠加）现代该乘数：现代调用参数 {@code base=0.3、exponent=amp+1}，故返回 {@code 1 - exponent*0.2}。
	 * {@code ni.e}（digSpeed）现代 {@code ×1+(amp+1)*0.2} 与 R196 一致，不改。
	 *
	 * <p>边界：{@code amp=0..4 → 0.8/0.6/0.4/0.2/0.0}；{@code amp>=5 → 负值}（原版经 {@code getRelativeBlockHardness}
	 * 判不可破；现代负进度行为未单测，列为待用户验证）。
	 */
	@Redirect(method = "getDestroySpeed", at = @At(value = "INVOKE", target = "Ljava/lang/Math;pow(DD)D"))
	private double mite$fatigueR196(double base, double exponent) {
		// uf.java:912 为 **float** 运算：str *= 1.0F - (amp+1)*0.2F。此处按原运算类型在 float 内计算后扩宽为 double 返回；
		// 现代调用端 `float scale = (float)Math.pow(...); speed *= scale;` 再收窄回 float 并做 float 乘算，语义一致。
		// 不加自定义钳制。
		float multiplier = 1.0F - (float) exponent * 0.2F;
		return multiplier;
	}

	/**
	 * R196 {@code uf.getCurrentPlayerStrVsBlock:923-927}（在现代效果/水中/离地之后施加，顺序一致）：
	 * {@code if (!hasFoodEnergy()) str /= 5;} {@code str *= 1 + getLevelModifier(HARVESTING);}。
	 * 工具层 0（需工具）经此仍为 0，不会错误变为可挖。
	 */
	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void mite$playerEnergyAndLevel(BlockState state, CallbackInfoReturnable<Float> cir) {
		// uf:866-868提前返回；RETURN注入也可能命中HEAD取消路径，不能再乘能量/等级。
		if (com.mite.content.MiteStartingBlockHardness.of(state, state.getBlock().defaultDestroyTime()) == 0.0F) {
			cir.setReturnValue(1.0F);
			return;
		}
		Player self = (Player) (Object) this;
		float speed = cir.getReturnValueF();


		// uf.java:1890-1892 hasFoodEnergy() = satiation + nutrition != 0
		if (self.getFoodData() instanceof MiteFoodData foodData && !foodData.mite$stats().hasFoodEnergy()) {
			speed /= 5.0F;
		}

		// uf.java:618-620/927 getLevelModifier(HARVESTING) = level * 0.02F
		speed *= 1.0F + MiteLevel.levelModifier(self, MiteLevel.Bonus.HARVESTING);

		cir.setReturnValue(speed);
	}

	@Redirect(method = "getDestroySpeed", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;isEyeInFluid(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean mite$replaceModernWaterMultiplier(Player player, net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> tag) {
		return false;
	}

	@Inject(method = "getDestroySpeed", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;onGround()Z"))
	private void mite$r196WaterSpeed(BlockState state, CallbackInfoReturnable<Float> cir,
			@com.llamalad7.mixinextras.sugar.Local(ordinal = 0) com.llamalad7.mixinextras.sugar.ref.LocalFloatRef speed) {
		Player self = (Player) (Object) this;
		if (self.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) && !hasAquaAffinity(self)) {
			speed.set(speed.get() / 5.0F);
		}
	}

	/** R196 {@code aaw.h(entity)}：任一护甲件带 {@code aqua_affinity}（{@code of:915 !aaw.h(this)} 的取反）。 */
	private static boolean hasAquaAffinity(net.minecraft.world.entity.LivingEntity entity) {
		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
				net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
			if (com.mite.content.MiteEnchantments.itemLevel(entity.getItemBySlot(slot), "minecraft:aqua_affinity") > 0) {
				return true;
			}
		}

		return false;
	}
}
