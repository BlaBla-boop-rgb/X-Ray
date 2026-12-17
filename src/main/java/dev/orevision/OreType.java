package dev.orevision;

import java.util.function.Predicate;

import net.minecraft.ChatFormatting;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Alle Erzarten, die die Mod kennt – mit Farbe (ARGB) und Standard-Einstellung. */
public enum OreType {
	DIAMOND("diamond", "Diamant", 0xFF3FE8E8, ChatFormatting.AQUA, true, s -> s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DEEPSLATE_DIAMOND_ORE)),
	EMERALD("emerald", "Smaragd", 0xFF2EE05A, ChatFormatting.GREEN, true, s -> s.is(Blocks.EMERALD_ORE) || s.is(Blocks.DEEPSLATE_EMERALD_ORE)),
	ANCIENT_DEBRIS("debris", "Antiker Schutt", 0xFF8B4A2B, ChatFormatting.DARK_RED, true, s -> s.is(Blocks.ANCIENT_DEBRIS)),
	GOLD("gold", "Gold", 0xFFFFD21F, ChatFormatting.GOLD, true, s -> s.is(BlockTags.GOLD_ORES)),
	IRON("iron", "Eisen", 0xFFE0B48F, ChatFormatting.WHITE, true, s -> s.is(BlockTags.IRON_ORES)),
	REDSTONE("redstone", "Redstone", 0xFFFF2A2A, ChatFormatting.RED, true, s -> s.is(Blocks.REDSTONE_ORE) || s.is(Blocks.DEEPSLATE_REDSTONE_ORE)),
	LAPIS("lapis", "Lapis", 0xFF2A55FF, ChatFormatting.BLUE, true, s -> s.is(Blocks.LAPIS_ORE) || s.is(Blocks.DEEPSLATE_LAPIS_ORE)),
	COPPER("copper", "Kupfer", 0xFFE0773A, ChatFormatting.GOLD, false, s -> s.is(BlockTags.COPPER_ORES)),
	COAL("coal", "Kohle", 0xFF3A3A3A, ChatFormatting.DARK_GRAY, false, s -> s.is(Blocks.COAL_ORE) || s.is(Blocks.DEEPSLATE_COAL_ORE)),
	QUARTZ("quartz", "Netherquarz", 0xFFF2EEE6, ChatFormatting.WHITE, false, s -> s.is(Blocks.NETHER_QUARTZ_ORE));

	public final String id;
	public final String displayName;
	public final int color;
	public final ChatFormatting chatColor;
	public boolean enabled;
	private final Predicate<BlockState> matcher;

	OreType(String id, String displayName, int color, ChatFormatting chatColor, boolean enabledByDefault, Predicate<BlockState> matcher) {
		this.id = id;
		this.displayName = displayName;
		this.color = color;
		this.chatColor = chatColor;
		this.enabled = enabledByDefault;
		this.matcher = matcher;
	}

	/** Gibt die (eingeschaltete) Erzart für diesen Block zurück oder null. */
	public static OreType match(BlockState state) {
		for (OreType type : values()) {
			if (type.enabled && type.matcher.test(state)) {
				return type;
			}
		}
		return null;
	}
}
