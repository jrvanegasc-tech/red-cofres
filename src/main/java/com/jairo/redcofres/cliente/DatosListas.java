package com.jairo.redcofres.cliente;

import com.jairo.redcofres.red.ListasPayload;

import java.util.List;

/** Última copia de las listas recibida del servidor. */
public final class DatosListas {
    public static List<ListasPayload.ListaVista> listas = List.of();
    public static boolean recibido = false;

    private DatosListas() {}

    public static void actualizar(ListasPayload p) {
        listas = p.listas();
        recibido = true;
    }
}
