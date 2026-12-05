package com.mite.content;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.storage.SavedDataStorage;

import com.mojang.datafixers.DataFixer;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * S1-066 世界版本保存的**绑定句柄**（消除任意 storage/path 配对漏洞）。
 *
 * <p>句柄由**同一个可信目录**拥有 storage：生产入口 {@link #bind(SavedDataStorage)} 从真实 overworld storage
 * （经最小 accessor 取其 {@code dataFolder}）绑定，**不新建第二个 storage 竞争同目录**；测试入口 {@link #openOwned} 单目录自建。
 * 初始化要求文件**确实不存在**（{@code Files.notExists}），否则（存在/未知）拒写。
 */
public final class MiteReleaseStore implements AutoCloseable {
	private final SavedDataStorage storage;
	private final Path dataDir;
	private boolean closed;

	private MiteReleaseStore(SavedDataStorage storage, Path dataDir) {
		this.storage = storage;
		this.dataDir = dataDir;
	}

	private void ensureOpen() {
		if (this.closed) {
			throw new IllegalStateException("MiteReleaseStore: store is closed");
		}
	}

	/** 绑定真实 storage 与其真实目录（同一所有者；不新建 storage）。 */
	public static MiteReleaseStore bind(SavedDataStorage storage) {
		Path dir = ((com.mite.mixin.SavedDataStorageAccessor) storage).mite$getDataFolder();
		return new MiteReleaseStore(storage, dir);
	}

	/** 测试/隔离：单目录自建 storage（句柄唯一所有者）。 */
	public static MiteReleaseStore openOwned(Path dataDir, DataFixer fixer, HolderLookup.Provider registries) {
		return new MiteReleaseStore(new SavedDataStorage(dataDir, fixer, registries), dataDir);
	}

	public Path dataDir() {
		return this.dataDir;
	}

	/** 只读：缺记录/损坏/坏来源返回 null（不得当新建覆盖）。 */
	public MiteReleaseData read() {
		ensureOpen();
		return this.storage.get(MiteReleaseData.TYPE);
	}

	/**
	 * 幂等初始化/迁移：已有**有效**值 → 原样返回（保留、**不新增 dirty、不写**）；已有文件而 get==null（损坏/坏来源）
	 * 或文件存在性未知 → 拒写抛异常；文件确实不存在 → 写入候选。
	 */
	public MiteReleaseData initialize(MiteReleaseData candidate) {
		ensureOpen();
		if (candidate == null || !candidate.isKnown()) {
			throw new IllegalArgumentException("MiteReleaseStore: refuse to write null/unknown candidate");
		}
		MiteReleaseData existing = this.storage.get(MiteReleaseData.TYPE);
		if (existing != null && existing.isKnown()) {
			return existing; // 幂等：保留原值，不新增 dirty
		}
		if (!Files.notExists(MiteReleaseData.storageFile(this.dataDir))) {
			throw new IllegalStateException("MiteReleaseStore: storage file exists or existence unknown; refuse overwrite");
		}
		this.storage.set(MiteReleaseData.TYPE, candidate);
		candidate.setDirty();
		return candidate;
	}

	public void save() {
		ensureOpen();
		this.storage.saveAndJoin();
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			this.storage.close();
		}
	}
}
