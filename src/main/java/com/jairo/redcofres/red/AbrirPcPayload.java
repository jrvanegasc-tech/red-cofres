package com.jairo.redcofres.red;

import com.jairo.redcofres.RedCofres;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Servidor → cliente: abre la pantalla del PC (con sus datos). */
public record AbrirPcPayload(int nivel, int lado, int contenedores) implements CustomPayload {
    public static final Id<AbrirPcPayload> ID = new Id<>(RedCofres.id("abrir_pc"));
    public static final PacketCodec<RegistryByteBuf, AbrirPcPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, AbrirPcPayload::nivel,
            PacketCodecs.VAR_INT, AbrirPcPayload::lado,
            PacketCodecs.VAR_INT, AbrirPcPayload::contenedores,
            AbrirPcPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
