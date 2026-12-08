package cr.mundoamigos.mundobros;

import java.util.List;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Lo que usa el botón "Transferir objetos" del cuerpo (mod Corpse):
 * pone la mochila y los artefactos en sus casillas, y nunca borra nada
 * (en creativo Minecraft borraba lo que no cabía en el inventario).
 */
public final class Equipar {
    private Equipar() {}

    /** Equipa en Curios todo lo que se pueda; lo que no, queda en la lista. */
    public static void curios(LivingEntity quien, List<ItemStack> cosas) {
        if (cosas.isEmpty()) return;
        try {
            List<ItemStack> quedan = new java.util.ArrayList<>();
            for (ItemStack st : cosas) {
                ItemStack resto = equipar(quien, st);
                if (!resto.isEmpty()) quedan.add(resto);
            }
            cosas.clear();
            cosas.addAll(quedan);
        } catch (Throwable e) {
            com.mojang.logging.LogUtils.getLogger().warn("Mundo Bros: no se pudo equipar en Curios", e);
        }
    }

    /** Intenta ponerla en una casilla vacía de Curios; devuelve lo que sobró. */
    public static ItemStack equipar(LivingEntity quien, ItemStack st) {
        if (st.isEmpty()) return ItemStack.EMPTY;
        ICuriosItemHandler inv = CuriosApi.getCuriosInventory(quien).orElse(null);
        if (inv == null) return st;
        for (String id : CuriosApi.getItemStackSlots(st, quien).keySet()) {
            ICurioStacksHandler h = inv.getStacksHandler(id).orElse(null);
            if (h == null) continue;
            IDynamicStackHandler pilas = h.getStacks();
            for (int i = 0; i < pilas.getSlots(); i++) {
                if (!pilas.getStackInSlot(i).isEmpty()) continue;
                boolean ver = i >= h.getRenders().size() || h.getRenders().get(i);
                SlotContext ctx = new SlotContext(id, quien, i, false, ver);
                if (!CuriosApi.isStackValid(ctx, st)) continue;
                if (!CuriosApi.getCurio(st).map(c -> c.canEquip(ctx)).orElse(true)) continue;
                pilas.setStackInSlot(i, st.copy());
                return ItemStack.EMPTY;
            }
        }
        return st;
    }

    /**
     * Como Inventory.add, pero si no cabe devuelve false sin borrar nada
     * (así el cuerpo se lo queda). Lo que entra a medias deja el resto en st.
     */
    public static boolean guardar(Inventory inv, ItemStack st) {
        if (st.isEmpty()) return true;
        boolean cabe = inv.getFreeSlot() >= 0 || (st.isStackable() && inv.getSlotWithRemainingSpace(st) >= 0);
        if (!cabe) return false;
        inv.add(st);
        return st.isEmpty();
    }
}
