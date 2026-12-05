package com.mite.content;

import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * R196 熔炉「肉类烹饪滋滋声」（canonical {@code vp.b:65-80}）。
 *
 * <pre>
 * vp:65-71  if (sizzle_sound_cooldown == 0) {
 *              if (a.a(0) == null || ((a.a(1) == null || a.a(2) == null) &amp;&amp; a.a == 0)) prevent_sizzle_sound = false;
 *           } else if (sizzle_sound_cooldown &gt; 0) { sizzle_sound_cooldown--; }
 * vp:73-80  if (a.a(0) != null &amp;&amp; a.a &gt; 0 &amp;&amp; a.c == 1) {          // 输入非空 且 BurnTime&gt;0 且 CookTime==1
 *              yc cooking_item = a.a(0).b();
 *              if (cooking_item instanceof ItemMeat &amp;&amp; !prevent_sizzle_sound) {
 *                 world.playSoundEffect(x+0.5, y+0.5, z+0.5, "imported.random.sizzle");   // 音量/音高默认 1.0
 *                 prevent_sizzle_sound = true;  sizzle_sound_cooldown = 100;
 *              }
 *           }
 * </pre>
 *
 * <p>字段口径（canonical {@code asg}）：{@code asg.a}=BurnTime、{@code asg.b}=CurrentItemBurnTime、
 * {@code asg.c}=CookTime；端口对应现代 {@code AbstractFurnaceBlockEntity}
 * {@code litTimeRemaining/litTotalTime/cookingTimer}，即菜单 {@code ContainerData} 索引
 * **0=BurnTime、1=litTotalTime、2=CookTime、3=cookingTotalTime**（26.3 已实核，见
 * {@code AbstractFurnaceMenu.getBurnProgress:144-148} 用 {@code get(2)/get(3)}、{@code getLitProgress:150-157}
 * 用 {@code get(0)/get(1)}）。
 *
 * <p>音效资产 = **R196 原包字节拷贝**：{@code MITE Resource Pack 1.6.4.zip →
 * assets/minecraft/sound/imported/random/sizzle.ogg} → 端口
 * {@code assets/mite/sounds/imported/random/sizzle.ogg}（SHA256 {@code 25494A8E…}），
 * 见 {@code assets/mite/sounds.json} 的 {@code random.sizzle}。
 *
 * <p><b>登记（载体近似）</b>：canonical 判定为 {@code instanceof ItemMeat}（R196 共 15 个实例：
 * {@code yc:60-61/90-91/104-111/399-400/499-500/512-513}）。端口按**注册名集合**承载（同时收录
 * {@code port_to_r196_ids.tsv} 中该 R196 id 的 R0/R1/R2 行名与端口食物层
 * {@link MiteFoodCurses} 已用载体名），未登记的别名永不匹配、无副作用；{@code minecraft:chicken}
 * （R196 id 109 chickenRaw）在 tsv 中与 block id 109 冲突缺行，按端口食物层既有载体名工单登记。
 */
public final class MiteFurnaceSizzle {
	private MiteFurnaceSizzle() {
	}

	/** R196 {@code imported.random.sizzle}（原包字节拷贝进端口资源）。 */
	public static final SoundEvent SIZZLE = SoundEvent.createVariableRangeEvent(
			Identifier.fromNamespaceAndPath("mite", "random.sizzle"));

	/**
	 * R196 {@code ItemMeat} 15 个实例的端口载体名（逐条对应 canonical：
	 * {@code yc.as/at}:63/64 porkchopRaw/Cooked；{@code aW/aX}:93/94 fishRaw/Cooked；
	 * {@code bk/bl}:107/108 beefRaw/Cooked；{@code bm/bn}:109/110 chickenRaw/Cooked；
	 * {@code bo}:111 rottenFlesh；{@code 916/917} lambchopRaw/Cooked；
	 * {@code 973/974} fishLargeRaw/Cooked；{@code 1024/1025} wormRaw/Cooked）。
	 */
	private static final Set<String> R196_ITEM_MEAT = Set.of(
			// 63 / 64：porkchopRaw / porkchopCooked
			"minecraft:porkchop", "minecraft:porkchop_raw", "mite:porkchop_raw",
			"minecraft:cooked_porkchop", "minecraft:porkchop_cooked", "mite:porkchop_cooked",
			// 93 / 94：fishRaw / fishCooked
			"minecraft:cod", "minecraft:fish_raw", "mite:fish_raw",
			"minecraft:cooked_cod", "minecraft:fish_cooked", "mite:fish_cooked",
			// 107 / 108：beefRaw / beefCooked
			"minecraft:beef", "minecraft:beef_raw", "mite:beef_raw",
			"minecraft:cooked_beef", "minecraft:beef_cooked", "mite:beef_cooked",
			// 109 / 110：chickenRaw / chickenCooked
			"minecraft:chicken", "minecraft:chicken_raw", "mite:chicken_raw",
			"minecraft:cooked_chicken", "minecraft:chicken_cooked", "mite:chicken_cooked",
			// 111：rottenFlesh
			"minecraft:rotten_flesh", "mite:rotten_flesh",
			// 916 / 917：lambchopRaw / lambchopCooked
			"minecraft:mutton", "minecraft:lambchop_raw", "mite:lambchop_raw",
			"minecraft:cooked_mutton", "minecraft:lambchop_cooked", "mite:lambchop_cooked",
			// 973 / 974：fishLargeRaw / fishLargeCooked
			// O-025（2026-10-16）：`minecraft:salmon`/`cooked_salmon` 已注销（死 id）⇒ 删除；
			// R196 大鱼以自有件承载（`mite:fish_large_raw/_cooked`）。
			"minecraft:fish_large_raw", "mite:fish_large_raw",
			"minecraft:fish_large_cooked", "mite:fish_large_cooked",
			// 1024 / 1025：wormRaw / wormCooked
			"minecraft:worm_raw", "mite:worm_raw",
			"minecraft:worm_cooked", "mite:worm_cooked");

	/** canonical {@code cooking_item instanceof ItemMeat}。 */
	public static boolean isR196ItemMeat(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id != null && R196_ITEM_MEAT.contains(id.toString());
	}

	/**
	 * canonical {@code world.playSoundEffect(x + 0.5F, y + 0.5F, z + 0.5F, "imported.random.sizzle")}
	 * —— 炉体方块中心、默认音量/音高 1.0。
	 *
	 * <p>音源类别：1.6.4 无现代 {@code SoundSource} 分类，端口按「方块语境」统一取 {@link SoundSource#BLOCKS}
	 * （与 {@link MiteFallingCrush#dislodgeOrCrush} 的 {@code playSoundEffect} 处理同口径，登记）。
	 */
	public static void play(Level level, double x, double y, double z) {
		level.playSound(null, x, y, z, SIZZLE, SoundSource.BLOCKS, 1.0F, 1.0F);
	}
}
