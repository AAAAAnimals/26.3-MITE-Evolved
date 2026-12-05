package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * R196 {@code ItemGelatinousSphere}（{@code yc.aO} id 85，5 子类型）——工单 #40 §C。
 *
 * <ul>
 *   <li>子类型（{@code ItemGelatinousSphere.names}）：{@code green/ochre/crimson/gray/black}（0..4）；</li>
 *   <li>{@code getAttackDamage(subtype) = subtype < 3 ? subtype + 1 : subtype}（{@code :84-86}）；</li>
 *   <li>{@code getDamageType(subtype) = subtype != 3 && subtype != 4 ? nb.pepsin : nb.acid}（{@code :96-98}）⇒
 *       {@code hasPepsin} = 0..2、{@code isAcidic} = 3/4；</li>
 *   <li>{@code onItemRightClick}：非创造消耗 1 + {@code addHungerServerSide(0.25F * enduranceModifier)} + {@code random.bow}
 *       + 生成 {@code EntityGelatinousSphere(world, player, this, subtype)}。</li>
 * </ul>
 *
 * <p><b>登记（适配）**：端口无 R196 物品子类型机制 ⇒ 以 **5 个独立物品** {@code mite:gelatinous_sphere_<color>} 表达
 * （子类型 = 注册序）；贴图取自 R196 原包
 * {@code assets/minecraft/textures/items/gelatinous_sphere/<color>.png}（已提取，非自造）。
 */
public final class MiteGelatinousSpheres {
	private MiteGelatinousSpheres() {
	}

	public static final String[] COLORS = {"green", "ochre", "crimson", "gray", "black"};
	public static final List<Item> ITEMS = new ArrayList<>();

	public static void register() {
		if (!ITEMS.isEmpty()) {
			return;
		}

		for (String color : COLORS) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
					Identifier.fromNamespaceAndPath("mite", "gelatinous_sphere_" + color));
			Item item = new Item(new Item.Properties().setId(key)) {
				@Override
				public void appendHoverText(net.minecraft.world.item.ItemStack stack, Item.TooltipContext context,
						net.minecraft.world.item.component.TooltipDisplay display,
						java.util.function.Consumer<net.minecraft.network.chat.Component> builder,
						net.minecraft.world.item.TooltipFlag flag) {
					super.appendHoverText(stack, context, display, builder, flag);
					if (flag.isAdvanced()) {
						// ItemGelatinousSphere:75-79: empty line, then a.j (BLUE); damage excludes the impact's +1.
						builder.accept(net.minecraft.network.chat.Component.empty());
						String format = net.minecraft.locale.Language.getInstance().getOrDefault("item.tooltip.missileDamage");
						builder.accept(net.minecraft.network.chat.Component.literal(String.format(java.util.Locale.ROOT,
								format, attackDamage(subtypeOf(stack.getItem())))).withStyle(net.minecraft.ChatFormatting.BLUE));
					}
				}
			};
			Registry.register(BuiltInRegistries.ITEM, key, item);
			ITEMS.add(item);
		}
	}

	/** R196 子类型（注册序）；{@code -1} = 非本类物品。 */
	public static int subtypeOf(Item item) {
		return ITEMS.indexOf(item);
	}

	/** R196 {@code ItemGelatinousSphere.getAttackDamage(subtype):84-86}。 */
	public static int attackDamage(int subtype) {
		return subtype < 3 ? subtype + 1 : subtype;
	}

	/** R196 {@code getDamageType(subtype):96-98}：{@code nb.pepsin}。 */
	public static boolean hasPepsin(int subtype) {
		return subtype != 3 && subtype != 4;
	}

	/** R196 {@code getDamageType(subtype):96-98}：{@code nb.acid}。 */
	public static boolean isAcidic(int subtype) {
		return subtype == 3 || subtype == 4;
	}
}
