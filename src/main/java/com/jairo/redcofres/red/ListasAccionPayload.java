package com.jairo.redcofres.red;

import com.jairo.redcofres.RedCofres;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Cliente → servidor: un cambio en las listas (o solo pedirlas). */
public record ListasAccionPayload(int accion, int lista, int entrada, int numero, String texto, ItemStack item)
        implements CustomPayload {
    public static final int PEDIR = 0, CREAR = 1, BORRAR_LISTA = 2, AGREGAR = 3, QUITAR = 4, CANTIDAD = 5, TACHAR = 6, FUENTE = 7;

    public static final Id<ListasAccionPayload> ID = new Id<>(RedCofres.id("listas_accion"));
    public static final PacketCodec<RegistryByteBuf, ListasAccionPayload> CODEC = PacketCodec.of(ListasAccionPayload::escribir, ListasAccionPayload::leer);

    public static ListasAccionPayload pedir() {
        return new ListasAccionPayload(PEDIR, -1, -1, 0, "", ItemStack.EMPTY);
    }

    private void escribir(RegistryByteBuf buf) {
        buf.writeVarInt(accion);
        buf.writeVarInt(lista);
        buf.writeVarInt(entrada);
        buf.writeVarInt(numero);
        buf.writeString(texto, 64);
        ItemStack.OPTIONAL_PACKET_CODEC.encode(buf, item);
    }

    private static ListasAccionPayload leer(RegistryByteBuf buf) {
        return new ListasAccionPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readString(64), ItemStack.OPTIONAL_PACKET_CODEC.decode(buf));
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
