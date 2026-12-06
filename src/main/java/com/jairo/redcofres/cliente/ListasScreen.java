package com.jairo.redcofres.cliente;

import com.jairo.redcofres.red.AbrirPcPayload;
import com.jairo.redcofres.red.BuscarPayload;
import com.jairo.redcofres.red.ListasAccionPayload;
import com.jairo.redcofres.red.ListasPayload;
import com.jairo.redcofres.red.Resultado;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.jairo.redcofres.cliente.Dibujo.barra;
import static com.jairo.redcofres.cliente.Dibujo.redondeado;
import static com.jairo.redcofres.cliente.Dibujo.suave;

/**
 * Listas de materiales. Se abre desde el PC (con aspecto de monitor)
 * o desde el celular (pestaña "Listas", con aspecto de teléfono).
 */
public class ListasScreen extends Screen {
    private enum Vista { LISTAS, DETALLE, AGREGAR }

    // Colores
    private static final int C_ACENTO = 0xFFFFC828;
    private static final int C_TEXTO = 0xFFFFFFFF;
    private static final int C_GRIS = 0xFF8A96A8;
    private static final int C_TARJETA = 0xFF182231;
    private static final int C_TARJETA_ENCIMA = 0xFF24344A;
    private static final int C_CAMPO = 0xFF223044;
    private static final int C_VERDE = 0xFF5BE37D;
    private static final int C_ROJO = 0xFFFF5A5A;

    private static final int FILA_LISTA = 33;
    private static final int FILA_ENTRADA = 25;
    private static final int CELDA = 18;

    /** Todos los ítems del juego (para el buscador de materiales). */
    private static List<ItemStack> todosLosItems;

    private final boolean telefono;
    @Nullable private final AbrirPcPayload infoPc;

    private Vista vista = Vista.LISTAS;
    private int listaActual = -1;
    private boolean creando = false;
    private int pendienteBorrar = -1;
    private long pendienteHasta = 0;
    private ItemStack elegido = ItemStack.EMPTY;
    private List<ItemStack> itemsFiltrados = new ArrayList<>();
    private int scroll = 0;
    private String aviso = "";
    private long avisoHasta = 0;

    private TextFieldWidget campoNombre, campoBuscar, campoCantidad;

    // Geometría
    private int fx1, fy1, fx2, fy2;     // marco exterior
    private int sx1, sy1, sx2, sy2;     // pantalla
    private int x1, x2, yTop, yAbajo;   // contenido
    private int off;                    // desplazamiento de la animación

    // Animaciones
    private final long abierto = Util.getMeasuringTimeMs();
    private final boolean animarEntrada;
    private long cierre = -1;
    private long cambioVista = abierto;
    private final Map<Integer, Float> animY = new HashMap<>();

    /** Zonas clicables registradas en el último dibujo. */
    private record Zona(int x1, int y1, int x2, int y2, Runnable accion) {}
    private final List<Zona> zonas = new ArrayList<>();
    @Nullable private ItemStack tooltip;

    public ListasScreen(boolean telefono, @Nullable AbrirPcPayload infoPc, boolean animarEntrada) {
        super(Text.translatable("redcofres.listas.titulo"));
        this.telefono = telefono;
        this.infoPc = infoPc;
        this.animarEntrada = animarEntrada;
    }

    // ================================================================ inicio

    @Override
    protected void init() {
        if (telefono) {
            int ancho = 236, alto = Math.min(height - 12, 380);
            fx1 = (width - ancho) / 2;
            fy1 = (height - alto) / 2;
            fx2 = fx1 + ancho;
            fy2 = fy1 + alto;
            sx1 = fx1 + 7; sy1 = fy1 + 7; sx2 = fx2 - 7; sy2 = fy2 - 7;
            x1 = sx1 + 8; x2 = sx2 - 8; yTop = sy1 + 22; yAbajo = sy2 - 14;
        } else {
            int ancho = Math.min(360, width - 16), alto = Math.min(260, height - 16);
            fx1 = (width - ancho) / 2;
            fy1 = (height - alto) / 2;
            fx2 = fx1 + ancho;
            fy2 = fy1 + alto;
            sx1 = fx1 + 10; sy1 = fy1 + 10; sx2 = fx2 - 10; sy2 = fy2 - 10;
            x1 = sx1 + 8; x2 = sx2 - 8; yTop = sy1 + 18; yAbajo = sy2 - 6;
        }

        campoNombre = campo(32, "redcofres.listas.nombre");
        campoBuscar = campo(40, "redcofres.listas.buscar_material");
        campoBuscar.setChangedListener(t -> {
            scroll = 0;
            filtrarItems();
        });
        campoCantidad = campo(5, "redcofres.listas.cantidad");
        campoCantidad.setTextPredicate(t -> t.matches("\\d{0,5}"));
        campoCantidad.setText("1");

        ClientPlayNetworking.send(ListasAccionPayload.pedir());
        ClientPlayNetworking.send(BuscarPayload.INSTANCE); // para poder marcar dónde está cada material
        filtrarItems();
        if (animarEntrada) {
            if (telefono) sonido(SoundEvents.BLOCK_NOTE_BLOCK_BIT, 1.8f);
            else if (client != null) client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_BEACON_ACTIVATE, 2.0f));
        }
    }

    private TextFieldWidget campo(int max, String placeholder) {
        TextFieldWidget c = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.translatable(placeholder));
        c.setDrawsBackground(false);
        c.setMaxLength(max);
        c.setEditableColor(0xFFFFFF);
        c.setPlaceholder(Text.translatable(placeholder).formatted(Formatting.DARK_GRAY));
        c.visible = false;
        addSelectableChild(c);
        return c;
    }

    public void datosRecibidos() {
        if (listaActual >= DatosListas.listas.size()) irA(Vista.LISTAS, -1);
    }

    private void sonido(RegistryEntry<SoundEvent> s, float tono) {
        if (client != null) client.getSoundManager().play(PositionedSoundInstance.master(s, tono));
    }

    private void enviar(int accion, int lista, int entrada, int numero, String texto, ItemStack item) {
        ClientPlayNetworking.send(new ListasAccionPayload(accion, lista, entrada, numero, texto, item));
    }

    private void irA(Vista v, int lista) {
        vista = v;
        listaActual = lista;
        scroll = 0;
        creando = false;
        pendienteBorrar = -1;
        animY.clear();
        cambioVista = Util.getMeasuringTimeMs();
        setFocused(null);
        if (v == Vista.AGREGAR) {
            elegido = ItemStack.EMPTY;
            campoBuscar.setText("");
            setFocused(campoBuscar);
            campoBuscar.setFocused(true);
        }
        sonido(SoundEvents.UI_BUTTON_CLICK, 1.6f);
    }

    private void filtrarItems() {
        if (todosLosItems == null) {
            todosLosItems = new ArrayList<>();
            for (Item it : Registries.ITEM) if (it != Items.AIR) todosLosItems.add(new ItemStack(it));
        }
        String q = campoBuscar == null ? "" : campoBuscar.getText().trim().toLowerCase(Locale.ROOT);
        itemsFiltrados = new ArrayList<>();
        for (ItemStack s : todosLosItems) {
            if (q.isEmpty() || s.getName().getString().toLowerCase(Locale.ROOT).contains(q)
                    || Registries.ITEM.getId(s.getItem()).getPath().contains(q)) {
                itemsFiltrados.add(s);
            }
        }
    }

    private void mostrarAviso(String clave, Object... args) {
        aviso = Text.translatable(clave, args).getString();
        avisoHasta = Util.getMeasuringTimeMs() + 1600;
    }

    // ================================================================ animación general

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
        ctx.fill(0, 0, width, height, ((int) (0x99 * progreso())) << 24);
    }

    // ================================================================ dibujo

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (cierre >= 0 && Util.getMeasuringTimeMs() - cierre > 180) {
            super.close();
            return;
        }
        renderBackground(ctx, mouseX, mouseY, delta);
        off = (int) ((1 - progreso()) * (telefono ? (height - fy1 + 10) : 40));
        int mx = mouseX, my = mouseY - off;
        zonas.clear();
        tooltip = null;
        campoNombre.visible = false;
        campoBuscar.visible = false;
        campoCantidad.visible = false;

        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, off, 0);
        if (telefono) marcoTelefono(ctx); else marcoMonitor(ctx);
        switch (vista) {
            case LISTAS -> vistaListas(ctx, mx, my);
            case DETALLE -> vistaDetalle(ctx, mx, my);
            case AGREGAR -> vistaAgregar(ctx, mx, my);
        }
        // Aviso flotante
        long ahora = Util.getMeasuringTimeMs();
        if (ahora < avisoHasta) {
            int w = textRenderer.getWidth(aviso) + 16;
            int cx = (sx1 + sx2) / 2;
            int y = yAbajo - 20;
            redondeado(ctx, cx - w / 2, y, cx + w / 2, y + 14, 6, 0xF02C3E52);
            ctx.drawText(textRenderer, aviso, cx - w / 2 + 8, y + 3, C_TEXTO, false);
        }
        ctx.getMatrices().pop();

        // Campos de texto (posición real en pantalla)
        for (TextFieldWidget c : List.of(campoNombre, campoBuscar, campoCantidad)) {
            if (c.visible) c.render(ctx, mouseX, mouseY, delta);
        }
        if (tooltip != null && !tooltip.isEmpty()) ctx.drawItemTooltip(textRenderer, tooltip, mouseX, mouseY);
    }

    private void marcoTelefono(DrawContext ctx) {
        redondeado(ctx, fx1 + 4, fy1 + 6, fx2 + 4, fy2 + 6, 14, 0x55000000);
        redondeado(ctx, fx1 - 1, fy1 - 1, fx2 + 1, fy2 + 1, 15, 0xFF2A2F3A);
        redondeado(ctx, fx1, fy1, fx2, fy2, 14, 0xFF0E1015);
        redondeado(ctx, sx1, sy1, sx2, sy2, 9, 0xFF0B1018);
        ctx.fillGradient(sx1, sy1 + 9, sx2, sy2 - 9, 0xFF1A2636, 0xFF0B1018);
        redondeado(ctx, sx1, sy1, sx2, sy1 + 18, 9, 0xFF1A2636);
        ctx.fill(sx1, sy1 + 9, sx2, sy1 + 18, 0xFF1A2636);
        int cx = (sx1 + sx2) / 2;
        redondeado(ctx, cx - 18, sy1 + 4, cx + 18, sy1 + 11, 3, 0xFF000000);
        redondeado(ctx, cx - 30, sy2 - 7, cx + 30, sy2 - 4, 1, 0xFFB0B8C4);
    }

    private void marcoMonitor(DrawContext ctx) {
        // Marco naranja como el kiosco, bisel oscuro y pantalla
        redondeado(ctx, fx1 + 4, fy1 + 6, fx2 + 4, fy2 + 6, 8, 0x55000000);
        redondeado(ctx, fx1, fy1, fx2, fy2, 8, 0xFFE87020);
        redondeado(ctx, fx1 + 4, fy1 + 4, fx2 - 4, fy2 - 4, 6, 0xFF14161C);
        int nivel = infoPc == null ? 1 : infoPc.nivel();
        int arriba = switch (nivel) {
            case 2 -> 0xFF143A26;
            case 3 -> 0xFF2C1846;
            case 4 -> 0xFF3A2C0A;
            default -> 0xFF14263E;
        };
        ctx.fillGradient(sx1, sy1, sx2, sy2, arriba, 0xFF0A0E14);
        // Línea de escaneo animada
        int alto = sy2 - sy1;
        int ly = sy1 + (int) ((Util.getMeasuringTimeMs() / 18) % alto);
        ctx.fill(sx1, ly, sx2, ly + 1, 0x14FFFFFF);
        // Barra superior con los datos del PC
        if (infoPc != null) {
            Text t = Text.translatable("redcofres.pcpantalla.barra", infoPc.nivel(), infoPc.lado(), infoPc.lado(), infoPc.contenedores());
            ctx.drawText(textRenderer, t, sx1 + 6, sy1 + 4, 0xFF7F8EA3, false);
        }
        // LED
        boolean encendido = (Util.getMeasuringTimeMs() / 500) % 2 == 0;
        ctx.fill(fx2 - 14, fy2 - 3, fx2 - 10, fy2 - 1, encendido ? C_VERDE : 0xFF1F5A30);
    }

    private void titulo(DrawContext ctx, Text t, int x, int y) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(1.4f, 1.4f, 1);
        // Solo se reserva espacio para las pestañas donde existen (vista de listas en el celular)
        int reservado = (telefono && vista == Vista.LISTAS) ? 100 : 2;
        ctx.drawText(textRenderer, textRenderer.trimToWidth(t.getString(), (int) ((x2 - x - reservado) / 1.4f)), 0, 0, C_TEXTO, true);
        ctx.getMatrices().pop();
    }

    /** Botón tipo píldora. Devuelve el ancho. */
    private int boton(DrawContext ctx, int x, int y, int ancho, int alto, Text t, int mx, int my, int fondo, int colorTexto, Runnable accion) {
        if (ancho <= 0) ancho = textRenderer.getWidth(t) + 12;
        boolean encima = mx >= x && mx < x + ancho && my >= y && my < y + alto && cierre < 0;
        redondeado(ctx, x, y, x + ancho, y + alto, Math.min(6, alto / 2), encima ? aclarar(fondo) : fondo);
        ctx.drawText(textRenderer, t, x + (ancho - textRenderer.getWidth(t)) / 2, y + (alto - 8) / 2, colorTexto, false);
        zonas.add(new Zona(x, y, x + ancho, y + alto, accion));
        return ancho;
    }

    private static int aclarar(int c) {
        int a = c >>> 24, r = Math.min(255, ((c >> 16) & 255) + 28), g = Math.min(255, ((c >> 8) & 255) + 28), b = Math.min(255, (c & 255) + 28);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void pestanas(DrawContext ctx, int mx, int my) {
        if (!telefono) return;
        int y = yTop - 1;
        int w2 = boton(ctx, x2 - 46, y, 46, 13, Text.translatable("redcofres.pestana.listas"), mx, my, C_ACENTO, 0xFF1A1A1A, () -> {});
        boton(ctx, x2 - w2 - 50, y, 46, 13, Text.translatable("redcofres.pestana.buscar"), mx, my, 0xFF223044, C_GRIS,
                () -> client.setScreen(new CelularScreen(false)));
    }

    // ---------------------------------------------------------------- vista: todas las listas

    private void vistaListas(DrawContext ctx, int mx, int my) {
        titulo(ctx, Text.translatable("redcofres.listas.titulo"), x1 + 2, yTop);
        pestanas(ctx, mx, my);

        int y = yTop + 18;
        if (creando) {
            redondeado(ctx, x1 - 1, y - 1, x2 - 37, y + 17, 6, C_ACENTO);
            redondeado(ctx, x1, y, x2 - 38, y + 16, 5, C_CAMPO);
            colocar(campoNombre, x1 + 6, y + 4, x2 - 38 - x1 - 10);
            boton(ctx, x2 - 34, y, 34, 16, Text.literal("OK"), mx, my, C_ACENTO, 0xFF1A1A1A, this::crearLista);
        } else {
            boton(ctx, x1, y, x2 - x1, 16, Text.translatable("redcofres.listas.nueva"), mx, my, 0xFF2C3E52, C_TEXTO, () -> {
                creando = true;
                campoNombre.setText("");
                setFocused(campoNombre);
                campoNombre.setFocused(true);
            });
        }

        int y0 = y + 22;
        List<ListasPayload.ListaVista> listas = DatosListas.listas;
        if (!DatosListas.recibido) {
            centrado(ctx, Text.translatable("redcofres.pantalla.cargando"), y0 + 20, C_GRIS);
            return;
        }
        if (listas.isEmpty()) {
            centrado(ctx, Text.translatable("redcofres.listas.vacio"), y0 + 20, C_TEXTO);
            centrado(ctx, Text.translatable("redcofres.listas.vacio2"), y0 + 32, C_GRIS);
            return;
        }
        int filas = Math.max(1, (yAbajo - y0) / FILA_LISTA);
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, listas.size() - filas));
        long ahora = Util.getMeasuringTimeMs();
        if (pendienteBorrar >= 0 && ahora > pendienteHasta) pendienteBorrar = -1;

        for (int i = 0; i < filas; i++) {
            int idx = scroll + i;
            if (idx >= listas.size()) break;
            ListasPayload.ListaVista l = listas.get(idx);
            float t = suave((ahora - cambioVista - i * 35L) / 220f);
            int dx = (int) ((1 - t) * 20);
            int ry = y0 + i * FILA_LISTA;
            int rx1 = x1 + dx, rx2 = x2 + dx;
            boolean encima = mx >= rx1 && mx < rx2 - 16 && my >= ry && my < ry + FILA_LISTA - 3 && cierre < 0;
            redondeado(ctx, rx1, ry, rx2, ry + FILA_LISTA - 3, 5, encima ? C_TARJETA_ENCIMA : C_TARJETA);
            if (encima) ctx.fill(rx1, ry + 5, rx1 + 2, ry + FILA_LISTA - 8, C_ACENTO);

            int total = l.entradas().size(), listas_ = l.completas();
            boolean terminada = total > 0 && listas_ == total;
            Text nombre = Text.literal(textRenderer.trimToWidth(l.nombre(), rx2 - rx1 - 40));
            if (terminada) nombre = nombre.copy().formatted(Formatting.STRIKETHROUGH);
            ctx.drawText(textRenderer, nombre, rx1 + 8, ry + 4, terminada ? C_GRIS : C_TEXTO, false);
            Text sub = (total == 0 ? Text.translatable("redcofres.listas.sin_materiales")
                    : Text.translatable("redcofres.listas.progreso", listas_, total)).copy();
            if (l.fuente() != 0) {
                ((net.minecraft.text.MutableText) sub).append(" · ").append(Text.translatable(
                        l.fuente() == 1 ? "redcofres.fuente.inventario" : "redcofres.fuente.cofres"));
            }
            ctx.drawText(textRenderer, sub, rx1 + 8, ry + 14, terminada ? C_VERDE : C_GRIS, false);
            barra(ctx, rx1 + 8, ry + 24, rx2 - 22, ry + 27, total == 0 ? 0 : (float) listas_ / total, 0xFF0F1622, terminada ? C_VERDE : C_ACENTO);
            zonas.add(new Zona(rx1, ry, rx2 - 18, ry + FILA_LISTA - 3, () -> irA(Vista.DETALLE, idx)));

            // Borrar (pide confirmar)
            boolean confirmar = pendienteBorrar == idx;
            boton(ctx, rx2 - 16, ry + 4, 12, 12, Text.literal(confirmar ? "!" : "✕"), mx, my,
                    confirmar ? C_ROJO : 0xFF2C3E52, confirmar ? C_TEXTO : C_GRIS, () -> {
                        if (pendienteBorrar == idx) {
                            enviar(ListasAccionPayload.BORRAR_LISTA, idx, -1, 0, "", ItemStack.EMPTY);
                            pendienteBorrar = -1;
                            sonido(SoundEvents.BLOCK_NOTE_BLOCK_BASS, 0.8f);
                        } else {
                            pendienteBorrar = idx;
                            pendienteHasta = Util.getMeasuringTimeMs() + 3000;
                            mostrarAviso("redcofres.listas.confirmar_borrar");
                        }
                    });
        }
    }

    private void crearLista() {
        String nombre = campoNombre.getText().trim();
        if (nombre.isEmpty()) return;
        enviar(ListasAccionPayload.CREAR, -1, -1, 0, nombre, ItemStack.EMPTY);
        creando = false;
        setFocused(null);
        sonido(SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 1.6f);
    }

    // ---------------------------------------------------------------- vista: una lista

    private void vistaDetalle(DrawContext ctx, int mx, int my) {
        if (listaActual < 0 || listaActual >= DatosListas.listas.size()) {
            irA(Vista.LISTAS, -1);
            return;
        }
        ListasPayload.ListaVista l = DatosListas.listas.get(listaActual);
        boton(ctx, x1, yTop - 1, 16, 14, Text.literal("‹"), mx, my, 0xFF2C3E52, C_TEXTO, () -> irA(Vista.LISTAS, -1));
        titulo(ctx, Text.literal(l.nombre()), x1 + 22, yTop);

        int total = l.entradas().size(), hechos = l.completas();
        String cuenta = hechos + "/" + total;
        int y = yTop + 18;
        barra(ctx, x1, y + 2, x2 - textRenderer.getWidth(cuenta) - 6, y + 6, total == 0 ? 0 : (float) hechos / total,
                0xFF0F1622, total > 0 && hechos == total ? C_VERDE : C_ACENTO);
        ctx.drawText(textRenderer, cuenta, x2 - textRenderer.getWidth(cuenta), y, C_GRIS, false);
        // Qué cuenta como "lo tengo": Todo | Inventario | Cofres
        String[] claves = {"redcofres.fuente.todo", "redcofres.fuente.inventario", "redcofres.fuente.cofres"};
        int anchoSeg = (x2 - x1) / 3;
        redondeado(ctx, x1, y + 11, x2, y + 25, 6, 0xFF0F1622);
        for (int k = 0; k < 3; k++) {
            int fuente = k;
            int bx1 = x1 + k * anchoSeg + 1, bx2 = (k == 2 ? x2 : x1 + (k + 1) * anchoSeg) - 1;
            boolean activa = l.fuente() == k;
            boolean encimaSeg = mx >= bx1 && mx < bx2 && my >= y + 12 && my < y + 24 && cierre < 0;
            if (activa) redondeado(ctx, bx1, y + 12, bx2, y + 24, 5, C_ACENTO);
            else if (encimaSeg) redondeado(ctx, bx1, y + 12, bx2, y + 24, 5, 0xFF24344A);
            Text tk = Text.translatable(claves[k]);
            ctx.drawText(textRenderer, tk, (bx1 + bx2) / 2 - textRenderer.getWidth(tk) / 2, y + 14, activa ? 0xFF1A1A1A : C_GRIS, false);
            if (!activa) zonas.add(new Zona(bx1, y + 12, bx2, y + 24, () -> {
                enviar(ListasAccionPayload.FUENTE, listaActual, -1, fuente, "", ItemStack.EMPTY);
                animY.clear();
                sonido(SoundEvents.UI_BUTTON_CLICK, 1.4f);
            }));
        }

        boton(ctx, x1, y + 29, x2 - x1, 16, Text.translatable("redcofres.listas.agregar"), mx, my, 0xFF2C3E52, C_TEXTO,
                () -> irA(Vista.AGREGAR, listaActual));

        int y0 = y + 50;
        if (l.entradas().isEmpty()) {
            centrado(ctx, Text.translatable("redcofres.listas.vacia"), y0 + 16, C_GRIS);
            return;
        }

        // Orden: primero lo que falta, al final lo completo (manteniendo el orden original)
        List<Integer> orden = new ArrayList<>();
        for (int i = 0; i < total; i++) if (!l.entradas().get(i).completa()) orden.add(i);
        for (int i = 0; i < total; i++) if (l.entradas().get(i).completa()) orden.add(i);

        int filas = Math.max(1, (yAbajo - y0) / FILA_ENTRADA);
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, orden.size() - filas));
        long ahora = Util.getMeasuringTimeMs();

        ctx.enableScissor(sx1, y0 - 1 + off, sx2, yAbajo + off);
        for (int pos = 0; pos < orden.size(); pos++) {
            int idx = orden.get(pos);
            ListasPayload.EntradaVista e = l.entradas().get(idx);

            // Cada fila se desliza hacia su nuevo lugar (así se ve cómo baja lo completado)
            float destino = y0 + (pos - scroll) * FILA_ENTRADA;
            float actual = animY.getOrDefault(idx, destino);
            actual += (destino - actual) * 0.22f;
            if (Math.abs(destino - actual) < 0.5f) actual = destino;
            animY.put(idx, actual);
            int ry = Math.round(actual);
            if (ry + FILA_ENTRADA < y0 || ry > yAbajo) continue;

            float t = suave((ahora - cambioVista - pos * 30L) / 220f);
            int dx = (int) ((1 - t) * 20);
            int rx1 = x1 + dx, rx2 = x2 + dx;
            boolean completa = e.completa();
            boolean encima = mx >= rx1 && mx < rx2 && my >= ry && my < ry + FILA_ENTRADA - 2 && my >= y0 && my < yAbajo && cierre < 0;
            redondeado(ctx, rx1, ry, rx2, ry + FILA_ENTRADA - 2, 4, completa ? 0xFF121A24 : (encima ? C_TARJETA_ENCIMA : C_TARJETA));

            boolean visible = ry >= y0 - 2 && ry + FILA_ENTRADA - 2 <= yAbajo + 2;

            // Casilla de tachar
            int cbx = rx1 + 4, cby = ry + 6;
            redondeado(ctx, cbx, cby, cbx + 11, cby + 11, 3, completa ? C_VERDE : 0xFF3A4A5E);
            if (!completa) redondeado(ctx, cbx + 1, cby + 1, cbx + 10, cby + 10, 2, 0xFF0F1622);
            else ctx.drawText(textRenderer, "✔", cbx + 2, cby + 2, 0xFF0B1A10, false);
            if (visible) zonas.add(new Zona(cbx - 2, cby - 2, cbx + 13, cby + 13, () -> {
                enviar(ListasAccionPayload.TACHAR, listaActual, idx, 0, "", ItemStack.EMPTY);
                sonido(SoundEvents.BLOCK_NOTE_BLOCK_HAT, e.manual() ? 1.0f : 1.6f);
            }));

            // Ícono y nombre
            ctx.drawItem(e.item(), rx1 + 19, ry + 3);
            String cuentaE = Math.min(e.tengo(), 999999) + "/" + e.cantidad();
            int anchoCuenta = textRenderer.getWidth(cuentaE);
            int maxNombre = rx2 - 6 - anchoCuenta - (rx1 + 39) - 6;
            Text nombre = Text.literal(textRenderer.trimToWidth(e.item().getName().getString(), Math.max(20, maxNombre)));
            if (completa) nombre = nombre.copy().formatted(Formatting.STRIKETHROUGH);
            ctx.drawText(textRenderer, nombre, rx1 + 39, ry + 3, completa ? 0xFF6A7688 : C_TEXTO, false);
            int colorCuenta = completa ? C_VERDE : (e.tengo() > 0 ? C_ACENTO : C_GRIS);
            ctx.drawText(textRenderer, cuentaE, rx2 - 6 - anchoCuenta, ry + 3, colorCuenta, false);

            if (encima && !completa) {
                // Controles: menos, más, quitar
                int bx = rx2 - 46;
                boton(ctx, bx, ry + 12, 12, 10, Text.literal("-"), mx, my, 0xFF2C3E52, C_TEXTO,
                        () -> enviar(ListasAccionPayload.CANTIDAD, listaActual, idx, e.cantidad() - paso(), "", ItemStack.EMPTY));
                boton(ctx, bx + 14, ry + 12, 12, 10, Text.literal("+"), mx, my, 0xFF2C3E52, C_TEXTO,
                        () -> enviar(ListasAccionPayload.CANTIDAD, listaActual, idx, e.cantidad() + paso(), "", ItemStack.EMPTY));
                boton(ctx, bx + 30, ry + 12, 12, 10, Text.literal("✕"), mx, my, 0xFF4A2A2A, C_ROJO, () -> {
                    enviar(ListasAccionPayload.QUITAR, listaActual, idx, 0, "", ItemStack.EMPTY);
                    animY.clear();
                });
                barra(ctx, rx1 + 39, ry + 15, bx - 6, ry + 18, (float) e.tengo() / e.cantidad(), 0xFF0F1622, C_ACENTO);
            } else {
                barra(ctx, rx1 + 39, ry + 15, rx2 - 6, ry + 18, completa ? 1 : (float) e.tengo() / e.cantidad(),
                        0xFF0F1622, completa ? 0xFF2E6B40 : C_ACENTO);
            }
            if (completa) {
                // La raya por la mitad
                ctx.fill(rx1 + 17, ry + 11, rx2 - 4, ry + 12, 0xB0C8D0DC);
            }
            // Clic en el material: marca el cofre donde está
            if (visible) zonas.add(new Zona(rx1 + 17, ry, rx2 - 50, ry + FILA_ENTRADA - 2, () -> marcarCofre(e.item())));
            if (encima && mx >= rx1 + 19 && mx < rx1 + 35) tooltip = e.item();
        }
        ctx.disableScissor();
    }

    private static int paso() {
        return hasShiftDown() ? 64 : (hasControlDown() ? 16 : 1);
    }

    private void marcarCofre(ItemStack item) {
        if (client == null || client.player == null || client.world == null) return;
        String dim = client.world.getRegistryKey().getValue().toString();
        BlockPos yo = client.player.getBlockPos();
        Resultado mejor = null;
        for (Resultado r : DatosCliente.resultados) {
            if (!r.item().isOf(item.getItem()) || !r.dimension().equals(dim)) continue;
            if (mejor == null || r.pos().getSquaredDistance(yo) < mejor.pos().getSquaredDistance(yo)) mejor = r;
        }
        if (mejor == null) {
            mostrarAviso("redcofres.listas.no_en_cofres");
            sonido(SoundEvents.BLOCK_NOTE_BLOCK_BASS, 0.7f);
            return;
        }
        Resaltador.marcar(mejor);
        String lugar = mejor.pos().getX() + ", " + mejor.pos().getY() + ", " + mejor.pos().getZ();
        client.player.sendMessage(Text.translatable("redcofres.marcado", mejor.item().getName(), lugar).formatted(Formatting.GOLD), true);
        sonido(SoundEvents.BLOCK_NOTE_BLOCK_PLING, 1.6f);
        cierre = Util.getMeasuringTimeMs() + 200;
    }

    // ---------------------------------------------------------------- vista: agregar material

    private void vistaAgregar(DrawContext ctx, int mx, int my) {
        boton(ctx, x1, yTop - 1, 16, 14, Text.literal("‹"), mx, my, 0xFF2C3E52, C_TEXTO, () -> irA(Vista.DETALLE, listaActual));
        titulo(ctx, Text.translatable("redcofres.listas.agregar_titulo"), x1 + 22, yTop);

        int y = yTop + 18;
        boolean foco = campoBuscar.isFocused();
        redondeado(ctx, x1 - 1, y - 1, x2 + 1, y + 17, 6, foco ? C_ACENTO : 0xFF2E3D52);
        redondeado(ctx, x1, y, x2, y + 16, 5, C_CAMPO);
        ctx.drawBorder(x1 + 6, y + 4, 6, 6, C_GRIS);
        ctx.fill(x1 + 11, y + 10, x1 + 13, y + 12, C_GRIS);
        colocar(campoBuscar, x1 + 18, y + 4, x2 - x1 - 24);

        int gy = y + 22;
        int abajoGrilla = elegido.isEmpty() ? yAbajo : yAbajo - 44;
        int cols = Math.max(1, (x2 - x1) / CELDA);
        int filas = Math.max(1, (abajoGrilla - gy) / CELDA);
        int totalFilas = (itemsFiltrados.size() + cols - 1) / cols;
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, totalFilas - filas));
        int gx = x1 + ((x2 - x1) - cols * CELDA) / 2;

        if (itemsFiltrados.isEmpty()) centrado(ctx, Text.translatable("redcofres.pantalla.sin_resultados"), gy + 16, C_GRIS);
        for (int f = 0; f < filas; f++) {
            for (int c = 0; c < cols; c++) {
                int idx = (scroll + f) * cols + c;
                if (idx >= itemsFiltrados.size()) break;
                ItemStack s = itemsFiltrados.get(idx);
                int cx = gx + c * CELDA, cy = gy + f * CELDA;
                boolean sel = !elegido.isEmpty() && elegido.isOf(s.getItem());
                boolean encima = mx >= cx && mx < cx + CELDA && my >= cy && my < cy + CELDA && cierre < 0;
                redondeado(ctx, cx, cy, cx + CELDA - 1, cy + CELDA - 1, 3, sel ? C_ACENTO : (encima ? C_TARJETA_ENCIMA : C_TARJETA));
                ctx.drawItem(s, cx + 1, cy + 1);
                if (encima) tooltip = s;
                zonas.add(new Zona(cx, cy, cx + CELDA, cy + CELDA, () -> {
                    elegido = s.copy();
                    campoCantidad.setText("1");
                    setFocused(campoCantidad);
                    campoCantidad.setFocused(true);
                    sonido(SoundEvents.UI_BUTTON_CLICK, 1.8f);
                }));
            }
        }

        if (!elegido.isEmpty()) {
            int py = yAbajo - 40;
            redondeado(ctx, x1, py, x2, yAbajo, 6, 0xFF1E2B3A);
            ctx.drawItem(elegido, x1 + 4, py + 3);
            ctx.drawText(textRenderer, textRenderer.trimToWidth(elegido.getName().getString(), x2 - x1 - 30), x1 + 24, py + 7, C_TEXTO, false);
            int fy = py + 22;
            boolean focoC = campoCantidad.isFocused();
            redondeado(ctx, x1 + 4, fy - 1, x1 + 46, fy + 14, 4, focoC ? C_ACENTO : 0xFF2E3D52);
            redondeado(ctx, x1 + 5, fy, x1 + 45, fy + 13, 3, C_CAMPO);
            colocar(campoCantidad, x1 + 9, fy + 3, 34);
            int bx = x1 + 50;
            for (int n : new int[]{1, 16, 64}) {
                bx += boton(ctx, bx, fy, 0, 13, Text.literal("+" + n), mx, my, 0xFF2C3E52, C_TEXTO, () -> {
                    int actual = cantidadEscrita();
                    campoCantidad.setText(String.valueOf(Math.min(99999, actual + n)));
                }) + 3;
            }
            int anchoAgregar = textRenderer.getWidth(Text.translatable("redcofres.listas.boton_agregar")) + 14;
            boton(ctx, x2 - 4 - anchoAgregar, fy, anchoAgregar, 13, Text.translatable("redcofres.listas.boton_agregar"), mx, my,
                    C_ACENTO, 0xFF1A1A1A, this::agregarElegido);
        }
    }

    private int cantidadEscrita() {
        try {
            return Math.max(0, Integer.parseInt(campoCantidad.getText()));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private void agregarElegido() {
        if (elegido.isEmpty()) return;
        int n = Math.max(1, cantidadEscrita());
        enviar(ListasAccionPayload.AGREGAR, listaActual, -1, n, "", elegido);
        mostrarAviso("redcofres.listas.agregado", n, elegido.getName().getString());
        sonido(SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 1.6f);
        elegido = ItemStack.EMPTY;
        setFocused(campoBuscar);
        campoBuscar.setFocused(true);
    }

    // ---------------------------------------------------------------- utilidades

    private void colocar(TextFieldWidget c, int x, int y, int ancho) {
        c.visible = true;
        c.setX(x);
        c.setY(y + off);
        c.setWidth(Math.max(10, ancho));
    }

    private void centrado(DrawContext ctx, Text t, int y, int color) {
        ctx.drawText(textRenderer, t, (sx1 + sx2) / 2 - textRenderer.getWidth(t) / 2, y, color, false);
    }

    // ================================================================ entrada

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (cierre >= 0) return true;
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        double my = mouseY - off;
        for (int i = zonas.size() - 1; i >= 0; i--) {
            Zona z = zonas.get(i);
            if (mouseX >= z.x1() && mouseX < z.x2() && my >= z.y1() && my < z.y2()) {
                z.accion().run();
                return true;
            }
        }
        setFocused(null);
        if (mouseX < fx1 || mouseX > fx2 || mouseY < fy1 || mouseY > fy2) {
            close();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean enter = keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER;
        if (enter && vista == Vista.LISTAS && creando) {
            crearLista();
            return true;
        }
        if (enter && vista == Vista.AGREGAR && !elegido.isEmpty()) {
            agregarElegido();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && vista != Vista.LISTAS) {
            irA(vista == Vista.AGREGAR ? Vista.DETALLE : Vista.LISTAS, vista == Vista.AGREGAR ? listaActual : -1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll = Math.max(0, scroll - (int) Math.signum(verticalAmount));
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
