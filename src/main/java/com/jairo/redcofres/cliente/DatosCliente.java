package com.jairo.redcofres.cliente;

import com.jairo.redcofres.red.Resultado;
import com.jairo.redcofres.red.ResultadosPayload;

import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Última respuesta del servidor, guardada en el cliente. */
public final class DatosCliente {
    public static List<Resultado> resultados = List.of();
    public static int pcsOk, pcsGuardados, pcsSinDatos, pcsPerdidos;
    public static boolean recibido = false;

    private DatosCliente() {}

    public static void reiniciar() {
        recibido = false;
    }

    public static void actualizar(ResultadosPayload p) {
        resultados = p.resultados();
        pcsOk = p.pcsOk();
        pcsGuardados = p.pcsGuardados();
        pcsSinDatos = p.pcsSinDatos();
        pcsPerdidos = p.pcsPerdidos();
        recibido = true;
    }

    /** Resultados que coinciden con la búsqueda, ordenados por nombre y distancia. */
    public static List<Resultado> filtrar(String consulta, BlockPos yo) {
        String q = consulta.trim().toLowerCase(Locale.ROOT);
        List<Resultado> salida = new ArrayList<>();
        for (Resultado r : resultados) {
            String nombre = r.item().getName().getString().toLowerCase(Locale.ROOT);
            String id = Registries.ITEM.getId(r.item().getItem()).getPath();
            if (q.isEmpty() || nombre.contains(q) || id.contains(q)) salida.add(r);
        }
        salida.sort(Comparator
                .comparing((Resultado r) -> r.item().getName().getString())
                .thenComparingDouble(r -> r.pos().getSquaredDistance(yo)));
        return salida;
    }

    /** Texto corto de dónde está: "Cofre · en Caja de shulker". */
    public static net.minecraft.text.MutableText donde(Resultado r) {
        net.minecraft.text.MutableText t = r.nombre().isEmpty()
                ? Registries.BLOCK.get(net.minecraft.util.Identifier.of(r.bloque())).getName().copy()
                : net.minecraft.text.Text.literal(r.nombre());
        if (!r.dentro().isEmpty()) {
            t.append(net.minecraft.text.Text.translatable("redcofres.dentro", r.dentro()));
        }
        return t;
    }
}
