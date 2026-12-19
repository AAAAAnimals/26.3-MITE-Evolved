package com.mite.mixin;

import com.mite.registry.MiteRegistryRemover;

import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;

import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.List;

/**
 * 给 {@link MappedRegistry} 增加真正的移除能力（MITE 移植用：删掉 1.6.4 之后新增的原版方块/物品）。
 *
 * <p>移除时会同步维护全部内部索引：{@code byId / toId / byLocation / byKey / byValue / registrationInfos}，
 * 并在移除后重建 id→序号的映射，保证网络 id 仍然连续。
 */
@Mixin(MappedRegistry.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public abstract class MappedRegistryMixin implements MiteRegistryRemover<Object> {
	@Shadow
	@Final
	private ObjectList byId;
	@Shadow
	@Final
	private Reference2IntMap toId;
	@Shadow
	@Final
	private Map byLocation;
	@Shadow
	@Final
	private Map byKey;
	@Shadow
	@Final
	private Map byValue;
	@Shadow
	@Final
	private Map registrationInfos;
	@Shadow
	private boolean frozen;

	@Shadow
	public abstract ResourceKey<?> key();

	@Unique
	private static final Identifier MITE_FLINT_TABLE = Identifier.fromNamespaceAndPath("mite", "tool_table_flint");

	/** The item and block name codecs use get(Identifier); saved data re-encodes the returned holder's canonical key. */
	@ModifyVariable(method = "get(Lnet/minecraft/resources/Identifier;)Ljava/util/Optional;",
			at = @At("HEAD"), argsOnly = true)
	private Identifier mite$mergeLegacyFlintTables(Identifier id) {
		// Resolve old workbench stacks only after the old item was removed and the replacement registered.
        if (id != null && Registries.ITEM.equals(this.key()) && "minecraft".equals(id.getNamespace())
                && "crafting_table".equals(id.getPath()) && !this.byLocation.containsKey(id)
                && this.byLocation.containsKey(MITE_FLINT_TABLE)) return MITE_FLINT_TABLE;
        if (id == null || !"mite".equals(id.getNamespace())) return id;
		if (!Registries.BLOCK.equals(this.key()) && !Registries.ITEM.equals(this.key())) return id;
		return switch (id.getPath()) {
			case "tool_table_flint_spruce", "tool_table_flint_birch", "tool_table_flint_jungle" -> MITE_FLINT_TABLE;
			default -> id;
		};
	}

	@Override
	@Unique
	public boolean mite$remove(Identifier id) {
		if (this.frozen) {
			return false;
		}

		Holder.Reference holder = (Holder.Reference) this.byLocation.get(id);

		if (holder == null) {
			return false;
		}

		ResourceKey key = holder.key();
		Object value = holder.value();
		int index = this.toId.getInt(value);

		if (index >= 0 && index < this.byId.size()) {
			this.byId.remove(index);
		}

		this.byLocation.remove(id);
		this.byKey.remove(key);
		this.byValue.remove(value);
		this.toId.removeInt(value);
		this.registrationInfos.remove(key);

		// 关键不变量：注销后该 holder 不参与数据包阶段的组件绑定（DataComponentInitializers 只遍历注册表内元素），
		// 而 Item.builtInRegistryHolder() 是 createIntrusiveHolder 的悬挂引用 ⇒ Reference.components() 恒抛
		// NPE: Components not bound yet（2026-10-13 实证：创造模式打开 E / 女巫小屋宝箱生成崩溃）。
		// 这里补绑空组件（与 vanilla「无数据驱动组件的元素」同态），恢复「静态 holder 始终已绑定」不变量。
		if (!holder.areComponentsBound()) {
			holder.bindComponents(DataComponentMap.EMPTY);
		}

		// 重建 id → 序号，保持连续（网络同步依赖稳定 id）
		for (int i = 0; i < this.byId.size(); i++) {
			Holder.Reference h = (Holder.Reference) this.byId.get(i);
			this.toId.put(h.value(), i);
		}

		return true;
	}

	/**
	 * 冻结时丢弃「未绑定的悬挂引用」（其他数据引用了已删除条目而产生的空 holder），
	 * 避免 vanilla 因 "Unbound values" 直接抛异常。
	 */
	@Inject(
			method = "freeze",
			at = @At(
					value = "INVOKE",
					target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V",
					shift = At.Shift.AFTER
			)
	)
	private void mite$dropUnboundEntries(CallbackInfoReturnable<Object> cir) {
		Iterator iterator = this.byKey.entrySet().iterator();

		while (iterator.hasNext()) {
			Map.Entry entry = (Map.Entry) iterator.next();
			Holder.Reference holder = (Holder.Reference) entry.getValue();

			if (!holder.isBound()) {
				iterator.remove();
			}
		}
	}

	/**
	 * 冻结刷新标签时，若标签里仍引用「已被移除的 holder」，直接跳过，避免 NPE。
	 */
	@Redirect(
			method = "lambda$refreshTagsInHolders$1",
			at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z")
	)
	private boolean mite$ignoreTagForRemovedHolder(List list, Object tagKey) {
		if (list == null) {
			return false;
		}

		return list.add(tagKey);
	}
}
