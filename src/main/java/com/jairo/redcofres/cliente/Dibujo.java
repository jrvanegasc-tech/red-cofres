package com.jairo.redcofres.cliente;

import net.minecraft.client.gui.DrawContext;

/** Ayudas de dibujo compartidas por las pantallas. */
public final class Dibujo {
    private Dibujo() {}

    /** Rectángulo con esquinas redondeadas. */
    public static void redondeado(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int color) {
        r = Math.min(r, Math.min((x2 - x1) / 2, (y2 - y1) / 2));
        if (r <= 0) {
            ctx.fill(x1, y1, x2, y2, color);
            return;
        }
        ctx.fill(x1, y1 + r, x2, y2 - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int sangria = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - d * d)));
            ctx.fill(x1 + sangria, y1 + i, x2 - sangria, y1 + i + 1, color);
            ctx.fill(x1 + sangria, y2 - i - 1, x2 - sangria, y2 - i, color);
        }
    }

    public static float suave(float t) {
        t = Math.max(0, Math.min(1, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** Barra de progreso redondeada. */
    public static void barra(DrawContext ctx, int x1, int y1, int x2, int y2, float progreso, int fondo, int color) {
        redondeado(ctx, x1, y1, x2, y2, (y2 - y1) / 2, fondo);
        int lleno = x1 + Math.round((x2 - x1) * Math.max(0, Math.min(1, progreso)));
        if (lleno - x1 >= 2) redondeado(ctx, x1, y1, lleno, y2, (y2 - y1) / 2, color);
    }
}
