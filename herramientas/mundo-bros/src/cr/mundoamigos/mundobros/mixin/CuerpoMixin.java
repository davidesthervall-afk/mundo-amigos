package cr.mundoamigos.mundobros.mixin;

import cr.mundoamigos.mundobros.Equipar;
import de.maxhenkel.corpse.entities.CorpseEntity;
import de.maxhenkel.corpse.gui.CorpseContainerBase;
import de.maxhenkel.corpse.gui.CorpseInventoryContainer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Botón "Transferir objetos" del cuerpo: antes de todo pone la mochila y los
 * artefactos en sus casillas de Curios, y lo que no cabe se queda en el cuerpo
 * en vez de borrarse (en creativo se borraba).
 */
@Mixin(value = CorpseInventoryContainer.class, remap = false)
public abstract class CuerpoMixin extends CorpseContainerBase {
    private CuerpoMixin() { super(null, 0, (Inventory) null, (CorpseEntity) null, false, false); }

    @Inject(method = "transferItems", at = @At("HEAD"))
    private void mundobros$equipar(CallbackInfo ci) {
        if (!this.isEditable() || !(this.playerInventory.player instanceof ServerPlayer jugador)) return;
        Equipar.curios(jugador, this.corpse.getDeath().getAdditionalItems());
    }

    @Redirect(method = "transferItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean mundobros$guardar(Inventory inv, ItemStack st) {
        return Equipar.guardar(inv, st);
    }
}
