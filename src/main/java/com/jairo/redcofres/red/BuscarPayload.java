package com.jairo.redcofres.red;

import com.jairo.redcofres.RedCofres;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Cliente → servidor: "dame lo que hay en los cofres de mis PCs". */
public record BuscarPayload() implements CustomPayload {
    public static final BuscarPayload INSTANCE = new BuscarPayload();
    public static final Id<BuscarPayload> ID = new Id<>(RedCofres.id("buscar"));
    public static final PacketCodec<RegistryByteBuf, BuscarPayload> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
