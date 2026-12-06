package com.jairo.redcofres.red;

import com.jairo.redcofres.RedCofres;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

import java.util.ArrayList;
import java.util.List;

/** Servidor → cliente: todas las listas con cuánto tienes de cada material. */
public record ListasPayload(List<ListaVista> listas) implements CustomPayload {
    public static final Id<ListasPayload> ID = new Id<>(RedCofres.id("listas"));
    public static final PacketCodec<RegistryByteBuf, ListasPayload> CODEC = PacketCodec.of(ListasPayload::escribir, ListasPayload::leer);

    public record EntradaVista(ItemStack item, int cantidad, int tengo, boolean manual) {
        public boolean completa() {
            return manual || tengo >= cantidad;
        }
    }

    public record ListaVista(String nombre, List<EntradaVista> entradas, int fuente) {
        public int completas() {
            int n = 0;
            for (EntradaVista e : entradas) if (e.completa()) n++;
            return n;
        }
    }

    private void escribir(RegistryByteBuf buf) {
        buf.writeVarInt(listas.size());
        for (ListaVista l : listas) {
            buf.writeString(l.nombre());
            buf.writeVarInt(l.fuente());
            buf.writeVarInt(l.entradas().size());
            for (EntradaVista e : l.entradas()) {
                ItemStack.PACKET_CODEC.encode(buf, e.item());
                buf.writeVarInt(e.cantidad());
                buf.writeVarInt(e.tengo());
                buf.writeBoolean(e.manual());
            }
        }
    }

    private static ListasPayload leer(RegistryByteBuf buf) {
        int n = buf.readVarInt();
        List<ListaVista> listas = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String nombre = buf.readString();
            int fuente = buf.readVarInt();
            int m = buf.readVarInt();
            List<EntradaVista> entradas = new ArrayList<>(m);
            for (int j = 0; j < m; j++) {
                entradas.add(new EntradaVista(ItemStack.PACKET_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
            }
            listas.add(new ListaVista(nombre, entradas, fuente));
        }
        return new ListasPayload(listas);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
