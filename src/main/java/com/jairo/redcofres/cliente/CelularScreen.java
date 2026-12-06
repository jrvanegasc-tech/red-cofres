package com.jairo.redcofres.cliente;

import com.jairo.redcofres.red.BuscarPayload;
import com.jairo.redcofres.red.Resultado;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pantalla del celular: diseño de teléfono, con animaciones. */
public class CelularScreen extends Screen {
    // Medidas del teléfono
    private static final int ANCHO = 236;
    private static final int BISEL = 7;
    private static final int FILA = 28;

    // Colores
    private static final int C_BISEL = 0xFF0E1015;
    private static final int C_BISEL_BORDE = 0xFF2A2F3A;
    private static final int C_FONDO_ARRIBA = 0xFF1A2636;
    private static final int C_FONDO_ABAJO = 0xFF0B1018;
    private static final int C_TARJETA = 0xFF182231;
    private static final int C_TARJETA_ENCIMA = 0xFF24344A;
    private static final int C_ACENTO = 0xFFFFC828;
    private static final int C_TEXTO = 0xFFFFFFFF;
    private static final int C_GRIS = 0xFF8A96A8;
    private static final int C_BUSCADOR = 0xFF223044;

    private static final String[] FLECHAS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static String consulta = "";

    private TextFieldWidget buscador;
    private List<Resultado> filtrados = List.of();
    private int scroll = 0;

    private int tx, ty, alto;           // teléfono
    private int sx1, sy1, sx2, sy2;     // pantalla interna
    private int listaY, listaAbajo, filas;

    private final long abierto = Util.getMeasuringTimeMs();
    private final boolean animarEntrada;
    private long cierre = -1;
    private long listaDesde = abierto;  // para la animación escalonada de las filas
    private int seleccionado = -1;

    public CelularScreen() {
        this(true);
    }

    public CelularScreen(boolean animarEntrada) {
        super(Text.translatable("redcofres.pantalla.titulo"));
        this.animarEntrada = animarEntrada;
    }

    // ---------------------------------------------------------------- inicio

    @Override
    protected void init() {
        alto = Math.min(height - 12, 380);
        tx = (width - ANCHO) / 2;
        ty = (height - alto) / 2;
        sx1 = tx + BISEL;
        sy1 = ty + BISEL;
        sx2 = tx + ANCHO - BISEL;
        sy2 = ty + alto - BISEL;
        listaY = sy1 + 70;
        listaAbajo = sy2 - 26;
        filas = Math.max(1, (listaAbajo - listaY) / FILA);

        buscador = new TextFieldWidget(textRenderer, sx1 + 26, 0, (sx2 - sx1) - 40, 12, Text.translatable("redcofres.pantalla.buscar"));
        buscador.setDrawsBackground(false);
        buscador.setPlaceholder(Text.translatable("redcofres.pantalla.buscar").formatted(Formatting.DARK_GRAY));
        buscador.setMaxLength(50);
        buscador.setText(consulta);
        buscador.setEditableColor(0xFFFFFF);
        buscador.setChangedListener(t -> {
            consulta = t;
            scroll = 0;
            filtrar(true);
        });
        addSelectableChild(buscador);
        setInitialFocus(buscador);

        DatosCliente.reiniciar();
        ClientPlayNetworking.send(BuscarPayload.INSTANCE);
        filtrar(false);
        if (animarEntrada) sonido(SoundEvents.BLOCK_NOTE_BLOCK_BIT, 1.8f);
    }

    public void datosRecibidos() {
        filtrar(true);
        sonido(SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 2.0f);
    }

    private void filtrar(boolean animar) {
        BlockPos yo = client != null && client.player != null ? client.player.getBlockPos() : BlockPos.ORIGIN;
        filtrados = DatosCliente.filtrar(consulta, yo);
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, filtrados.size() - filas));
        if (animar) listaDesde = Util.getMeasuringTimeMs();
    }

    private void sonido(net.minecraft.registry.entry.RegistryEntry<net.minecraft.sound.SoundEvent> s, float tono) {
        if (client != null) client.getSoundManager().play(PositionedSoundInstance.master(s, tono));
    }

    // ---------------------------------------------------------------- animación

    private static float suave(float t) {
        t = MathHelper.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** 0 = escondido abajo, 1 = en su sitio. */
    private float progreso() {
        long ahora = Util.getMeasuringTimeMs();
        float abrir = animarEntrada ? suave((ahora - abierto) / 260f) : 1;
        if (cierre < 0) return abrir;
        float cerrar = MathHelper.clamp((ahora - cierre) / 180f, 0, 1);
        return abrir * (1 - cerrar * cerrar);
    }

    @Override
    public void close() {
        if (cierre < 0) {
            cierre = Util.getMeasuringTimeMs();
            sonido(SoundEvents.BLOCK_NOTE_BLOCK_BIT, 1.2f);
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int a = (int) (0x99 * progreso());
        ctx.fill(0, 0, width, height, a << 24);
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (cierre >= 0 && Util.getMeasuringTimeMs() - cierre > 180) {
            super.close();
            return;
        }
        renderBackground(ctx, mouseX, mouseY, delta);

        int off = (int) ((1 - progreso()) * (height - ty + 10));
        int my = mouseY - off; // posición del mouse relativa al teléfono animado
        pestanaEncima = sobrePestanaListas(mouseX, my);

        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, off, 0);

        dibujarTelefono(ctx);
        dibujarBarraEstado(ctx);
        dibujarEncabezado(ctx);
        dibujarBuscador(ctx);
        ctx.getMatrices().pop();

        // El campo de texto se dibuja aparte (tiene su propia posición)
        buscador.setY(sy1 + 54 + off);
        buscador.render(ctx, mouseX, mouseY, delta);

        ctx.enableScissor(sx1, listaY - 2 + off, sx2, listaAbajo + off);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, off, 0);
        dibujarLista(ctx, mouseX, my);
        ctx.getMatrices().pop();
        ctx.disableScissor();

        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, off, 0);
        dibujarPie(ctx);
        ctx.getMatrices().pop();
    }

    private void dibujarTelefono(DrawContext ctx) {
        // Sombra
        redondeado(ctx, tx + 4, ty + 6, tx + ANCHO + 4, ty + alto + 6, 14, 0x55000000);
        // Cuerpo
        redondeado(ctx, tx - 1, ty - 1, tx + ANCHO + 1, ty + alto + 1, 15, C_BISEL_BORDE);
        redondeado(ctx, tx, ty, tx + ANCHO, ty + alto, 14, C_BISEL);
        // Botones laterales
        ctx.fill(tx + ANCHO + 1, ty + 60, tx + ANCHO + 3, ty + 90, C_BISEL_BORDE);
        ctx.fill(tx - 3, ty + 50, tx - 1, ty + 66, C_BISEL_BORDE);
        ctx.fill(tx - 3, ty + 72, tx - 1, ty + 88, C_BISEL_BORDE);
        // Pantalla con degradado
        redondeado(ctx, sx1, sy1, sx2, sy2, 9, C_FONDO_ABAJO);
        ctx.fillGradient(sx1, sy1 + 9, sx2, sy2 - 9, C_FONDO_ARRIBA, C_FONDO_ABAJO);
        redondeado(ctx, sx1, sy1, sx2, sy1 + 18, 9, C_FONDO_ARRIBA);
        ctx.fill(sx1, sy1 + 9, sx2, sy1 + 18, C_FONDO_ARRIBA);
        // Isla de la cámara
        int cx = (sx1 + sx2) / 2;
        redondeado(ctx, cx - 18, sy1 + 4, cx + 18, sy1 + 11, 3, 0xFF000000);
        ctx.fill(cx + 10, sy1 + 6, cx + 13, sy1 + 9, 0xFF1D2A44);
    }

    private void dibujarBarraEstado(DrawContext ctx) {
        // Hora del mundo
        String hora = "--:--";
        if (client.world != null) {
            long t = client.world.getTimeOfDay() % 24000;
            int h = (int) ((t / 1000 + 6) % 24);
            int m = (int) ((t % 1000) * 60 / 1000);
            hora = String.format("%02d:%02d", h, m);
        }
        ctx.drawText(textRenderer, hora, sx1 + 10, sy1 + 4, C_TEXTO, false);

        // Señal = PCs con datos
        int senal = Math.min(4, DatosCliente.pcsOk * 2 + DatosCliente.pcsGuardados);
        int x = sx2 - 42;
        for (int i = 0; i < 4; i++) {
            int h = 2 + i * 2;
            ctx.fill(x + i * 3, sy1 + 11 - h, x + i * 3 + 2, sy1 + 11, i < senal ? C_TEXTO : 0xFF3A4352);
        }
        // Batería
        int bx = sx2 - 26;
        ctx.drawBorder(bx, sy1 + 4, 14, 7, 0xFFB0B8C4);
        ctx.fill(bx + 14, sy1 + 6, bx + 15, sy1 + 9, 0xFFB0B8C4);
        ctx.fill(bx + 2, sy1 + 6, bx + 10, sy1 + 9, 0xFF5BE37D);
    }

    private void dibujarEncabezado(DrawContext ctx) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(sx1 + 12, sy1 + 22, 0);
        ctx.getMatrices().scale(1.5f, 1.5f, 1);
        ctx.drawText(textRenderer, Text.translatable("redcofres.app.titulo"), 0, 0, C_TEXTO, true);
        ctx.getMatrices().pop();

        Text sub;
        if (!DatosCliente.recibido) {
            sub = Text.translatable("redcofres.pantalla.cargando");
        } else {
            Set<BlockPos> cofres = new HashSet<>();
            int total = 0;
            for (Resultado r : filtrados) {
                cofres.add(r.pos());
                total += r.cantidad();
            }
            sub = Text.translatable("redcofres.app.resumen", total, cofres.size());
        }
        ctx.drawText(textRenderer, sub, sx1 + 12, sy1 + 38, C_GRIS, false);

        // Pestañas: Buscar (activa) | Listas
        int px2 = sx2 - 8, py = sy1 + 21;
        Dibujo.redondeado(ctx, px2 - 46, py, px2, py + 13, 6, C_ACENTO);
        Text tl = Text.translatable("redcofres.pestana.buscar");
        Text tr = Text.translatable("redcofres.pestana.listas");
        ctx.drawText(textRenderer, tl, px2 - 23 - textRenderer.getWidth(tl) / 2, py + 3, 0xFF1A1A1A, false);
        Dibujo.redondeado(ctx, px2 - 96, py, px2 - 50, py + 13, 6, pestanaEncima ? 0xFF2C3E52 : C_BUSCADOR);
        ctx.drawText(textRenderer, tr, px2 - 73 - textRenderer.getWidth(tr) / 2, py + 3, C_GRIS, false);
    }

    private boolean pestanaEncima = false;

    private boolean sobrePestanaListas(double mx, double my) {
        int px2 = sx2 - 8, py = sy1 + 21;
        return mx >= px2 - 96 && mx < px2 - 50 && my >= py && my < py + 13;
    }

    private void dibujarBuscador(DrawContext ctx) {
        int x1 = sx1 + 8, y1 = sy1 + 50, x2 = sx2 - 8, y2 = y1 + 16;
        boolean foco = buscador.isFocused();
        redondeado(ctx, x1 - 1, y1 - 1, x2 + 1, y2 + 1, 6, foco ? C_ACENTO : 0xFF2E3D52);
        redondeado(ctx, x1, y1, x2, y2, 5, C_BUSCADOR);
        // Lupa
        int lx = x1 + 6, ly = y1 + 4;
        ctx.drawBorder(lx, ly, 6, 6, C_GRIS);
        ctx.fill(lx + 5, ly + 6, lx + 7, ly + 8, C_GRIS);
        ctx.fill(lx + 7, ly + 8, lx + 9, ly + 9, C_GRIS);
    }

    private void dibujarLista(DrawContext ctx, int mx, int my) {
        int ancho = sx2 - sx1;
        if (!DatosCliente.recibido) {
            // Tres puntos que saltan
            long t = Util.getMeasuringTimeMs();
            int cx = (sx1 + sx2) / 2;
            for (int i = 0; i < 3; i++) {
                int salto = (int) (Math.max(0, Math.sin((t / 140.0) - i * 0.8)) * 5);
                redondeado(ctx, cx - 12 + i * 9, listaY + 30 - salto, cx - 7 + i * 9, listaY + 35 - salto, 2, C_ACENTO);
            }
            centrado(ctx, Text.translatable("redcofres.pantalla.cargando"), listaY + 44, C_GRIS);
            return;
        }
        int totalPcs = DatosCliente.pcsOk + DatosCliente.pcsGuardados + DatosCliente.pcsSinDatos + DatosCliente.pcsPerdidos;
        if (totalPcs == 0) {
            vacio(ctx, "⚠", Text.translatable("redcofres.pantalla.sin_pcs"), Text.translatable("redcofres.celular.ayuda"));
            return;
        }
        if (filtrados.isEmpty()) {
            vacio(ctx, "?", Text.translatable("redcofres.pantalla.sin_resultados"), Text.translatable("redcofres.app.otra_busqueda"));
            return;
        }

        long ahora = Util.getMeasuringTimeMs();
        BlockPos yo = client.player.getBlockPos();
        for (int i = 0; i < filas + 1; i++) {
            int idx = scroll + i;
            if (idx >= filtrados.size()) break;
            Resultado r = filtrados.get(idx);

            // Entrada escalonada: cada fila llega un poco después que la anterior
            float t = suave((ahora - listaDesde - i * 35L) / 220f);
            int dx = (int) ((1 - t) * 24);
            int x1 = sx1 + 8 + dx, x2 = sx2 - 10 + dx;
            int y = listaY + i * FILA;

            boolean encima = mx >= x1 && mx < x2 && my >= y && my < y + FILA - 3 && my < listaAbajo && cierre < 0;
            boolean elegido = idx == seleccionado;
            int fondo = elegido ? 0xFF3A4E2A : (encima ? C_TARJETA_ENCIMA : C_TARJETA);
            redondeado(ctx, x1, y, x2, y + FILA - 3, 5, fondo);
            if (encima || elegido) ctx.fill(x1, y + 4, x1 + 2, y + FILA - 7, C_ACENTO);

            // Icono del ítem en un cuadro redondeado
            redondeado(ctx, x1 + 5, y + 3, x1 + 24, y + 22, 4, 0xFF0F1622);
            ctx.drawItem(r.item(), x1 + 7, y + 5);

            // Nombre
            int texX = x1 + 30;
            String distanciaTxt;
            String flecha = "";
            boolean mismaDim = client.world != null && client.world.getRegistryKey().getValue().toString().equals(r.dimension());
            if (mismaDim) {
                distanciaTxt = (int) Math.sqrt(r.pos().getSquaredDistance(yo)) + " m";
                flecha = flecha(r.pos());
            } else {
                distanciaTxt = r.dimension().replace("minecraft:", "");
            }
            int anchoDist = textRenderer.getWidth(distanciaTxt) + (flecha.isEmpty() ? 0 : textRenderer.getWidth(flecha) + 3);
            String nombre = r.item().getName().getString();
            String cantidad = "x" + r.cantidad();
            int anchoCant = textRenderer.getWidth(cantidad) + 6;
            int maxNombre = (x2 - 8 - anchoDist - 6) - texX - anchoCant - 4;
            ctx.drawText(textRenderer, textRenderer.trimToWidth(nombre, Math.max(20, maxNombre)), texX, y + 4, C_TEXTO, false);

            // Etiqueta con la cantidad
            int cx1 = texX + Math.min(textRenderer.getWidth(nombre), Math.max(20, maxNombre)) + 4;
            redondeado(ctx, cx1, y + 3, cx1 + anchoCant, y + 13, 3, C_ACENTO);
            ctx.drawText(textRenderer, cantidad, cx1 + 3, y + 4, 0xFF1A1A1A, false);

            // Dónde está
            String donde = DatosCliente.donde(r).getString() + " · " + r.pos().getX() + " " + r.pos().getY() + " " + r.pos().getZ();
            ctx.drawText(textRenderer, textRenderer.trimToWidth(donde, (x2 - 8 - anchoDist) - texX - 4), texX, y + 14, C_GRIS, false);

            // Distancia y flecha hacia el cofre
            int dxTexto = x2 - 6 - anchoDist;
            if (!flecha.isEmpty()) {
                ctx.drawText(textRenderer, flecha, dxTexto, y + 9, C_ACENTO, false);
                dxTexto += textRenderer.getWidth(flecha) + 3;
            }
            ctx.drawText(textRenderer, distanciaTxt, dxTexto, y + 9, mismaDim ? 0xFFB8C4D4 : 0xFFB07CFF, false);
        }

        // Barra de desplazamiento
        if (filtrados.size() > filas) {
            int altoTotal = listaAbajo - listaY;
            int altoBarra = Math.max(12, altoTotal * filas / filtrados.size());
            int maxScroll = filtrados.size() - filas;
            int yBarra = listaY + (altoTotal - altoBarra) * scroll / maxScroll;
            redondeado(ctx, sx2 - 6, listaY, sx2 - 4, listaAbajo, 1, 0x30FFFFFF);
            redondeado(ctx, sx2 - 6, yBarra, sx2 - 4, yBarra + altoBarra, 1, C_ACENTO);
        }
        ancho = ancho + 0;
    }

    private void dibujarPie(DrawContext ctx) {
        // Indicadores de los PCs
        int y = sy2 - 22;
        int x = sx1 + 10;
        x = chip(ctx, x, y, DatosCliente.pcsOk, "redcofres.app.activos", 0xFF5BE37D);
        x = chip(ctx, x, y, DatosCliente.pcsGuardados, "redcofres.app.guardados", 0xFFFFC828);
        x = chip(ctx, x, y, DatosCliente.pcsSinDatos, "redcofres.app.sin_datos", 0xFF8A96A8);
        chip(ctx, x, y, DatosCliente.pcsPerdidos, "redcofres.app.perdidos", 0xFFFF5A5A);
        // Barra de inicio
        int cx = (sx1 + sx2) / 2;
        redondeado(ctx, cx - 30, sy2 - 7, cx + 30, sy2 - 4, 1, 0xFFB0B8C4);
    }

    private int chip(DrawContext ctx, int x, int y, int n, String clave, int color) {
        if (n <= 0 || !DatosCliente.recibido) return x;
        Text t = Text.translatable(clave, n);
        int w = textRenderer.getWidth(t) + 14;
        redondeado(ctx, x, y, x + w, y + 11, 4, 0xFF182231);
        redondeado(ctx, x + 4, y + 4, x + 7, y + 7, 1, color);
        ctx.drawText(textRenderer, t, x + 10, y + 2, 0xFFC8D0DC, false);
        return x + w + 4;
    }

    private void vacio(DrawContext ctx, String icono, Text titulo, Text detalle) {
        int cx = (sx1 + sx2) / 2;
        redondeado(ctx, cx - 14, listaY + 14, cx + 14, listaY + 42, 8, 0xFF182231);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(cx - textRenderer.getWidth(icono), listaY + 21, 0);
        ctx.getMatrices().scale(2, 2, 1);
        ctx.drawText(textRenderer, icono, 0, 0, C_ACENTO, false);
        ctx.getMatrices().pop();
        centrado(ctx, titulo, listaY + 52, C_TEXTO);
        int y = listaY + 64;
        for (var linea : textRenderer.wrapLines(detalle, sx2 - sx1 - 30)) {
            ctx.drawText(textRenderer, linea, cx - textRenderer.getWidth(linea) / 2, y, C_GRIS, false);
            y += 10;
        }
    }

    private void centrado(DrawContext ctx, Text t, int y, int color) {
        ctx.drawText(textRenderer, t, (sx1 + sx2) / 2 - textRenderer.getWidth(t) / 2, y, color, false);
    }

    /** Flecha que apunta al cofre según hacia dónde estás mirando. */
    private String flecha(BlockPos destino) {
        if (client.player == null) return "";
        double dx = destino.getX() + 0.5 - client.player.getX();
        double dz = destino.getZ() + 0.5 - client.player.getZ();
        if (dx * dx + dz * dz < 4) return "•";
        double rumbo = Math.toDegrees(Math.atan2(-dx, dz));
        float relativo = MathHelper.wrapDegrees((float) (rumbo - client.player.getYaw()));
        return FLECHAS[Math.floorMod(Math.round(relativo / 45f), 8)];
    }

    /** Rectángulo con esquinas redondeadas. */
    private static void redondeado(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int color) {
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

    // ---------------------------------------------------------------- entrada

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (cierre >= 0) return true;
        if (sobrePestanaListas(mouseX, mouseY)) {
            client.setScreen(new ListasScreen(true, null, false));
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int buscadorY1 = sy1 + 50;
        if (mouseX >= sx1 + 8 && mouseX < sx2 - 8 && mouseY >= buscadorY1 && mouseY < buscadorY1 + 16) {
            setFocused(buscador);
            buscador.setFocused(true);
            return true;
        }
        if (mouseX >= sx1 + 8 && mouseX < sx2 - 10 && mouseY >= listaY && mouseY < listaAbajo && DatosCliente.recibido) {
            int fila = (int) ((mouseY - listaY) / FILA);
            int idx = scroll + fila;
            if (idx < filtrados.size()) {
                Resultado r = filtrados.get(idx);
                seleccionado = idx;
                Resaltador.marcar(r);
                if (client.player != null) {
                    String lugar = r.pos().getX() + ", " + r.pos().getY() + ", " + r.pos().getZ();
                    client.player.sendMessage(Text.translatable("redcofres.marcado", r.item().getName(), lugar).formatted(Formatting.GOLD), true);
                }
                sonido(SoundEvents.BLOCK_NOTE_BLOCK_PLING, 1.6f);
                cierre = Util.getMeasuringTimeMs() + 220; // deja ver la fila elegida un instante
                return true;
            }
        }
        // Clic fuera del teléfono: cerrar
        if (mouseX < tx || mouseX > tx + ANCHO || mouseY < ty || mouseY > ty + alto) {
            close();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll = MathHelper.clamp(scroll - (int) Math.signum(verticalAmount), 0, Math.max(0, filtrados.size() - filas));
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
