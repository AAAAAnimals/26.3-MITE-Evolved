package com.mite.command;

import com.mite.content.MiteAiWorld;
import com.mite.content.MiteSkill;
import com.mite.content.MiteSkillSettings;
import com.mite.content.MiteStructureWorldDay;
import com.mite.content.MiteLevel;
import com.mite.content.MiteAttachments;
import com.mite.content.MiteXpSounds;
import com.mite.player.MitePlayerData;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/** R196 aa.executeCommand public skill/day/memory entries, before Brigadier parsing errors. */
public final class W01CanonicalCommands {
	private W01CanonicalCommands() { }

	public static void register(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> dispatcher) {
		for (String name : new String[] {"day", "mem", "load", "chunks", "xp", "skills", "commands", "syncpos",
				"ground", "version", "versions", "villages", "mute", "hunger"}) {
			dispatcher.register(net.minecraft.commands.Commands.literal(name).executes(context -> {
				execute(context.getSource(), name);
				return 1;
			}));
		}
		for (String name : new String[] {"skill", "learn", "abandon"}) {
			var root = net.minecraft.commands.Commands.literal(name);
			if (!name.equals("skill")) root.requires(source -> MiteSkillSettings.of(source.getLevel()).skillsEnabled());
			dispatcher.register(root.then(net.minecraft.commands.Commands.argument("skill",
					com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(context -> {
					execute(context.getSource(), name + " " + com.mojang.brigadier.arguments.StringArgumentType.getString(context, "skill"));
					return 1;
				})));
		}
	}

	private static void say(CommandSourceStack source, String text, ChatFormatting color) {
		source.sendSystemMessage(Component.literal(text).withStyle(color));
	}

	private static String localized(String key) {
		return MiteSkill.localize(key);
	}

	private static String profession(MiteSkill skill) {
		return localized(skill.unlocalizedName + ".profession");
	}

	private static MiteSkill find(String name) {
		for (MiteSkill skill : MiteSkill.values()) {
			if (localized(skill.unlocalizedName).equalsIgnoreCase(name)) return skill;
		}
		for (MiteSkill skill : MiteSkill.values()) {
			if (profession(skill).equalsIgnoreCase(name)) return skill;
		}
		return null;
	}

	private static String skills(int mask, boolean professions) {
		StringBuilder result = new StringBuilder();
		for (MiteSkill skill : MiteSkill.values()) {
			if ((mask & skill.bit) == 0) continue;
			if (!result.isEmpty()) result.append(", ");
			result.append(professions ? profession(skill) : localized(skill.unlocalizedName));
		}
		return result.toString();
	}

	private static String aOrAn(String word) {
		boolean vowel = word != null && !word.isEmpty() && "aeiou".indexOf(word.toLowerCase().charAt(0)) >= 0;
		return (vowel ? "an " : "a ") + word;
	}

	private static String currentProfession(MitePlayerData data) {
		return data.mite$getSkills() != 0 ? aOrAn(skills(data.mite$getSkills(), true))
				: localized("skill.none").toLowerCase();
	}

	/** Returns true only for canonical entries implemented here; all other commands keep their dispatcher. */
	public static boolean execute(CommandSourceStack source, String input) {
		String text = input.trim();
		if (text.startsWith("/")) text = text.substring(1);
		if (text.equalsIgnoreCase("day")) {
			int day = MiteStructureWorldDay.fromTotalWorldTime(source.getServer().overworld().getGameTime());
			say(source, "It is day " + day + " of this world", ChatFormatting.YELLOW);
			return true;
		}
		if (text.equalsIgnoreCase("mem")) {
			Runtime runtime = Runtime.getRuntime();
			say(source, "The server is using " + (runtime.totalMemory() - runtime.freeMemory()) / 1024L / 1024L
					+ "MB of memory (" + runtime.totalMemory() / 1024L / 1024L + "MB is allocated)", ChatFormatting.YELLOW);
			return true;
		}
		if (text.equalsIgnoreCase("load")) {
			// R196 aa:111-120：int load = (int)(mc_server.getLoadOnServer() * 100.0F)，< 0 时提示仍在计算。
			// getLoadOnServer 的精确递推（MinecraftServer.java:432-451）由 R196ServerLoadMixin 承载；
			// 该 mixin 待主窗注册，未注册时按 canonical 的「仍在计算」分支回落（aa:113-114）。
			int load = source.getServer() instanceof com.mite.content.W01ServerLoadView loadView
					? (int) (loadView.w01$getServerLoad() * 100.0F)
					: -1;
			if (load < 0) {
				say(source, "The load on the server is still being calculated", ChatFormatting.YELLOW);
			} else {
				say(source, "The server is at " + load + "% of its processing limit", ChatFormatting.YELLOW);
			}
			return true;
		}
		if (text.equalsIgnoreCase("chunks")) {
			say(source, "There are " + countActiveChunks(source) + " chunks loaded", ChatFormatting.YELLOW);
			return true;
		}
		if (text.equalsIgnoreCase("xp") && source.getPlayer() != null) {
			say(source, "You have " + source.getPlayer().totalExperience + " experience", ChatFormatting.YELLOW);
			return true;
		}
		if (text.equalsIgnoreCase("version")) {
			say(source, "You are playing MITE 1.6.4 R196", ChatFormatting.YELLOW);
			return true;
		}
		if (text.equalsIgnoreCase("versions")) {
			var history = com.mite.content.MiteReleaseStore.bind(source.getServer().overworld().getDataStorage()).read();
			if (history == null || !history.isKnown()) return false;
			say(source, history.versionsDescription(), ChatFormatting.YELLOW);
			return true;
		}
		if (text.equalsIgnoreCase("villages")) {
			int conditions = com.mite.content.MiteWorldInfoData.of(source.getLevel()).villageConditions();
			if (conditions < 16) {
				say(source, "Villages can generate after the following conditions are met:", ChatFormatting.YELLOW);
				if ((conditions & 16) == 0) say(source, "- Craft an iron pickaxe or war hammer (or better)", ChatFormatting.YELLOW);
			} else if (MiteStructureWorldDay.fromTotalWorldTime(source.getServer().overworld().getGameTime()) < 60) {
				say(source, "Villages can generate at day 60", ChatFormatting.YELLOW);
			} else say(source, "Villages can generate", ChatFormatting.YELLOW);
			return true;
		}
		if (source.getPlayer() != null) {
			if (text.equals("mute") || text.equalsIgnoreCase("commands")) {
				int signal = text.equals("mute") ? W01CommandSignalPayload.TOGGLE_MUTE : W01CommandSignalPayload.LIST_COMMANDS;
				ServerPlayNetworking.send(source.getPlayer(), new W01CommandSignalPayload(signal, 0, 0, 0));
				return true;
			}
			if (text.equalsIgnoreCase("syncpos")) {
				ServerPlayer current = source.getPlayer();
				ServerPlayNetworking.send(current, new W01CommandSignalPayload(W01CommandSignalPayload.SYNC_POS,
						current.getX(), current.getY(), current.getZ()));
				return true;
			}
			if (text.equalsIgnoreCase("ground")) {
				// aa:298-311: lift the feet into the block above when the cell under the feet is not air/passable.
				ServerPlayer current = source.getPlayer();
				double posY = current.getY();
				int y = (int) posY;
				if (posY - y > 0.9F) y++;
				if (!MiteAiWorld.isAirOrPassableBlock(current.level(), current.getBlockX(), y - 1,
						current.getBlockZ(), true)) {
					current.setPos(current.getX(), y, current.getZ());
				}
				return true;
			}
		}
		if (!(text.equalsIgnoreCase("skills") || text.startsWith("skill ") || text.startsWith("learn ") || text.startsWith("abandon "))) return false;
		MiteSkillSettings settings = MiteSkillSettings.of(source.getLevel());
		if (text.equalsIgnoreCase("skills")) {
			if (settings.skillsEnabled()) {
				say(source, "Available skills are: " + skills(-1, false), ChatFormatting.YELLOW);
				say(source, "Type /skill <skill> for more information", ChatFormatting.GRAY);
			} else say(source, "Skills are not enabled", ChatFormatting.RED);
			return true;
		}
		if (text.startsWith("skill ")) {
			if (!settings.skillsEnabled()) say(source, "Skills are not enabled", ChatFormatting.RED);
			else {
				String name = text.substring(6);
				MiteSkill skill = find(name);
				if (skill == null) say(source, "Invalid skill name \"" + name + "\"", ChatFormatting.RED);
				else {
					say(source, localized(skill.unlocalizedName + ".description"), ChatFormatting.YELLOW);
					if (source.getPlayer() != null) say(source, ((MitePlayerData) source.getPlayer()).mite$hasSkill(skill)
							? "Type /abandon <skill> to forget a skill" : "Type /learn <skill> to gain a skill", ChatFormatting.GRAY);
				}
			}
			return true;
		}
		ServerPlayer player = source.getPlayer();
		if (player == null || !settings.skillsEnabled()) return false;
		MitePlayerData data = (MitePlayerData) player;
		if (text.startsWith("learn ")) {
			String name = text.substring(6);
			MiteSkill skill = find(name);
			if (skill == null) { say(source, "Invalid skill name \"" + name + "\"", ChatFormatting.RED); return true; }
			if (data.mite$hasSkill(skill)) {
				say(source, "You are already " + aOrAn(profession(skill)), ChatFormatting.YELLOW);
				return true;
			}
			int count = MiteSkill.getNumSkills(data.mite$getSkills());
			int cost = MiteLevel.experienceRequired(5 * (count + 1));
			if (player.totalExperience < cost) {
				String ordinal = count == 0 ? "a" : count == 1 ? "a second" : count == 2 ? "a third"
						: count == 3 ? "a fourth" : count == 4 ? "a fifth" : "another";
				say(source, "You must reach level " + 5 * (count + 1) + " before learning " + ordinal + " profession", ChatFormatting.YELLOW);
				return true;
			}
			int day = MiteStructureWorldDay.fromTotalWorldTime(player.level().getGameTime());
			if (player.getAttachedOrElse(MiteAttachments.LAST_SKILL_LEARNED_ON_DAY, 0) >= day) {
				say(source, "You can only learn one skill per day", ChatFormatting.YELLOW);
				return true;
			}
			data.mite$addSkill(skill);
			player.giveExperiencePoints(-cost);
			say(source, "You are now " + currentProfession(data), ChatFormatting.YELLOW);
			player.setAttached(MiteAttachments.LAST_SKILL_LEARNED_ON_DAY, day);
			return true;
		}
		if (text.startsWith("abandon ")) {
			String name = text.substring(8);
			MiteSkill skill = find(name);
			if (skill == null) say(source, "Invalid skill name \"" + name + "\"", ChatFormatting.RED);
			else if (data.mite$hasSkill(skill)) {
				data.mite$setSkills(data.mite$getSkills() & ~skill.bit);
				player.level().playSound(null, player.getX(), player.getY(), player.getZ(), MiteXpSounds.LEVEL_DRAIN,
						SoundSource.PLAYERS, 1.0F, 1.0F);
				say(source, "You are now " + currentProfession(data), ChatFormatting.YELLOW);
			} else say(source, "You don't have that skill", ChatFormatting.YELLOW);
			return true;
		}
		return false;
	}

	/**
	 * R196 aa:122-133: the reported number is the size of every world's <em>active</em> chunk set
	 * ({@code abw.G}, abw:52), which abw:3414-3432 rebuilds each tick as the union of the 15x15 chunk
	 * square (radius 7) around every player of that world, summed over all world servers. It is therefore
	 * not the number of chunks held by the modern chunk cache and not the server-view distance.
	 */
	static int countActiveChunks(CommandSourceStack source) {
		int activeChunks = 0;
		for (net.minecraft.server.level.ServerLevel level : source.getServer().getAllLevels()) {
			java.util.HashSet<Long> chunks = new java.util.HashSet<>();
			for (ServerPlayer player : level.players()) {
				int chunkX = net.minecraft.util.Mth.floor(player.getX() / 16.0);
				int chunkZ = net.minecraft.util.Mth.floor(player.getZ() / 16.0);
				for (int dx = -7; dx <= 7; dx++) {
					for (int dz = -7; dz <= 7; dz++) {
						chunks.add(net.minecraft.world.level.ChunkPos.pack(dx + chunkX, dz + chunkZ));
					}
				}
			}
			activeChunks += chunks.size();
		}
		return activeChunks;
	}
}
