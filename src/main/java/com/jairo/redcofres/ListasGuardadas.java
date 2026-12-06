package com.jairo.redcofres;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.List;

/** Listas de materiales del mundo (se guardan con la partida). */
public class ListasGuardadas extends PersistentState {
    public static final int MAX_LISTAS = 50;
    public static final int MAX_ENTRADAS = 100;
    public static final int MAX_CANTIDAD = 99999;

    public static final class Entrada {
        public final ItemStack item;
        public int cantidad;
        public boolean manual; // tachada a mano

        public Entrada(ItemStack item, int cantidad, boolean manual) {
            this.item = item.copyWithCount(1);
            this.cantidad = cantidad;
            this.manual = manual;
        }

        static final Codec<Entrada> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.CODEC.fieldOf("item").forGetter(e -> e.item),
                Codec.INT.fieldOf("cantidad").forGetter(e -> e.cantidad),
                Codec.BOOL.optionalFieldOf("manual", false).forGetter(e -> e.manual)
        ).apply(i, Entrada::new));
    }

    /** Qué cuenta como "lo tengo" en una lista. */
    public static final int FUENTE_TODO = 0, FUENTE_INVENTARIO = 1, FUENTE_COFRES = 2;

    public static final class Lista {
        public String nombre;
        public final List<Entrada> entradas;
        public int fuente;

        public Lista(String nombre, List<Entrada> entradas, int fuente) {
            this.nombre = nombre;
            this.entradas = new ArrayList<>(entradas);
            this.fuente = (fuente >= 0 && fuente <= 2) ? fuente : FUENTE_TODO;
        }

        static final Codec<Lista> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("nombre").forGetter(l -> l.nombre),
                Entrada.CODEC.listOf().fieldOf("entradas").forGetter(l -> l.entradas),
                Codec.INT.optionalFieldOf("fuente", FUENTE_TODO).forGetter(l -> l.fuente)
        ).apply(i, Lista::new));
    }

    private static final Codec<List<Lista>> CODEC = Lista.CODEC.listOf();
    public static final Type<ListasGuardadas> TYPE = new Type<>(ListasGuardadas::new, ListasGuardadas::leer, null);

    public final List<Lista> listas = new ArrayList<>();

    public static ListasGuardadas de(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "redcofres_listas");
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        RegistryOps<NbtElement> ops = registros.getOps(NbtOps.INSTANCE);
        CODEC.encodeStart(ops, listas)
                .resultOrPartial(e -> RedCofres.LOGGER.warn("No se pudieron guardar las listas: {}", e))
                .ifPresent(n -> nbt.put("listas", n));
        return nbt;
    }

    private static ListasGuardadas leer(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        ListasGuardadas g = new ListasGuardadas();
        if (nbt.contains("listas")) {
            RegistryOps<NbtElement> ops = registros.getOps(NbtOps.INSTANCE);
            CODEC.parse(ops, nbt.get("listas"))
                    .resultOrPartial(e -> RedCofres.LOGGER.warn("No se pudieron leer las listas: {}", e))
                    .ifPresent(g.listas::addAll);
        }
        return g;
    }
}
