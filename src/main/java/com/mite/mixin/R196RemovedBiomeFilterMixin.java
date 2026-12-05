package com.mite.mixin;

import com.mite.content.MiteContentRemoval;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-224/O-229：被移除的群系与 advancement 在**资源枚举阶段**直接排除，而不是让它们解析失败。
 *
 * <p>旧实现（{@code PendingRegistrationMixin}）对被删群系返回
 * {@code JsonParser.parseString("\"__mite_removed\"")}（一个 JSON 字符串，不是对象），
 * 令元素解码必然抛 {@code Not a JSON object: "__mite_removed"}，再由
 * {@code RegistryLoadTaskMixin} 丢弃并逐条 WARN —— 每次资源重载约 4000 条 WARN/异常栈。
 *
 * <p>现在在 {@code FileToIdConverter.listMatchingResources}（{@code ResourceManager.listResources}
 * 的唯一注册表枚举入口，见 {@code ResourceManagerRegistryLoadTask.load:43}）返回前，把
 * {@link MiteContentRemoval#REMOVED_BIOMES}（{@code worldgen/biome}）与
 * {@link MiteContentRemoval#REMOVED_ADVANCEMENTS}（{@code advancement}）中列出的资源从 map 里删掉：
 * 这些元素**从未进入** {@code RegistryLoadTask} ⇒ 不解析、不抛异常、不注册，语义与旧实现一致
 * （"被移除"= 未注册），但零 WARN。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(FileToIdConverter.class)
public abstract class R196RemovedBiomeFilterMixin {
	@Inject(method = "listMatchingResources", at = @At("RETURN"), cancellable = true)
	private void mite$filterRemovedBiomes(ResourceManager manager,
			CallbackInfoReturnable<Map<Identifier, Resource>> cir) {
		FileToIdConverter self = (FileToIdConverter) (Object) this;
		String prefix = self.prefix();

		// Registries.elementsDirPath(biome) = "worldgen/biome"；advancement = "advancement"。
		boolean biome = "worldgen/biome".equals(prefix);
		boolean advancement = "advancement".equals(prefix);

		// O-350：prune_data.txt 里按 registry 目录声明的剔除规则（含 "<ns>:*" 通配）。
		if (!biome && !advancement && !MiteContentRemoval.hasPruneRules(prefix)) {
			return;
		}

		Map<Identifier, Resource> resources = cir.getReturnValue();

		if (resources == null || resources.isEmpty()) {
			return;
		}

		Map<Identifier, Resource> filtered = new LinkedHashMap<>(resources);
		filtered.keySet().removeIf(id -> MiteContentRemoval.shouldPrune(prefix, id)
				|| (biome && MiteContentRemoval.REMOVED_BIOMES.contains(id.toString()))
				|| (advancement && MiteContentRemoval.REMOVED_ADVANCEMENTS.contains(id.toString())));

		cir.setReturnValue(filtered);
	}
}
