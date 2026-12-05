package com.mite.content;

import java.util.function.BooleanSupplier;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** uf:119-144 diagnostic calls and atv:156-176 first-error state. */
public final class MiteSkillDiagnostics {
	private static BooleanSupplier clientSkillsEnabled = () -> false;
	private static String errorMessage;

	private MiteSkillDiagnostics() {
	}

	public static void setClientSkillsEnabledSupplier(BooleanSupplier supplier) {
		clientSkillsEnabled = java.util.Objects.requireNonNull(supplier);
	}

	/** The warning never changes the skill-bit result returned by the caller. */
	public static void checkEnabled(Level level, String method) {
		boolean enabled = level instanceof ServerLevel server
				? MiteSkillSettings.of(server).skillsEnabled() : clientSkillsEnabled.getAsBoolean();
		if (!enabled) {
			setErrorMessage(method + ": skills aren't enabled");
			new Exception().printStackTrace();
		}
	}

	public static void setErrorMessage(String text) {
		setErrorMessage(text, true);
	}

	public static void setErrorMessage(String text, boolean echoToErr) {
		if (echoToErr && (errorMessage == null || !errorMessage.equals(text))) {
			System.err.println(text);
		}
		if (errorMessage == null) {
			errorMessage = text.replaceAll("\n", "");
		}
	}

	public static String getErrorMessage() {
		return errorMessage;
	}

	public static void clearErrorMessage() {
		errorMessage = null;
	}
}
