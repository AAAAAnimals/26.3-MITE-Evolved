package com.mite.client;

import net.minecraft.resources.Identifier;

/**
 * R196 special splash art registry — canonical {@code EnumSpecialSplash} (verified-src/EnumSpecialSplash.java:1-40).
 *
 * <p>Each entry keeps the R196 splash text it is matched against plus the R196 geometry that blt.java draws inside the
 * rotated splash matrix:
 * <ul>
 *   <li>ronin_pawn: {@code blt.java:621-625} splash texture 28x28 at (-14,-18) + click_me 8x8 at (-1,7)</li>
 *   <li>mite_migos: {@code blt.java:626-631} splash texture 96x24 at (-48,-18) + click_me 8x8 at (-8,0)</li>
 *   <li>guten_tag: {@code blt.java:632-676} animated 7-frame 28x28 at (-10,-16) — this port draws frame 0 only
 *       (animation/gunshot/bullet-hole chain registered as a follow-up; see F1-234-report.md)</li>
 *   <li>ice_cream: {@code blt.java:617-620} item texture 20x20 at (-3,-2)</li>
 *   <li>cogmind / ludwig: {@code blt.java:677-687} click_me 8x8 at (-1,0)</li>
 *   <li>elite_dangerous: {@code blt.java:606-613} two extra yellow strings (the splash texture is null)</li>
 * </ul>
 */
public enum MiteTitleSplash {
	RONIN_PAWN("RoninPawn!", "textures/gui/title/ronin_pawn.png", "https://www.youtube.com/watch?v=UaSVsuklHjA"),
	MITE_MIGOS("MiTE 'Migos!", "textures/gui/title/mite_migos.png",
			"http://www.minecraftforum.net/forums/servers/pc-servers/survival-servers/2383945-mite-migos-fan-server-minecraft-is-too-easy"),
	GUTEN_TAG("Guten Tag!", "textures/gui/title/hans_grosse/0.png", null),
	ELITE_DANGEROUS("Elite: Dangerous!", null, null),
	ICE_CREAM("That ice cream though!", null, null),
	COGMIND("Also try Cogmind!", null, "http://www.gridsagegames.com/cogmind/"),
	LUDWIG("Ludwig DeLarge!", null, "http://imgur.com/a/YAzpR");

	/** R196 {@code blt.java:41} {@code getAnimatedTextures(7, "textures/gui/title/hans_grosse/", false)}（7 帧 64x64）。 */
	public static final Identifier[] GUTEN_TAG_FRAMES = {
		Identifier.fromNamespaceAndPath("mite", "textures/gui/title/hans_grosse/0.png"),
		Identifier.fromNamespaceAndPath("mite", "textures/gui/title/hans_grosse/1.png"),
		Identifier.fromNamespaceAndPath("mite", "textures/gui/title/hans_grosse/2.png"),
		Identifier.fromNamespaceAndPath("mite", "textures/gui/title/hans_grosse/3.png"),
		Identifier.fromNamespaceAndPath("mite", "textures/gui/title/hans_grosse/4.png"),
		Identifier.fromNamespaceAndPath("mite", "textures/gui/title/hans_grosse/5.png"),
		Identifier.fromNamespaceAndPath("mite", "textures/gui/title/hans_grosse/6.png"),
	};

	private final String splashText;
	private final Identifier art;
	private final String url;

	MiteTitleSplash(String splashText, String artPath, String url) {
		this.splashText = splashText;
		this.art = artPath == null ? null : Identifier.fromNamespaceAndPath("mite", artPath);
		this.url = url;
	}

	public String splashText() {
		return this.splashText;
	}

	public Identifier art() {
		return this.art;
	}

	/** canonical {@code EnumSpecialSplash.getURL()/hasURL()}（URL 逐字取自 {@code EnumSpecialSplash.java:2-38}）。 */
	public String url() {
		return this.url;
	}

	/** canonical {@code blt.getModifiedSplashText()} (blt.java:492-513). */
	public String modifiedText(String raw) {
		return switch (this) {
			case RONIN_PAWN -> "Ronin        Pawn!";
			case MITE_MIGOS -> "";
			case GUTEN_TAG -> "Guten        Tag!";
			default -> raw;
		};
	}

	/** canonical {@code EnumSpecialSplash.getSpecialSplash} (EnumSpecialSplash.java:62-70): exact text match. */
	public static MiteTitleSplash byText(String text) {
		for (MiteTitleSplash value : values()) {
			if (value.splashText.equals(text)) {
				return value;
			}
		}
		return null;
	}
}
