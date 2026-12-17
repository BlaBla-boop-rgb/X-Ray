package dev.orevision;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

public class OreVisionClient implements ClientModInitializer {
	private static final int MIN_RADIUS = 4;
	private static final int MAX_RADIUS = 40;
	/** Obergrenze, damit es bei riesigen Erzadern nicht ruckelt. */
	private static final int MAX_BOXES = 4000;
	/** Alle 10 Ticks (= 0,5 s) wird die Umgebung neu durchsucht. */
	private static final int SCAN_INTERVAL = 10;

	private static boolean active = false;
	private static int radius = 24;
	private static int tickCounter = 0;

	private record Found(BlockPos pos, int color) { }

	private static volatile List<Found> found = List.of();

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> registerCommands(dispatcher));
		ClientTickEvents.END_CLIENT_TICK.register(OreVisionClient::onTick);
		LevelRenderEvents.BEFORE_GIZMOS.register(OreVisionClient::onRender);
	}

	// ---------------------------------------------------------------- Suche

	private static void onTick(Minecraft mc) {
		if (!active || mc.level == null || mc.player == null) {
			return;
		}

		if (++tickCounter < SCAN_INTERVAL) {
			return;
		}

		tickCounter = 0;
		scan(mc.level, mc.player.blockPosition());
	}

	private static void scan(ClientLevel level, BlockPos center) {
		List<Found> result = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		int minY = Math.max(level.getMinY(), center.getY() - radius);
		int maxY = Math.min(level.getMaxY(), center.getY() + radius);
		int r2 = radius * radius;

		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				int horizontal = x * x + z * z;

				if (horizontal > r2) {
					continue;
				}

				for (int y = minY; y <= maxY; y++) {
					int dy = y - center.getY();

					if (horizontal + dy * dy > r2) {
						continue;
					}

					pos.set(center.getX() + x, y, center.getZ() + z);
					BlockState state = level.getBlockState(pos);

					if (state.isAir()) {
						continue;
					}

					OreType type = OreType.match(state);

					if (type != null) {
						result.add(new Found(pos.immutable(), type.color));

						if (result.size() >= MAX_BOXES) {
							found = result;
							return;
						}
					}
				}
			}
		}

		found = result;
	}

	// ---------------------------------------------------------------- Anzeige

	private static void onRender(LevelRenderContext context) {
		if (!active) {
			return;
		}

		List<Found> list = found;

		if (list.isEmpty()) {
			return;
		}

		Vec3 cam = context.levelState().cameraRenderState.pos;
		double maxSq = (radius + 2.0) * (radius + 2.0);

		for (Found f : list) {
			BlockPos p = f.pos();
			double dx = p.getX() + 0.5 - cam.x;
			double dy = p.getY() + 0.5 - cam.y;
			double dz = p.getZ() + 0.5 - cam.z;

			if (dx * dx + dy * dy + dz * dz > maxSq) {
				continue;
			}

			// Leicht vergrößert, damit der Rahmen nicht mit dem Block flackert.
			AABB box = new AABB(p).inflate(0.002);
			// setAlwaysOnTop = durch Wände sichtbar
			Gizmos.cuboid(box, GizmoStyle.stroke(f.color(), 2.0f)).setAlwaysOnTop();
		}
	}

	// ---------------------------------------------------------------- Befehle

	private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal("ores")
				.executes(ctx -> setActive(ctx.getSource(), !active))
				.then(ClientCommands.literal("on").executes(ctx -> setActive(ctx.getSource(), true)))
				.then(ClientCommands.literal("off").executes(ctx -> setActive(ctx.getSource(), false)))
				.then(ClientCommands.literal("list").executes(ctx -> showList(ctx.getSource())))
				.then(ClientCommands.literal("radius")
						.executes(ctx -> {
							ctx.getSource().sendFeedback(prefix().append(Component.literal("Radius: " + radius + " Blöcke").withStyle(ChatFormatting.WHITE)));
							return 1;
						})
						.then(ClientCommands.argument("blocks", IntegerArgumentType.integer(MIN_RADIUS, MAX_RADIUS))
								.executes(ctx -> {
									radius = IntegerArgumentType.getInteger(ctx, "blocks");
									tickCounter = SCAN_INTERVAL; // sofort neu suchen
									ctx.getSource().sendFeedback(prefix().append(Component.literal("Radius auf " + radius + " Blöcke gesetzt.").withStyle(ChatFormatting.WHITE)));
									return 1;
								})));

		LiteralArgumentBuilder<FabricClientCommandSource> toggle = ClientCommands.literal("toggle");

		for (OreType type : OreType.values()) {
			toggle.then(ClientCommands.literal(type.id).executes(ctx -> {
				type.enabled = !type.enabled;
				tickCounter = SCAN_INTERVAL;
				ctx.getSource().sendFeedback(prefix()
						.append(Component.literal(type.displayName).withStyle(type.chatColor))
						.append(Component.literal(type.enabled ? " wird angezeigt." : " wird ausgeblendet.").withStyle(ChatFormatting.WHITE)));
				return 1;
			}));
		}

		root.then(toggle);
		dispatcher.register(root);
	}

	private static int setActive(FabricClientCommandSource source, boolean value) {
		active = value;
		tickCounter = SCAN_INTERVAL;

		if (!active) {
			found = List.of();
		}

		source.sendFeedback(prefix().append(active
				? Component.literal("AN").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
				: Component.literal("AUS").withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
				.append(Component.literal(active ? "  (Radius " + radius + ")" : "").withStyle(ChatFormatting.GRAY)));
		return 1;
	}

	private static int showList(FabricClientCommandSource source) {
		source.sendFeedback(prefix().append(Component.literal("Erze (umschalten mit /ores toggle <erz>):").withStyle(ChatFormatting.WHITE)));

		for (OreType type : OreType.values()) {
			source.sendFeedback(Component.literal(type.enabled ? "  ✔ " : "  ✘ ")
					.withStyle(type.enabled ? ChatFormatting.GREEN : ChatFormatting.RED)
					.append(Component.literal(type.displayName).withStyle(type.chatColor))
					.append(Component.literal("  (" + type.id + ")").withStyle(ChatFormatting.DARK_GRAY)));
		}

		return 1;
	}

	private static MutableComponent prefix() {
		return Component.literal("[Ore Vision] ").withStyle(ChatFormatting.DARK_AQUA);
	}
}
