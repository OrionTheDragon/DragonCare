package com.dragoncare.worldgen.structure;

import com.dragoncare.config.AddonConfig;
import com.dragoncare.worldgen.AddonSchematics;
import com.dragoncare.worldgen.ParsedSchematic;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Optional;

public class GuildStructure extends Structure {

    public static final MapCodec<GuildStructure> CODEC = createCodec(GuildStructure::new);

    private static final int MAX_TERRAIN_VARIANCE = 6;
    private static final int ATTEMPTS = 8;
    private static final int JITTER = 48;
    private static final int GROUND_LAYER = 2;

    public GuildStructure(Config config) {
        super(config);
    }

    @Override
    protected Optional<StructurePosition> getStructurePosition(Context ctx) {
        if (AddonConfig.DISABLE_ALL_STRUCTURES.get() || AddonConfig.DISABLE_GUILD.get()) return Optional.empty();
        ChunkRandom random = ctx.random();
        if (!SiteSampler.passesMultiplier(random, AddonConfig.GUILD_SPAWN_MULTIPLIER.get())) return Optional.empty();

        AddonSchematics.ensureLoaded();
        ParsedSchematic schem = AddonSchematics.getSchematic(AddonSchematics.GUILD_FILE);
        if (schem == null) return Optional.empty();

        BlockRotation rotation = BlockRotation.random(random);
        int w = schem.rotatedWidth(rotation);
        int l = schem.rotatedLength(rotation);
        ChunkPos chunk = ctx.chunkPos();

        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            int x = chunk.getStartX() + 8 - w / 2;
            int z = chunk.getStartZ() + 8 - l / 2;
            if (attempt > 0) {
                x += random.nextInt(JITTER * 2 + 1) - JITTER;
                z += random.nextInt(JITTER * 2 + 1) - JITTER;
            }
            SiteSampler.Site site = SiteSampler.sample(ctx, x, z, w, l, 4, 4);
            if (site == null || site.variance() > MAX_TERRAIN_VARIANCE) continue;
            int ground = site.ground();
            if (!SiteSampler.fitsHeight(ctx, ground - GROUND_LAYER, schem.height + 5)) continue;
            String biome = SiteSampler.biomePath(ctx, x + w / 2, ground, z + l / 2);
            if (biome.contains("ocean") || biome.contains("river") || biome.contains("beach")) continue;

            BlockPos origin = new BlockPos(x, ground - GROUND_LAYER, z);
            long seed = random.nextLong();
            return Optional.of(new StructurePosition(new BlockPos(x + w / 2, ground, z + l / 2),
                    collector -> collector.addPiece(new SchematicPiece(AddonSchematics.GUILD_FILE, schem, origin,
                            rotation, seed, SchematicPiece.Kind.GUILD, GROUND_LAYER))));
        }
        return Optional.empty();
    }

    public static boolean forceSpawn(ServerWorld world, BlockPos pos) {
        AddonSchematics.ensureLoaded();
        ParsedSchematic schem = AddonSchematics.getSchematic(AddonSchematics.GUILD_FILE);
        if (schem == null) return false;
        BlockPos origin = pos.down(GROUND_LAYER + 1);
        SchematicPiece piece = new SchematicPiece(AddonSchematics.GUILD_FILE, schem, origin, BlockRotation.NONE,
                world.getRandom().nextLong(), SchematicPiece.Kind.GUILD, GROUND_LAYER);
        BlockBox box = piece.getBoundingBox();
        for (int chunkX = box.getMinX() >> 4; chunkX <= box.getMaxX() >> 4; chunkX++) {
            for (int chunkZ = box.getMinZ() >> 4; chunkZ <= box.getMaxZ() >> 4; chunkZ++) {
                ChunkPos chunk = new ChunkPos(chunkX, chunkZ);
                world.getChunk(chunkX, chunkZ);
                BlockBox chunkBox = new BlockBox(chunk.getStartX(), world.getBottomY(), chunk.getStartZ(),
                        chunk.getEndX(), world.getTopY() - 1, chunk.getEndZ());
                piece.generate(world, world.getStructureAccessor(), world.getChunkManager().getChunkGenerator(),
                        world.getRandom(), chunkBox, chunk, origin);
            }
        }
        return true;
    }

    @Override
    public StructureType<?> getType() {
        return ModStructures.GUILD.get();
    }
}
