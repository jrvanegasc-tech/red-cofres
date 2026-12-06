package com.jairo.redcofres;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** El celular: se vincula a PCs y abre el buscador. */
public class CelularItem extends Item {
    public static final int NIVEL_MAX = 3;
    /** PCs a los que se puede conectar según el nivel del celular. */
    private static final int[] PCS_POR_NIVEL = {1, 3, 5};

    public static int nivel(ItemStack celular) {
        return Math.max(1, Math.min(NIVEL_MAX, celular.getOrDefault(RedCofres.NIVEL_CELULAR, 1)));
    }

    public static int maxPcs(ItemStack celular) {
        return PCS_POR_NIVEL[nivel(celular) - 1];
    }

    /** Lo asigna el lado cliente; así el servidor nunca carga clases de pantallas. */
    public static Runnable abrirPantalla = () -> {};

    public CelularItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        World world = ctx.getWorld();
        BlockPos pos = PcRegistroBlock.base(world, ctx.getBlockPos());
        if (pos == null) {
            return ActionResult.PASS; // no es un PC: se comporta como clic normal (abre el buscador)
        }
        if (!world.isClient) {
            ItemStack celular = ctx.getStack();
            PlayerEntity jugador = ctx.getPlayer();
            GlobalPos pc = GlobalPos.create(world.getRegistryKey(), pos.toImmutable());
            List<GlobalPos> lista = new ArrayList<>(celular.getOrDefault(RedCofres.PCS_VINCULADOS, List.of()));

            if (lista.remove(pc)) {
                avisar(jugador, Text.translatable("redcofres.celular.desvinculado", texto(pos)).formatted(Formatting.YELLOW));
            } else if (lista.size() >= maxPcs(celular)) {
                avisar(jugador, Text.translatable("redcofres.celular.lleno", lista.size(), maxPcs(celular)).formatted(Formatting.RED));
                return ActionResult.FAIL;
            } else {
                lista.add(pc);
                avisar(jugador, Text.translatable("redcofres.celular.vinculado", texto(pos)).formatted(Formatting.GREEN));
                if (world instanceof net.minecraft.server.world.ServerWorld sw) {
                    PcRegistroBlock.chispas(sw, pos, 12);
                    world.playSound(null, pos, net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(),
                            net.minecraft.sound.SoundCategory.BLOCKS, 0.8f, 1.8f);
                }
            }
            celular.set(RedCofres.PCS_VINCULADOS, List.copyOf(lista));
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) {
            abrirPantalla.run();
        }
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        List<GlobalPos> lista = stack.getOrDefault(RedCofres.PCS_VINCULADOS, List.of());
        tooltip.add(Text.translatable("redcofres.celular.nivel", nivel(stack), NIVEL_MAX).formatted(Formatting.AQUA));
        tooltip.add(Text.translatable("redcofres.celular.capacidad", lista.size(), maxPcs(stack)).formatted(Formatting.GRAY));
        for (GlobalPos pc : lista) {
            tooltip.add(Text.literal(" • ").append(texto(pc.pos())).formatted(Formatting.DARK_AQUA));
        }
        if (lista.isEmpty()) {
            tooltip.add(Text.translatable("redcofres.celular.ayuda").formatted(Formatting.DARK_GRAY));
        }
    }

    private static Text texto(BlockPos p) {
        return Text.literal(p.getX() + ", " + p.getY() + ", " + p.getZ());
    }

    private static void avisar(PlayerEntity jugador, Text mensaje) {
        if (jugador != null) {
            jugador.sendMessage(mensaje, true);
        }
    }
}
