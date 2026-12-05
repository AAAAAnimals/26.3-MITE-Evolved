package com.mite.content;

/**
 * O-302（FS-WORLD-03）：R196 的**方块域**（block domain）边界常量。
 *
 * <pre>
 * aei:43            this.block_domain_radius = 524288 / (is_nether ? 8 : 1);
 * abw:155-160       min_chunk_xz = -radius / 16;  max_chunk_xz = radius / 16 - 1;
 * abw:6278-6280     isChunkWithinBlockDomain(x, z) = x &gt;= min &amp;&amp; x &lt;= max &amp;&amp; z &gt;= min &amp;&amp; z &lt;= max;
 * aet:276-283       if (!world.isChunkWithinBlockDomain(x, z)) { return 空白区块 + generateSkylightMap(true); }
 * </pre>
 *
 * <p>主世界半径 524288 方块 ⇒ chunk ∈ [-32768, 32767]；下界半径 65536 ⇒ chunk ∈ [-4096, 4095]。
 */
public final class MiteBlockDomain {
	/** {@code aei:43} 主世界半径。 */
	public static final int OVERWORLD_RADIUS = 524288;
	/** {@code aei:43} 下界半径（{@code 524288 / 8}）。 */
	public static final int NETHER_RADIUS = 65536;

	public static final int MIN_CHUNK = -OVERWORLD_RADIUS / 16;          // -32768
	public static final int MAX_CHUNK = OVERWORLD_RADIUS / 16 - 1;       // 32767

	private MiteBlockDomain() {
	}

	/** canonical {@code abw.isChunkWithinBlockDomain:6278-6280}。 */
	public static boolean isChunkWithinBlockDomain(int chunkX, int chunkZ) {
		return chunkX >= MIN_CHUNK && chunkX <= MAX_CHUNK && chunkZ >= MIN_CHUNK && chunkZ <= MAX_CHUNK;
	}
}
