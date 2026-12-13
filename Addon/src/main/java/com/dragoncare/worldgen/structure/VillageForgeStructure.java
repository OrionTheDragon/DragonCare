package com.dragoncare.worldgen.structure;

import com.dragoncare.config.AddonConfig;
import com.dragoncare.worldgen.AddonSchematics;
import com.dragoncare.worldgen.ParsedSchematic;
import com.mojang.serialization.MapCodec;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.structure.StructurePiecesCollector;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public class VillageForgeStructure extends Structure {

    public static final MapCodec<VillageForgeStructure> CODEC = createCodec(VillageForgeStructure::new);

    private static final int MIN_OFFSET = 30;
    private static final int MAX_OFFSET = 95;
    private static final int VILLAGE_MARGIN = 6;
    private static final int MAX_TERRAIN_VARIANCE = 5;
    private static final int ATTEMPTS = 24;
    private static final int REACH_CHUNKS = 7;

    private record VillageSet(StructureSet set, RandomSpreadStructurePlacement placement) {}

    private static volatile Registry<StructureSet> cachedRegistry;
    private static volatile List<VillageSet> cachedSets = List.of();

    public VillageForgeStructure(Config config) {
        super(config);
    }

    @Override
    protected Optional<StructurePosition> getStructurePosition(Context ctx) {
        if (AddonConfig.DISABLE_ALL_STRUCTURES.get() || AddonConfig.DISABLE_VILLAGE_FORGE.get()) return Optional.empty();
        ChunkPos chunk = ctx.chunkPos();
        for (VillageSet villageSet : villageSets(ctx.dynamicRegistryManager())) {
            RandomSpreadStructurePlacement placement = villageSet.placement();
            ChunkPos start = placement.getStartChunk(ctx.seed(), chunk.x, chunk.z);
            if (start.x != chunk.x || start.z != chunk.z) continue;
            if (!placement.applyFrequencyReduction(chunk.x, chunk.z, ctx.seed())) continue;
            BlockBox village = villageBounds(ctx, villageSet.set());
            if (village == null) continue;
            return placeNear(ctx, village);
        }
        return Optional.empty();
    }

    private static List<VillageSet> villageSets(DynamicRegistryManager registries) {
        Registry<StructureSet> registry = registries.get(RegistryKeys.STRUCTURE_SET);
        if (registry == cachedRegistry) return cachedSets;
        List<VillageSet> found = new ArrayList<>();
        for (StructureSet set : registry) {
            if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) continue;
            boolean hasVillage = false;
            for (StructureSet.WeightedEntry entry : set.structures()) {
                if (entry.structure().isIn(StructureTags.VILLAGE)) {
                    hasVillage = true;
                    break;
                }
            }
            if (hasVillage) found.add(new VillageSet(set, spread));
        }
        cachedSets = List.copyOf(found);
        cachedRegistry = registry;
        return cachedSets;
    }

    private static BlockBox villageBounds(Context ctx, StructureSet set) {
        List<StructureSet.WeightedEntry> entries = new ArrayList<>(set.structures());
        if (entries.size() == 1) return boundsOf(ctx, entries.get(0));

        ChunkRandom picker = new ChunkRandom(new CheckedRandom(0L));
        picker.setCarverSeed(ctx.seed(), ctx.chunkPos().x, ctx.chunkPos().z);
        int total = 0;
        for (StructureSet.WeightedEntry entry : entries) total += entry.weight();
        while (!entries.isEmpty()) {
            int roll = picker.nextInt(total);
            int index = 0;
            for (StructureSet.WeightedEntry entry : entries) {
                roll -= entry.weight();
                if (roll < 0) break;
                index++;
            }
            StructureSet.WeightedEntry chosen = entries.get(index);
            BlockBox bounds = boundsOf(ctx, chosen);
            if (bounds != null) {
                return chosen.structure().isIn(StructureTags.VILLAGE) ? bounds : null;
            }
            entries.remove(index);
            total -= chosen.weight();
        }
        return null;
    }

    private static BlockBox boundsOf(Context ctx, StructureSet.WeightedEntry entry) {
        Structure structure = entry.structure().value();
        Context villageCtx = new Context(ctx.dynamicRegistryManager(), ctx.chunkGenerator(), ctx.biomeSource(),
                ctx.noiseConfig(), ctx.structureTemplateManager(), ctx.seed(), ctx.chunkPos(), ctx.world(),
                structure.getValidBiomes()::contains);
        Optional<StructurePosition> position = structure.getValidStructurePosition(villageCtx);
        if (position.isEmpty()) return null;
        StructurePiecesCollector pieces = position.get().generate();
        return pieces.isEmpty() ? null : pieces.getBoundingBox();
    }

    private Optional<StructurePosition> placeNear(Context ctx, BlockBox village) {
        ChunkRandom random = ctx.random();
        if (!SiteSampler.passesMultiplier(random, AddonConfig.VILLAGE_FORGE_SPAWN_MULTIPLIER.get())) return Optional.empty();

        AddonSchematics.ensureLoaded();
        Random rng = new Random(random.nextLong());
        String file = AddonSchematics.rollForgeName(rng);
        ParsedSchematic schem = file == null ? null : AddonSchematics.getSchematic(file);
        if (schem == null) return Optional.empty();

        BlockRotation rotation = BlockRotation.random(random);
        int w = schem.rotatedWidth(rotation);
        int l = schem.rotatedLength(rotation);
        int cx = (village.getMinX() + village.getMaxX()) / 2;
        int cz = (village.getMinZ() + village.getMaxZ()) / 2;
        ChunkPos chunk = ctx.chunkPos();
        int reachMinX = (chunk.x - REACH_CHUNKS) << 4;
        int reachMaxX = ((chunk.x + REACH_CHUNKS) << 4) + 15;
        int reachMinZ = (chunk.z - REACH_CHUNKS) << 4;
        int reachMaxZ = ((chunk.z + REACH_CHUNKS) << 4) + 15;

        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            int dist = MIN_OFFSET + rng.nextInt(MAX_OFFSET - MIN_OFFSET + 1);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int maxX = x + w - 1;
            int maxZ = z + l - 1;

            if (maxX >= village.getMinX() - VILLAGE_MARGIN && x <= village.getMaxX() + VILLAGE_MARGIN
                    && maxZ >= village.getMinZ() - VILLAGE_MARGIN && z <= village.getMaxZ() + VILLAGE_MARGIN) {
                continue;
            }
            if (x < reachMinX || maxX > reachMaxX || z < reachMinZ || maxZ > reachMaxZ) continue;

            SiteSampler.Site site = SiteSampler.sample(ctx, x, z, w, l, 3, 3);
            if (site == null || site.variance() > MAX_TERRAIN_VARIANCE) continue;
            int ground = site.ground();
            if (!SiteSampler.fitsHeight(ctx, ground, schem.height)) continue;

            BlockPos origin = new BlockPos(x, ground, z);
            long seed = rng.nextLong();
            return Optional.of(new StructurePosition(new BlockPos(x + w / 2, ground, z + l / 2),
                    collector -> collector.addPiece(new SchematicPiece(file, schem, origin, rotation, seed,
                            SchematicPiece.Kind.FORGE, 0))));
        }
        return Optional.empty();
    }

    @Override
    public StructureType<?> getType() {
        return ModStructures.VILLAGE_FORGE.get();
    }
}
