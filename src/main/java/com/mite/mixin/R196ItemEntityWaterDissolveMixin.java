package com.mite.mixin;

import com.mite.content.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ss:241-319: vessel peer changes occur in super's medium tick, before pickup delay and movement. */
@Mixin(ItemEntity.class)
public class R196ItemEntityWaterDissolveMixin {
	@Shadow private int age;
	@Shadow private int pickupDelay;

	/**
	 * canonical 的岩浆伤害**整条链由 {@code ss.spentTickInLava():293-320} 接管**：
	 * {@code nn.spentTickInLava():276-289} → {@code A():606-616} → {@code attackEntityFrom} →
	 * 免疫者在 {@code nn.isImmuneTo:1657-1658} 直接返回 null，其余一律走 {@code ss:375-377} 的
	 * {@code destroyItem}（首 tick 就销毁，无 health 扣血）。
	 *
	 * <p>原版 {@code ItemEntity.hurtServer}（26.3 {@code ItemEntity.java:287-309}）是 health 5 / 每 tick −4
	 * ⇒ 第 2 tick 才消失，且**没有**材质免疫、没有 {@code burned_up_in_lava} 特效，不属于 R196 语义。
	 * 故在入口把 {@code DamageTypes.LAVA} 这一条**整体**取消（只取消岩浆，不动火/溶解/其它来源），
	 * 由 {@link #mite$r196MediumTick} 在本 tick 内按 canonical 结算。
	 */
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void mite$r196SuppressVanillaLavaDamage(ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, float amount,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (source.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) {
			cir.setReturnValue(false);
		}
	}

	/**
	 * {@code nn.java:287} 的 {@code this.T *= 0.5F}，其中 {@code T} 就是 FallDistance
	 * （{@code nn.java:1791} 以 {@code "FallDistance"} 键写盘、{@code nn.java:1300-1305} 用于摔落伤害、
	 * {@code nn.java:1399} 入水清零）。它只在 {@code spentTickInLava()} 落到 super 时执行，
	 * 而 {@code ss.java:304} 的 return 把这一行也一起跳过。
	 * <p>宿主把同一条规则实现成 {@code Entity.baseTick()} 里的
	 * {@code if (this.isInLava()) this.fallDistance *= 0.5}（26.3 {@code Entity.java:574-576}，由
	 * {@code Entity.tick():518-520} 直接调用），并且已经在本 tick 的 {@code super.tick()}
	 * （26.3 {@code ItemEntity.java:123}）里执行过；因此在本 tick 头部留一份快照，
	 * 命中 ss:304 分支时写回——等价于 canonical 本 tick 根本没有减半。
	 */
	@Unique private double mite$r196FallDistanceBeforeTick;

	/**
	 * {@code A()}（{@code nn.java:606-616}）的另一半副作用是 {@code d(15)}（15 秒点燃，
	 * {@code nn.java:618-627}：{@code 15*20+10} 后再经 {@code abg.a} 放大），同样被
	 * {@code ss.java:304} 的 return 跳过；但 canonical 的**燃料倒计时本身**不受影响——它跑在
	 * {@code nn.java:533-548}（{@code checkForContactWithFireAndLava()} 之前）：{@code d > 0} 且
	 * {@code canCatchFire() && isHarmedByFire()} 时先每 20 tick 扣 1 点火焰伤害、再 {@code d--}。
	 * <p>宿主这边，点燃来自 {@code Entity.lavaIgnite()}（26.3 {@code Entity.java:632-636} →
	 * {@code igniteForSeconds(15)} ≡ 300 tick），由 {@code applyEffectsFromBlocks()} 触发，
	 * 子类 mixin 无法在它之前拦；因此本 tick 头部记录原火焰剩余 tick，命中 ss:304 分支时在
	 * {@code tick} 的 TAIL 把它写回成「只跑了 canonical 倒计时」的值——
	 * {@code d > 0} 时 {@code d - 1}（宿主 baseTick 已先做过同样的 -1），{@code d <= 0} 时原值不变。
	 */
	@Unique private int mite$r196FireTicksBeforeTick;

	/** 本 tick 是否命中过 ss:304 分支（TAIL 用它决定是否回收 lavaIgnite 的 300 tick）。 */
	@Unique private boolean mite$r196DousedThisTick;

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196SnapshotMediumState(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		this.mite$r196FallDistanceBeforeTick = self.fallDistance;
		this.mite$r196FireTicksBeforeTick = self.getRemainingFireTicks();
		this.mite$r196DousedThisTick = false;
	}

	/** ss:114-124: biome-temperature melting follows movement and age/despawn checks. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196TemperatureMelt(CallbackInfo ci) {
		MiteSnowMelt.tickItem((ItemEntity) (Object) this);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196RestoreFireTicksForDousedVessel(CallbackInfo ci) {
		if (!this.mite$r196DousedThisTick) return;
		ItemEntity self = (ItemEntity) (Object) this;
		int before = this.mite$r196FireTicksBeforeTick;
		self.setRemainingFireTicks(before > 0 ? before - 1 : before);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V", shift = At.Shift.AFTER))
	private void mite$r196MediumTick(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (!(self.level() instanceof ServerLevel level) || self.isRemoved()) return;

		// nn.java:523 先水、nn.java:550 后岩浆，两段各自重读当前物品（ss.java:264 / ss.java:296）：
		// 水段把熔岩桶转成石桶后，岩浆段看到的必须是**转换后**的桶，不是本 tick 开头的旧 contents。
		if (self.isInWater()) {
			Item item = self.getItem().getItem();
			MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(item);
			MiteAncientMetalBucket.Content contents = MiteAncientMetalBucket.contentOf(item);
			if (metal != null) {
				if (contents == MiteAncientMetalBucket.Content.LAVA) {
					// ss.java:267-274：冒汽 + 转石桶，然后 return（super.spentTickInWater() 在 nn.java:260-261 是空体）。
					MiteEntityFX.steamWithHiss(level, self);
					mite$convert(level, self, MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.STONE));
				} else if (contents != MiteAncientMetalBucket.Content.STONE) {
					mite$convert(level, self, MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.WATER));
				}
			} else if (mite$isBowl(item)) {
				mite$convert(level, self, BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "bowl_water")));
			} else MiteItemDissolve.tickInWater(level, self);
		}
		if (self.isInLava() && !self.isRemoved()) {
			// ss:297 的类门是 ItemVessel 的两个具体族：wr（金属桶）与 yi（ItemBowl）——
			// 碗**在**岩浆段内（L297 "item instanceof wr || item instanceof yi"），
			// 二者共用 L299-304 的"内容物可灭火"分支，也共用 L307-309 的"变岩浆内容物"分支。
			Item item = self.getItem().getItem();
			MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(item);
			boolean bowl = metal == null && mite$isBowl(item);
			if (metal != null || bowl) {
				// ItemVessel.java:61-63 canContentsDouseFire() = 内容物材质带 canDouseFire()
				// （水：akb 构造 setLiquid("water")；奶：akc.java:74 setLiquid(true)；
				// 冰/雪/人造雪/冰淇淋：akc.java:62-64,84）。端口按 canonical 材质表判，见
				// MiteItemDissolve.canContentsDouseFire —— 容器本体材质（wood/金属）都不带该标志，
				// 故「清单中任一项」与「内容物」等价。
				boolean douses = MiteItemDissolve.canContentsDouseFire(self.getItem());
				if (douses) {
					// ss:304 的 return 让 nn.java:276-289 整段不执行（无岩浆伤害、无点燃、无 T 减半）。
					// nn.java:287 的 T 减半同样被这条 return 跳过（见上方 mite$ 快照字段的说明）。
					self.fallDistance = this.mite$r196FallDistanceBeforeTick;
					// nn.java:278 的 A() 里 d(15) 点燃也一并跳过；TAIL 里回收 lavaIgnite 的 300 tick。
					this.mite$r196DousedThisTick = true;
					if (mite$solidify(level, self.blockPosition()))
						mite$convert(level, self, metal != null
								? MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY)
								: BuiltInRegistries.ITEM.getValue(
										net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "bowl")));
					return; // ss:304：无论是否换成空容器都 return，跳过 super.spentTickInLava()。
				}
				if (metal != null)
					mite$convert(level, self, MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.LAVA));
				// 碗族里非灭火内容物（汤/炖/沙拉…）canonical 走 ss:308 的 getPeerForContents(akc.i)，
				// 而 ItemBowl.getPeer:108-167 对岩浆内容物返回 null ⇒ canonical 会在 convertItem 里空指针；
				// 端口不复制这条崩溃路径，保持原样（回执 remaining 已登记）。
			} else if (item == Items.ICE || item == Items.SNOW_BLOCK) mite$solidify(level, self.blockPosition());

			// ss:319 super.spentTickInLava() → nn:276-289 → A()（nn:606-616）：
			// isHarmedByLava() 者 attackEntityFrom(Damage(nb.c, 4.0F)) → ss:375-377 destroyItem（首 tick 销毁、
			// 无产出、burned_up_in_lava）；免疫者（akc:30 adamantium / akc:35 netherrack / akc:49 lava）不受伤。
			// 宿主的岩浆伤害已在 hurtServer 入口整体取消，故这里是 R196 唯一的岩浆结算点。
			// 重读 getItem()：容器转成岩浆桶、冰/雪固化成石后，判的必须是**转换后**的栈（canonical 同）。
			if (!self.isRemoved() && MiteItemDissolve.isHarmedByLava(self.getItem())) {
				MiteItemDissolve.destroyInLava(level, self);
			}
		}
	}

	@Unique private static boolean mite$isBowl(Item item) {
		var id = BuiltInRegistries.ITEM.getKey(item);
		return item == Items.BOWL || item == Items.MUSHROOM_STEW || id != null && id.getNamespace().equals("mite")
				&& (id.getPath().equals("bowl") || id.getPath().startsWith("bowl_"));
	}

	/** abw:5966-5979: FX precedes the full-source/scheduled-flow decision; no server RNG. */
	@Unique private static boolean mite$solidify(ServerLevel level, BlockPos pos) {
		var state = level.getBlockState(pos);
		var fluid = state.getFluidState();
		if (!fluid.is(net.minecraft.tags.FluidTags.LAVA)) return false;
		MiteLavaMixingFXPayload.broadcast(level, pos);
		boolean full = fluid.isSource() && fluid.isFull();
		boolean scheduled = MiteScheduledBlockChange.isScheduledToBecome(level, pos, Blocks.LAVA, -1);
		level.setBlock(pos, (full && !scheduled ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState(), 3);
		return true;
	}

	/** ss:241-258: whole-stack peer conversion loses tags, splits overflow in max-sized chunks, copies age/delay/motion. */
	@Unique private void mite$convert(ServerLevel level, ItemEntity self, Item peer) {
		if (peer == null) throw new IllegalStateException("Missing registered R196 vessel peer");
		int count = self.getItem().getCount();
		ItemStack converted = new ItemStack(peer, count);
		self.setItem(converted);
		int max = converted.getMaxStackSize();
		while (converted.getCount() > max) {
			int split = Math.min(converted.getCount() - max, max);
			ItemEntity spawned = new ItemEntity(level, self.getX(), self.getY(), self.getZ(), new ItemStack(peer, split));
			spawned.setDeltaMovement(self.getDeltaMovement());
			((ItemEntityAgeAccessor) spawned).mite$setAge(this.age);
			spawned.setPickUpDelay(this.pickupDelay);
			level.addFreshEntity(spawned);
			converted.shrink(split);
		}
		self.setItem(converted);
	}
}
