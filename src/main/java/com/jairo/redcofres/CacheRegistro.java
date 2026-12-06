package com.jairo.redcofres;

import com.jairo.redcofres.red.Resultado;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.block.BlockState;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.World;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;

/**
 * Memoria de cada PC: lo último que registró. Se guarda con el mundo,
 * así el celular puede mostrar los cofres aunque estés lejos de la base.
 */
public class CacheRegistro extends PersistentState {
    private static final Codec<Map<String, List<Resultado>>> CODEC =
            Codec.unboundedMap(Codec.STRING, Resultado.CODEC_GUARDADO.listOf());

    public static final Type<CacheRegistro> TYPE = new Type<>(CacheRegistro::new, CacheRegistro::leer, null);

    private final Map<String, List<Resultado>> datos = new HashMap<>();

    public static CacheRegistro de(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "redcofres_registro");
    }

    private static String clave(GlobalPos pc) {
        return pc.dimension().getValue() + "|" + pc.pos().asLong();
    }

    public List<Resultado> obtener(GlobalPos pc) {
        return datos.get(clave(pc));
    }

    public void guardar(GlobalPos pc, List<Resultado> lista) {
        datos.put(clave(pc), List.copyOf(lista));
        markDirty();
    }

    public void quitar(GlobalPos pc) {
        if (datos.remove(clave(pc)) != null) markDirty();
    }

    /** Vuelve a leer los PCs que están en zonas cargadas, para tener los datos frescos. */
    public void actualizarCargados(MinecraftServer server) {
        for (String clave : new ArrayList<>(datos.keySet())) {
            int sep = clave.lastIndexOf('|');
            if (sep < 0) continue;
            Identifier dim = Identifier.tryParse(clave.substring(0, sep));
            if (dim == null) continue;
            ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dim));
            if (world == null) continue;
            BlockPos pos = BlockPos.fromLong(Long.parseLong(clave.substring(sep + 1)));
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockState st = world.getBlockState(pos);
            if (st.isOf(RedCofres.PC_REGISTRO)) Escaner.actualizar(world, pos, st);
        }
    }

    /** Todo lo registrado por todos los PCs, sin contar dos veces un cofre que cubren dos PCs. */
    public List<Resultado> todosSinRepetir() {
        return sinRepetir(datos.values());
    }

    public static List<Resultado> sinRepetir(Iterable<List<Resultado>> grupos) {
        Set<String> vistos = new HashSet<>();
        List<Resultado> salida = new ArrayList<>();
        for (List<Resultado> lista : grupos) {
            for (Resultado r : lista) {
                String clave = r.dimension() + "|" + r.pos().asLong() + "|" + r.dentro() + "|"
                        + net.minecraft.registry.Registries.ITEM.getId(r.item().getItem()) + "|" + r.item().getComponentChanges().hashCode();
                if (vistos.add(clave)) salida.add(r);
            }
        }
        return salida;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        RegistryOps<NbtElement> ops = registros.getOps(NbtOps.INSTANCE);
        CODEC.encodeStart(ops, datos)
                .resultOrPartial(e -> RedCofres.LOGGER.warn("No se pudo guardar la memoria de los PCs: {}", e))
                .ifPresent(n -> nbt.put("pcs", n));
        return nbt;
    }

    private static CacheRegistro leer(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        CacheRegistro c = new CacheRegistro();
        if (nbt.contains("pcs")) {
            RegistryOps<NbtElement> ops = registros.getOps(NbtOps.INSTANCE);
            CODEC.parse(ops, nbt.get("pcs"))
                    .resultOrPartial(e -> RedCofres.LOGGER.warn("No se pudo leer la memoria de los PCs: {}", e))
                    .ifPresent(c.datos::putAll);
        }
        return c;
    }
}
