package com.mite.content;

/** Publishes a server-thread snapshot of the overworld hour to the status handlers. */
public interface R196ServerListClock {
	String mite$serverListClockSuffix();

	/** als.getWorldTimeOfDay:72-74; abw.getAdjustedTimeOfDay:1667-1669 and getHourOfDay:2494-2496. */
	static int hourOfDay(long totalWorldTime) {
		return (int) (((totalWorldTime % 24000L + 6000L) % 24000L) / 1000L);
	}

	/** MinecraftServer.ac:1009: append the hour to the MOTD, with Chinese labels by request. */
	static String suffix(int hour) {
		String label = switch (hour) {
			case 0 -> "午夜12点";
			case 1, 2, 3, 4, 5 -> "凌晨" + hour + "点";
			case 6, 7, 8, 9, 10, 11 -> "上午" + hour + "点";
			case 12 -> "中午12点";
			case 13, 14, 15, 16, 17 -> "下午" + (hour - 12) + "点";
			default -> "晚上" + (hour - 12) + "点";
		};
		return " (" + label + ")";
	}
}
