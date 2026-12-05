package com.mite.content;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * MITE R196 沙砾物理（BlockFalling.java:34-81 / sr.java:54-77）。
 *
 * <p>canonical：{@code tryToFall} 可在 {@code fallInstantly}（世界生成期，aep:323 / aet:452 置位）
 * 或目标区域未加载时<b>逐格瞬间下落</b>（BlockFalling.java:38-50），否则才生成
 * {@code sr} 实体（动画）；{@code canFallDownTo} 把 {@code isDislodgedOrCrushedByFallingBlock}
 * 也视为可下落（BlockFalling.java:77-81，默认实现 aqz.java:1149-1151 =
 * {@code !isSolid || 可被下落方块替换}）；落入同格方块时按
 * {@code sr.java:59-77} 处理：下方仍可下落 ⇒ {@code setCollidedWith}（正常掉落 + random.pop），
 * 否则 {@code setCrushed}（{@code aqz.java:1179-1181} 直接 0 掉落）。
 */
public final class MiteFallingPhysics {
    private MiteFallingPhysics() {
    }

    /** 世界生成期的 {@code BlockFalling.fallInstantly}（BlockFalling.java:4,38）。 */
    private static int instantDepth;

    /**
     * 下落方块破坏同格方块期间置位的深度计数（R196 {@code BlockBreakInfo.setCollidedWith}/{@code setCrushed}）。
     *
     * <p>这两个来源既不是 {@code wasSelfDropped} 也不是 {@code wasNotLegal}，
     * 故 {@code BlockBush:153-158} 的浆果门在此时为假（{@code MiteBlueberryBushBlock#getDrops} 读此信号）。
     */
    private static final ThreadLocal<int[]> FALLING_BREAK_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    public static boolean isFallingBlockBreak() {
        return FALLING_BREAK_DEPTH.get()[0] > 0;
    }

    public static boolean isInstant() {
        return instantDepth > 0;
    }

    public static void beginInstant() {
        instantDepth++;
    }

    public static void endInstant() {
        if (instantDepth > 0) {
            instantDepth--;
        }
    }

    /**
     * {@code !isSolid(metadata) || 可被下落方块替换}（aqz.java:1149-1151
     * {@code isDislodgedOrCrushedByFallingBlock}；sr.java:54-56 {@code canDislodgeOrCrushBlockAt}）。
     *
     * <p>R196 的 {@code isSolid} 是“标准实心方块”语义（带 metadata：栅栏门按开合、雪层 >1 层），
     * 直接对应 {@link MiteBlockSolidity#isSolid(BlockState)}（B01 统一替代），不再用碰撞外形判等：
     * 雪层 1 层/压力板等有外形但非实心的方块在 R196 里可被撞掉，外形判等会漏掉。
     * canonical 的 {@code falling_block.canReplaceBlock(...)} 逐方块覆写仍以
     * {@code BlockState#canBeReplaced()} 近似（MiteFallingCrush 已登记的同一处近似）。
     */
    public static boolean isDislodgeable(Level level, BlockPos pos, BlockState state) {
		if (state.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock) return false; // amy:130-132
        if (state.isAir() || state.liquid()) {
            return false;
        }
        return !MiteBlockSolidity.isSolid(state) || state.canBeReplaced();
    }

    public static boolean canFallDownTo(Level level, BlockPos below, BlockState falling) {
        BlockState state = level.getBlockState(below);
        if (FallingBlock.isFree(state)) {
            return true;
        }
        // 铁砧有独有的 canReplaceBlock 覆写（amv:163-165，circuits 材质也算可替换）；沙/砾没有这一条。
        if (falling.getBlock() instanceof MiteAnvilBlock) {
            return anvilCanReplace(state);
        }
        return isDislodgeable(level, below, state);
    }

    /**
     * R196 铁砧专用的 {@code canReplaceBlock}（canonical {@code amv.java:162-165}）：
     *
     * <pre>
     * amv:163-165  public boolean canReplaceBlock(int metadata, aqz existing_block, int existing_block_metadata) {
     *                 return super.canReplaceBlock(metadata, existing_block, existing_block_metadata) ? true
     *                        : existing_block != null &amp;&amp; existing_block.cU == akc.q;   // akc.q = circuits 材质
     *              }
     * aqz:1545-1552 基类：existing 非空且非空气 ⇒ {@code existing.canBeReplacedBy(existingMeta, this, meta)}；否则 false
     * </pre>
     *
     * <p>语义：铁砧下落时，除了「超类认可的（非实心 / 可被替换）」之外，**材质为 circuits 的方块**也算可替换
     * （铁轨/红石线/中继器/比较器/拉杆/按钮/绊线钩/绊线/红石火把/火把/梯子/花盆/头颅/激活铁轨等都属 {@code akc.q}）。
     * 这是铁砧**独有**的覆写，其它下落方块（沙/砾）没有这一条，所以必须由调用点按「下落方块是不是铁砧」选用。
     *
     * <p>调用点（都不在 W02 可写范围，见 {@code reviews/offline-fix-20261026/W02/results-039.json} 的 remaining）：
     * ① 方块 tick 链 {@code MiteAnvilBlock.java:110-114}；② 落体实体链 W03 的
     * {@code MiteFallingCrush.isDislodgedOrCrushedByFallingBlock}（那里拿不到下落方块身份，需补参数）。
     *
     * @param existing 下方被判定为「可否被铁砧替换」的方块状态
     * @return true ⇒ 铁砧可落进该格（并压碎/挤掉该方块，按 {@code sr.java:59-77} 的 collided 语义）
     */
    public static boolean anvilCanReplace(BlockState existing) {
        if (existing.isAir()) {
            return false; // 基类对空气走 error 分支返回 false；空气在 canFallDownTo 的更外层已先行处理
        }
        if (!MiteBlockSolidity.isSolid(existing) || existing.canBeReplaced()) {
            return true;
        }
        return R196_CIRCUITS.contains(existing.getBlock());
    }

    /**
     * R196 {@code akc.q}（circuits 材质）方块的端口映射，由
     * {@code data/mite/reference/r196_block_props.tsv} 的 {@code material_name=circuits} 行
     * 经 {@code r196_block_self_drop.tsv} 的 port_ids 列机械导出（共 21 个 R196 id / 25 个端口方块；
     * 差异来自 26.3 把头颅拆成 7 个独立方块、把红石火把再拆出墙面版本）。
     */
    private static final java.util.Set<Block> R196_CIRCUITS = java.util.Set.of(
            // 27/157/66/28 铁轨族
            Blocks.RAIL, Blocks.POWERED_RAIL, Blocks.DETECTOR_RAIL, Blocks.ACTIVATOR_RAIL,
            // 50/75/76 火把与红石火把
            Blocks.TORCH, Blocks.WALL_TORCH, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH,
            // 55 红石线
            Blocks.REDSTONE_WIRE,
            // 65 梯子
            Blocks.LADDER,
            // 69/77/143 拉杆与按钮
            Blocks.LEVER, Blocks.STONE_BUTTON, Blocks.OAK_BUTTON,
            // 93/94/149/150 中继器与比较器
            Blocks.REPEATER, Blocks.COMPARATOR,
            // 131/132 绊线钩与绊线
            Blocks.TRIPWIRE_HOOK, Blocks.TRIPWIRE,
            // 140/248 花盆
            Blocks.FLOWER_POT,
            // 144 头颅（26.3 拆成具体种类；R196 只有一个 aqk + 元数据）
            Blocks.SKELETON_SKULL, Blocks.WITHER_SKELETON_SKULL, Blocks.ZOMBIE_HEAD,
            Blocks.PLAYER_HEAD, Blocks.CREEPER_HEAD,
            // A-334: aqk:1-14 has the same circuits material for metadata 1 (floor) and 2-5 (wall).
            Blocks.SKELETON_WALL_SKULL, Blocks.WITHER_SKELETON_WALL_SKULL, Blocks.ZOMBIE_WALL_HEAD,
            Blocks.PLAYER_WALL_HEAD, Blocks.CREEPER_WALL_HEAD
    );

    /**
     * 瞬间下落（BlockFalling.java:38-50）：清原位、逐格下探、落到最终 y 处放置。
     *
     * @return 是否真的下移
     */
    public static boolean instantFall(Level level, BlockPos pos, BlockState state) {
        if (!canFallDownTo(level, pos.below(), state)) {
            return false;
        }
        int minY = level.getMinY();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos candidate = pos.below();
        while (candidate.getY() > minY && canFallDownTo(level, candidate.below(), state)) {
            candidate = candidate.below();
        }
        level.setBlock(candidate, state, Block.UPDATE_CLIENTS);
        return true;
    }

    /**
     * canonical {@code sr.java:64} 的内层「还能否继续下落」判据：{@code aqz.J.canFallDownTo(world, x, y-1, z, meta)}。
     *
     * <p>关键在于 {@code aqz.J} 是**沙方块**的身份常量（不是"正在下落的那块"），所以这里只有基类两档
     * （{@code !isSolid} / {@code 可被替换}），**不含**铁砧 {@code amv:163-165} 追加的 circuits 分支；
     * 铁砧下落实体在 26.3 走 {@code FallingBlockEntity}，其落地压碎判定同样只按基类两档（W03 的
     * {@code MiteFallingCrush.canFallDownTo} 已是该口径）。
     */
    private static boolean sandInnerCanFallDownTo(Level level, BlockPos below) {
        BlockState belowState = level.getBlockState(below);
        return FallingBlock.isFree(belowState) || isDislodgeable(level, below, belowState);
    }

    /**
     * 落入同格方块（sr.java:59-77）：下方仍可下落 ⇒ 正常掉落并播 random.pop；否则压碎且不掉落。
     */
    public static void crush(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!isDislodgeable(level, pos, state)) {
            return;
        }
        // canonical sr.java:64 的内层判据写死 `aqz.J.canFallDownTo(...)`——`aqz.J` 是**沙方块**身份，
        // 与"正在下落的是谁"无关（铁砧下落实体也走同一条 sr 通道）。因此内层**不享** `amv:163-165` 的
        // circuits 覆写，必须用沙身份（= 基类两档）判定，不能用 canFallDownTo(..., 占用方块状态)。
        boolean collided = sandInnerCanFallDownTo(level, pos.below());
        boolean dropped;
        int[] depth = FALLING_BREAK_DEPTH.get();
        depth[0]++;
        // canonical BlockFalling.java:116：压碎时 destroyBlock(info, true, true)
        // ⇒ 位17(SFX_2001_SUPPRESS_SOUND) + 位18(SFX_2001_WAS_NOT_LEGAL) 都置位（abw.java:1210-1216）。
        MiteBreakContext.enterCrushSilentNotLegal();
        try {
            dropped = level.destroyBlock(pos, collided);
        } finally {
            MiteBreakContext.exit();
            depth[0]--;
        }
        // sr.java:只有真的掉出物品且是 setCollidedWith（未被压碎）时才播 random.pop。
        if (collided && dropped) {
            // 音高 = ((randA - randB) * 0.7F + 1.0F) * 2.0F（sr.java，两次 nextFloat，顺序同 canonical）。
            float pitch = ((level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F;
            level.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, pitch);
        }
    }
}
