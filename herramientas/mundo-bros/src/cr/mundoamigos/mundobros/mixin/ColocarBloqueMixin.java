package cr.mundoamigos.mundobros.mixin;

import cr.mundoamigos.mundobros.Colocar;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pone el bloque con la orientación del plano de Litematica (solo en el servidor). */
@Mixin(value = BlockItem.class, remap = false)
public abstract class ColocarBloqueMixin {
    @Inject(method = "getPlacementState", at = @At("RETURN"), cancellable = true)
    private void mundobros$litematica(BlockPlaceContext ctx, CallbackInfoReturnable<BlockState> cir) {
        BlockState antes = cir.getReturnValue();
        BlockState despues = Colocar.aplicar(antes, ctx);
        if (despues != antes) cir.setReturnValue(despues);
    }
}
