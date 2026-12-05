package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * S1-066 主线01：**世界级持久签名集**（canonical {@code world.x} 的 {@code hasSignatureBeenAdded/addSignature}，
 * 依据 {@code WorldInfoShared:224-229/329-336/357-370}）。
 *
 * <p>所有者：生成期由 {@code WorldGenLevel.getLevel().getServer().overworld()} 的 storage `computeIfAbsent` 取得保存级共享实例。
 *
 * <p><b>保存协议（Astra r24/r25，修正最新-encode 误判）</b>：storage 保存顺序为 `encode → setDirty(false)`。
 * 关键：{@code encodedVersion} **只**由**实际 storage 的 encode**（{@link com.mite.mixin.SavedDataStorageSignatureMixin}
 * 钩住 {@code SavedDataStorage.encodeUnchecked}）记录，**不**由任意普通 CODEC encode 记录（避免“普通 encode 覆盖 token → ack 误清 dirty”）。
 * `add` 期间版本变化时 ack（{@code setDirty(false)}）被忽略，保持 dirty → 下次保存落盘。
 * 同一 lock 也用于 {@code added/add}、纯 codec 快照、{@code isDirty} 读取；**whole-chest 操作**经 {@link #lock()} 外层串行化。
 *
 * <p>**注意（canonical）**：{@code mk:82-89} 签名分支不 break/不清空已加入项；保留四次重试，不做绝对去重。
 */
public final class MiteSignatureData extends SavedData implements MiteUnderworldLoot.SignatureState {
	/** 纯快照（不记录 token）；token 由 storage encode 钩子记录。 */
	public static final Codec<MiteSignatureData> CODEC = Codec.INT.listOf().xmap(
			list -> new MiteSignatureData(new HashSet<>(list)),
			MiteSignatureData::snapshot);

	public static final SavedDataType<MiteSignatureData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "signatures"),
			MiteSignatureData::new,
			CODEC,
			DataFixTypes.LEVEL);

	private final Object lock = new Object();
	private final Set<Integer> added;
	private long version;
	private long encodedVersion = -1; // -1：尚未经 storage 编码
	private volatile boolean dirty;

	public MiteSignatureData() {
		this.added = new HashSet<>();
	}

	private MiteSignatureData(Set<Integer> added) {
		this.added = added;
	}

	/** whole-chest 操作串行化用的监视器（不跨磁盘 IO、不等待主线程）。 */
	public Object lock() {
		return this.lock;
	}

	@Override
	public boolean added(int signature) {
		synchronized (this.lock) {
			return this.added.contains(signature);
		}
	}

	@Override
	public void add(int signature) {
		synchronized (this.lock) {
			if (this.added.add(signature)) {
				this.version++;
				this.dirty = true;
			}
		}
	}

	/** 实际 storage 的编码：记录本实例被持久化到的版本（由 storage encode 钩子调用）。 */
	public void onStorageEncode() {
		synchronized (this.lock) {
			this.encodedVersion = this.version;
		}
	}

	/** 纯 codec 保存方向（不记录 token）。 */
	private List<Integer> snapshot() {
		synchronized (this.lock) {
			ArrayList<Integer> sorted = new ArrayList<>(this.added);
			sorted.sort(Integer::compareTo);
			return sorted;
		}
	}

	/** 保存确认：仅在**实际 storage encode 记录的版本等于当前版本**时清除 dirty。 */
	@Override
	public void setDirty(boolean dirty) {
		synchronized (this.lock) {
			if (!dirty) {
				if (this.encodedVersion != this.version) {
					return; // encode 与 ack 之间发生变更（或未经 storage 编码）→ 保持 dirty
				}
				this.dirty = false;
				return;
			}
			this.dirty = true;
		}
	}

	@Override
	public boolean isDirty() {
		return this.dirty;
	}
}
