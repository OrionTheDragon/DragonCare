package com.dragoncare.worldgen.structure;

import com.dragoncare.worldgen.AddonSchematics;
import com.dragoncare.worldgen.DragonHunterMarkers;
import com.dragoncare.worldgen.DragonHunterState;
import com.dragoncare.worldgen.MarkerProcessor;
import com.dragoncare.worldgen.ParsedSchematic;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;

public class SchematicPiece extends StructurePiece {

    public enum Kind { CAMP, GUILD, FORGE }

    private final String schematic;
    private final BlockPos origin;
    private final BlockRotation rotation;
    private final long seed;
    private final Kind kind;

    public SchematicPiece(String schematic, ParsedSchematic schem, BlockPos origin, BlockRotation rotation,
                          long seed, Kind kind, int groundLayer) {
        super(ModStructures.SCHEMATIC_PIECE.get(), 0, boxFor(schem, origin, rotation, groundLayer));
        this.schematic = schematic;
        this.origin = origin;
        this.rotation = rotation;
        this.seed = seed;
        this.kind = kind;
    }

    public SchematicPiece(StructureContext context, NbtCompound nbt) {
        super(ModStructures.SCHEMATIC_PIECE.get(), nbt);
        this.schematic = nbt.getString("Schematic");
        this.origin = new BlockPos(nbt.getInt("OX"), nbt.getInt("OY"), nbt.getInt("OZ"));
        this.rotation = BlockRotation.valueOf(nbt.getString("Rot"));
        this.seed = nbt.getLong("Seed");
        this.kind = Kind.valueOf(nbt.getString("Kind"));
    }

    public static BlockBox boxFor(ParsedSchematic schem, BlockPos origin, BlockRotation rotation, int groundLayer) {
        return new BlockBox(
                origin.getX(), origin.getY() + groundLayer + 1, origin.getZ(),
                origin.getX() + schem.rotatedWidth(rotation) - 1,
                origin.getY() + schem.height - 1,
                origin.getZ() + schem.rotatedLength(rotation) - 1);
    }

    @Override
    protected void writeNbt(StructureContext context, NbtCompound nbt) {
        nbt.putString("Schematic", schematic);
        nbt.putInt("OX", origin.getX());
        nbt.putInt("OY", origin.getY());
        nbt.putInt("OZ", origin.getZ());
        nbt.putString("Rot", rotation.name());
        nbt.putLong("Seed", seed);
        nbt.putString("Kind", kind.name());
    }

    @Override
    public void generate(StructureWorldAccess world, StructureAccessor structureAccessor, ChunkGenerator chunkGenerator,
                         Random random, BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        AddonSchematics.ensureLoaded();
        ParsedSchematic schem = AddonSchematics.getSchematic(schematic);
        if (schem == null) return;
        MarkerProcessor processor = kind == Kind.FORGE ? null : new DragonHunterMarkers(kind == Kind.GUILD);
        schem.placeInChunk(world, origin, rotation, seed, processor, chunkBox);

        if (kind == Kind.GUILD && chunkBox.contains(origin)) {
            ServerWorld server = world.toServerWorld();
            int x = origin.getX(), z = origin.getZ();
            if (world == server) {
                DragonHunterState.get(server).addGuildPlacement(x, z);
            } else {
                server.getServer().execute(() -> DragonHunterState.get(server).addGuildPlacement(x, z));
            }
        }
    }
}
