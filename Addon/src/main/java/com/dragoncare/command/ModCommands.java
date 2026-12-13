package com.dragoncare.command;

import com.dragoncare.DragonCare;
import com.dragoncare.worldgen.structure.GuildStructure;
import com.dragoncare.worldgen.structure.ModStructures;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class ModCommands {

    private ModCommands() {}

    /* ===================== Registration ===================== */

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {

        // Cheat-only: requires op level 2 (standard Minecraft cheat/op permission)
        dispatcher.register(CommandManager.literal("iaf_locate")
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.literal("camp")
                        .executes(ModCommands::locateCamp))
                .then(CommandManager.literal("forge")
                        .executes(ModCommands::locateForge))
                .then(CommandManager.literal("map")
                        .executes(ModCommands::giveGuildMap))
        );

        // Cheat-only: requires op level 2 (standard Minecraft cheat/op permission)
        dispatcher.register(CommandManager.literal("iaf_spawn")
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.literal("guild")
                        .executes(ModCommands::spawnGuild))
        );
    }

    /* ===================== /iaf_spawn guild ===================== */

    private static int spawnGuild(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        BlockPos pos = BlockPos.ofFloored(source.getPosition());
        if (!GuildStructure.forceSpawn(source.getWorld(), pos)) {
            source.sendError(Text.literal("Dragon Hunter Guild schematic is not loaded.").formatted(Formatting.RED));
            return 0;
        }
        source.sendFeedback(() -> Text.literal("Forced Dragon Hunter Guild spawn at " + pos.toShortString())
                .formatted(Formatting.GREEN), true);
        return 1;
    }

    private static int giveGuildMap(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        
        // TODO: Implement map logic later. Currently disabled.
        source.sendError(Text.literal("This feature is currently disabled.").formatted(Formatting.RED));
        return 0;

        /*
        ServerWorld world = source.getWorld();
        BlockPos playerPos = BlockPos.ofFloored(source.getPosition());

        BlockPos targetPos = null;

        com.dragoncare.worldgen.DragonHunterState state = com.dragoncare.worldgen.DragonHunterState.get(world);
        BlockPos placedGuild = state.getFirstGuildPos();
        if (placedGuild != null) {
            targetPos = placedGuild;
        } else {
            // Find closest planned sunflower spiral candidate
            BlockPos spawn = world.getSpawnPos();
            double baseAngle = (world.getSeed() & 0xFFFFFL) * (2.0 * Math.PI / 0xFFFFFL);
            double goldenAngle = 2.39996322972865332D;
            int sunflowerSamples = 40;
            int sunflowerMinRadius = 600;
            int sunflowerMaxRadius = 3000;

            List<BlockPos> candidates = new ArrayList<>();
            for (int i = 0; i < sunflowerSamples; i++) {
                double angle = baseAngle + i * goldenAngle;
                double t = (i + 0.5D) / sunflowerSamples;
                double radius = sunflowerMinRadius + (sunflowerMaxRadius - sunflowerMinRadius) * Math.sqrt(t);

                int blockX = spawn.getX() + (int) Math.round(Math.cos(angle) * radius);
                int blockZ = spawn.getZ() + (int) Math.round(Math.sin(angle) * radius);
                candidates.add(new BlockPos(blockX, 0, blockZ));
            }
            if (!candidates.isEmpty()) {
                candidates.sort(Comparator.comparingDouble(c ->
                        Math.pow(c.getX() - playerPos.getX(), 2) + Math.pow(c.getZ() - playerPos.getZ(), 2)));
                targetPos = candidates.get(0);
            }
        }

        if (targetPos == null) {
            source.sendError(Text.literal("Could not find any placed guilds or planned candidates. Try spawning one first."));
            return 0;
        }

        try {
            net.minecraft.server.network.ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld overworld = world.getServer() != null ? world.getServer().getOverworld() : world;

            // Generate map of scale 3 centered on targetPos (corresponds to the loot table map)
            net.minecraft.item.ItemStack map = net.minecraft.item.FilledMapItem.createMap(overworld, targetPos.getX(), targetPos.getZ(),
                    (byte) 3, true, true);
            
            // Add Red-X decoration to map state
            net.minecraft.item.map.MapState.addDecorationsNbt(map, targetPos, "+dragoncare_guild", net.minecraft.item.map.MapDecorationTypes.RED_X);
            
            // Add localized custom name
            map.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.translatable("item.dragoncare.guild_map"));

            // Insert into inventory, drop if full
            if (!player.getInventory().insertStack(map)) {
                player.dropItem(map, false);
            }

            BlockPos finalTarget = targetPos;
            source.sendFeedback(() -> Text.literal("Gave Dragon Hunter Guild Map pointing to " + finalTarget.toShortString())
                    .formatted(Formatting.GREEN), true);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            source.sendError(Text.literal("This command must be executed by a player."));
            return 0;
        }
        */
    }

    /* ===================== /iaf_locate camp / forge ===================== */

    private static int locateCamp(CommandContext<ServerCommandSource> context) {
        return locate(context, ModStructures.HUNTER_CAMP_KEY, "Camp");
    }

    private static int locateForge(CommandContext<ServerCommandSource> context) {
        return locate(context, ModStructures.VILLAGE_FORGE_KEY, "Forge");
    }

    private static int locate(CommandContext<ServerCommandSource> context, RegistryKey<Structure> key, String label) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        BlockPos pos = BlockPos.ofFloored(source.getPosition());

        Registry<Structure> registry = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
        Optional<RegistryEntry.Reference<Structure>> entry = registry.getEntry(key);
        if (entry.isEmpty()) {
            source.sendError(Text.literal(label + " structure is not registered.").formatted(Formatting.RED));
            return 0;
        }

        source.sendFeedback(() -> Text.literal("Searching for nearest " + label.toLowerCase() + "...").formatted(Formatting.GRAY), false);

        var result = world.getChunkManager().getChunkGenerator()
                .locateStructure(world, RegistryEntryList.of(entry.get()), pos, 100, false);

        if (result != null) {
            BlockPos found = result.getFirst();
            int dist = (int) Math.sqrt(Math.pow(found.getX() - pos.getX(), 2) + Math.pow(found.getZ() - pos.getZ(), 2));
            String biome = getBiomeName(world, found.getX(), found.getZ());
            sendLocateResult(source, label, found, dist, biome, true);
            return 1;
        }

        source.sendError(Text.literal("No " + label.toLowerCase() + " found within 100 chunks.").formatted(Formatting.RED));
        return 0;
    }

    /* ===================== Helpers ===================== */

    /** Get the human-readable biome name at a position. */
    private static String getBiomeName(ServerWorld world, int x, int z) {
        int y = world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z) - 1;
        RegistryEntry<Biome> biomeEntry = world.getBiome(new BlockPos(x, y, z));
        Optional<net.minecraft.registry.RegistryKey<Biome>> keyOpt = biomeEntry.getKey();
        return keyOpt.map(k -> k.getValue().getPath()).orElse("unknown");
    }

    /** Send a locate result with distance, biome info, and clickable teleport. */
    private static void sendLocateResult(ServerCommandSource source, String type,
                                          BlockPos pos, int dist, String biome, boolean validBiome) {
        String coords = String.format("[%d, ~, %d]", pos.getX(), pos.getZ());

        MutableText msg = Text.literal("").append(
                Text.literal("● " + type).formatted(Formatting.GREEN, Formatting.BOLD)
        ).append(
                Text.literal(" at ").formatted(Formatting.GRAY)
        ).append(
                Text.literal(coords)
                        .formatted(Formatting.AQUA, Formatting.UNDERLINE)
                        .styled(style -> style
                                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                                        "/tp @s " + pos.getX() + " ~ " + pos.getZ()))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                        Text.literal("Click to teleport"))))
        ).append(
                Text.literal(" (~" + dist + " blocks)").formatted(Formatting.GRAY)
        ).append(
                Text.literal(" [" + biome + "]").formatted(validBiome ? Formatting.DARK_GREEN : Formatting.RED)
        );

        source.sendFeedback(() -> msg, false);
    }
}
