package com.mite.content;

/**
 * R196 {@code tw:10/32/97/218/236} 的 {@code is_smart} 持久化访问口。
 *
 * <p>语义：创建时 {@code isRevenant() || nextInt(8)==0}；被玩家伤害后置 true；写/读 NBT；
 * 挖掘门 {@code tw:389-395} = {@code !is_smart && !isFrenzied ? 持械 : true}。
 * 由 {@code ZombieDigMixin} 在 {@code Zombie} 上实现，{@code R196ZombieSmartSaveMixin} 以该接口为门。
 */
public interface MiteZombieSmart {
	boolean mite$isSmart();

	void mite$setSmart(boolean value);
}
