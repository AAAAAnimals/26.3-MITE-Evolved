package com.mite.food;

/** 由 {@code FoodDataMixin} 实现，暴露 MITE 生存数值，供命令/网络同步使用。 */
public interface MiteFoodData {
	MiteFoodStats mite$stats();
}
