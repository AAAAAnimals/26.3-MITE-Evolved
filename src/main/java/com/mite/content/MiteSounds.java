package com.mite.content;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * R196 {@code SoundsMITE}（原包音效加载器）在端口的 SoundEvent 适配点。
 *
 * <p>R196 以**字符串事件名**播放（如 {@code "imported.random.chest_locked"}）；端口把 R196 事件名去掉
 * {@code imported.} 前缀后登记在 {@code assets/mite/sounds.json}（与既有 {@code mob.hellhound.*} 同约定），
 * 事件 id 即 {@code mite:<去前缀名>}。用 {@link SoundEvent#createVariableRangeEvent} 构造（无需进
 * {@code BuiltInRegistries.SOUND_EVENT}；与既有 MITE 音一致）。
 *
 * <p><b>红线 2</b>：ogg 字节只取 R196 原包（{@code MITE Resource Pack 1.6.4.zip}）的对应路径，逐字节拷贝；
 * 取不到即登记缺口，禁自造。
 */
public final class MiteSounds {
	private MiteSounds() {
	}

	private static SoundEvent mite(String path) {
		return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("mite", path));
	}

	/** sq:173/157-161/328: exact legacy random.splash, dig.wood[1..4], random.break samples. */
	public static final SoundEvent R196_BOAT_SPLASH = mite("r196.boat.splash");
	public static final SoundEvent R196_BOAT_BUMP = mite("r196.boat.bump");
	public static final SoundEvent R196_BOAT_BREAK = mite("r196.boat.break");

	/**
	 * canonical {@code ank.java:284}（普通箱 {@code canOpenChest} 失败）/ {@code aod.java:56}（末影箱上方被挡）/
	 * {@code BlockStrongbox.java:38}（非主玩家）：{@code imported.random.chest_locked}，音量 {@code 0.2F}、音高 {@code 1.0F}。
	 */
	public static final SoundEvent RANDOM_CHEST_LOCKED = mite("random.chest_locked");

	/** canonical {@code ary:269} / {@code asf:43}: R196 random.chestclosed, volume 0.5F, pitch 0.9F–1.0F. */
	public static final SoundEvent RANDOM_CHEST_CLOSED = mite("random.chest_closed");

	/** canonical EntityCubic.getJumpSound for size-1 Ooze: imported mob.slime.small. */
	public static final SoundEvent MOB_SLIME_SMALL = mite("mob.slime.small");

	/**
	 * canonical {@code blt.java:522-533}（R196 主菜单「枪击」特效）：
	 * <ul>
	 *   <li>{@code fireBullet()} — {@code this.f.v.a("imported.random.gunshot", 0.1F, 0.5F)}（音效 0.1、音调 0.5）</li>
	 *   <li>{@code guten_tag} 动画进入时预载 — {@code this.f.v.a("imported.random.gunshot", 0.001F, 0.5F)}（0.001 音量）</li>
	 * </ul>
	 * 端口事件名按既有约定去 {@code imported.} 前缀：{@code mite:random.gunshot}（ogg 已随 O-173 逐字节拷入）。
	 */
	public static final SoundEvent RANDOM_GUNSHOT = mite("random.gunshot");

	/**
	 * canonical {@code aps.java:582}（传送门/符文门随机显示 tick，1%/tick）：符文门通往主世界的门用
	 * {@code imported.portal.runegate}（音量 {@code 0.5F}、音高 {@code nextFloat()*0.4F+0.8F}），其余用原版
	 * {@code portal.portal}。
	 */
	public static final SoundEvent PORTAL_RUNEGATE = mite("portal.runegate");

	/** canonical {@code axf:58}（书 GUI {@code initGui} 首行）：{@code imported.random.book_open}，{@code 0.5F}。 */
	public static final SoundEvent RANDOM_BOOK_OPEN = mite("random.book_open");

	/** canonical {@code axf:169}（翻页按钮回调、页号变化时）：{@code imported.random.book_page}，{@code 0.5F}。 */
	public static final SoundEvent RANDOM_BOOK_PAGE = mite("random.book_page");

	/** canonical {@code axf:81}（书 GUI {@code onGuiClosed}）：{@code imported.random.book_close}，{@code 2.0F}。 */
	public static final SoundEvent RANDOM_BOOK_CLOSE = mite("random.book_close");

	// --- MITE 1.6.4 livestock events ---
	public static final SoundEvent MOB_CHICKEN_SAY = mite("mob.chicken.say");
	public static final SoundEvent MOB_CHICKEN_HURT = mite("mob.chicken.hurt");
	public static final SoundEvent MOB_CHICKEN_STEP = mite("mob.chicken.step");
	public static final SoundEvent MOB_CHICKEN_PLOP = mite("mob.chicken.plop");
	public static final SoundEvent MOB_COW_SAY = mite("mob.cow.say");
	public static final SoundEvent MOB_COW_HURT = mite("mob.cow.hurt");
	public static final SoundEvent MOB_COW_STEP = mite("mob.cow.step");
	public static final SoundEvent MOB_PIG_SAY = mite("mob.pig.say");
	public static final SoundEvent MOB_PIG_DEATH = mite("mob.pig.death");
	public static final SoundEvent MOB_PIG_STEP = mite("mob.pig.step");
	public static final SoundEvent MOB_SHEEP_SAY = mite("mob.sheep.say");
	public static final SoundEvent MOB_SHEEP_STEP = mite("mob.sheep.step");

	// --- mob 族（canonical：各 Entity 的 r()/aO()/aP()） ---

	/** canonical {@code EntityDemonSpider:16}（{@code r()}）。 */
	public static final SoundEvent MOB_DEMONSPIDER_SAY = mite("mob.demonspider.say");

	/** canonical {@code EntityDemonSpider:21}（{@code aO()}）。 */
	public static final SoundEvent MOB_DEMONSPIDER_HURT = mite("mob.demonspider.hurt");

	/** canonical {@code EntityDemonSpider:26}（{@code aP()}）。 */
	public static final SoundEvent MOB_DEMONSPIDER_DEATH = mite("mob.demonspider.death");

	/** canonical {@code EntityGhoul:55}（{@code r()}）。 */
	public static final SoundEvent MOB_GHOUL_SAY = mite("mob.ghoul.say");

	/** canonical {@code EntityGhoul:60}（{@code aO()}）。 */
	public static final SoundEvent MOB_GHOUL_HURT = mite("mob.ghoul.hurt");

	/** canonical {@code EntityGhoul:65}（{@code aP()}）。 */
	public static final SoundEvent MOB_GHOUL_DEATH = mite("mob.ghoul.death");

	/** canonical {@code EntityInvisibleStalker:43}（{@code r()}）。 */
	public static final SoundEvent MOB_INVISIBLESTALKER_SAY = mite("mob.invisiblestalker.say");

	/** canonical {@code EntityInvisibleStalker:48}（{@code aO()}）。 */
	public static final SoundEvent MOB_INVISIBLESTALKER_HURT = mite("mob.invisiblestalker.hurt");

	/** canonical {@code EntityInvisibleStalker:53}（{@code aP()}）。 */
	public static final SoundEvent MOB_INVISIBLESTALKER_DEATH = mite("mob.invisiblestalker.death");

	/** canonical {@code EntityShadow:75}（{@code r()}）。 */
	public static final SoundEvent MOB_SHADOW_SAY = mite("mob.shadow.say");

	/** canonical {@code EntityShadow:80}（{@code aO()}）。 */
	public static final SoundEvent MOB_SHADOW_HURT = mite("mob.shadow.hurt");

	/** canonical {@code EntityShadow:85}（{@code aP()}；2 个变体）。 */
	public static final SoundEvent MOB_SHADOW_DEATH = mite("mob.shadow.death");

	/** canonical {@code EntityWight:56}（{@code r()}）。 */
	public static final SoundEvent MOB_WIGHT_SAY = mite("mob.wight.say");

	/** canonical {@code EntityWight:61}（{@code aO()}）。 */
	public static final SoundEvent MOB_WIGHT_HURT = mite("mob.wight.hurt");

	/** canonical {@code EntityWight:66}（{@code aP()}）。 */
	public static final SoundEvent MOB_WIGHT_DEATH = mite("mob.wight.death");

	/** canonical {@code tv:63-66}（`EntityWitch.aO()`）。 */
	public static final SoundEvent MOB_WITCH_HURT = mite("mob.witch.hurt");

	/**
	 * canonical {@code tv:68-71}（`EntityWitch.aP()`）。
	 */
	public static final SoundEvent MOB_WITCH_DEATH = mite("mob.witch.death");

	/** canonical {@code sf:132-134}（狼 `getLongDistanceLivingSound()` = 夜间/未攻击/未逃跑/4%/露天 ⇒ 嚎叫）。 */
	public static final SoundEvent MOB_WOLF_HOWL = mite("mob.wolf.howl");

	/** canonical {@code tv:72-84}（女巫 `getLongDistanceLivingSound()` ⇒ cackle；音量 0.6F）。 */
	public static final SoundEvent MOB_WITCH_CACKLE = mite("mob.witch.cackle");

	/**
	 * canonical {@code bcw:1831}（入液溅落，`sr` = {@code EntityFallingSand} 分支，`nt:165`）：{@code imported.liquid.block_splash}。
	 */
	public static final SoundEvent LIQUID_BLOCK_SPLASH = mite("liquid.block_splash");

	/**
	 * canonical {@code vf:40}（酿造台容器 `detectAndSendChanges`，brew time 0→400 起始）：
	 * {@code imported.random.boil}，音量 **0.2F**，音高 {@code 0.9F + (nextFloat()+nextFloat())/10.0F}（{@code abw:1897-1898}）。
	 */
	public static final SoundEvent RANDOM_BOIL = mite("random.boil");

	/** canonical {@code atv:846/858}（截图快门）：{@code imported.random.camera}，音量/音高 **1.0F/1.0F**（全局 UI 音，{@code bln:371}）。 */
	public static final SoundEvent RANDOM_CAMERA = mite("random.camera");

	/**
	 * canonical {@code tf.java:88-89}（苦力怕膨胀 tick：{@code swellDir > 0 && swell == 0} 时
	 * {@code playSound("random.fuse", 1.0F, 0.5F)}）：音量 **1.0F**、音高 **0.5F**。
	 *
	 * <p>R196 用**字符串事件名**播 `random.fuse`；ogg 取自 R196 原包
	 * {@code MITE R196原始无模组端/.minecraft/assets/virtual/legacy/sound/random/fuse.ogg}
	 * （29271B，SHA256 4CF9560E566BCF200F61E460E47CD18F6002304A28D376C6BA2139EC96628828），
	 * 逐字节拷入 {@code assets/mite/sounds/imported/random/fuse.ogg}（红线 2：只取 R196 原包，不自造）。
	 */
	public static final SoundEvent RANDOM_FUSE = mite("random.fuse");

	/**
	 * R196 {@code random.fizz}：物体入水/遇水汽化时的嘶声（服务端 {@code world.playSound} 全服广播）。
	 *
	 * <p>消费点：{@code nn.causeQuenchEffect:1226-1230} 与岩浆/水接触链；音频取自 R196 原包
	 * {@code MITE R196原始无模组端/.minecraft/assets/virtual/legacy/sound/random/fizz.ogg}
	 * （17002B，SHA256 32C42C9C46B99B40191AB10DCA9096FF7D7FC05F69276B418A4AE244F08E319E），
	 * 逐字节拷入 {@code assets/mite/sounds/imported/random/fizz.ogg}（红线 2：只取 R196 原包，不自造）。</p>
	 */
	public static final SoundEvent RANDOM_FIZZ = mite("random.fizz");
}
