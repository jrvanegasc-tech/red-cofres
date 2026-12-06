package com.jairo.redcofres.cliente;

import com.jairo.redcofres.mixin.HandledScreenAccessor;
import net.minecraft.block.ChestBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.math.BlockPos;

/**
 * Cuando abres el cofre marcado: ilumina las casillas del ítem buscado
 * y quita la marca en cuanto sacas ese ítem.
 */
public final class CasillaResaltada {
    /** Último bloque al que el jugador le dio clic derecho (para saber qué cofre abrió). */
    public static BlockPos ultimoBloque;

    private static Screen pantallaMarcada;
    private static int maxVisto;

    private CasillaResaltada() {}

    /** Se llama cuando se abre cualquier pantalla. */
    public static void alAbrir(Screen pantalla) {
        pantallaMarcada = null;
        maxVisto = 0;
        if (!(pantalla instanceof HandledScreen<?>) || !Resaltador.activo() || ultimoBloque == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !mc.world.getRegistryKey().getValue().toString().equals(Resaltador.dimension())) return;

        BlockPos marcado = Resaltador.pos();
        boolean mismo = ultimoBloque.equals(marcado);
        // En un cofre doble pudiste abrir por la otra mitad.
        boolean otraMitad = ultimoBloque.getManhattanDistance(marcado) == 1
                && ultimoBloque.getY() == marcado.getY()
                && mc.world.getBlockState(ultimoBloque).getBlock() instanceof ChestBlock
                && mc.world.getBlockState(marcado).getBlock() instanceof ChestBlock;
        if (mismo || otraMitad) {
            pantallaMarcada = pantalla;
        }
    }

    /** Cada tick: revisa si ya sacaste el ítem. */
    public static void tick(MinecraftClient mc) {
        if (pantallaMarcada == null) return;
        if (mc.currentScreen != pantallaMarcada || !Resaltador.activo()) {
            pantallaMarcada = null;
            return;
        }
        HandledScreen<?> hs = (HandledScreen<?>) pantallaMarcada;
        int cantidad = contarEnCofre(hs);
        boolean enCursor = Resaltador.cantidadEn(hs.getScreenHandler().getCursorStack()) > 0;
        if (enCursor || cantidad < maxVisto) {
            Resaltador.limpiar(); // lo agarraste: se quita la marca
            pantallaMarcada = null;
            return;
        }
        maxVisto = Math.max(maxVisto, cantidad);
    }

    /** Dibuja el brillo encima de las casillas que tienen el ítem. */
    public static void dibujar(Screen pantalla, DrawContext ctx) {
        if (pantalla != pantallaMarcada || !Resaltador.activo()) return;
        HandledScreen<?> hs = (HandledScreen<?>) pantalla;
        HandledScreenAccessor acc = (HandledScreenAccessor) hs;
        float pulso = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 180.0);
        int alfa = (int) (70 + 90 * pulso);
        int relleno = (alfa << 24) | 0xFFC828;

        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 250); // por encima de los ítems
        for (Slot slot : hs.getScreenHandler().slots) {
            if (slot.inventory instanceof PlayerInventory) continue;
            if (Resaltador.cantidadEn(slot.getStack()) <= 0) continue;
            int x = acc.redcofres$getX() + slot.x, y = acc.redcofres$getY() + slot.y;
            ctx.fill(x, y, x + 16, y + 16, relleno);
            ctx.drawBorder(x - 1, y - 1, 18, 18, 0xFFFFC828);
        }
        ctx.getMatrices().pop();
    }

    private static int contarEnCofre(HandledScreen<?> hs) {
        int total = 0;
        for (Slot slot : hs.getScreenHandler().slots) {
            if (slot.inventory instanceof PlayerInventory) continue;
            total += Resaltador.cantidadEn(slot.getStack());
        }
        return total;
    }
}
