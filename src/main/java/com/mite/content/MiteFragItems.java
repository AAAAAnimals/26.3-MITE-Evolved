package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * canonical 碎片物品 {@code yc.fragsCreeper} / {@code yc.fragsInfernalCreeper} / {@code yc.fragsNetherspawn}
 * 的现代注册点（R196 {@code yc.java:455} id 954 {@code "frag/creeper"}、
 * {@code yc.java:456} id 955 {@code "frag/infernal_creeper"}、{@code yc.java:508} id 1020 {@code "frag/netherspawn"}）。
 *
 * <p>这三件物品在 R196 里**只能**由 {@code nn.spawnFragParticles():2743-2754} 作为
 * {@code EnumParticle.iconcrack} 的贴图来源使用，没有任何合成/掉落/交互路径；端口同样只作为
 * {@link MiteFragParticles} 的粒子贴图载体注册（物品贴图文件直接取自 R196 原包，未自造）。
 *
 * <p>注册时机：{@link #register()} 必须由 {@code MiteMod} 的静态初始化期调用（与 {@code MiteCoins} 等一致）。
 * 若调用点缺失，{@link #fragsCreeper()} 等查询返回 {@code null}，粒子链自动跳过（不抛异常、不悬念空注册）。
 */
public final class MiteFragItems {
	public static final Identifier FRAGS_CREEPER_ID = Identifier.fromNamespaceAndPath("mite", "frags_creeper");
	public static final Identifier FRAGS_INFERNAL_CREEPER_ID = Identifier.fromNamespaceAndPath("mite", "frags_infernal_creeper");
	public static final Identifier FRAGS_NETHERSPAWN_ID = Identifier.fromNamespaceAndPath("mite", "frags_netherspawn");

	/** canonical {@code tf:190 getFragParticle() -> yc.fragsCreeper.cv}。 */
	public static Item fragsCreeper() {
		return BuiltInRegistries.ITEM.getValue(FRAGS_CREEPER_ID);
	}

	/** canonical {@code EntityInfernalCreeper:36 -> yc.fragsInfernalCreeper.cv}。 */
	public static Item fragsInfernalCreeper() {
		return BuiltInRegistries.ITEM.getValue(FRAGS_INFERNAL_CREEPER_ID);
	}

	/** canonical {@code EntityNetherspawn:44 -> yc.fragsNetherspawn.cv}。 */
	public static Item fragsNetherspawn() {
		return BuiltInRegistries.ITEM.getValue(FRAGS_NETHERSPAWN_ID);
	}

	/** 由 {@code MiteMod} 在静态初始化期调用，触发三件碎片物品的注册。 */
	public static void register() {
		register(FRAGS_CREEPER_ID);
		register(FRAGS_INFERNAL_CREEPER_ID);
		register(FRAGS_NETHERSPAWN_ID);
	}

	private static void register(Identifier id) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
		Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)
                .overrideDescription("item." + id.getPath() + ".name")));
	}

	private MiteFragItems() {
	}
}
