package com.mite.registry;

import net.minecraft.resources.Identifier;

/**
 * 由 {@code MappedRegistryMixin} 实现，允许在注册表冻结前**物理移除**条目
 * （不是隐藏/禁用，而是从 byId/byKey/byValue/toId 中彻底注销）。
 */
public interface MiteRegistryRemover<T> {
	/** @return 是否真的移除了（条目不存在返回 false）。 */
	boolean mite$remove(Identifier id);
}
