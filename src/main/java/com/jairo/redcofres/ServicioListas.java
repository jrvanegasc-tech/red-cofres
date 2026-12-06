package com.jairo.redcofres;

import com.jairo.redcofres.red.ListasAccionPayload;
import com.jairo.redcofres.red.ListasPayload;
import com.jairo.redcofres.red.Resultado;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lógica de las listas en el servidor. */
public final class ServicioListas {
    private ServicioListas() {}

    public static void manejar(ServerPlayerEntity jugador, ListasAccionPayload a) {
        MinecraftServer server = jugador.getServer();
        if (server == null) return;
        ListasGuardadas g = ListasGuardadas.de(server);
        boolean cambio = aplicar(g, a);
        if (cambio) g.markDirty();
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(jugador, construir(jugador));
    }

    private static boolean aplicar(ListasGuardadas g, ListasAccionPayload a) {
        List<ListasGuardadas.Lista> listas = g.listas;
        ListasGuardadas.Lista lista = (a.lista() >= 0 && a.lista() < listas.size()) ? listas.get(a.lista()) : null;
        ListasGuardadas.Entrada entrada = (lista != null && a.entrada() >= 0 && a.entrada() < lista.entradas.size())
                ? lista.entradas.get(a.entrada()) : null;
        switch (a.accion()) {
            case ListasAccionPayload.CREAR -> {
                String nombre = a.texto().trim();
                if (nombre.isEmpty() || listas.size() >= ListasGuardadas.MAX_LISTAS) return false;
                listas.add(new ListasGuardadas.Lista(nombre.length() > 32 ? nombre.substring(0, 32) : nombre, List.of(), ListasGuardadas.FUENTE_TODO));
                return true;
            }
            case ListasAccionPayload.BORRAR_LISTA -> {
                if (lista == null) return false;
                listas.remove(lista);
                return true;
            }
            case ListasAccionPayload.AGREGAR -> {
                if (lista == null || a.item().isEmpty()) return false;
                int n = Math.max(1, Math.min(ListasGuardadas.MAX_CANTIDAD, a.numero()));
                for (ListasGuardadas.Entrada e : lista.entradas) {
                    if (e.item.isOf(a.item().getItem())) { // ya estaba: se suma
                        e.cantidad = Math.min(ListasGuardadas.MAX_CANTIDAD, e.cantidad + n);
                        return true;
                    }
                }
                if (lista.entradas.size() >= ListasGuardadas.MAX_ENTRADAS) return false;
                lista.entradas.add(new ListasGuardadas.Entrada(a.item(), n, false));
                return true;
            }
            case ListasAccionPayload.QUITAR -> {
                if (entrada == null) return false;
                lista.entradas.remove(entrada);
                return true;
            }
            case ListasAccionPayload.CANTIDAD -> {
                if (entrada == null) return false;
                entrada.cantidad = Math.max(1, Math.min(ListasGuardadas.MAX_CANTIDAD, a.numero()));
                return true;
            }
            case ListasAccionPayload.TACHAR -> {
                if (entrada == null) return false;
                entrada.manual = !entrada.manual;
                return true;
            }
            case ListasAccionPayload.FUENTE -> {
                if (lista == null || a.numero() < 0 || a.numero() > 2) return false;
                lista.fuente = a.numero();
                return true;
            }
            default -> {
                return false; // PEDIR
            }
        }
    }

    /** Arma la vista de las listas con lo que el jugador tiene (cofres de los PCs + inventario). */
    public static ListasPayload construir(ServerPlayerEntity jugador) {
        MinecraftServer server = jugador.getServer();
        Map<Item, Integer> enCofres = contarCofres(jugador);
        Map<Item, Integer> encima = contarInventario(jugador);
        List<ListasPayload.ListaVista> vistas = new ArrayList<>();
        for (ListasGuardadas.Lista l : ListasGuardadas.de(server).listas) {
            List<ListasPayload.EntradaVista> entradas = new ArrayList<>();
            for (ListasGuardadas.Entrada e : l.entradas) {
                Item it = e.item.getItem();
                int tengo = switch (l.fuente) {
                    case ListasGuardadas.FUENTE_INVENTARIO -> encima.getOrDefault(it, 0);
                    case ListasGuardadas.FUENTE_COFRES -> enCofres.getOrDefault(it, 0);
                    default -> encima.getOrDefault(it, 0) + enCofres.getOrDefault(it, 0);
                };
                entradas.add(new ListasPayload.EntradaVista(e.item, e.cantidad, tengo, e.manual));
            }
            vistas.add(new ListasPayload.ListaVista(l.nombre, entradas, l.fuente));
        }
        return new ListasPayload(vistas);
    }

    private static Map<Item, Integer> contarCofres(ServerPlayerEntity jugador) {
        Map<Item, Integer> mapa = new HashMap<>();
        CacheRegistro cache = CacheRegistro.de(jugador.getServer());
        cache.actualizarCargados(jugador.getServer());
        for (Resultado r : cache.todosSinRepetir()) {
            mapa.merge(r.item().getItem(), r.cantidad(), Integer::sum);
        }
        return mapa;
    }

    private static Map<Item, Integer> contarInventario(ServerPlayerEntity jugador) {
        Map<Item, Integer> mapa = new HashMap<>();
        for (int i = 0; i < jugador.getInventory().size(); i++) {
            sumar(mapa, jugador.getInventory().getStack(i));
        }
        return mapa;
    }

    private static void sumar(Map<Item, Integer> mapa, ItemStack s) {
        if (s.isEmpty()) return;
        mapa.merge(s.getItem(), s.getCount(), Integer::sum);
        ContainerComponent shulker = s.get(DataComponentTypes.CONTAINER);
        if (shulker != null) for (ItemStack d : shulker.iterateNonEmpty()) mapa.merge(d.getItem(), d.getCount(), Integer::sum);
        BundleContentsComponent bolsa = s.get(DataComponentTypes.BUNDLE_CONTENTS);
        if (bolsa != null) for (ItemStack d : bolsa.iterate()) if (!d.isEmpty()) mapa.merge(d.getItem(), d.getCount(), Integer::sum);
    }
}
