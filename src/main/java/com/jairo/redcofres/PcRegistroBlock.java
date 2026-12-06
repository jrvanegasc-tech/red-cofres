package com.jairo.redcofres;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

/**
 * El PC de registro: un kiosco de 2 bloques de alto. La mitad de abajo es "el PC"
 * (guarda la posición, escanea y se vincula); la de arriba es la pantalla.
 */
public class PcRegistroBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final IntProperty NIVEL = IntProperty.of("nivel", 1, 4);
    public static final EnumProperty<DoubleBlockHalf> HALF = Properties.DOUBLE_BLOCK_HALF;
    public static final int NIVEL_MAX = 4;
    /** Lado del área cubierta por nivel (bloques). */
    private static final int[] LADO = {16, 32, 64, 100};
    /** Cada cuánto el PC se actualiza solo (ticks; 200 = 10 segundos). */
    private static final int INTERVALO = 200;

    private static final VoxelShape FORMA_ABAJO = VoxelShapes.union(
            Block.createCuboidShape(2, 0, 2, 14, 1, 15),
            Block.createCuboidShape(4.5, 1, 6, 11.5, 16, 12.5));
    private static final VoxelShape FORMA_ARRIBA = Block.createCuboidShape(1, 0, 1, 15, 15.5, 14);

    public PcRegistroBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState()
                .with(FACING, Direction.NORTH).with(NIVEL, 1).with(HALF, DoubleBlockHalf.LOWER));
    }

    public static int lado(BlockState state) {
        return LADO[state.get(NIVEL) - 1];
    }

    public static int radio(BlockState state) {
        return lado(state) / 2;
    }

    /** Posición de la mitad de abajo (la que cuenta como PC), o null si ahí no hay PC. */
    @Nullable
    public static BlockPos base(BlockView world, BlockPos pos) {
        BlockState st = world.getBlockState(pos);
        if (!st.isOf(RedCofres.PC_REGISTRO)) return null;
        if (st.get(HALF) == DoubleBlockHalf.LOWER) return pos;
        BlockPos abajo = pos.down();
        return world.getBlockState(abajo).isOf(RedCofres.PC_REGISTRO) ? abajo : null;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, NIVEL, HALF);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(HALF) == DoubleBlockHalf.LOWER ? FORMA_ABAJO : FORMA_ARRIBA;
    }

    // ---------- Colocar y romper (2 bloques) ----------

    @Override
    @Nullable
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        BlockPos pos = ctx.getBlockPos();
        World world = ctx.getWorld();
        if (pos.getY() < world.getTopY() - 1 && world.getBlockState(pos.up()).canReplace(ctx)) {
            return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
        }
        return null; // no hay espacio para la pantalla
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        world.setBlockState(pos.up(), state.with(HALF, DoubleBlockHalf.UPPER), Block.NOTIFY_ALL);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState,
                                                   WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        if (state.get(HALF) == DoubleBlockHalf.UPPER && direction == Direction.DOWN) {
            // La pantalla copia el nivel y la orientación de la parte de abajo; si la quitan, desaparece.
            return neighborState.isOf(this) && neighborState.get(HALF) == DoubleBlockHalf.LOWER
                    ? neighborState.with(HALF, DoubleBlockHalf.UPPER)
                    : Blocks.AIR.getDefaultState();
        }
        return super.getStateForNeighborUpdate(state, direction, neighborState, world, pos, neighborPos);
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        if (state.get(HALF) == DoubleBlockHalf.UPPER) {
            BlockState abajo = world.getBlockState(pos.down());
            return abajo.isOf(this) && abajo.get(HALF) == DoubleBlockHalf.LOWER;
        }
        return super.canPlaceAt(state, world, pos);
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient && state.get(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos abajo = pos.down();
            BlockState estadoAbajo = world.getBlockState(abajo);
            if (estadoAbajo.isOf(this) && estadoAbajo.get(HALF) == DoubleBlockHalf.LOWER) {
                if (player.isCreative()) {
                    world.setBlockState(abajo, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.SKIP_DROPS);
                    world.syncWorldEvent(player, 2001, abajo, Block.getRawIdFromState(estadoAbajo));
                } else {
                    world.breakBlock(abajo, true, player); // suelta el PC (con su nivel)
                }
            }
        }
        return super.onBreak(world, pos, state, player);
    }

    // ---------- Uso ----------

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        ItemStack mano = player.getMainHandStack();
        if (mano.isOf(RedCofres.CELULAR) || mano.isOf(RedCofres.CHIP_MEJORA)) {
            return ActionResult.PASS; // el ítem hace su propia acción
        }
        BlockPos base = base(world, pos);
        if (base == null) return ActionResult.PASS;
        if (!world.isClient && world instanceof ServerWorld sw) {
            BlockState estado = world.getBlockState(base);
            int contenedores = Escaner.actualizar(sw, base, estado);
            programar(sw, base);
            int lado = lado(estado);
            if (player instanceof net.minecraft.server.network.ServerPlayerEntity sp) {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(sp,
                        new com.jairo.redcofres.red.AbrirPcPayload(estado.get(NIVEL), lado, contenedores));
            }
            chispas(sw, base, 6);
        }
        return ActionResult.success(world.isClient);
    }

    // ---------- Actualización automática ----------

    @Override
    protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (state.get(HALF) == DoubleBlockHalf.LOWER && world instanceof ServerWorld sw) programar(sw, pos);
    }

    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (state.get(HALF) != DoubleBlockHalf.LOWER) return;
        // PCs de versiones anteriores (1 bloque) o pantalla destruida: se repone la parte de arriba si hay espacio.
        BlockPos arriba = pos.up();
        BlockState estadoArriba = world.getBlockState(arriba);
        if (!estadoArriba.isOf(this) && (estadoArriba.isAir() || estadoArriba.isReplaceable())) {
            world.setBlockState(arriba, state.with(HALF, DoubleBlockHalf.UPPER), Block.NOTIFY_ALL);
        }
        Escaner.actualizar(world, pos, state); // guarda lo que hay para cuando estés lejos
        world.scheduleBlockTick(pos, this, INTERVALO);
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (state.get(HALF) == DoubleBlockHalf.LOWER && !newState.isOf(this) && world instanceof ServerWorld sw) {
            CacheRegistro.de(sw.getServer()).quitar(GlobalPos.create(sw.getRegistryKey(), pos));
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    // ---------- Animación de la pantalla (lado cliente) ----------

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (state.get(HALF) != DoubleBlockHalf.UPPER || random.nextInt(4) != 0) return;
        // Pequeños destellos que salen de la pantalla
        Direction frente = state.get(FACING);
        double x = pos.getX() + 0.5 + frente.getOffsetX() * 0.45 + (random.nextDouble() - 0.5) * 0.6;
        double y = pos.getY() + 0.45 + random.nextDouble() * 0.45;
        double z = pos.getZ() + 0.5 + frente.getOffsetZ() * 0.45 + (random.nextDouble() - 0.5) * 0.6;
        world.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, frente.getOffsetX() * 0.02, 0.01, frente.getOffsetZ() * 0.02);
    }

    public static void programar(ServerWorld world, BlockPos pos) {
        if (!world.getBlockTickScheduler().isQueued(pos, RedCofres.PC_REGISTRO)) {
            world.scheduleBlockTick(pos, RedCofres.PC_REGISTRO, 20);
        }
    }

    /** Chispas alrededor de la pantalla (vincular, mejorar, consultar). */
    public static void chispas(ServerWorld world, BlockPos base, int cantidad) {
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                base.getX() + 0.5, base.getY() + 1.6, base.getZ() + 0.5, cantidad, 0.35, 0.3, 0.35, 0.05);
    }
}
