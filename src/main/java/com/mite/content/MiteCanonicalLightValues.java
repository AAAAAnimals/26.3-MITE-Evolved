package com.mite.content;

import java.util.Optional;

/**
 * Canonical R196 light-array facts for the 221 registered block IDs and air.
 *
 * <p>Source: aqz:22-24,28-299,391-461,697-705,2669. The constructor's
 * k(opaque ? 255 : 0) runs before subclass and registration setters. k(0)
 * enables canHaveLightValue, k(15 or greater) disables it, and k(1..14)
 * preserves the preceding flag. Thus water, leaves, web and ice retain true
 * even though their opacity is nonzero. These are the final registered-ID
 * facts, rather than a replacement for arbitrary setter histories.
 *
 * <p>This class only looks up canonical IDs. State projection belongs to
 * MiteCanonicalLightProjection. Unregistered or unknown IDs return empty;
 * their array defaults must not be mistaken for the special air fact.
 * The source derivation is recorded in
 * reviews/offline-fix-20261026/W05/light-opacity-next-evidence.json.
 */
public final class MiteCanonicalLightValues {
	public record Facts(int opacity, boolean canHaveLightValue) { }

	private static final Facts CLEAR = new Facts(0, true);
	private static final Facts FILTER_ONE = new Facts(1, true);
	private static final Facts FILTER_THREE = new Facts(3, true);
	private static final Facts OPAQUE = new Facts(255, false);

	private MiteCanonicalLightValues() { }

	/** Returns the final registered-ID fact, including the explicit air ID 0. */
	public static Optional<Facts> lookup(int canonicalId) {
		return switch (canonicalId) {
			case 0,
					6, 10, 11, 20, 26, 27, 28, 29, 31, 32, 33, 34, 36, 37, 38, 39, 40,
					50, 51, 52, 54, 55, 59, 63, 64, 65, 66, 68, 69, 70, 71, 72, 75, 76,
					77, 78, 81, 83, 85, 90, 92, 93, 94, 96, 101, 102, 104, 105, 106,
					107, 111, 113, 115, 117, 118, 119, 120, 122, 127, 130, 131, 132,
					138, 139, 140, 141, 142, 143, 144, 145, 146, 147, 148, 149, 150,
					151, 154, 157, 171, 199, 208, 209, 210, 211, 212, 213, 214, 215,
					216, 217, 229, 230, 231, 232, 233, 234, 235, 236, 237, 238, 239,
					240, 241, 242, 243, 244, 246, 248, 249, 253, 254, 255 -> Optional.of(CLEAR);
			case 18, 30 -> Optional.of(FILTER_ONE);
			case 8, 9, 79 -> Optional.of(FILTER_THREE);
			case 1, 2, 3, 4, 5, 7, 12, 13, 14, 15, 16, 17, 19, 21, 22, 23, 24, 25,
					35, 41, 42, 43, 44, 45, 46, 47, 48, 49, 53, 56, 57, 58, 60, 61,
					62, 67, 73, 74, 80, 82, 84, 86, 87, 88, 89, 91, 95, 97, 98, 99,
					100, 103, 108, 109, 110, 112, 114, 116, 121, 123, 124, 125, 126,
					128, 129, 133, 134, 135, 136, 137, 152, 153, 155, 156, 158, 159,
					170, 172, 173, 198, 200, 201, 202, 203, 204, 205, 206, 207, 218,
					219, 220, 221, 222, 223, 224, 225, 226, 227, 228, 245, 247, 250,
					251, 252 -> Optional.of(OPAQUE);
			default -> Optional.empty();
		};
	}
}
