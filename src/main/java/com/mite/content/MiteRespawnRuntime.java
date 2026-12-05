package com.mite.content;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import java.util.Set;

/** Runtime bridge for the R196 uf/anb bed candidate search. */
public final class MiteRespawnRuntime {
    private MiteRespawnRuntime() { }

    public static Optional<TeleportTransition> tryBed(ServerPlayer player, boolean consume,
            TeleportTransition.PostTeleportTransition post) {
        ServerPlayer.RespawnConfig config = player.getRespawnConfig();
        if (config == null) return Optional.of(defaultRespawn(player, post, false));
        ServerLevel level = player.level().getServer().getLevel(config.respawnData().dimension());
        if (level == null) return Optional.of(defaultRespawn(player, post, true));
        BlockPos head = config.respawnData().pos();
        BlockState state = level.getBlockState(head);
        if (!(state.getBlock() instanceof AbstractBedBlock)) return Optional.empty();
        int direction = direction(state.getValue(AbstractBedBlock.FACING));
        MiteRespawnSearch.Position found = MiteRespawnSearch.find(
                new World(level), head.getX(), head.getY(), head.getZ(), direction, 0,
                (MiteRespawnSearch.Position) null);
        // hn:325-327 sends ef(0,0) after anb failure.  Preserve that visible
        // missing-respawn transition while replacing only its modern default
        // position with the R196 jv constructor algorithm below.
        if (found == null) {
            return Optional.of(defaultRespawn(player, post, true));
        }
        return Optional.of(new TeleportTransition(level,
                new Vec3(found.x() + .5, found.y() + .1, found.z() + .5), Vec3.ZERO,
                0.0F, 0.0F, post));
    }

    /** R196 jv:70-88 default constructor path; deliberately separate from modern PlayerSpawnFinder. */
    private static TeleportTransition defaultRespawn(ServerPlayer player,
            TeleportTransition.PostTeleportTransition post, boolean missing) {
        MinecraftServer server = player.level().getServer();
        ServerLevel target = server.findRespawnDimension();
        BlockPos shared = target.getRespawnData().pos();
        int radius = spawnProtection(server);
        int x = shared.getX(), z = shared.getZ();
        int y = shared.getY();
        if (!target.dimensionType().hasCeiling() && server.getDefaultGameType() != GameType.ADVENTURE) {
            int range = Math.max(5, radius - 6);
            x += player.getRandom().nextInt(range * 2) - range;
            z += player.getRandom().nextInt(range * 2) - range;
            y = topSolidMite(target, x, z);
        }
        double px = x + 0.5D, pz = z + 0.5D;
        double py = y;
        AABB box = player.getBoundingBox().move(px - player.getX(), py - player.getY(), pz - player.getZ());
        while (!target.noCollision(player, box)) {
            py += 1.0D;
            box = box.move(0.0D, 1.0D, 0.0D);
        }
        return new TeleportTransition(target, new Vec3(px, py, pz), Vec3.ZERO,
                0.0F, 0.0F, missing, false, Set.of(), post);
    }

    private static int spawnProtection(MinecraftServer server) {
        return server instanceof DedicatedServer dedicated ? dedicated.spawnProtectionRadius() : 16;
    }

    /** abw:2451-2468. Block-level solidity unified to R196 aqz.isSolid via B01 base (was material-level). */
    private static int topSolidMite(ServerLevel level, int x, int z) {
        // canonical adr:2451-2468 的起点是 adr.h()+15，即 MITE 世界 0..255 的最高已分配 section 顶部。
        // 26.3 的 getHighestSectionPosition() 已弃用，且世界高度可变（含负 Y）⇒ 取「宿主顶部 与 R196 顶部 255 的较小值」，
        // 保持 canonical 的 0..255 上界语义；下方仍搜到 y > 0 为止，与 adr 一致。
        int start = Math.min(level.getMaxY(), 255);
        for (int y = start; y > 0; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            var state = level.getBlockState(pos);
            if (state.isAir() || state.getBlock() instanceof LeavesBlock) continue;
            if (MiteBlockSolidity.isSolid(state) || !state.getFluidState().isEmpty()) return y;
        }
        return -1;
    }

    /** canonical {@code anb:177} `j(world.h(bed))` 的床朝向 → R196 metadata（0=NORTH…3=WEST）。 */
    static int direction(Direction direction) {
        return switch (direction) {
            case NORTH -> 0;
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** 供 {@link MiteBedRecovery} 复用同一份 {@code anb} 世界适配器（口径不得分叉）。 */
    static MiteRespawnSearch.World searchWorld(ServerLevel level) {
        return new World(level);
    }

    static final class World implements MiteRespawnSearch.World {
        private final ServerLevel level;
        World(ServerLevel level) { this.level = level; }
        public void ensureChunk(int x, int z) { level.getChunk(x, z); }
        public boolean solid(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            // canonical anb:194-196 `block_below.isSolid(metadata)` => B01 base MiteBlockSolidity.
            return MiteBlockSolidity.isSolid(state);
        }
        public boolean passable(int x, int y, int z, boolean allowLiquid) {
            BlockState state = level.getBlockState(new BlockPos(x, y, z));
            // canonical anb:197 `world.isAirOrPassableBlock(x,y,z,true)` = !block.isSolid(...) => B01 base.
            return state.isAir() || (allowLiquid && state.getFluidState().isEmpty() == false)
                    || !MiteBlockSolidity.isSolid(state);
        }
        public boolean specialPassable(int x, int y, int z) {
            return level.getBlockState(new BlockPos(x, y, z)).getBlock()
                    .isPossibleToRespawnInThis(level.getBlockState(new BlockPos(x, y, z)));
        }
        /**
         * canonical anb:230-234 `!world.g(x,y,z).a()` —— {@code abw.g:1132} 返回 {@code akc}（材质），
         * {@code akc.a():206-208} = **材质级**实心（默认 true，覆写者除外）⇒ 仍用
         * {@link MiteMaterialContract}（与上方块级 {@code solid/passable} 不同源，勿混用）。
         */
        public boolean nonSolid(int x, int y, int z) {
            BlockState state = level.getBlockState(new BlockPos(x, y, z));
            return !MiteMaterialContract.classify(
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()).isSolid();
        }
        public boolean canSee(int fx, int fy, int fz, int tx, int ty, int tz) {
            // R196 anb:195-208：`world.canCastRayBetweenBlockCenters(for_physical_reach, ..., true)`
            // （两端方块中心射线；命中恰在目标方块也算「可射线」）。
            return MiteRaycast.canCastRayBetweenBlockCenters(level, MiteRaycastPolicies.FOR_PHYSICAL_REACH,
                    fx, fy, fz, tx, ty, tz, true);
        }
    }
}
