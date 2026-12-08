package cr.mundoamigos.mundobros;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;

/**
 * Colocación fácil de Litematica en el servidor (protocolo v3, igual que Servux).
 * El cliente esconde la orientación del bloque en la coordenada X del clic:
 * x = bloque + 2 + valor. Aquí se lee ese valor y se arma el bloque igual al plano.
 * Un clic normal siempre cae entre 0 y 1, así que a los demás no les cambia nada.
 */
public final class Colocar {
    private Colocar() {}

    private static final Set<Property<?>> PERMITIDAS = Set.of(
            BlockStateProperties.INVERTED, BlockStateProperties.OPEN, BlockStateProperties.BELL_ATTACHMENT,
            BlockStateProperties.AXIS, BlockStateProperties.HALF, BlockStateProperties.ATTACH_FACE,
            BlockStateProperties.CHEST_TYPE, BlockStateProperties.MODE_COMPARATOR, BlockStateProperties.DOOR_HINGE,
            BlockStateProperties.FACING, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.FACING_HOPPER,
            BlockStateProperties.ORIENTATION, BlockStateProperties.RAIL_SHAPE, BlockStateProperties.RAIL_SHAPE_STRAIGHT,
            BlockStateProperties.SLAB_TYPE, BlockStateProperties.STAIRS_SHAPE, BlockStateProperties.BITES,
            BlockStateProperties.DELAY, BlockStateProperties.NOTE, BlockStateProperties.ROTATION_16);

    /** ¿El clic trae un valor escondido? (x relativo de 2 en adelante). */
    public static boolean codificado(double relX) {
        return relX >= 2 && relX < 1 << 20;
    }

    private static boolean enServidorDedicado(Level nivel) {
        return !nivel.isClientSide() && nivel.getServer() != null && nivel.getServer().isDedicatedServer();
    }

    /** Se llama con el bloque que Minecraft iba a poner; devuelve el del plano (o null si no puede ir ahí). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static BlockState aplicar(BlockState estado, BlockPlaceContext ctx) {
        if (estado == null) return null;
        Level nivel = ctx.getLevel();
        if (!enServidorDedicado(nivel)) return estado;
        BlockPos pos = ctx.getClickedPos();
        double relX = ctx.getClickLocation().x - pos.getX();
        if (!codificado(relX)) return estado;
        int valor = (int) relX - 2;
        boolean agua = estado.hasProperty(BlockStateProperties.WATERLOGGED) && estado.getValue(BlockStateProperties.WATERLOGGED)
                || estado.getFluidState().getType().isSame(Fluids.WATER);
        BlockState original = estado;

        DirectionProperty dir = null;
        for (Property<?> p : estado.getProperties()) {
            if (p instanceof DirectionProperty d) { dir = d; break; }
        }
        if (dir != null && dir != BlockStateProperties.VERTICAL_DIRECTION) {
            estado = direccion(estado, ctx, dir, valor);
            if (estado == null) return null;
            if (estado.canSurvive(nivel, pos)) original = estado; else estado = original;
            valor >>>= 3;
        }
        valor >>>= 1;

        List<Property<?>> props = new ArrayList<>(estado.getBlock().getStateDefinition().getProperties());
        props.sort(Comparator.comparing(Property::getName));
        try {
            for (Property p : props) {
                if (dir != null && dir.equals(p)) continue;
                if (!PERMITIDAS.contains(p)) continue;
                List<Comparable> lista = new ArrayList<>(p.getPossibleValues());
                lista.sort(Comparable::compareTo);
                int bits = Mth.log2(Mth.smallestEncompassingPowerOfTwo(lista.size()));
                int indice = valor & ~(-1 << bits);
                if (indice >= 0 && indice < lista.size()) {
                    Comparable v = lista.get(indice);
                    if (!estado.getValue(p).equals(v) && v != SlabType.DOUBLE) {
                        estado = estado.setValue(p, v);
                        if (estado.canSurvive(nivel, pos)) original = estado; else estado = original;
                    }
                    valor >>>= bits;
                }
            }
        } catch (Exception e) {
            com.mojang.logging.LogUtils.getLogger().warn("Mundo Bros: no se pudo leer la colocación de Litematica", e);
        }

        if (estado.hasProperty(BlockStateProperties.WATERLOGGED)) {
            estado = estado.setValue(BlockStateProperties.WATERLOGGED, agua);
        }
        if (estado.hasProperty(BlockStateProperties.POWERED)) estado = estado.setValue(BlockStateProperties.POWERED, false);
        return estado.canSurvive(nivel, pos) ? estado : null;
    }

    private static BlockState direccion(BlockState estado, BlockPlaceContext ctx, DirectionProperty prop, int valor) {
        Direction antes = estado.getValue(prop);
        Direction cara = antes;
        int i = (valor & 15) >> 1;
        if (i == 6) {
            cara = cara.getOpposite();
        } else if (i >= 0 && i <= 5) {
            cara = Direction.from3DDataValue(i);
            if (!prop.getPossibleValues().contains(cara) && ctx.getPlayer() != null) cara = ctx.getPlayer().getDirection().getOpposite();
        }
        if (cara != antes && prop.getPossibleValues().contains(cara)) {
            if (estado.getBlock() instanceof BedBlock
                    && !ctx.getLevel().getBlockState(ctx.getClickedPos().relative(cara)).canBeReplaced(ctx)) return null;
            estado = estado.setValue(prop, cara);
        }
        return estado;
    }
}
