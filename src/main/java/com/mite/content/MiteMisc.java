package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.LinkedHashMap;
import java.util.Map;

/** MITE 杂项物品。当前：皮筋（R107，替代绳子）。 */
public final class MiteMisc {
	private MiteMisc() {
	}

	public static final Map<String, Item> ITEMS = new LinkedHashMap<>();

	/** 蜘蛛投掷的网（R178.4）。 */
	public static Item THROWN_WEB;

	private static void item(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
		Item item = new Item(new Item.Properties().setId(key));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ITEMS.put(name, item);
	}

	/** R196 {@code yc.java:134 new xs(129).b("fireball")}（FS-CONTENT-05）：右键点火 + 发射器喷小火焰弹。 */
	private static void fireball() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", "fireball"));
		Item item = new MiteFireballItem(new Item.Properties().setId(key));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ITEMS.put("fireball", item);
		net.minecraft.world.level.block.DispenserBlock.registerBehavior(item, MiteFireballItem.dispenserBehavior());
	}

	/** 注册 SoundEvent（jukebox_song 的 sound_event 引用需真实注册项，否则 holder 解析失败）。 */
	private static net.minecraft.sounds.SoundEvent soundEvent(String name) {
		net.minecraft.resources.ResourceKey<net.minecraft.sounds.SoundEvent> key =
				ResourceKey.create(Registries.SOUND_EVENT, Identifier.fromNamespaceAndPath("mite", name));
		net.minecraft.sounds.SoundEvent event = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
				Identifier.fromNamespaceAndPath("mite", name));
		Registry.register(BuiltInRegistries.SOUND_EVENT, key, event);
		return event;
	}

	/** 4 张地下世界唱片的 SoundEvent 名（`mite:music_disc.<song>`），生产与探针共用真源。 */
	public static final java.util.List<String> RECORD_SONGS =
			java.util.List.of("underworld", "descent", "wanderer", "legends");

	/** 供离线探针复用的“生产上下文”：注册 4 个唱片 SoundEvent（生产 register() 内也会调用）。 */
	public static void registerRecordSoundEvents() {
		for (String song : RECORD_SONGS) {
			soundEvent("music_disc." + song);
		}
	}

	/**
	 * 唱片（canonical {@code yr:16 d(1)} 单堆叠 + jukebox 可播放）。**音频已备**：4 个 `mite:music_disc.*`
	 * SoundEvent → `assets/mite/sounds/records/imported/*.ogg`（**字节 = R196 原包**）。**曲长 = ogg 实际时长**
	 * （R196 `yr` 无固定时长字段，整曲播完）：`data/mite/jukebox_song/*.json` 的 `length_in_seconds` 按实测填
	 * `119.38 / 62.56 / 122.91 / 123.77`（守卫 `R196JukeboxSongLengthCheck`）。
	 */
	private static void recordItem(net.minecraft.core.Registry<Item> target, String name, String song) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
		Item item = new Item(new Item.Properties().setId(key).stacksTo(1)
				.jukeboxPlayable(ResourceKey.create(Registries.JUKEBOX_SONG,
						Identifier.fromNamespaceAndPath("mite", song))));
		Registry.register(target, key, item);
		ITEMS.put(name, item);
	}

	/** 供离线探针在**独立 intrusive-holders 注册表**内注册 4 唱片（生产 register() 内也调用，目标为 BuiltInRegistries.ITEM）。 */
	public static void registerRecordsInto(net.minecraft.core.Registry<Item> target) {
		for (String song : RECORD_SONGS) {
			recordItem(target, "record_" + song, song);
		}
	}

	private static void manure() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", "manure"));
		Item item = new MiteManureItem(new Item.Properties().setId(key));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ITEMS.put("manure", item);
	}

	/**
	 * R196 {@code ItemBottleOfDisenchanting}（id 958）：可饮祛咒（{@code ItemBottleOfDisenchanting:10-17}）。
	 * 使用 32 tick（{@code d_}=32）、饮用动画、清空状态效果（{@code aK()}）、产物玻璃瓶（{@code bv}），
	 * 诅咒移除见 {@link MiteBottleOfDisenchantingItem}。
	 */
	private static void disenchantBottle() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
				Identifier.fromNamespaceAndPath("mite", "bottle_of_disenchanting"));
		Item item = new MiteBottleOfDisenchantingItem(new Item.Properties().setId(key).stacksTo(1)
				.component(net.minecraft.core.component.DataComponents.CONSUMABLE,
						net.minecraft.world.item.component.Consumable.builder()
								.consumeSeconds(1.6F)
								.animation(net.minecraft.world.item.ItemUseAnimation.DRINK)
								.sound(net.minecraft.sounds.SoundEvents.GENERIC_DRINK)
								.hasConsumeParticles(false)
								.onConsume(net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect.INSTANCE)
								.build())
				.usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ITEMS.put("bottle_of_disenchanting", item);
	}

	public static void register() {
		MiteGelatinousSpheres.register();
		item("sinew");
		fireball();
		manure();
		item("flint_shard");
		item("obsidian_shard");
		item("emerald_shard");
		item("diamond_shard");
		item("quartz_shard");
		// R196 yc.shardGlass（ItemShard，id 890 附近）；现代玻璃板拆解产物（aae.block_or_crystal_dismantling_based_items）。
		item("glass_shard");
		item("flour");
		item("thrown_web");
		THROWN_WEB = ITEMS.get("thrown_web");
		// R196 yc.bottleOfDisenchanting（id958）：铁砧祛魔输入/可饮祛咒；纹理取原包。
		disenchantBottle();
		// R196 yc.referencedBook（ItemReferencedBook，id 972；extends zo=ItemBook → 复用原版书贴图）——工单 #33。
		{
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
					Identifier.fromNamespaceAndPath("mite", "referenced_book"));
			Item item = new MiteReferencedBookItem(new Item.Properties().setId(key));
			Registry.register(BuiltInRegistries.ITEM, key, item);
			ITEMS.put("referenced_book", item);
		}
		// 地下世界宝箱 4 张唱片（canonical yc.recordUnderworld/Descent/Wanderer/Legends，yr）。
		// 单堆叠 + jukebox 可播放；先注册对应 SoundEvent（否则 jukebox_song 的 sound_event holder 解析失败）。
		// 标记未完成：canonical imported.* 音频文件未备（事件已注册但无音频）；length/comparator 占位未验。
		registerRecordSoundEvents();
		recordItem(BuiltInRegistries.ITEM, "record_underworld", "underworld");
		recordItem(BuiltInRegistries.ITEM, "record_descent", "descent");
		recordItem(BuiltInRegistries.ITEM, "record_wanderer", "wanderer");
		recordItem(BuiltInRegistries.ITEM, "record_legends", "legends");
	}
}
