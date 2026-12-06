package com.jairo.redcofres;

import com.jairo.redcofres.red.BuscarPayload;
import com.jairo.redcofres.red.ResultadosPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.component.ComponentType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.GlobalPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mojang.serialization.Codec;

import java.util.List;

/** Punto de entrada del mod (lado común: cliente y servidor). */
public class RedCofres implements ModInitializer {
    public static final String MOD_ID = "redcofres";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String ruta) {
        return Identifier.of(MOD_ID, ruta);
    }

    /** Lista de PCs a los que está vinculado un celular (se guarda dentro del ítem). */
    public static final ComponentType<List<GlobalPos>> PCS_VINCULADOS = Registry.register(
            Registries.DATA_COMPONENT_TYPE, id("pcs_vinculados"),
            ComponentType.<List<GlobalPos>>builder()
                    .codec(GlobalPos.CODEC.listOf())
                    .packetCodec(GlobalPos.PACKET_CODEC.collect(PacketCodecs.toList()))
                    .build());

    /** Nivel del celular (1 a 3). */
    public static final ComponentType<Integer> NIVEL_CELULAR = Registry.register(
            Registries.DATA_COMPONENT_TYPE, id("nivel_celular"),
            ComponentType.<Integer>builder()
                    .codec(Codec.INT)
                    .packetCodec(PacketCodecs.VAR_INT)
                    .build());

    public static final Block PC_REGISTRO = Registry.register(Registries.BLOCK, id("pc_registro"),
            new PcRegistroBlock(AbstractBlock.Settings.create()
                    .mapColor(MapColor.IRON_GRAY)
                    .strength(3.0f, 6.0f)
                    .requiresTool()
                    .sounds(BlockSoundGroup.METAL)
                    .luminance(estado -> 5 + 2 * estado.get(PcRegistroBlock.NIVEL))
                    .nonOpaque()
                    .pistonBehavior(PistonBehavior.BLOCK)));

    public static final Item PC_REGISTRO_ITEM = Registry.register(Registries.ITEM, id("pc_registro"),
            new BlockItem(PC_REGISTRO, new Item.Settings()));

    public static final Item CELULAR = Registry.register(Registries.ITEM, id("celular"),
            new CelularItem(new Item.Settings().maxCount(1)));

    public static final Item CHIP_MEJORA = Registry.register(Registries.ITEM, id("chip_mejora"),
            new ChipMejoraItem(new Item.Settings().maxCount(16)));

    @Override
    public void onInitialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(e -> e.add(PC_REGISTRO_ITEM));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> {
            e.add(CELULAR);
            e.add(CHIP_MEJORA);
        });

        // Paquetes de red: el celular (cliente) pide los datos y el servidor responde.
        PayloadTypeRegistry.playC2S().register(BuscarPayload.ID, BuscarPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ResultadosPayload.ID, ResultadosPayload.CODEC);

        PayloadTypeRegistry.playC2S().register(com.jairo.redcofres.red.ListasAccionPayload.ID, com.jairo.redcofres.red.ListasAccionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.jairo.redcofres.red.ListasPayload.ID, com.jairo.redcofres.red.ListasPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.jairo.redcofres.red.AbrirPcPayload.ID, com.jairo.redcofres.red.AbrirPcPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(com.jairo.redcofres.red.ListasAccionPayload.ID, (payload, contexto) ->
                ServicioListas.manejar(contexto.player(), payload));

        ServerPlayNetworking.registerGlobalReceiver(BuscarPayload.ID, (payload, contexto) ->
                ServerPlayNetworking.send(contexto.player(), Escaner.escanear(contexto.player())));

        LOGGER.info("Red de Cofres cargado");
    }
}
