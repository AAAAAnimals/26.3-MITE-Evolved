package com.mite.content;

import java.util.ArrayList;
import java.util.List;

/**
 * R196 成就（canonical {@code ko.java:1-97} + {@code kp.java:1-92}）——工单 #38。
 *
 * <p>{@code ko}: {@code id}（stat id = {@code 5242880 + par1}）、{@code name}（→ {@code "achievement." + name}）、
 * 描述键 {@code "achievement." + name + ".desc"}、图标（{@code ye}/{@code yc}/{@code aqz}）、{@code x}/{@code y} 布局、
 * 父成就、{@code setFlipped}、{@code .b()}（special）、{@code tooltip_width}（默认 120）。
 *
 * <p><b>登记（未做）</b>：① 图标以 canonical 引用字符串（如 {@code "yc.q"}）承载，端口物品 id 解析属 GUI 阶段；
 * ② {@code ko.a(kq)}（动态描述格式器）、{@code kp.a()/clearAchievements()}、Packet93 同步与成就 GUI 未接。
 */
public final class MiteAchievement {
	/** R196 {@code ko} 构造的 stat id 基址（{@code 5242880 + par1}）。 */
	public static final int STAT_ID_BASE = 5242880;

	/** R196 {@code kp.f}（{@code new ko(0, "openInventory", -2, 0, yc.aN, null).a().c()}）：打开背包成就。 */
	public static final int OPEN_INVENTORY_STAT_ID = STAT_ID_BASE;

	private final int id;
	private final String name;
	private final int x;
	private final int y;
	private final MiteAchievement parent;
	private final String iconRef;
	private final boolean flipped;
	private final boolean special;
	private final int tooltipWidth;
	/** R196 {@code ko.second_parent}（{@code kp.java:98}：{@code D.setSecondParent(emeralds)}）。 */
	private MiteAchievement secondParent;

	private MiteAchievement(int id, String name, int x, int y, String iconRef, MiteAchievement parent,
			boolean flipped, boolean special, int tooltipWidth) {
		this.id = id;
		this.name = name;
		this.x = x;
		this.y = y;
		this.parent = parent;
		this.iconRef = iconRef;
		this.flipped = flipped;
		this.special = special;
		this.tooltipWidth = tooltipWidth;
	}

	static MiteAchievement of(int id, String name, int x, int y, String iconRef, MiteAchievement parent) {
		return new MiteAchievement(id, name, x, y, iconRef, parent, false, false, 120);
	}

	/** R196 {@code ko.setFlipped:90-93}。 */
	public MiteAchievement setFlipped() {
		return new MiteAchievement(this.id, this.name, this.x, this.y, this.iconRef, this.parent, true, this.special,
				this.tooltipWidth);
	}

	/** R196 {@code ko.b:51-54}（special）。 */
	public MiteAchievement special() {
		return new MiteAchievement(this.id, this.name, this.x, this.y, this.iconRef, this.parent, this.flipped, true,
				this.tooltipWidth);
	}

	/** R196 {@code ko.setTooltipWidth}。 */
	public MiteAchievement tooltipWidth(int width) {
		return new MiteAchievement(this.id, this.name, this.x, this.y, this.iconRef, this.parent, this.flipped,
				this.special, width);
	}

	public int id() {
		return this.id;
	}

	public int statId() {
		return STAT_ID_BASE + this.id;
	}

	public String name() {
		return this.name;
	}

	public String titleKey() {
		return "achievement." + this.name;
	}

	public String descriptionKey() {
		return "achievement." + this.name + ".desc";
	}

	public int x() {
		return this.x;
	}

	public int y() {
		return this.y;
	}

	public MiteAchievement parent() {
		return this.parent;
	}

	public String iconRef() {
		return this.iconRef;
	}

	public boolean isFlipped() {
		return this.flipped;
	}

	public boolean isSpecial() {
		return this.special;
	}

	public int tooltipWidth() {
		return this.tooltipWidth;
	}

	/** R196 {@code ko.setSecondParent:99-102}（在 {@code kp} 静态块对 {@code D=enchantments} 设 {@code emeralds}）。 */
	public MiteAchievement setSecondParent(MiteAchievement secondParent) {
		this.secondParent = secondParent;
		return this;
	}

	public MiteAchievement secondParent() {
		return this.secondParent;
	}

	public boolean hasSecondParent() {
		return this.secondParent != null;
	}

	/**
	 * R196 {@code kp.a/b/c/d}（由 {@code ko} 构造时逐步更新的成就网格包围盒；{@code ReferenceFileWriter}
	 * 的 {@code awq} 平移限位 {@code u/v/w/x = kp.* × 24 - 112/77} 使用）。此处按 {@link #all()} 全表重算
	 * （初始值 0 亦参与 min/max，与 canonical 构造序一致）。
	 */
	private static int MIN_X;
	private static int MIN_Y;
	private static int MAX_X;
	private static int MAX_Y;

	public static int minX() {
		all();
		return MIN_X;
	}

	public static int minY() {
		all();
		return MIN_Y;
	}

	public static int maxX() {
		all();
		return MAX_X;
	}

	public static int maxY() {
		all();
		return MAX_Y;
	}

	/** R196 {@code kp.o}（{@code buildBetterPickaxe}，{@code kp.java:26}）：tooltip 特判「Unlocks villages」。 */
	public static MiteAchievement buildBetterPickaxe() {
		for (MiteAchievement achievement : all()) {
			if ("buildBetterPickaxe".equals(achievement.name())) {
				return achievement;
			}
		}

		return null;
	}

	/** R196 {@code kp.getAchievementForId:77-87}（{@code id + 5242880}）。 */
	public static MiteAchievement byStatId(int statId) {
		for (MiteAchievement achievement : all()) {
			if (achievement.statId() == statId) {
				return achievement;
			}
		}

		return null;
	}

	private static List<MiteAchievement> ALL;

	/** R196 {@code kp.java:11-72} 全部成就（顺序与 canonical 声明一致）。 */
	public static synchronized List<MiteAchievement> all() {
		if (ALL != null) {
			return ALL;
		}

		List<MiteAchievement> list = new ArrayList<>();
		MiteAchievement openInventory = MiteAchievement.of(0, "openInventory", -2, 0, "yc.aN", null);
		list.add(openInventory);
		MiteAchievement stickPicker = MiteAchievement.of(102, "stickPicker", 0, 1, "yc.F", openInventory).setFlipped();
		list.add(stickPicker);
		MiteAchievement cuttingEdge = MiteAchievement.of(103, "cuttingEdge", 2, 1, "yc.hatchetFlint", stickPicker);
		list.add(cuttingEdge);
		MiteAchievement mineWood = MiteAchievement.of(1, "mineWood", 2, -1, "aqz.O", cuttingEdge).tooltipWidth(130);
		list.add(mineWood);
		MiteAchievement buildWorkBench = MiteAchievement.of(2, "buildWorkBench", 4, -1, "aqz.aD", mineWood);
		list.add(buildWorkBench);
		MiteAchievement buildShovel = MiteAchievement.of(106, "buildShovel", 4, 1, "yc.u", buildWorkBench);
		list.add(buildShovel);
		MiteAchievement nuggets = MiteAchievement.of(107, "nuggets", 4, 3, "yc.copperNugget", buildShovel);
		list.add(nuggets);
		MiteAchievement betterTools = MiteAchievement.of(135, "betterTools", 6, 3, "ye(aqz.aD,1,4)", nuggets).tooltipWidth(125);
		list.add(betterTools);
		MiteAchievement buildPickaxe = MiteAchievement.of(3, "buildPickaxe", 5, 5, "yc.pickaxeCopper", betterTools);
		list.add(buildPickaxe);
		MiteAchievement buildFurnace = MiteAchievement.of(4, "buildFurnace", 5, 7, "aqz.aG", buildPickaxe);
		list.add(buildFurnace);
		MiteAchievement acquireIron = MiteAchievement.of(5, "acquireIron", 3, 7, "yc.q", buildFurnace);
		list.add(acquireIron);
		MiteAchievement buildHoe = MiteAchievement.of(6, "buildHoe", 7, 6, "yc.hoeCopper", betterTools);
		list.add(buildHoe);
		MiteAchievement flour = MiteAchievement.of(126, "flour", 7, 8, "yc.flour", buildHoe);
		list.add(flour);
		MiteAchievement makeBread = MiteAchievement.of(7, "makeBread", 6, 9, "yc.W", flour);
		list.add(makeBread);
		MiteAchievement bakeCake = MiteAchievement.of(8, "bakeCake", 8, 10, "yc.bb", flour);
		list.add(bakeCake);
		MiteAchievement buildBetterPickaxe = MiteAchievement.of(9, "buildBetterPickaxe", 1, 7, "yc.i", acquireIron);
		list.add(buildBetterPickaxe);
		MiteAchievement onARail = MiteAchievement.of(11, "onARail", 3, 5, "aqz.aL", acquireIron).special();
		list.add(onARail);
		MiteAchievement buildClub = MiteAchievement.of(104, "buildClub", 6, -1, "yc.clubWood", buildWorkBench);
		list.add(buildClub);
		MiteAchievement killEnemy = MiteAchievement.of(13, "killEnemy", 8, -1, "yc.aZ", buildClub);
		list.add(killEnemy);
		MiteAchievement killCow = MiteAchievement.of(14, "killCow", 7, -3, "yc.aH", buildClub);
		list.add(killCow);
		MiteAchievement flyPig = MiteAchievement.of(15, "flyPig", 7, -5, "yc.aC", killCow).special();
		list.add(flyPig);
		MiteAchievement snipeSkeleton = MiteAchievement.of(16, "snipeSkeleton", 10, -1, "yc.m", killEnemy).special();
		list.add(snipeSkeleton);
		MiteAchievement obsidianFurnace = MiteAchievement.of(128, "obsidianFurnace", 0, 9, "aqz.furnaceObsidianIdle", buildBetterPickaxe);
		list.add(obsidianFurnace);
		MiteAchievement mithrilIngot = MiteAchievement.of(129, "mithrilIngot", -2, 9, "yc.ingotMithril", obsidianFurnace);
		list.add(mithrilIngot);
		MiteAchievement diamonds = MiteAchievement.of(17, "diamonds", -3, 7, "yc.p", mithrilIngot).setFlipped();
		list.add(diamonds);
		MiteAchievement portal = MiteAchievement.of(18, "portal", 2, 9, "aqz.au", buildBetterPickaxe);
		list.add(portal);
		MiteAchievement portalToNether = MiteAchievement.of(134, "portalToNether", 2, 11, "aqz.mantleOrCore", portal);
		list.add(portalToNether);
		MiteAchievement ghast = MiteAchievement.of(19, "ghast", 3, 13, "yc.br", portalToNether).special();
		list.add(ghast);
		MiteAchievement blazeRod = MiteAchievement.of(20, "blazeRod", 1, 13, "yc.bq", portalToNether);
		list.add(blazeRod);
		MiteAchievement potion = MiteAchievement.of(21, "potion", -1, 13, "yc.bu", blazeRod);
		list.add(potion);
		MiteAchievement theEnd = MiteAchievement.of(22, "theEnd", 3, 16, "yc.bC", blazeRod).special();
		list.add(theEnd);
		MiteAchievement theEnd2 = MiteAchievement.of(23, "theEnd2", 6, 16, "aqz.bP", theEnd).special();
		list.add(theEnd2);
		MiteAchievement enchantments = MiteAchievement.of(24, "enchantments", -2, 5, "aqz.bJ", diamonds).setFlipped();
		list.add(enchantments);
		MiteAchievement overkill = MiteAchievement.of(30, "overkill", 0, 5, "yc.swordMithril", enchantments).setFlipped().special();
		list.add(overkill);
		MiteAchievement bookcase = MiteAchievement.of(26, "bookcase", -4, 5, "aqz.as", enchantments).setFlipped();
		list.add(bookcase);
		MiteAchievement seeds = MiteAchievement.of(100, "seeds", -2, -2, "yc.U", openInventory);
		list.add(seeds);
		MiteAchievement eggs = MiteAchievement.of(101, "eggs", -1, -3, "yc.aR", seeds);
		list.add(eggs);
		MiteAchievement buildAxe = MiteAchievement.of(105, "buildAxe", 5, -3, "yc.axeFlint", buildWorkBench);
		list.add(buildAxe);
		MiteAchievement buildScythe = MiteAchievement.of(108, "buildScythe", 8, 5, "yc.scytheCopper", buildHoe);
		list.add(buildScythe);
		MiteAchievement wearLeather = MiteAchievement.of(109, "wearLeather", 9, -3, "yc.Y", killCow);
		list.add(wearLeather);
		MiteAchievement buildChainMail = MiteAchievement.of(110, "buildChainMail", 6, 1, "yc.plateChainIron", betterTools);
		list.add(buildChainMail);
		MiteAchievement wearAllPlateArmor = MiteAchievement.of(111, "wearAllPlateArmor", 8, 1, "yc.ag", buildChainMail);
		list.add(wearAllPlateArmor);
		MiteAchievement wearAllAdamantiumPlateArmor = MiteAchievement.of(112, "wearAllAdamantiumPlateArmor", 10, 1, "yc.plateAdamantium", wearAllPlateArmor).special();
		list.add(wearAllAdamantiumPlateArmor);
		MiteAchievement buildOven = MiteAchievement.of(113, "buildOven", -2, 2, "aqz.furnaceClayIdle", openInventory);
		list.add(buildOven);
		MiteAchievement flintFinder = MiteAchievement.of(114, "flintFinder", 0, -1, "yc.ar", openInventory).setFlipped();
		list.add(flintFinder);
		MiteAchievement buildTorches = MiteAchievement.of(115, "buildTorches", 5, -5, "aqz.av", buildWorkBench);
		list.add(buildTorches);
		MiteAchievement soilEnrichment = MiteAchievement.of(116, "soilEnrichment", 9, 7, "yc.manure", buildHoe).setFlipped();
		list.add(soilEnrichment);
		MiteAchievement wellRested = MiteAchievement.of(117, "wellRested", 3, -5, "yc.bc", buildWorkBench);
		list.add(wellRested);
		MiteAchievement seaworthy = MiteAchievement.of(118, "seaworthy", 4, -7, "yc.aG", buildWorkBench);
		list.add(seaworthy);
		MiteAchievement explorer = MiteAchievement.of(119, "explorer", -4, 0, "yc.aa", openInventory).special();
		list.add(explorer);
		MiteAchievement enlightenment = MiteAchievement.of(120, "enlightenment", -5, 6, "yc.aN", bookcase).setFlipped().special();
		list.add(enlightenment);
		MiteAchievement runegate = MiteAchievement.of(121, "runegate", 4, 9, "aqz.runestoneMithril", portal).special();
		list.add(runegate);
		MiteAchievement fishingRod = MiteAchievement.of(122, "fishingRod", 8, 3, "yc.fishingRodCopper", betterTools);
		list.add(fishingRod);
		MiteAchievement cookFish = MiteAchievement.of(10, "cookFish", 10, 3, "yc.aX", fishingRod);
		list.add(cookFish);
		MiteAchievement plantDoctor = MiteAchievement.of(123, "plantDoctor", 10, 5, "ye(yc.aY,1,15)", buildHoe).setFlipped();
		list.add(plantDoctor);
		MiteAchievement makeMycelium = MiteAchievement.of(124, "makeMycelium", 11, 7, "aqz.bD", soilEnrichment);
		list.add(makeMycelium);
		MiteAchievement supersizeMe = MiteAchievement.of(125, "supersizeMe", 13, 7, "ye(aqz.bs,1,5)", makeMycelium);
		list.add(supersizeMe);
		MiteAchievement emeralds = MiteAchievement.of(127, "emeralds", -1, 7, "yc.bJ", buildBetterPickaxe);
		list.add(emeralds);
		MiteAchievement netherrackFurnace = MiteAchievement.of(130, "netherrackFurnace", 0, 15, "aqz.furnaceNetherrackIdle", blazeRod);
		list.add(netherrackFurnace);
		MiteAchievement adamantiumIngot = MiteAchievement.of(131, "adamantiumIngot", -2, 15, "yc.ingotAdamantium", netherrackFurnace);
		list.add(adamantiumIngot);
		MiteAchievement fineDining = MiteAchievement.of(132, "fineDining", 3, -3, "yc.bowlSalad", buildWorkBench);
		list.add(fineDining);
		MiteAchievement crystalBreaker = MiteAchievement.of(133, "crystalBreaker", -4, 15, "yc.pickaxeAdamantium", adamantiumIngot).special();
		list.add(crystalBreaker);

		// R196 kp.java:98（静态块）：D(=enchantments) 的第二父成就 = emeralds。
		enchantments.setSecondParent(emeralds);
		// R196 kp.a/b/c/d（ko 构造逐次更新，初值 0）：全表包围盒。
		int minX = 0;
		int minY = 0;
		int maxX = 0;
		int maxY = 0;

		for (MiteAchievement achievement : list) {
			if (achievement.x < minX) {
				minX = achievement.x;
			}

			if (achievement.y < minY) {
				minY = achievement.y;
			}

			if (achievement.x > maxX) {
				maxX = achievement.x;
			}

			if (achievement.y > maxY) {
				maxY = achievement.y;
			}
		}

		MIN_X = minX;
		MIN_Y = minY;
		MAX_X = maxX;
		MAX_Y = maxY;

		ALL = List.copyOf(list);
		return ALL;
	}
}
