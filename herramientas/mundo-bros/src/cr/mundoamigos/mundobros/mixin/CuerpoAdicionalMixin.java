package cr.mundoamigos.mundobros.mixin;

import cr.mundoamigos.mundobros.Equipar;
import de.maxhenkel.corpse.entities.CorpseEntity;
import de.maxhenkel.corpse.gui.CorpseAdditionalContainer;
import de.maxhenkel.corpse.gui.CorpseContainerBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "Transferir objetos" en la pantalla de objetos adicionales: primero equipa en Curios. */
@Mixin(value = CorpseAdditionalContainer.class, remap = false)
public abstract class CuerpoAdicionalMixin extends CorpseContainerBase {
    private CuerpoAdicionalMixin() { super(null, 0, (Inventory) null, (CorpseEntity) null, false, false); }

    @Inject(method = "transferItems", at = @At("HEAD"))
    private void mundobros$equipar(CallbackInfo ci) {
        if (!this.isEditable() || !(this.playerInventory.player instanceof ServerPlayer jugador)) return;
        for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            var st = this.inventory.getItem(i);
            if (st.isEmpty()) continue;
            var resto = Equipar.equipar(jugador, st);
            if (resto != st) this.inventory.setItem(i, resto);
        }
    }
}
