package com.jairo.redcofres;

import com.jairo.redcofres.red.Resultado;
import com.jairo.redcofres.red.ResultadosPayload;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Nameable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/** Lee el contenido de los contenedores alrededor de cada PC (lado servidor). */
public final class Escaner {
    /** Límite de seguridad para que el paquete de red no crezca demasiado. */
    private static final int MAX_RESULTADOS = 5000;

    private Escaner() {}

    /** Respuesta para el celular de un jugador. */
    public static ResultadosPayload escanear(ServerPlayerEntity jugador) {
        List<List<Resultado>> grupos = new ArrayList<>();
        int ok = 0, guardados = 0, sinDatos = 0, perdidos = 0;

        ItemStack celular = buscarCelular(jugador);
        MinecraftServer server = jugador.getServer();
        if (server == null) {
            return new ResultadosPayload(new ArrayList<>(), 0, 0, 0, 0);
        }
        CacheRegistro cache = CacheRegistro.de(server);
        if (celular.isEmpty()) {
            // Sin celular (por ejemplo, desde la pantalla del PC): todo lo que registraron los PCs.
            List<Resultado> todo = cache.todosSinRepetir();
            if (todo.size() > MAX_RESULTADOS) todo = new ArrayList<>(todo.subList(0, MAX_RESULTADOS));
            return new ResultadosPayload(todo, 0, 0, 0, 0);
        }

        for (GlobalPos pc : celular.getOrDefault(RedCofres.PCS_VINCULADOS, List.<GlobalPos>of())) {
            ServerWorld world = server.getWorld(pc.dimension());
            if (world == null) {
                perdidos++;
                continue;
            }
            BlockPos pos = pc.pos();
            if (world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
                BlockState state = world.getBlockState(pos);
                if (!state.isOf(RedCofres.PC_REGISTRO)) {
                    cache.quitar(pc);
                    perdidos++;
                    continue;
                }
                actualizar(world, pos, state);
                PcRegistroBlock.programar(world, pos);
                ok++;
            } else {
                // El PC está lejos: usamos lo último que registró.
                if (cache.obtener(pc) == null) {
                    sinDatos++;
                    continue;
                }
                guardados++;
            }
            grupos.add(cache.obtener(pc));
        }
        List<Resultado> resultados = CacheRegistro.sinRepetir(grupos);
        if (resultados.size() > MAX_RESULTADOS) resultados = new ArrayList<>(resultados.subList(0, MAX_RESULTADOS));
        return new ResultadosPayload(resultados, ok, guardados, sinDatos, perdidos);
    }

    /** Vuelve a leer los cofres del PC y guarda el resultado en su memoria. Devuelve cuántos contenedores hay. */
    public static int actualizar(ServerWorld world, BlockPos pc, BlockState state) {
        int radio = PcRegistroBlock.radio(state);
        String dimension = world.getRegistryKey().getValue().toString();
        List<Resultado> lista = new ArrayList<>();
        int contenedores = 0;

        int minCx = (pc.getX() - radio) >> 4, maxCx = (pc.getX() + radio) >> 4;
        int minCz = (pc.getZ() - radio) >> 4, maxCz = (pc.getZ() + radio) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!world.isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk = world.getChunk(cx, cz);
                for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                    BlockPos p = be.getPos();
                    if (!dentro(p, pc, radio)) continue;
                    if (!(be instanceof Inventory inv)) continue;
                    // Cofres de estructuras que aún no generan su botín: no los tocamos.
                    if (be instanceof LootableContainerBlockEntity botin && botin.getLootTable() != null) continue;

                    // Cofre doble: se cuenta una sola vez, con el contenido de las dos mitades.
                    String nombre = nombre(be);
                    BlockState st = world.getBlockState(p);
                    if (st.getBlock() instanceof ChestBlock cofre && st.contains(ChestBlock.CHEST_TYPE)
                            && st.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
                        BlockPos otra = p.offset(ChestBlock.getFacing(st));
                        if (st.get(ChestBlock.CHEST_TYPE) == ChestType.RIGHT && dentro(otra, pc, radio)) continue;
                        Inventory doble = ChestBlock.getInventory(cofre, st, world, p, true);
                        if (doble != null) inv = doble;
                        if (nombre.isEmpty()) nombre = nombre(world.getBlockEntity(otra));
                    }
                    contenedores++;
                    if (lista.size() < MAX_RESULTADOS) leerContenedor(world, inv, p, nombre, dimension, lista);
                }
            }
        }
        CacheRegistro.de(world.getServer()).guardar(GlobalPos.create(world.getRegistryKey(), pc.toImmutable()), lista);
        return contenedores;
    }

    private static boolean dentro(BlockPos p, BlockPos pc, int radio) {
        return Math.abs(p.getX() - pc.getX()) <= radio && Math.abs(p.getZ() - pc.getZ()) <= radio;
    }

    private static String nombre(BlockEntity be) {
        return (be instanceof Nameable n && n.getCustomName() != null) ? n.getCustomName().getString() : "";
    }

    /** Agrupa por (ítem, dónde está guardado). */
    private static final class Grupo {
        final ItemStack tipo;
        final String dentro;
        int cantidad;

        Grupo(ItemStack tipo, String dentro) {
            this.tipo = tipo;
            this.dentro = dentro;
        }
    }

    private static void sumar(List<Grupo> grupos, ItemStack s, String dentro) {
        for (Grupo g : grupos) {
            if (g.dentro.equals(dentro) && ItemStack.areItemsAndComponentsEqual(g.tipo, s)) {
                g.cantidad += s.getCount();
                return;
            }
        }
        Grupo g = new Grupo(s.copyWithCount(1), dentro);
        g.cantidad = s.getCount();
        grupos.add(g);
    }

    private static void leerContenedor(ServerWorld world, Inventory inv, BlockPos pos, String nombre,
                                       String dimension, List<Resultado> salida) {
        List<Grupo> grupos = new ArrayList<>();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (s.isEmpty()) continue;
            sumar(grupos, s, "");
            // Lo que hay dentro de shulkers y bolsas
            String contenedor = s.getName().getString();
            ContainerComponent shulker = s.get(DataComponentTypes.CONTAINER);
            if (shulker != null) {
                for (ItemStack dentro : shulker.iterateNonEmpty()) sumar(grupos, dentro, contenedor);
            }
            BundleContentsComponent bolsa = s.get(DataComponentTypes.BUNDLE_CONTENTS);
            if (bolsa != null) {
                for (ItemStack dentro : bolsa.iterate()) if (!dentro.isEmpty()) sumar(grupos, dentro, contenedor);
            }
        }
        if (grupos.isEmpty()) return;

        String bloque = Registries.BLOCK.getId(world.getBlockState(pos).getBlock()).toString();
        for (Grupo g : grupos) {
            salida.add(new Resultado(g.tipo, g.cantidad, pos.toImmutable(), dimension, bloque, nombre, g.dentro));
        }
    }

    private static ItemStack buscarCelular(ServerPlayerEntity jugador) {
        if (jugador.getMainHandStack().isOf(RedCofres.CELULAR)) return jugador.getMainHandStack();
        if (jugador.getOffHandStack().isOf(RedCofres.CELULAR)) return jugador.getOffHandStack();
        for (int i = 0; i < jugador.getInventory().size(); i++) {
            ItemStack s = jugador.getInventory().getStack(i);
            if (s.isOf(RedCofres.CELULAR)) return s;
        }
        return ItemStack.EMPTY;
    }
}
