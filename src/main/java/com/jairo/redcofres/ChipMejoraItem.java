package com.jairo.redcofres;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;

/**
 * Chip de mejora.
 * - Clic derecho a un PC: sube su nivel (más área).
 * - Celular en una mano y chip en la otra, clic derecho al aire: sube el nivel del celular (más PCs).
 */
public class ChipMejoraItem extends Item {
    public ChipMejoraItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        World world = ctx.getWorld();
        BlockPos pos = PcRegistroBlock.base(world, ctx.getBlockPos());
        if (pos == null) return ActionResult.PASS;
        BlockState state = world.getBlockState(pos);
        PlayerEntity jugador = ctx.getPlayer();
        if (!world.isClient && jugador != null) {
            int nivel = state.get(PcRegistroBlock.NIVEL);
            if (nivel >= PcRegistroBlock.NIVEL_MAX) {
                jugador.sendMessage(Text.translatable("redcofres.chip.pc_max").formatted(Formatting.RED), true);
                return ActionResult.FAIL;
            }
            BlockState nuevo = state.with(PcRegistroBlock.NIVEL, nivel + 1);
            world.setBlockState(pos, nuevo);
            ctx.getStack().decrementUnlessCreative(1, jugador);
            int lado = PcRegistroBlock.lado(nuevo);
            jugador.sendMessage(Text.translatable("redcofres.chip.pc_mejorado", nivel + 1, lado, lado).formatted(Formatting.GREEN), true);
            world.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 0.6f, 1.4f);
            if (world instanceof ServerWorld sw) {
                Escaner.actualizar(sw, pos, nuevo);
                sw.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD,
                        pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 25, 0.4, 0.6, 0.4, 0.04);
                PcRegistroBlock.chispas(sw, pos, 15);
            }
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity jugador, Hand mano) {
        ItemStack chip = jugador.getStackInHand(mano);
        ItemStack otra = jugador.getStackInHand(mano == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
        if (!otra.isOf(RedCofres.CELULAR)) {
            if (!world.isClient) {
                jugador.sendMessage(Text.translatable("redcofres.chip.ayuda").formatted(Formatting.YELLOW), true);
            }
            return TypedActionResult.fail(chip);
        }
        if (!world.isClient) {
            int nivel = CelularItem.nivel(otra);
            if (nivel >= CelularItem.NIVEL_MAX) {
                jugador.sendMessage(Text.translatable("redcofres.chip.celular_max").formatted(Formatting.RED), true);
                return TypedActionResult.fail(chip);
            }
            otra.set(RedCofres.NIVEL_CELULAR, nivel + 1);
            chip.decrementUnlessCreative(1, jugador);
            jugador.sendMessage(Text.translatable("redcofres.chip.celular_mejorado", nivel + 1, CelularItem.maxPcs(otra)).formatted(Formatting.GREEN), true);
            world.playSound(null, jugador.getBlockPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.6f, 1.6f);
        }
        return TypedActionResult.success(chip, world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("redcofres.chip.tooltip1").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("redcofres.chip.tooltip2").formatted(Formatting.GRAY));
    }
}
