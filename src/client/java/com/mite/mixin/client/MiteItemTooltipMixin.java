package com.mite.mixin.client;

import java.util.List;

import com.mite.content.MiteArmorProtection;
import com.mite.content.MiteAncientMetalBucket;
import com.mite.content.MiteComponents;
import com.mite.content.MiteQuality;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 物品详细信息（{@code ye.getTooltip:667-798}）——按 canonical 行序与显示门实现。
 *
 * <ul>
 *   <li>名称 + 创造 {@code #id}（{@code ye:672-687}，门 = **Shift + 创造**，{@code h()} 时带 {@code /subtype}、
 *       {@code hasSignature()} 时带 {@code [signature]}（端口无签名串，登记）；</li>
 *   <li>品质行（{@code ye:697-699}）：紧随名称，{@code a.h}(§7) + {@code quality.getDescriptor()}；</li>
 *   <li>护甲防护（{@code wh.addInformation:238-244}，门 = **该物品属于 wh** + Shift）：空行 + {@code item.tooltip.protectionBonus}
 *       （{@code formatFloat(protection, protection<1?2:1)}）；</li>
 *   <li>银武器（{@code ye:760-765}，Shift + {@code xj} 材质 silver）→ {@code item.tooltip.bonusVsUndead}；</li>
 *   <li>品质耐久 ±%（{@code ye:767-774}，Shift + 有品质）→ {@code a.m}/§c 或 {@code a.j}/§9；</li>
 *   <li>artifact（{@code ye:776-779}，**无 Shift 门**）→ 空行 + {@code a.l}(§b) + "Artifact"；</li>
 *   <li>flavor_text（{@code ye:781-789}，Shift + 有该数据）→ 空行 + {@code a.i}(§8)+{@code a.u}(§o)，120 像素换行；</li>
 *   <li>耐久（{@code ye:791-798}，门 = **Shift && (F3+H || 创造) && g()**）：空行 + {@code item.tooltip.durability + " " + (max-damage) + " / " + max}
 *       （{@code i()} 未损坏时只输出 {@code max}）。</li>
 * </ul>
 *
 * <p>Shift 门取现代 {@code InputConstants.isKeyDown(KEY_LSHIFT/RSHIFT)}（R196 {@code awe.p()=Keyboard.isKeyDown(42)||54}）。
 *
 * <p><b>移除的现代行</b>：整段 attribute 段（{@code addAttributeTooltips}，含 "When in main hand:" 武器行与
 * 攻击速度行）＋ 原版 F3+H 的 {@code item.durability}（与 {@code ye:791-798} 重复）。依据：{@code ye:737-758}
 * 只在 Shift 且物品自带 {@code AttributeModifiers} 时输出，而 MITE 物品在 R196 不设该字段；R196 亦无 attack_speed。
 *
 * <p><b>登记（未完成）</b>：① {@code [signature]}（{@code ye:685-687}，端口无签名串）；② {@code is_map} 分支
 * （{@code ye:688-694}）；③ artifact 以「带 {@code MiteComponents.REFERENCE_INDEX} 的创世之书」近似
 * {@code isArtifact()}；④ addInformation 已接 食物（yc:839-866）/箭（ItemArrow:76-86）/金属强化弓（wp:168-176）
 * 与工具攻击（xj.h + ye:737-758）；其它类（钓鱼竿/附魔书/烟花…）仍未接。
 * **未游戏验证**。
 */
@Mixin(ItemStack.class)
public class MiteItemTooltipMixin {
	/** 懒加载 R196 legacy id 表（{@code /data/mite/reference/port_to_r196_ids.tsv}，客户端可读）；block 项显示 id = 块 id + 256（1.6.4）。 */
	@org.spongepowered.asm.mixin.Unique
	private static java.util.Map<String, Integer> mite$portToR196;

	@org.spongepowered.asm.mixin.Unique
	private static Integer mite$lookupR196Id(net.minecraft.world.item.ItemStack stack) {
		if (mite$portToR196 == null) {
			mite$portToR196 = com.mite.content.MiteReferenceTables.tooltipIds(); // OPT-25/26: shared, preloaded cache
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(stack.getItem());

		if (id == null) {
			return null;
		}

		Integer found = mite$portToR196.get(id.toString());

		if (found != null) {
			return found;
		}

		// R196 ItemRunestone 是**单物品 16 metadata**；端口以 `_1.._15` 表达子类型 ⇒ 回退到基名 id
		// （表内仅有 `minecraft:runestone_mithril` / `_adamantium`）。
		String path = id.getPath();

		if (path.startsWith("runestone_mithril_") || path.startsWith("runestone_adamantium_")) {
			return mite$portToR196.get(id.getNamespace() + ":" + path.substring(0, path.lastIndexOf('_')));
		}

		return null;
	}

	@Inject(method = "getTooltipLines(Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;)Ljava/util/List;",
			at = @At("RETURN"))
	private void mite$r196Tooltip(Item.TooltipContext context, Player player, TooltipFlag tooltipFlag,
			CallbackInfoReturnable<List<Component>> cir) {
		ItemStack self = (ItemStack) (Object) this;
		List<Component> lines = cir.getReturnValue();

		if (lines == null) {
			return;
		}
		// R196 ye.getTooltip has no modern component-count diagnostic.
		lines.removeIf(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
				&& "item.components".equals(text.getKey()));
		if (player == null) {
			return;
		}

		boolean extended = com.mojang.blaze3d.platform.InputConstants.isKeyDown(
				com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
				|| com.mojang.blaze3d.platform.InputConstants.isKeyDown(
						com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT);

		// ye:672-687：创造 + Shift（non-map）→ 名称行追加 `(#%04d[/%d])`（`h()`=物品类型有子类型时带 subtype）。
		if (extended && player.hasInfiniteMaterials() && !self.is(net.minecraft.world.item.Items.FILLED_MAP)
				&& !lines.isEmpty()) {
			Integer r196Id = mite$lookupR196Id(self);

			if (r196Id != null) {
				Integer subtype = mite$r196Subtype(self);
				String suffix = subtype == null
						? String.format(java.util.Locale.ROOT, "#%04d", r196Id)
						: String.format(java.util.Locale.ROOT, "#%04d/%d", r196Id, subtype);
				lines.set(0, lines.get(0).copy().append(" (" + suffix + ")"));
			}
		}

		// ye:697-699：品质行紧随名称；R196 EnumQuality.getDescriptor() = Translator.get("quality.<name>")，色 a.h = LIGHT_GRAY(0xC0C0C0)。
		MiteQuality quality = self.get(MiteComponents.QUALITY);

		if (quality != null && !lines.isEmpty()) {
			lines.add(1, Component.translatable("quality." + quality.name().toLowerCase(java.util.Locale.ROOT))
					.withStyle(ChatFormatting.GRAY)); // R196 a.h = §7 灰(170,170,170)
		}

		// ye:719 var4.addInformation(...)：各物品类的附加信息（Shift 门由各实现自带）。
		if (extended) {
			mite$r196AddInformation(self, player, lines);
		}

		// wh:238-244：护甲防护（Shift）——canonical 门是「该物品属于 wh(ItemArmor)」，不看保护值（0 也输出）。
		if (extended && MiteArmorProtection.isR196Armor(self)) {
			float protection = MiteArmorProtection.protectionAfterDamageFactor(self, player);
			int decimalPlaces = protection < 1.0F ? 2 : 1;
			lines.add(Component.empty());
			lines.add(Component.translatable("item.tooltip.protectionBonus",
					String.format(java.util.Locale.ROOT, "%." + decimalPlaces + "f", protection))
					.withStyle(ChatFormatting.BLUE)); // R196 a.j = §9 蓝(85,85,255)
		}

		// ye:737-758：attribute 段（Shift 且 D() 非空）。R196 只有 xj.h():244-248（全部工具/武器）
		// 放入 `generic.attackDamage` op0 = getCombinedDamageVsEntity() ⇒ 空行 + a.j(§9) "+N 攻击伤害"。
		if (extended) {
			Double attack = mite$r196ToolAttack(self);

			if (attack != null && attack != 0.0) {
				lines.add(Component.empty());
				java.text.DecimalFormat format = new java.text.DecimalFormat("#.###"); // ye.a
				Component name = Component.translatable(
						net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE.value().getDescriptionId());

				if (attack > 0.0) {
					lines.add(Component.translatable("attribute.modifier.plus.0", format.format(attack), name)
							.withStyle(ChatFormatting.BLUE));
				} else {
					lines.add(Component.translatable("attribute.modifier.take.0", format.format(-attack), name)
							.withStyle(ChatFormatting.RED));
				}
			}
		}

		// ye:760-765：银武器（xj 材质 silver）→ 对亡灵额外伤害（仅 extended=Shift）。
		net.minecraft.resources.Identifier heldId = self.isEmpty() ? null
				: net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(self.getItem());

		if (extended && heldId != null && "mite".equals(heldId.getNamespace())
				&& heldId.getPath().startsWith("silver_")
				&& com.mite.content.MiteToolStats.of(self) != null) {
			lines.add(Component.translatable("item.tooltip.bonusVsUndead")
					.withStyle(ChatFormatting.WHITE)); // R196 a.p = §f 白
		}

		// ye:767-774：品质耐久 ±%（仅 extended=Shift）。
		if (extended && quality != null) {
			float modifier = quality.getDurabilityModifier();

			if (modifier < 1.0F) {
				lines.add(Component.translatable("item.tooltip.durabilityPenalty", (int) ((1.0F - modifier) * 100.0F))
						.withStyle(ChatFormatting.RED)); // R196 a.m = §c 红(255,85,85)
			} else if (modifier > 1.0F) {
				lines.add(Component.translatable("item.tooltip.durabilityBonus", (int) ((modifier - 1.0F) * 100.0F))
						.withStyle(ChatFormatting.BLUE)); // R196 a.j = §9 蓝
			}
		}

		// ye:776-779：artifact（**无 Shift 门**）→ 空行 + a.l(§b 青) + "Artifact"。
		// 端口 artifact = 带 MiteComponents.REFERENCE_INDEX 的创世之书（登记：该映射为近似）。
		if (self.has(MiteComponents.REFERENCE_INDEX)) {
			lines.add(Component.empty());
			lines.add(Component.literal("Artifact").withStyle(ChatFormatting.AQUA));
		}

		// ye:781-789：flavor_text（Shift + 有该数据）→ 空行 + a.i(§8 DARK_GRAY) + a.u(§o ITALIC) + 按 120 像素换行
		// （canonical `atv.O.l.c(text, 120)`）。
		if (extended) {
			String flavor = self.get(MiteComponents.REFERENCE_FLAVOR_TEXT);

			if (flavor != null && !flavor.isEmpty()) {
				lines.add(Component.empty());

				for (net.minecraft.network.chat.FormattedText piece : Minecraft.getInstance().font.getSplitter()
						.splitLines(flavor, 120, net.minecraft.network.chat.Style.EMPTY)) {
					lines.add(Component.literal(piece.getString())
							.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
				}
			}
		}

		// ye:791-798：Shift && (F3+H || creative) && g()；i() 决定「N / M」或仅「M」。
		boolean advanced = Minecraft.getInstance().options.advancedItemTooltips;

		if (extended && (advanced || player.hasInfiniteMaterials()) && self.isDamageableItem()) {
			Component head = Component.translatable("item.tooltip.durability");
			int max = self.getMaxDamage();
			lines.add(Component.empty());

			if (self.isDamaged()) { // ye.i()
				lines.add(head.copy().append(" " + (max - self.getDamageValue()) + " / " + max));
			} else {
				lines.add(head.copy().append(" " + max));
			}
		}

		// 去掉 R196 不应有的现代行：
		// ① 原版「攻击速度 N」属性行（R196 无 attack_speed 概念；工单 ②③ 的可见影响）；
		// ② 原版 F3+H 的 `item.durability`（与上方 ye:791-798 重复输出）。
		// 注：整段现代 attribute 行（含「When in main hand:/When worn:」）已由 `addAttributeTooltips` 取消。
		String attackSpeedName = Component.translatable(
				net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED.value().getDescriptionId())
				.getString();
		lines.removeIf(line -> {
			if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translatable
					&& "item.durability".equals(translatable.getKey())) {
				return true;
			}

			return line.getString().trim().endsWith(attackSpeedName);
		});
	}

	/**
	 * R196 的现代 attribute 段整体不显示：{@code ye:737-758} 只在 {@code par2}(Shift) 且物品自带
	 * {@code AttributeModifiers}（{@code D()} 非空）时输出，而 MITE 物品在 R196 不设该字段
	 * （{@code D()} 回退 {@code this.b().h()} = 空）；且 R196 无 attack_speed 概念。
	 * 端口现行「攻击伤害/攻击速度 + When in main hand:」只是现代承载（{@code MiteTools} 用 ATTACK_DAMAGE
	 * 表达 R196 合计攻击），并非 R196 tooltip 内容 ⇒ 整段取消。
	 */
	@Inject(method = "addAttributeTooltips(Ljava/util/function/Consumer;Lnet/minecraft/world/item/component/TooltipDisplay;Lnet/minecraft/world/entity/player/Player;)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196NoAttributeTooltips(java.util.function.Consumer<Component> consumer,
			net.minecraft.world.item.component.TooltipDisplay display, Player player,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		ci.cancel();
	}

	/** R196 {@code a.BROWN('g',192,144,96)}。 */
	@org.spongepowered.asm.mixin.Unique
	private static final net.minecraft.network.chat.TextColor MITE$BROWN =
			net.minecraft.network.chat.TextColor.fromRgb(0xC09060);

	/**
	 * R196 {@code yc.addInformation} 子类实现（调用前已判 extended）：
	 * <ul>
	 *   <li>食物 {@code yc:839-866}：空行；红蘑菇（{@code aqz.al}）两行 §c；否则饱和度
	 *       （含糖且胰岛素抵抗 ⇒ 抵抗等级色 mild §e / moderate §6 / severe §c，否则 BROWN）+ 营养（BROWN）；
	 *       饱和度取 {@code getSatiation(player):1224-1230}（不能代谢糖 ⇒ 扣糖）。</li>
	 *   <li>箭 {@code ItemArrow:76-86}：空行；§9 missileDamage（材质伤害取整）；银 §f bonusVsUndead；§7 missileRecovery。</li>
	 *   <li>弓 {@code wp:168-176}：强化材质为金属 ⇒ 空行 + §9 velocityBonus（秘银 25，否则 10）。</li>
	 * </ul>
	 */
	@org.spongepowered.asm.mixin.Unique
	private static void mite$r196AddInformation(ItemStack self, Player player, List<Component> lines) {
		// ItemHorseArmor:51-58: the horse item's own addInformation, independent of wh armor.
		float barding = MiteArmorProtection.bardingProtection(self);
		if (barding > 0.0F) {
			lines.add(Component.empty());
			lines.add(Component.translatable("item.tooltip.protectionBonus",
					String.format(java.util.Locale.ROOT, "%.1f", barding)).withStyle(ChatFormatting.BLUE));
		}
		// wr:385-397: Shift only. The same material probability drives actual lava pickup.
		var bucketContent = MiteAncientMetalBucket.contentOf(self.getItem());
		if (bucketContent == MiteAncientMetalBucket.Content.WATER || bucketContent == MiteAncientMetalBucket.Content.LAVA) {
			if (player.totalExperience >= 100) {
				lines.add(Component.translatable("item.tooltip.placeBucketAsSource").withStyle(
						bucketContent == MiteAncientMetalBucket.Content.WATER ? ChatFormatting.BLUE : ChatFormatting.RED));
			}
			if (bucketContent == MiteAncientMetalBucket.Content.LAVA) {
				int percent = (int) (MiteAncientMetalBucket.metalOf(self.getItem()).meltChance() * 100.0F);
				if (percent > 0) {
					lines.add(Component.empty());
					lines.add(Component.translatable("item.tooltip.whenBucketFilled").withStyle(ChatFormatting.DARK_PURPLE));
					lines.add(Component.translatable("item.tooltip.chanceOfBucketMelting", percent).withStyle(ChatFormatting.RED));
				}
			}
		}
		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(self.getItem());
		com.mite.food.MiteFoodValues.Value food = id == null ? null : com.mite.food.MiteFoodValues.get(id);

		if (food != null) {
			int nutrition = food.nutrition();
			int satiation = food.satiation();
			boolean canMetabolize = !(player instanceof com.mite.player.MitePlayerData data)
					|| data.mite$canMetabolizeFoodSugars();

			if (!canMetabolize && food.sugar() > 0) {
				satiation = food.sugar() < 1000 ? satiation - 1 : satiation - food.sugar() / 1000;
			}

			if (food.satiation() > 0 || nutrition > 0) {
				lines.add(Component.empty());

				if (self.is(net.minecraft.world.item.Items.RED_MUSHROOM)) {
					lines.add(Component.translatable("item.tooltip.satiation", satiation).withStyle(ChatFormatting.RED));
					lines.add(Component.translatable("item.tooltip.nutrition", nutrition).withStyle(ChatFormatting.RED));
					return;
				}

				if (food.satiation() > 0) {
					int level = player instanceof com.mite.player.MitePlayerData data
							? data.mite$getInsulinResistanceLevel() : -1;
					net.minecraft.network.chat.MutableComponent line =
							Component.translatable("item.tooltip.satiation", satiation);

					if (food.sugar() > 0 && level >= 0) {
						line.withStyle(level == 0 ? ChatFormatting.YELLOW
								: level == 1 ? ChatFormatting.GOLD : ChatFormatting.RED);
					} else {
						line.withStyle(style -> style.withColor(MITE$BROWN));
					}

					lines.add(line);
				}

				if (nutrition > 0) {
					lines.add(Component.translatable("item.tooltip.nutrition", nutrition)
							.withStyle(style -> style.withColor(MITE$BROWN)));
				}
			}

			return;
		}

		if (com.mite.content.MiteArrows.isMiteArrow(self)) {
			// getMaterialDamageVsEntity = (getDamage() - 0.5) / 0.5（MiteArrows.arrowDamage = 0.5 + 材质×0.5）。
			int materialDamage = (int) ((com.mite.content.MiteArrows.arrowDamage(self) - 0.5F) * 2.0F);
			lines.add(Component.empty());
			lines.add(Component.translatable("item.tooltip.missileDamage", materialDamage)
					.withStyle(ChatFormatting.BLUE));

			if (com.mite.content.MiteArrows.isSilver(self)) {
				lines.add(Component.translatable("item.tooltip.bonusVsUndead").withStyle(ChatFormatting.WHITE));
			}

			lines.add(Component.translatable("item.tooltip.missileRecovery",
					(int) (com.mite.content.MiteArrows.recoveryChance(self) * 100.0F)).withStyle(ChatFormatting.GRAY));
			return;
		}

		boolean mithrilBow = com.mite.content.MiteBows.isBow(self, com.mite.content.MiteBows.MITHRIL_BOW);

		if (mithrilBow || com.mite.content.MiteBows.isBow(self, com.mite.content.MiteBows.ANCIENT_METAL_BOW)) {
			lines.add(Component.empty());
			lines.add(Component.translatable("item.tooltip.velocityBonus", mithrilBow ? 25 : 10)
					.withStyle(ChatFormatting.BLUE));
		}
	}

	/**
	 * R196 {@code xj.h()} 的 {@code generic.attackDamage} = {@code getCombinedDamageVsEntity()}（{@code xj:24/46-50}）。
	 * 仅 R196 工具/武器（{@code MiteToolStats.of != null}）；原版 id 保留件取 {@code vanillaCombinedDamage}，
	 * MITE 件的 ATTACK_DAMAGE 修饰符即 R196 合计攻击（{@code MiteTools.java:192-195}）。
	 */
	@org.spongepowered.asm.mixin.Unique
	private static Double mite$r196ToolAttack(ItemStack self) {
		if (com.mite.content.MiteToolStats.of(self) == null) {
			return null;
		}

		Float vanilla = com.mite.content.MiteToolStats.vanillaCombinedDamage(self);

		if (vanilla != null) {
			return (double) vanilla;
		}

		return self.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
				net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
				.compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 0.0,
						net.minecraft.world.entity.EquipmentSlot.MAINHAND);
	}

	/** R196 {@code ye.h():198-200} = 物品类型有子类型（{@code yc.g[d].n()}）；端口对应 R196 单物品 16 metadata 的符文石。 */
	@org.spongepowered.asm.mixin.Unique
	private static Integer mite$r196Subtype(net.minecraft.world.item.ItemStack stack) {
		net.minecraft.world.item.component.BlockItemStateProperties state = stack
				.get(net.minecraft.core.component.DataComponents.BLOCK_STATE);

		return state == null ? null : state.get(com.mite.content.MiteRunestoneBlock.RUNE);
	}
}
