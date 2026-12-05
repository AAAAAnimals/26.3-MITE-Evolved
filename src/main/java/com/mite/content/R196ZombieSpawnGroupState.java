package com.mite.content;

/**
 * R196 僵尸「村民类型位」的集成接口（canonical {@code tw} 的数据位 13 / {@code bT()}）。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code tw.java:44-50} {@code a()}：{@code addObject(12,(byte)0)}、{@code addObject(13,(byte)0)}、
 *       {@code addObject(14,(byte)0)}（12=幼年、13=村民、14=转化中）；</li>
 *   <li>{@code tw.java:70-72} {@code bT()} = {@code this.v().a(13) == 1}；</li>
 *   <li>{@code tw.java:74-86} {@code setVillager(boolean par1, int profession)}：{@code this.profession = par1 ? profession : 0}，
 *       置位 13；竞技场模式强制 false；</li>
 *   <li>{@code tw.java:271-288} {@code a(oi)}：{@code new ty(this, nextFloat()&lt;0.05F (a=幼年), nextFloat()&lt;0.05F (b=村民), null)}，
 *       随后 **先** {@code if (var3.b) setVillager(true, 0)}、**后** {@code if (var3.a) a(true)}；
 *       装备/南瓜/属性加值都在其后（{@code tw:290-303}）。</li>
 * </ul>
 *
 * <p><b>为什么需要主窗接力</b>：R196 的僵尸村民与僵尸是**同一实体**（只差数据位 13 + {@code profession}）；
 * 现代 26.3 是**不同实体类型**（{@code ZombieVillager extends Zombie}）。因此「野生生成 5% 村民僵尸」
 * 必须由主窗在**实体生成落库前**把 {@code Zombie} 换成 {@code ZombieVillager} 实体表示，本接口只提供
 * 决定与值（不自行改类型、不伪造治愈/掉落语义）。
 *
 * <p>本接口由 {@link com.mite.mixin.ZombieAdultStateMixin} 实现（挂在 {@code Zombie} 上）。
 * 使用方（主窗 {@code MiteEntities} 的生成替换钩子）应在 {@code finalizeSpawn} 返回之后、实体真正加入世界之前：
 * <ol>
 *   <li>若 {@link #mite$isSpawnedAsVillagerZombie()} 为 true 且实体类型为 {@code minecraft:zombie}
 *       （排除已是 {@code ZombieVillager}/{@code Husk}/{@code Drowned}/{@code ZombifiedPiglin} 的情形）；</li>
 *   <li>新建 {@code EntityTypes.ZOMBIE_VILLAGER.create(level, EntitySpawnReason.MOB_SUMMONED)}，
 *       {@code snapTo} 复制原实体的位置/朝向，{@code setVillagerData(new VillagerData(biomeType, profession, 1))}，
 *       profession 取 {@link #mite$spawnProfession()}（canonical {@code setVillager(true, 0)} ⇒ 恒 0）；</li>
 *   <li>把原僵尸已经算好的装备槽、{@code MAX_HEALTH/FOLLOW_RANGE/KNOCKBACK_RESISTANCE/SPAWN_REINFORCEMENTS_CHANCE}
 *       加值与血量复制过去（canonical 的顺序是「先置村民位，再装备/南瓜/属性」，同一实体不重复抽取，
 *       故**不要**让新实体再跑一次本 Mixin 的 {@code finalizeSpawn}）。</li>
 * </ol>
 * 这样两次 {@code nextFloat()} 抽取仍然恰好发生在原僵尸的 {@code finalizeSpawn} 内部（{@code tw:276} 的位置），
 * 世界 RNG 顺序与 R196 完全一致。
 */
public interface R196ZombieSpawnGroupState {
	/** canonical {@code tw.bT()}：本次生成是否被标记为村民僵尸（数据位 13）。 */
	boolean mite$isSpawnedAsVillagerZombie();

	/** canonical {@code setVillager(true, profession)} 的 profession（野生生成恒 0，{@code tw:282}）。 */
	int mite$spawnProfession();
}
