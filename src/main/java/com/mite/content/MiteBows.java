package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * R196 弓（{@code wp}）族。出处：{@code yc.java:280-281}。
 *
 * <p>canonical 弓族共 3 件：基础弓 {@code yc.m}（id 5，{@code akc.d} wood）＝ 现代 {@code minecraft:bow} 承载；
 * {@code bowMithril}（id 792，强化材质 {@code akc.mithril}）与 {@code bowAncientMetal}（id 995，
 * {@code akc.ancient_metal}）。古金属弓由 {@link MiteAncientMetalItems} 注册；本类补齐 R196 存在的
 * {@code mite:mithril_bow}（此前**完全未注册**：C 窗 2026-10-15 20:4x §4 三查实证）。
 *
 * <p><b>逐项取证</b>：
 * <ul>
 *   <li>构造 {@code yc:280} {@code new wp(792, akc.mithril)}（{@code wp:11-22}）；</li>
 *   <li>耐久 {@code wp:19}：{@code reinforcement == mithril ? 128 : (ancient_metal ? 64 : 32)} ⇒ <b>128</b>
 *       （与 {@link MiteAnvilDamage#BOW_MITHRIL_DURABILITY} 一致；铁砧 {@code vc.a:34} 比值链以 128 为分母）；</li>
 *   <li>附魔能力 {@code yc.getMaterialForEnchantment:1121-1131}＝取物品材料中**附魔能力最大者**；
 *       {@code wp} 材料＝{@code akc.d} wood(10) + mithril(100) ⇒ <b>100</b>
 *       （{@code EnumEquipmentMaterial.java:12} mithril enchantability=100；古金属弓同法 =40）；</li>
 *   <li>修理技能集 {@code wp:21}（金属强化材质 ⇒ ARCHERY + BLACKSMITHING）见 {@link MiteSkillsets}；</li>
 *   <li>射速加分派 {@code uh:162-170}（射手为玩家：秘银 ×1.25、古金属 ×1.1）见
 *       {@link com.mite.mixin.BowPowerEnchantMixin}；</li>
 *   <li>配方 {@code aam:49-50}（{@code " #X" / "#IX" / " #X"}，X=string、I=ingotMithril、#=stick）
 *       见 {@code data/mite/recipe/mithril_bow.json}；燃料燃烧时间 200 tick（{@code akc.d} wood，同古金属弓）。</li>
 * </ul>
 *
 * <p>贴图取自 R196 原包 {@code assets/minecraft/textures/items/bows/mithril/standby.png}
 * （与 {@code ancient_metal_bow} 用 {@code bows/ancient_metal/standby.png} 同法，**未自造**）。
 *
 * <p><b>未游戏验证</b>（注册/配方/射速分派均须实机确认；A 合入后由夜窗或启动期实测覆盖）。
 */
public final class MiteBows {
	private MiteBows() {
	}

	public static final Map<String, Item> ITEMS = new LinkedHashMap<>();

	/** R196 {@code yc:280} {@code bowMithril}。 */
	public static final String MITHRIL_BOW = "mithril_bow";

	/** R196 {@code yc:281} {@code bowAncientMetal}（由 {@link MiteAncientMetalItems} 注册）。 */
	public static final String ANCIENT_METAL_BOW = "ancient_metal_bow";

	private static void register(String name, Item item) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ITEMS.put(name, item);
	}

	public static void register() {
		// R196 yc:280 bowMithril (id 792, akc.mithril)：耐久 128（wp:19）、附魔能力 100（mitril
		// 为 wp 材料中附魔能力最大者，yc:1121-1131）。
		register(MITHRIL_BOW, new BowItem(new Item.Properties()
				.setId(ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", MITHRIL_BOW)))
				.durability(MiteAnvilDamage.BOW_MITHRIL_DURABILITY)
				.enchantable(MiteVanillaEnchantability.MITHRIL)));
	}

	/** 已注册弓物品（供 mixin 判定；未注册返回 {@code null}）。 */
	public static Item item(String name) {
		return ITEMS.get(name);
	}

	public static boolean isBow(ItemStack stack, String name) {
		Item item = ITEMS.get(name);

		if (item == null) {
			item = MiteAncientMetalItems.ITEMS.get(name);
		}

		return item != null && !stack.isEmpty() && stack.is(item);
	}

	/** R196 wp:24-26, aaw:41-54: Quickness changes the pull duration, not the use duration. */
	public static int ticksForMaxPull(ItemStack bow) {
		return 20 - MiteEnchantments.levelFractionOfInteger(bow, "mite:quickness", 5, 10);
	}

	/**
	 * R196 {@code uh:162-170}：射手为玩家（{@code this.c instanceof uf}）时按弓族给箭初速乘子——
	 * 秘银弓 ×1.25、古金属弓 ×1.1、其余 ×1.0。launcher＝射手手持弓（{@code uh.getLauncher:147-154}
	 * ＝{@code of.getHeldItemStack()}）。
	 */
	public static float launchVelocityMultiplier(ItemStack launcher) {
		if (isBow(launcher, MITHRIL_BOW)) {
			return 1.25F;
		}

		if (isBow(launcher, ANCIENT_METAL_BOW)) {
			return 1.1F;
		}

		return 1.0F;
	}

	/** R196 {@code ud:29-31 i()} = 9（快捷栏槽数）；宿主 {@code Inventory.isHotbarSlot} 同为 {@code 0..8}。 */
	private static final int H_HOTBAR_SLOTS = 9;

	/**
	 * R196 搭箭选的权威实现（W03 的 {@code MiteBowModelData} 等客户端渲染数据直接用它的族名）。
	 *
	 * <p>canonical 两步：
	 * <ul>
	 *   <li>{@code ud:169-177 getHotbarSlotContainArrow()}：按<b>快捷栏槽序 0→8</b>线性扫描，返回<b>第一个</b>
	 *       满足「非空、{@code b() instanceof ItemArrow}、{@code b > 0}」的槽；找不到返回 -1；</li>
	 *   <li>{@code ud:190-198 getReadiedArrow()}：槽位 -1 时返回 {@code null}，否则返回该槽栈的
	 *       {@code (ItemArrow) item_stack.b()}。</li>
	 * </ul>
	 *
	 * <p>注意 R196 的取箭顺序<b>不是</b>材质优先级表，就是「快捷栏下标最小者」；背包主区（9..35）不参与。
	 * 本方法对应 {@code getHotbarSlotContainArrow} 的槽定位，返回该槽栈（空栈表示无箭）。
	 */
	public static ItemStack selectedArrowStack(Player player) {
		if (player == null) {
			return ItemStack.EMPTY;
		}

		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < H_HOTBAR_SLOTS; slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (!stack.isEmpty() && stack.getCount() > 0 && MiteArrows.isMiteArrow(stack)) {
				return stack;
			}
		}

		return ItemStack.EMPTY;
	}

	/**
	 * 手持弓此刻会搭上的箭族名（{@code flint}/{@code obsidian}/…/{@code ancient_metal}，顺序即
	 * {@code ItemArrow.java:5-7}＝{@link MiteArrows#MATERIALS}）。
	 *
	 * <p>返回 {@code null} 表示「没有可搭的箭」——对应 canonical {@code player.bn.getReadiedArrow() == null}：
	 * 此时 {@code wp:106-108} 在非创造模式直接放弃拉弓，故「无箭」与某个族是两件事，不能都塌成 {@code flint}。
	 *
	 * <p>创造模式回落 {@code flint}：{@code wp:110-113} 先取 {@code getReadiedArrow()}，为空且创造模式时
	 * {@code player.nocked_arrow = yc.arrowFlint}；{@code yc.arrowFlint} 是 id 784 的
	 * {@code new ItemArrow(784, akc.flint)}（{@code yc.java:271}），即 {@code ItemArrow.material_types[0]}
	 * （{@code ItemArrow.java:5-7,18-30}）＝本类 {@link MiteArrows#MATERIALS} 的 0 号。
	 *
	 * <p>「创造模式」用 {@link Player#hasInfiniteMaterials()}（{@code abilities.instabuild}，
	 * {@code Player.java:1305-1307}；唯一写入点 {@code GameType.updatePlayerAbilities}，
	 * {@code GameType.java:68-76}）而非 {@link Player#isCreative()}：canonical {@code uf.inCreativeMode()}
	 * 读的是能力位 {@code bG.d}（{@code uf.java:2354-2356}），该位在 1.6.4 存档里就叫 {@code instabuild}
	 * （{@code uc.java:20,33}），与 26.3 {@code Abilities} 的同名字段（{@code Abilities.java:59}）逐位对应；
	 * gametype 枚举只是它的赋值来源，不是它的定义。
	 *
	 * <p>弓是否在手由调用点保证（canonical 该判定在 {@code wp:99-102 getItemInUseAction} 与
	 * {@code wp:105-121 onItemRightClick} 内）；取箭本身（{@code ud:169-198}）与手持物无关，
	 * 故此处不重复判手持弓。
	 *
	 * <p>渲染端的「无箭」还有一层：{@code wp:138-145 getItemIconForUseDuration} 在
	 * {@code nocked_arrow == null} 时返回 {@code b[par1]}，也就是族 0（flint）的图标，
	 * 故消费方对本方法的 {@code null} 应回落族 0，而不是丢弃整个模型。
	 *
	 * <p>行号口径：本类引用的 {@code wp.java} 行号取 {@code reference/MITE-R196-verified-src/wp.java}；
	 * 任务书里出现的 {@code wp.java:95-97} 与 {@code wp.java:129-136} 是同一份类的
	 * {@code reference/MITE-R196-cfr-full/wp.java} 副本行号（该副本 L95-97 是弓门
	 * {@code getItemInUseAction}，L129-136 是族索引 {@code getItemIconForUseDuration}），
	 * 在 verified-src 里分别是 L99-102 与 L138-145；族序仍在 {@code ItemArrow.java:5-7}。
	 */
	public static String selectedArrowFamily(Player player) {
		ItemStack arrow = selectedArrowStack(player);

		if (!arrow.isEmpty()) {
			return MiteArrows.materialName(arrow);
		}

		if (player != null && player.hasInfiniteMaterials()) {
			return MiteArrows.MATERIALS[0];
		}

		return null;
	}

	/**
	 * R196 木弓的耐久（canonical {@code wp:19}：非秘银、非古金属材质一律 32）。
	 *
	 * <p>现代 {@code minecraft:bow} 的默认耐久是 384（{@code Items.java:1624}），R196 把原版 id 261 重定义为
	 * {@code wp} 的木质实例（{@code yc.java:280} 只另给 mithril/ancient 两行），故需按 id 覆写成 32。
	 */
	public static final int WOOD_MAX_DAMAGE = 32;

	/**
	 * 按物品 id 覆盖耐久（目前只有木弓一条），供 {@code R196ItemComponentsMixin} 在
	 * {@code Holder$Reference.bindComponents} 阶段写进 {@code DataComponents.MAX_DAMAGE}。
	 *
	 * <p>canonical {@code wp:19}：{@code max_damage = akc.mithril ? 128 : (akc.ancient_metal ? 64 : 32)}。
	 * 秘银/古金属两把弓由 {@code MiteAncientMetalItems}、{@code MiteBows} 注册时就带正确耐久（128 / 64），
	 * 只有落回原版 {@code minecraft:bow} 的木弓需要这张表。
	 *
	 * @param id 物品注册名，可为 {@code null}
	 * @param vanillaMaxDamage 现代组件里的原值
	 * @return 应写入的耐久；不需覆盖时原样返回 {@code vanillaMaxDamage}
	 */
	public static int r196MaxDamage(Identifier id, int vanillaMaxDamage) {
		if (id != null && "minecraft".equals(id.getNamespace()) && "bow".equals(id.getPath())) {
			return WOOD_MAX_DAMAGE;
		}

		return vanillaMaxDamage;
	}

	/**
	 * 松手时真正会射出的那支箭（可能为空栈），即 canonical 的 {@code getReadiedArrow()} 取箭结果。
	 *
	 * <p>canonical {@code wp:39} 在松手时**重新**取一次 {@code player.bn.getReadiedArrow()}（不是用
	 * 右键那一刻冻结的 {@code nocked_arrow}）：非空就用它；为空且创造模式时回落到
	 * {@code player.nocked_arrow}（{@code wp:40-46}），而非创造模式直接 {@code return}（不射出，射速与
	 * 耐久消耗都不发生）。
	 *
	 * <p>端口没有 {@code nocked_arrow} 的按玩家冻结位（canonical 用 {@code Packet85SimpleSignal} 同步到
	 * 客户端，{@code wp:115-117}），因此创造模式为空时回落 {@link MiteArrows#MATERIALS} 的 0 号（燧石），
	 * 与 {@link #selectedArrowFamily(Player)} 的创造回落、以及 {@code wp:111-113} 右键时的
	 * {@code yc.arrowFlint} 三处同源。
	 *
	 * <p>存在的理由：26.3 的 {@code Player.getProjectile}（{@code Player.java:1859-1881}）在创造模式
	 * 且背包无箭时返回 {@code new ItemStack(Items.ARROW)}（{@code Player.java:1880}），而端口已把
	 * {@code minecraft:arrow} 物理注销（{@code resources/mite/remove_items.txt:35} ⇒
	 * {@code MiteContentRemoval.physicalRemove}），该实例没有注册表 id，进箭实体后
	 * {@code AbstractArrow.addAdditionalSaveData} 的 {@code ItemStack.CODEC} 编码会失败
	 * （{@code AbstractArrow.java:609}）。故松手取弹必须由本方法代答。
	 *
	 * <p>调用点：{@code com.mite.mixin.R196BowProjectileMixin} 在 {@code Player.getProjectile} 的
	 * {@code HEAD} 处拦截，命中 {@code BowItem} 时直接返回本方法的结果（原 {@code IR-003} 已闭合）。
	 * 由于 {@code BowItem.use:97-100} 与 {@code BowItem.releaseUsing:28} 都只通过
	 * {@code Player.getProjectile} 取箭，本方法同时覆盖「能否拉弓」与「射出哪支箭」两条路径。
	 *
	 * @param player 松手的玩家，可为 {@code null}
	 * @return 要射出的箭栈；{@code null} 或空栈表示本次不射出
	 */
	public static ItemStack releaseProjectileStack(Player player) {
		if (player == null) {
			return ItemStack.EMPTY;
		}

		ItemStack arrow = selectedArrowStack(player);

		if (!arrow.isEmpty()) {
			return arrow;
		}

		if (!player.hasInfiniteMaterials()) {
			return ItemStack.EMPTY;
		}

		Item flint = MiteArrows.item(MiteArrows.MATERIALS[0]);

		return flint == null ? ItemStack.EMPTY : new ItemStack(flint);
	}
}

