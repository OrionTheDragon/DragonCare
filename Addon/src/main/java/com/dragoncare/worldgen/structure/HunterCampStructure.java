package com.dragoncare.worldgen.structure;

import com.dragoncare.config.AddonConfig;
import com.dragoncare.worldgen.AddonSchematics;
import com.dragoncare.worldgen.ParsedSchematic;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Optional;

public class HunterCampStructure extends Structure {

    public static final MapCodec<HunterCampStructure> CODEC = createCodec(HunterCampStructure::new);

    private static final int MAX_TERRAIN_VARIANCE = 3;

    public HunterCampStructure(Config config) {
        super(config);
    }

    @Override
    protected Optional<StructurePosition> getStructurePosition(Context ctx) {
        if (AddonConfig.DISABLE_ALL_STRUCTURES.get() || AddonConfig.DISABLE_HUNTER_HOUSE.get()) return Optional.empty();
        ChunkRandom random = ctx.random();
        if (!SiteSampler.passesMultiplier(random, AddonConfig.HUNTER_HOUSE_SPAWN_MULTIPLIER.get())) return Optional.empty();

        ChunkPos chunk = ctx.chunkPos();
        int cx = chunk.getStartX() + 4 + random.nextInt(8);
        int cz = chunk.getStartZ() + 4 + random.nextInt(8);
        int surface = ctx.chunkGenerator().getHeight(cx, cz, Heightmap.Type.WORLD_SURFACE_WG,
                ctx.world(), ctx.noiseConfig());
        String wood = woodFor(SiteSampler.biomePath(ctx, cx, surface - 1, cz));
        if (wood == null) return Optional.empty();

        AddonSchematics.ensureLoaded();
        String file = AddonSchematics.hunterFileFor(wood);
        ParsedSchematic schem = file == null ? null : AddonSchematics.getSchematic(file);
        if (schem == null) return Optional.empty();

        BlockRotation rotation = BlockRotation.random(random);
        int w = schem.rotatedWidth(rotation);
        int l = schem.rotatedLength(rotation);
        int x = cx - w / 2;
        int z = cz - l / 2;
        SiteSampler.Site site = SiteSampler.sample(ctx, x, z, w, l, 5, 4);
        if (site == null || site.variance() > MAX_TERRAIN_VARIANCE) return Optional.empty();
        int ground = site.ground();
        if (!SiteSampler.fitsHeight(ctx, ground, schem.height)) return Optional.empty();

        BlockPos origin = new BlockPos(x, ground, z);
        long seed = random.nextLong();
        return Optional.of(new StructurePosition(new BlockPos(cx, ground, cz),
                collector -> collector.addPiece(new SchematicPiece(file, schem, origin, rotation, seed,
                        SchematicPiece.Kind.CAMP, 0))));
    }

    static String woodFor(String path) {
        if (path.contains("ocean") || path.contains("river") || path.contains("desert")
                || path.contains("badlands") || path.contains("mesa") || path.contains("end_")
                || path.contains("nether") || path.contains("the_void")
                || path.contains("beach") || (path.contains("snowy") && !path.contains("taiga"))) {
            return null;
        }
        if (path.contains("plain") || path.contains("meadow") || path.contains("flower_field")) return null;

        if (path.contains("birch") && (path.contains("forest") || path.contains("grove"))) return "birch";
        if (path.contains("dark_forest") || path.contains("dark_oak") || path.contains("roofed")) return "dark_oak";
        if ((path.contains("jungle") || path.contains("bamboo")) && !path.contains("edge")) return "jungle";
        if (path.contains("savanna") || path.contains("acacia")) return "acacia";
        if (path.contains("taiga") || path.contains("spruce") || path.contains("coniferous")) return "spruce";
        if ((path.contains("forest") || path.contains("oak")) && !path.contains("plain")) return "oak";
        return null;
    }

    @Override
    public StructureType<?> getType() {
        return ModStructures.HUNTER_CAMP.get();
    }
}
