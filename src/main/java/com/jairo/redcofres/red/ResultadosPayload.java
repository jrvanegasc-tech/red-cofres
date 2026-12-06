package com.jairo.redcofres.red;

import com.jairo.redcofres.RedCofres;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

import java.util.List;

/** Servidor → cliente: todo lo encontrado + estado de los PCs vinculados. */
public record ResultadosPayload(List<Resultado> resultados, int pcsOk, int pcsGuardados, int pcsSinDatos, int pcsPerdidos)
        implements CustomPayload {
    public static final Id<ResultadosPayload> ID = new Id<>(RedCofres.id("resultados"));
    public static final PacketCodec<RegistryByteBuf, ResultadosPayload> CODEC = PacketCodec.tuple(
            Resultado.CODEC.collect(PacketCodecs.toList()), ResultadosPayload::resultados,
            PacketCodecs.VAR_INT, ResultadosPayload::pcsOk,
            PacketCodecs.VAR_INT, ResultadosPayload::pcsGuardados,
            PacketCodecs.VAR_INT, ResultadosPayload::pcsSinDatos,
            PacketCodecs.VAR_INT, ResultadosPayload::pcsPerdidos,
            ResultadosPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
