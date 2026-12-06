package com.jairo.redcofres.cliente;

import com.jairo.redcofres.red.Resultado;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/** Dibuja una caja que palpita sobre el cofre seleccionado, visible a través de las paredes. */
public final class Resaltador {
    /** Respaldo: si nunca sacas el ítem, la marca se quita sola a los 10 minutos. */
    private static final long DURACION_MS = 10 * 60_000;

    private static BlockPos pos;
    private static String dimension;
    private static ItemStack item = ItemStack.EMPTY;
    private static long hasta;

    private Resaltador() {}

    public static void marcar(Resultado r) {
        pos = r.pos();
        dimension = r.dimension();
        item = r.item().copy();
        hasta = System.currentTimeMillis() + DURACION_MS;
    }

    public static void limpiar() {
        pos = null;
        item = ItemStack.EMPTY;
    }

    public static boolean activo() {
        if (pos != null && System.currentTimeMillis() > hasta) limpiar();
        return pos != null;
    }

    public static BlockPos pos() {
        return pos;
    }

    public static String dimension() {
        return dimension;
    }

    /** ¿Este stack es el ítem que se buscó? */
    public static boolean esElItem(ItemStack s) {
        return !s.isEmpty() && !item.isEmpty() && ItemStack.areItemsAndComponentsEqual(s, item);
    }

    /** Cuántos del ítem buscado hay en este stack, contando dentro de shulkers y bolsas. */
    public static int cantidadEn(ItemStack s) {
        if (s.isEmpty() || item.isEmpty()) return 0;
        if (esElItem(s)) return s.getCount();
        int total = 0;
        ContainerComponent shulker = s.get(DataComponentTypes.CONTAINER);
        if (shulker != null) {
            for (ItemStack d : shulker.iterateNonEmpty()) if (esElItem(d)) total += d.getCount();
        }
        BundleContentsComponent bolsa = s.get(DataComponentTypes.BUNDLE_CONTENTS);
        if (bolsa != null) {
            for (ItemStack d : bolsa.iterate()) if (esElItem(d)) total += d.getCount();
        }
        return total;
    }

    public static void dibujar(WorldRenderContext ctx) {
        if (!activo()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !mc.world.getRegistryKey().getValue().toString().equals(dimension)) return;

        Vec3d cam = ctx.camera().getPos();
        // Fijamos nosotros la rotación de la cámara, sin depender de cómo la dejó el juego.
        // (Antes se aplicaba dos veces y la caja flotaba y se movía con la cámara.)
        Matrix4fStack vista = RenderSystem.getModelViewStack();
        vista.pushMatrix();
        vista.identity();
        vista.mul(ctx.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        Matrix4f m = new Matrix4f(); // los vértices ya van relativos a la cámara
        // Si es un cofre doble, la caja cubre las dos mitades.
        BlockPos desde = pos, hasta2 = pos;
        BlockState st = mc.world.getBlockState(pos);
        if (st.getBlock() instanceof ChestBlock && st.contains(ChestBlock.CHEST_TYPE)
                && st.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
            BlockPos otra = pos.offset(ChestBlock.getFacing(st));
            desde = new BlockPos(Math.min(pos.getX(), otra.getX()), pos.getY(), Math.min(pos.getZ(), otra.getZ()));
            hasta2 = new BlockPos(Math.max(pos.getX(), otra.getX()), pos.getY(), Math.max(pos.getZ(), otra.getZ()));
        }
        float e = 0.003f;
        float x1 = (float) (desde.getX() - cam.x) - e, y1 = (float) (desde.getY() - cam.y) - e, z1 = (float) (desde.getZ() - cam.z) - e;
        float x2 = (float) (hasta2.getX() + 1 - cam.x) + e, y2 = (float) (hasta2.getY() + 1 - cam.y) + e, z2 = (float) (hasta2.getZ() + 1 - cam.z) + e;

        float pulso = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 180.0);
        int r = 255, g = 200, b = 40; // amarillo
        int alfaCaras = (int) (35 + 55 * pulso);

        RenderSystem.disableDepthTest(); // esto es lo que permite verlo a través de las paredes
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        BufferBuilder caras = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        cara(caras, m, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, r, g, b, alfaCaras); // abajo
        cara(caras, m, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, r, g, b, alfaCaras); // arriba
        cara(caras, m, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, r, g, b, alfaCaras); // norte
        cara(caras, m, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, r, g, b, alfaCaras); // sur
        cara(caras, m, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, r, g, b, alfaCaras); // oeste
        cara(caras, m, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, r, g, b, alfaCaras); // este
        BufferRenderer.drawWithGlobalProgram(caras.end());

        BufferBuilder lineas = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        float[][] v = {
                {x1, y1, z1}, {x2, y1, z1}, {x2, y1, z2}, {x1, y1, z2},
                {x1, y2, z1}, {x2, y2, z1}, {x2, y2, z2}, {x1, y2, z2}};
        int[][] aristas = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] a : aristas) {
            lineas.vertex(m, v[a[0]][0], v[a[0]][1], v[a[0]][2]).color(r, g, b, 255);
            lineas.vertex(m, v[a[1]][0], v[a[1]][1], v[a[1]][2]).color(r, g, b, 255);
        }
        // Columna vertical para encontrarlo de lejos
        float cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
        lineas.vertex(m, cx, y2, cz).color(r, g, b, 255);
        lineas.vertex(m, cx, y2 + 6, cz).color(r, g, b, 0);
        BufferRenderer.drawWithGlobalProgram(lineas.end());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();

        vista.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static void cara(BufferBuilder b, Matrix4f m,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             int r, int g, int bl, int a) {
        b.vertex(m, ax, ay, az).color(r, g, bl, a);
        b.vertex(m, bx, by, bz).color(r, g, bl, a);
        b.vertex(m, cx, cy, cz).color(r, g, bl, a);
        b.vertex(m, dx, dy, dz).color(r, g, bl, a);
    }
}
