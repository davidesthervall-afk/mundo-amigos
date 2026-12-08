package cr.mundoamigos.mundobros.mixin;

import org.spongepowered.asm.mixin.Mixin;

/**
 * La cuadrícula de la mejora de crafteo de las mochilas venía con 99 por casilla.
 * Con Sensible Stackables los montones llegan a 32 768, así que la cuadrícula también.
 * Solo toca la cuadrícula de crafteo, no el resto de la mochila.
 */
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.upgrades.crafting.CraftingUpgradeWrapper$1", remap = false)
public abstract class GrillaMochilaMixin {
    public int getSlotLimit(int casilla) { return 32768; }
}