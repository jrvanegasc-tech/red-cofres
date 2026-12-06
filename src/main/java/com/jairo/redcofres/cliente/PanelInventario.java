package com.jairo.redcofres.cliente;

import com.jairo.redcofres.RedCofres;
import com.jairo.redcofres.mixin.HandledScreenAccessor;
import com.jairo.redcofres.red.BuscarPayload;
import com.jairo.redcofres.red.Resultado;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Buscador a la derecha del inventario (tecla E), si llevas el celular encima. */
public final class PanelInventario {
    private static final int FILA = 20;
    private static final int ANCHO_MAX = 170;
    private static final int ANCHO_MIN = 100;

    private static String consulta = "";
    private static InventoryScreen pantalla;
    private static TextFieldWidget campo;
    private static List<Resultado> lista = new ArrayList<>();
    private static int scroll;
    private static int px, py, ancho, alto, inicioLista, filas;
    private static boolean visible;

    private PanelInventario() {}

    public static void alAbrir(MinecraftClient mc, Screen s) {
        pantalla = null;
        campo = null;
        if (!(s instanceof InventoryScreen inv) || mc.player == null || !tieneCelular(mc.player)) return;
        pantalla = inv;

        campo = new TextFieldWidget(mc.textRenderer, 0, 0, 100, 14, Text.translatable("redcofres.pantalla.buscar"));
        campo.setPlaceholder(Text.translatable("redcofres.pantalla.buscar").formatted(Formatting.DARK_GRAY));
        campo.setMaxLength(40);
        campo.setText(consulta);
        campo.setChangedListener(t -> {
            consulta = t;
            scroll = 0;
            filtrar(mc);
        });
        Screens.getButtons(s).add(campo);

        ScreenEvents.afterRender(s).register((sc, ctx, mx, my, delta) -> dibujar(mc, ctx, mx, my, delta));
        ScreenMouseEvents.allowMouseClick(s).register((sc, mx, my, boton) -> !clic(mc, sc, mx, my));
        ScreenMouseEvents.allowMouseScroll(s).register((sc, mx, my, h, v) -> !rueda(mx, my, v));
        // Mientras escribes, las teclas (como la E) no cierran el inventario.
        ScreenKeyboardEvents.allowKeyPress(s).register((sc, tecla, scan, mods) -> {
            if (campo != null && campo.isFocused() && tecla != GLFW.GLFW_KEY_ESCAPE) {
                campo.keyPressed(tecla, scan, mods);
                return false;
            }
            return true;
        });

        DatosCliente.reiniciar();
        ClientPlayNetworking.send(BuscarPayload.INSTANCE);
        filtrar(mc);
    }

    public static void datosRecibidos(MinecraftClient mc) {
        if (pantalla != null) filtrar(mc);
    }

    private static void filtrar(MinecraftClient mc) {
        BlockPos yo = mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
        lista = DatosCliente.filtrar(consulta, yo);
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, lista.size() - Math.max(1, filas)));
    }

    /** Ubica el panel al lado de la ventana (se mueve si abres el libro de recetas). */
    private static void ubicar(MinecraftClient mc) {
        HandledScreenAccessor acc = (HandledScreenAccessor) pantalla;
        px = acc.redcofres$getX() + acc.redcofres$getAncho() + 4;
        py = acc.redcofres$getY();
        ancho = Math.min(ANCHO_MAX, pantalla.width - px - 4);
        alto = acc.redcofres$getAlto();
        inicioLista = py + 32;
        filas = Math.max(1, (alto - 34) / FILA);
        visible = ancho >= ANCHO_MIN;
        campo.visible = visible;
        campo.setX(px + 4);
        campo.setY(py + 14);
        campo.setWidth(ancho - 8);
    }

    private static void dibujar(MinecraftClient mc, DrawContext ctx, int mx, int my, float delta) {
        if (pantalla == null || campo == null) return;
        ubicar(mc);
        if (!visible) return;

        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 300);
        ctx.fill(px, py, px + ancho, py + alto, 0xE0101418);
        ctx.drawBorder(px, py, ancho, alto, 0xFF3A4A5A);
        ctx.drawTextWithShadow(mc.textRenderer, Text.translatable("redcofres.panel.titulo"), px + 5, py + 4, 0xFFC828);
        campo.render(ctx, mx, my, delta);

        if (!DatosCliente.recibido) {
            ctx.drawTextWithShadow(mc.textRenderer, Text.translatable("redcofres.pantalla.cargando"), px + 5, inicioLista + 4, 0xAAAAAA);
        } else if (lista.isEmpty()) {
            Text msj = (DatosCliente.pcsOk + DatosCliente.pcsGuardados + DatosCliente.pcsSinDatos + DatosCliente.pcsPerdidos) == 0
                    ? Text.translatable("redcofres.panel.sin_pcs")
                    : Text.translatable("redcofres.pantalla.sin_resultados");
            ctx.drawTextWrapped(mc.textRenderer, msj, px + 5, inicioLista + 4, ancho - 10, 0xAAAAAA);
        }

        BlockPos yo = mc.player.getBlockPos();
        int anchoTexto = ancho - 28;
        for (int i = 0; i < filas; i++) {
            int idx = scroll + i;
            if (idx >= lista.size()) break;
            Resultado r = lista.get(idx);
            int y = inicioLista + i * FILA;
            boolean encima = mx >= px + 2 && mx < px + ancho - 2 && my >= y && my < y + FILA;
            ctx.fill(px + 2, y, px + ancho - 2, y + FILA - 1, encima ? 0x80FFC828 : 0x40000000);
            ctx.drawItem(r.item(), px + 4, y + 1);

            String nombre = r.item().getName().getString() + " x" + r.cantidad();
            ctx.drawTextWithShadow(mc.textRenderer, mc.textRenderer.trimToWidth(nombre, anchoTexto), px + 23, y + 1, 0xFFFFFF);
            String lugar = DatosCliente.donde(r).getString() + " · " + (int) Math.sqrt(r.pos().getSquaredDistance(yo)) + " m";
            ctx.drawTextWithShadow(mc.textRenderer, mc.textRenderer.trimToWidth(lugar, anchoTexto), px + 23, y + 10, 0x909090);
        }

        if (lista.size() > filas) {
            int altoTotal = filas * FILA;
            int altoBarra = Math.max(8, altoTotal * filas / lista.size());
            int maxScroll = lista.size() - filas;
            int yBarra = inicioLista + (altoTotal - altoBarra) * scroll / maxScroll;
            ctx.fill(px + ancho - 3, yBarra, px + ancho - 1, yBarra + altoBarra, 0xFFFFC828);
        }
        ctx.getMatrices().pop();
    }

    /** Devuelve true si el clic fue dentro del panel (y lo maneja). */
    private static boolean clic(MinecraftClient mc, Screen sc, double mx, double my) {
        if (pantalla == null || campo == null || !visible) return false;
        boolean enCampo = campo.isMouseOver(mx, my);
        if (!enCampo && campo.isFocused()) {
            campo.setFocused(false); // al hacer clic fuera, la E vuelve a cerrar el inventario
            sc.setFocused(null);
        }
        if (mx < px || mx >= px + ancho || my < py || my >= py + alto) return false;
        if (enCampo) return false; // que lo maneje el campo de texto
        if (my >= inicioLista) {
            int fila = (int) ((my - inicioLista) / FILA);
            int idx = scroll + fila;
            if (fila < filas && idx < lista.size()) {
                Resultado r = lista.get(idx);
                Resaltador.marcar(r);
                String lugar = r.pos().getX() + ", " + r.pos().getY() + ", " + r.pos().getZ();
                mc.player.sendMessage(Text.translatable("redcofres.marcado", r.item().getName(), lugar).formatted(Formatting.GOLD), true);
            }
        }
        return true;
    }

    private static boolean rueda(double mx, double my, double v) {
        if (pantalla == null || !visible) return false;
        if (mx < px || mx >= px + ancho || my < py || my >= py + alto) return false;
        scroll = MathHelper.clamp(scroll - (int) Math.signum(v), 0, Math.max(0, lista.size() - filas));
        return true;
    }

    private static boolean tieneCelular(PlayerEntity jugador) {
        for (int i = 0; i < jugador.getInventory().size(); i++) {
            if (jugador.getInventory().getStack(i).isOf(RedCofres.CELULAR)) return true;
        }
        return false;
    }
}
