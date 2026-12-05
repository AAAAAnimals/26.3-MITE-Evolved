package com.mite.content;

import java.util.Random;

/** R196 {@code aiu} 结构材料选择器（aig/ahn 等共享）；{@code select} 后由调用方取 {@code block()}/{@code metadata()}。 */
public interface MiteStructureBlockSelector {
	/** canonical {@code aiu.a(Random,x,y,z,edge)}。 */
	void select(Random random, int x, int y, int z, boolean edge);

	/** canonical {@code aiu.a()}。 */
	int block();

	/** canonical {@code aiu.b()}。 */
	int metadata();
}
