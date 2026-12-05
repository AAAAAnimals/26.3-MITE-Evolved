package com.mite.mixin;

import net.minecraft.resources.RegistryLoadTask;
import net.minecraft.resources.ResourceKey;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 动态注册表容错：元素（配方/战利品表/进度/世界生成/附魔…）因引用了被删除的条目而解析失败时，
 * **丢弃该元素**，而不是让整个注册表加载失败。
 *
 * <p>这是内容删除能落地的关键：删掉方块后，原版数据里引用它的配方、战利品、进度会被自动丢弃。
 *
 * <p><b>O-224</b>：不再逐元素 WARN（旧实现每次资源重载约 4000 条 WARN + 异常栈）。
 * 现在只累加计数，在 {@code freezeRegistry} 结束时按注册表各打印**一条**汇总：
 * {@code [MITE] dropped N registry elements in <registry>}，且不带异常对象。
 * 被移除的群系已由 {@link R196RemovedBiomeFilterMixin} 在枚举阶段排除，通常 N=0（不打印）。
 */
@Mixin(RegistryLoadTask.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public abstract class RegistryLoadTaskMixin {
	/** registry id -> 丢弃计数（跨任务共享，freeze 时取走并清零）。 */
	private static final Map<String, AtomicInteger> MITE_DROPPED = new ConcurrentHashMap<>();
	private static final Map<String, java.util.List<String>> MITE_FIRST_ERRORS = new ConcurrentHashMap<>();

	@Shadow
	protected abstract ResourceKey<? extends net.minecraft.core.Registry<?>> registryKey();

	@Redirect(
			method = "lambda$registerElements$2",
			at = @At(
					value = "INVOKE",
					target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"
			)
	)
	private Object mite$ignoreElementLoadErrors(Map loadingErrors, Object key, Object error) {
		// 不逐条记录解析失败：对应元素保持未注册状态，等同于被删除；只在 freeze 时汇总一行。
		if (key instanceof ResourceKey<?> rk) {
			MITE_DROPPED.computeIfAbsent(rk.registry().toString(), k -> new AtomicInteger()).incrementAndGet();
			java.util.List<String> samples = MITE_FIRST_ERRORS.computeIfAbsent(rk.registry().toString(), k -> java.util.Collections.synchronizedList(new java.util.ArrayList<>()));
			if (samples.size() < 3) {
				Throwable cause = error instanceof Throwable t ? t : null;
				StringBuilder chain = new StringBuilder();
				int depth = 0;
				while (cause != null && depth < 4) { chain.append(" <- ").append(cause); cause = cause.getCause(); depth++; }
				samples.add(rk.identifier() + " :: " + error + chain);
			}
		}

		return null;
	}

	@Inject(method = "freezeRegistry", at = @At("RETURN"))
	private void mite$logDropSummary(Map<ResourceKey<?>, Exception> loadingErrors,
			CallbackInfoReturnable<Boolean> cir) {
		AtomicInteger dropped = MITE_DROPPED.remove(this.registryKey().identifier().toString());

		java.util.List<String> samples = MITE_FIRST_ERRORS.remove(this.registryKey().identifier().toString());

		if (samples != null) {
			for (String sample : samples) {
				// O-350：逐条样本只作排障用（默认不输出）；有意丢弃由下面的汇总行报告。
				com.mite.MiteMod.LOGGER.debug("[MITE] element load error in {}: {}", this.registryKey().identifier(), sample);
			}
		}

		if (dropped != null && dropped.get() > 0) {
			com.mite.MiteMod.LOGGER.warn("[MITE] dropped {} registry elements in {} (references to removed content)",
					dropped.get(), this.registryKey().identifier());
		}
	}
}
