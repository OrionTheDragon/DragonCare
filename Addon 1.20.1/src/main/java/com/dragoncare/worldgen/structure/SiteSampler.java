package com.dragoncare.worldgen.structure;

import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.structure.Structure;

import java.util.Locale;

final class SiteSampler {

    record Site(int ground, int variance) {}

    private SiteSampler() {}

    static Site sample(Structure.Context ctx, int x0, int z0, int width, int length, int stepsX, int stepsZ) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        long sum = 0;
        int count = 0;
        for (int i = 0; i < stepsX; i++) {
            for (int j = 0; j < stepsZ; j++) {
                int x = x0 + (stepsX == 1 ? width / 2 : i * (width - 1) / (stepsX - 1));
                int z = z0 + (stepsZ == 1 ? length / 2 : j * (length - 1) / (stepsZ - 1));
                int surface = ctx.chunkGenerator().getHeight(x, z, Heightmap.Type.WORLD_SURFACE_WG, ctx.world(), ctx.noiseConfig());
                int floor = ctx.chunkGenerator().getHeight(x, z, Heightmap.Type.OCEAN_FLOOR_WG, ctx.world(), ctx.noiseConfig());
                if (surface != floor) return null;
                min = Math.min(min, surface);
                max = Math.max(max, surface);
                sum += surface;
                count++;
            }
        }
        return new Site((int) Math.round(sum / (double) count) - 1, max - min);
    }

    static String biomePath(Structure.Context ctx, int x, int y, int z) {
        RegistryEntry<Biome> biome = ctx.biomeSource().getBiome(
                BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(y), BiomeCoords.fromBlock(z),
                ctx.noiseConfig().getMultiNoiseSampler());
        return biome.getKey().map(k -> k.getValue().getPath().toLowerCase(Locale.ROOT)).orElse("");
    }

    static boolean passesMultiplier(Random random, double multiplier) {
        return multiplier >= 1.0 || random.nextDouble() < multiplier;
    }

    static boolean fitsHeight(Structure.Context ctx, int bottom, int height) {
        return bottom > ctx.world().getBottomY() && bottom + height < ctx.world().getTopY() - 5;
    }
}
