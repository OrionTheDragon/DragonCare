package com.dragoncare.worldgen.structure;

import com.dragoncare.DragonCare;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {

    public static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(RegistryKeys.STRUCTURE_TYPE, DragonCare.MOD_ID);

    public static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(RegistryKeys.STRUCTURE_PIECE, DragonCare.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<GuildStructure>> GUILD =
            TYPES.register("guild", () -> () -> GuildStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<HunterCampStructure>> HUNTER_CAMP =
            TYPES.register("hunter_camp", () -> () -> HunterCampStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<VillageForgeStructure>> VILLAGE_FORGE =
            TYPES.register("village_forge", () -> () -> VillageForgeStructure.CODEC);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SCHEMATIC_PIECE =
            PIECES.register("schematic", () -> SchematicPiece::new);

    public static final RegistryKey<Structure> GUILD_KEY = key("guild");
    public static final RegistryKey<Structure> HUNTER_CAMP_KEY = key("hunter_camp");
    public static final RegistryKey<Structure> VILLAGE_FORGE_KEY = key("village_forge");

    private ModStructures() {}

    private static RegistryKey<Structure> key(String name) {
        return RegistryKey.of(RegistryKeys.STRUCTURE, Identifier.of(DragonCare.MOD_ID, name));
    }
}
