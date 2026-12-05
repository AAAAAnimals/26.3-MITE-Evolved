package com.mite.content;

import com.mite.player.MitePlayerData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Canonical ul:119-166 and :296-352; per-tick Bernoulli, never expected-wait countdown. */
public final class MiteFishingBite {
	public interface ClientFx {
		void sound(FishingHook hook, float volume, float pitch);
		void particle(FishingHook hook, boolean bubble, double x, double y, double z, double vx, double vy, double vz);
	}
	private static ClientFx clientFx;
	private static java.util.function.BooleanSupplier clientSkillsEnabled = () -> false;
	public static void setClientSkillsEnabledSupplier(java.util.function.BooleanSupplier supplier) {
		clientSkillsEnabled = java.util.Objects.requireNonNull(supplier);
	}
	private MiteFishingBite() {}
	public static void installClientFx(ClientFx sink) { clientFx = sink; }
	/** ul:141-160, only evaluated after all spatial gates. */
	public static int chanceIn(FishingHook hook) {
		Player angler = hook.getPlayerOwner();
		Level level = hook.level();
		long time = level.getOverworldClockTime();
		int tod = ((int) (time % 24000L) + 6000) % 24000;
		float factor = Math.min(Math.abs(tod - 5500), Math.abs(tod - 17500)) / 600.0F;
		int chance = MiteMoon.isBlueMoon(time, true) ? 600 : Mth.clamp((int) (600.0F * factor), 600, 2400);
		// Canonical ul:125 and :144: rain is tested at x=floor(u), y=floor(v-.2)+1, z=floor(w).
		int rainY = Mth.floor(hook.getY() - 0.2F) + 1;
		BlockPos rainPos = new BlockPos(Mth.floor(hook.getX()), rainY, Mth.floor(hook.getZ()));
		if (isRainingAt(level, rainPos)) chance /= 2;
		// ul:148-150 reads the world's skill setting on either logical side.
		boolean skillsEnabled = level instanceof ServerLevel server
				? MiteSkillSettings.of(server).skillsEnabled() : clientSkillsEnabled.getAsBoolean();
		if (skillsEnabled && angler instanceof MitePlayerData data
				&& !data.mite$hasSkill(MiteSkill.FISHING)) chance *= 2;
		int fortune = angler == null ? 0 : MiteEnchantments.itemLevel(angler.getMainHandItem(), "mite:fishing_fortune");
		for (int i = 0; i < fortune; i++) chance = chance * 9 / 10;
		if (angler != null && hasWormInHotbar(angler)) chance = (int) (chance * 0.5F);
		return chance;
	}
	/** ul:123-166; failed gates consume no final nextInt(chance). */
	public static boolean checkForBite(FishingHook hook) {
		Level level = hook.level();
		int x = Mth.floor(hook.getX()), y = Mth.floor(hook.getY() - 0.2F), z = Mth.floor(hook.getZ());
		BlockPos pos = new BlockPos(x, y, z);
		if (!isFullWater(level.getBlockState(pos)) || !level.getBlockState(pos.above()).isAir()) return false;
		var random = hook.getRandom();
		int dx = random.nextInt(7) - 3;
		int dy = -random.nextInt(4);
		int dz = random.nextInt(7) - 3;
		BlockState target = level.getBlockState(new BlockPos(x + dx, y + dy, z + dz));
		// Modern WATER collapses the R196 moving/still block identity (documented carrier residue).
		if (!isFullWater(target) && !(target.is(Blocks.WATER) && target.getValue(LiquidBlock.LEVEL) == 8)) return false;
		Vec3 from = new Vec3(x + 0.5F, y + 0.5F, z + 0.5F);
		Vec3 to = new Vec3(x + dx + 0.5F, y + dy + 0.5F, z + dz + 0.5F);
		if (MiteRaycast.forPhysicalReach(level, from, to) != null) return false;
		return random.nextInt(chanceIn(hook)) == 0;
	}
	private static boolean isFullWater(BlockState state) {
		return state.is(Blocks.WATER) && state.getValue(LiquidBlock.LEVEL) == 0;
	}
	/** abw.F:5317-5331; acq snow/disabled-rain flags rather than modern temperature precipitation. */
	public static boolean isRainingAt(Level level, BlockPos pos) {
		if (!(level.getRainLevel(1.0F) > 0.2F) || !MiteAiWorld.canSeeSky(level, pos)) return false;
		if (precipitationHeight(level, pos.getX(), pos.getZ()) > pos.getY()) return false;
		int biome = MiteAgricultureClimate.biomeId(level, pos);
		if (biome == 5 || biome == 10 || biome == 11 || biome == 12 || biome == 13 || biome == 19) return false;
		boolean disabled = biome == 2 || biome == 8 || biome == 9 || biome == 17 || biome == 23 || biome == 26;
		return !disabled || MiteMoon.isBloodMoon(level.getOverworldClockTime(), false);
	}
	/** All canonical overrides of aqz.blocksPrecipitation, including metadata gates. */
	public static boolean blocksPrecipitation(BlockState state) {
		var block = state.getBlock();
		if (block instanceof net.minecraft.world.level.block.CakeBlock)
			return state.getValue(net.minecraft.world.level.block.CakeBlock.BITES) == 0; // anh:123
		if (block instanceof net.minecraft.world.level.block.TrapDoorBlock)
			return !state.getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN); // ari:236
		if (state.is(Blocks.SPAWNER)) return false; // api:44
		if (block instanceof MiteAnvilBlock || block instanceof MiteEmeraldEnchantingTable
				|| block instanceof net.minecraft.world.level.block.SlabBlock
				|| block instanceof net.minecraft.world.level.block.StairBlock
				|| state.is(net.minecraft.tags.BlockTags.BEDS) || state.is(net.minecraft.tags.BlockTags.ANVIL)
				|| state.is(net.minecraft.tags.BlockTags.PRESSURE_PLATES) || state.is(net.minecraft.tags.BlockTags.SLABS)
				|| state.is(net.minecraft.tags.BlockTags.STAIRS) || state.is(net.minecraft.tags.BlockTags.WOOL_CARPETS)
				|| state.is(net.minecraft.tags.BlockTags.CAULDRONS)
				|| block instanceof net.minecraft.world.level.block.ChestBlock
				|| state.is(Blocks.ENDER_CHEST) || state.is(Blocks.CACTUS) || state.is(Blocks.DAYLIGHT_DETECTOR)
				|| state.is(Blocks.DRAGON_EGG) || state.is(Blocks.FARMLAND) || state.is(Blocks.ENCHANTING_TABLE)
				|| state.is(Blocks.HOPPER) || state.is(Blocks.END_PORTAL) || state.is(Blocks.SNOW)
				|| state.is(Blocks.END_PORTAL_FRAME) || state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR)
				|| state.is(Blocks.LILY_PAD) || state.is(Blocks.MOVING_PISTON)
				|| state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON)) return true;
		return MiteBlockProperties.blocksPrecipitation(state); // aqz:2196-2198 default
	}

	/** adr:1551-1589; shared with the canonical splash particle's falling/removal check. */
	public static int precipitationHeight(Level level, int x, int z) {
		for (int y = level.getMaxY(); y > 0; y--) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			if (!state.isAir() && blocksPrecipitation(state)) return y + 1;
		}
		return -1;
	}
	public record WaterTick(int nibble, Vec3 movement) {}
	/** ul:296-352 at the native post-move/rotation water-motion point, not tick TAIL. */
	public static WaterTick advanceWater(FishingHook hook, int nibble, Vec3 motion) {
		// ul:297 tests nn.F||nn.G = onGround (nn:1151/1848) || horizontalCollision (nn:1149), NOT the fluid state.
		float drag = hook.onGround() || hook.horizontalCollision ? 0.5F : 0.92F;
		AABB box = hook.getBoundingBox();
		double liquid = 0.0;
		for (int i = 0; i < 5; i++) {
			double min = box.minY + (box.maxY - box.minY) * (i + 0) / 5 - 0.125 + 0.125;
			double max = box.minY + (box.maxY - box.minY) * (i + 1) / 5 - 0.125 + 0.125;
			AABB slice = new AABB(box.minX, min, box.minZ, box.maxX, max, box.maxZ);
			if (containsLiquid(hook.level(), slice, Blocks.WATER) || containsLiquid(hook.level(), slice, Blocks.LAVA)) liquid += 1.0 / 5;
		}
		var random = hook.getRandom();
		double vy = motion.y;
		if (liquid > 0.0) {
			if (nibble > 0) nibble--;
			else if (checkForBite(hook)) {
				nibble = random.nextInt(30) + 10;
				nibble += 20;
				vy -= 0.2F;
				float pitch = 1.0F + (random.nextFloat() - random.nextFloat()) * 0.4F;
				if (hook.level() instanceof ServerLevel server) MiteFishingSoundPayload.send(server, hook, 0.25F, pitch);
				else if (clientFx != null) clientFx.sound(hook, 0.25F, pitch);
				float surface = Mth.floor(box.minY), width = hook.getBbWidth();
				for (int i = 0; i < 1.0F + width * 20.0F; i++) {
					float dx = (random.nextFloat() * 2.0F - 1.0F) * width;
					float dz = (random.nextFloat() * 2.0F - 1.0F) * width;
					double pvy = vy - random.nextFloat() * 0.2F;
					if (hook.level().isClientSide() && clientFx != null)
						clientFx.particle(hook, true, hook.getX() + dx, surface + 1.0F, hook.getZ() + dz, motion.x, pvy, motion.z);
				}
				for (int i = 0; i < 1.0F + width * 20.0F; i++) {
					float dx = (random.nextFloat() * 2.0F - 1.0F) * width;
					float dz = (random.nextFloat() * 2.0F - 1.0F) * width;
					if (hook.level().isClientSide() && clientFx != null)
						clientFx.particle(hook, false, hook.getX() + dx, surface + 1.0F, hook.getZ() + dz, motion.x, vy, motion.z);
				}
			}
		}
		if (nibble > 0) vy = vy - random.nextFloat() * random.nextFloat() * random.nextFloat() * 0.2;
		vy += 0.04F * (liquid * 2.0 - 1.0);
		if (liquid > 0.0) { drag = (float) (drag * 0.9); vy *= 0.8; }
		return new WaterTick(nibble, new Vec3(motion.x * drag, vy * drag, motion.z * drag));
	}
	/** canonical {@code ul.material} membership ({@code nn.a(akc)}): water or lava material over the hook box. */
	public static boolean isInHookMaterial(FishingHook hook) {
		AABB box = hook.getBoundingBox();
		return containsLiquid(hook.level(), box, Blocks.WATER) || containsLiquid(hook.level(), box, Blocks.LAVA);
	}
	/** abw.b(AABB,material):2995-3023 including integer top bounds and metadata/8.0. */
	private static boolean containsLiquid(Level level, AABB box, net.minecraft.world.level.block.Block block) {
		for (int x = Mth.floor(box.minX); x < Mth.floor(box.maxX + 1.0); x++)
			for (int y = Mth.floor(box.minY); y < Mth.floor(box.maxY + 1.0); y++)
				for (int z = Mth.floor(box.minZ); z < Mth.floor(box.maxZ + 1.0); z++) {
					BlockState state = level.getBlockState(new BlockPos(x, y, z));
					if (!state.is(block)) continue;
					double top = y + 1;
					int metadata = state.getValue(LiquidBlock.LEVEL);
					if (metadata < 8) top = y + 1 - metadata / 8.0;
					if (top >= box.minY) return true;
				}
		return false;
	}
	public static boolean hasWormInHotbar(Player angler) {
		var inventory = angler.getInventory();
		var worm = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse("mite:worm_raw"))
				.orElse(net.minecraft.world.item.Items.AIR);
		if (worm == net.minecraft.world.item.Items.AIR) return false;
		for (int i = 0; i < 9; i++) if (inventory.getItem(i).is(worm)) return true;
		return false;
	}
}

