package cr.mundoamigos.mundobros.crafteo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * El crafteo de verdad, en el servidor. Usa las mismas reglas que craftear a mano (mayús+clic en el resultado):
 * llena la cuadrícula con tandas, saca el resultado de uno en uno y para en cuanto algo no cuadra.
 * Como mucho 64 crafteos por tick para no trabar el servidor.
 */
public final class Trabajo {
    public static final int MAXIMO = 100_000;
    private static final int POR_TICK = 64;
    private static final Map<UUID, Trabajo> activos = new HashMap<>();

    private final ServerPlayer jugador;
    private final AbstractContainerMenu menu;
    private final ItemStack esperado;
    private final int objetivo;
    private int hechos;
    private boolean cancelado;

    private Trabajo(ServerPlayer jugador, Mesa mesa, int objetivo) {
        this.jugador = jugador; this.menu = mesa.menu; this.esperado = mesa.salida.copy(); this.objetivo = objetivo;
    }

    /** Llega el pedido del jugador: valida todo y empieza. */
    public static void pedir(ServerPlayer jugador, int containerId, int crafteos) {
        if (activos.containsKey(jugador.getUUID())) return;
        AbstractContainerMenu menu = jugador.containerMenu;
        if (menu == null || menu.containerId != containerId || crafteos <= 0) return;
        Mesa mesa = Mesa.de(menu, jugador);
        if (mesa == null) { avisar(jugador, 0, 0, Red.FIN, "Esa receta no se puede repetir"); return; }
        if (jugador.level().getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) && !jugador.getRecipeBook().contains(mesa.receta)) {
            avisar(jugador, 0, 0, Red.FIN, "Todavía no conoces esa receta"); return;
        }
        registrar(jugador, mesa, crafteos);
    }

    public static void cancelar(ServerPlayer jugador) {
        Trabajo t = activos.get(jugador.getUUID());
        if (t != null) t.cancelado = true;
    }

    public static void salio(ServerPlayer jugador) { activos.remove(jugador.getUUID()); }

    /** Se llama al final de cada tick del servidor. */
    public static void tickTodos() {
        if (activos.isEmpty()) return;
        activos.values().removeIf(Trabajo::tick);
    }

    /** true = terminó (por lo que sea). */
    private boolean tick() {
        String motivo = null;
        try {
            if (jugador.isRemoved()) return true;
            if (cancelado) motivo = "Cancelado";
            else if (jugador.containerMenu != menu) motivo = "Cerraste la mesa";
            int este = 0;
            while (motivo == null && hechos < objetivo && este < POR_TICK) {
                Mesa mesa = Mesa.de(menu, jugador);
                if (mesa == null || !ItemStack.isSameItemSameComponents(mesa.salida, esperado)) {
                    motivo = rellenar();
                    if (motivo != null) break;
                    mesa = Mesa.de(menu, jugador);
                    if (mesa == null || !ItemStack.isSameItemSameComponents(mesa.salida, esperado)) { motivo = "La receta cambió"; break; }
                }
                if (mesa.crafteosQueCaben() < 1) { motivo = "No cabe más en el inventario"; break; }
                // Se cuentan los crafteos por lo que se gastó de la primera casilla (por si otro mod hace varios de una vez)
                Mesa.Posicion p0 = mesa.posiciones.get(0);
                int antes = cuenta(mesa, p0);
                ItemStack movido = menu.quickMoveStack(jugador, mesa.indiceResultado);
                int gastados = Math.max(0, antes - cuenta(mesa, p0));
                if (movido.isEmpty() && gastados == 0) { motivo = "No cabe más en el inventario"; break; }
                hechos += Math.max(1, gastados); este += Math.max(1, gastados);
            }
            if (motivo == null && hechos >= objetivo) motivo = "";
        } catch (Exception e) {
            motivo = "Algo falló; se detuvo";
        }
        if (motivo == null) { avisar(jugador, hechos, objetivo, Red.AVANCE, ""); return false; }
        devolverSobrantes();
        menu.broadcastChanges();
        avisar(jugador, hechos, objetivo, Red.FIN, motivo);
        return true;
    }

    // La tanda: cuántos crafteos se cargan de una vez en la cuadrícula
    private String rellenar() {
        Mesa base = mesaGuardada;
        if (base == null) return "La receta cambió";
        // 1. Lo que no corresponde (botellas y baldes vacíos que devuelven algunas recetas) vuelve al inventario
        for (Mesa.Posicion p : base.posiciones) {
            ItemStack it = base.grilla.getItem(p.indice());
            if (!it.isEmpty() && !p.ingrediente().test(it)) {
                ItemStack resto = guardar(base, it.copy());
                base.grilla.setItem(p.indice(), resto);
                if (!resto.isEmpty()) return "No cabe más en el inventario";
            }
        }
        int falta = objetivo - hechos;
        int tanda = falta;
        for (Mesa.Posicion p : base.posiciones) {
            ItemStack it = base.grilla.getItem(p.indice());
            ItemStack modelo = it.isEmpty() ? buscar(base, p) : it;
            if (modelo.isEmpty()) return faltaDe(p);
            tanda = Math.min(tanda, Math.min(base.grilla.getMaxStackSize(modelo), modelo.getMaxStackSize()));
        }
        tanda = Math.max(1, tanda);
        // 2. Cada casilla queda con "tanda" unidades, sacadas de la mochila y del inventario
        for (Mesa.Posicion p : base.posiciones) {
            ItemStack it = base.grilla.getItem(p.indice()).copy();
            if (it.getCount() >= tanda) continue;
            for (Slot s : base.fuentes) {
                if (it.getCount() >= tanda) break;
                ItemStack f = s.getItem();
                if (f.isEmpty() || !p.ingrediente().test(f) || !s.mayPickup(jugador)) continue;
                if (!it.isEmpty() && !ItemStack.isSameItemSameComponents(it, f)) continue;
                ItemStack sacado = s.remove(Math.min(tanda - it.getCount(), f.getCount()));
                if (sacado.isEmpty()) continue;
                if (it.isEmpty()) it = sacado; else it.grow(sacado.getCount());
            }
            if (it.isEmpty()) return faltaDe(p);
            base.grilla.setItem(p.indice(), it);
        }
        base.menu.slotsChanged(base.grilla);
        // FastWorkbench deja el resultado para el próximo tick: si la receta calza, se pone ya mismo
        if (!base.resultado.hasItem() && base.receta.value().matches(base.grilla.asCraftInput(), jugador.level())
            && base.resultado.container instanceof net.minecraft.world.inventory.RecipeCraftingHolder h) {
            h.setRecipeUsed(base.receta);
            base.resultado.container.setItem(0, base.receta.value().assemble(base.grilla.asCraftInput(), jugador.level().registryAccess()));
        }
        return null;
    }

    private Mesa mesaGuardada;

    private static int cuenta(Mesa m, Mesa.Posicion p) {
        ItemStack it = m.grilla.getItem(p.indice());
        return p.ingrediente().test(it) ? it.getCount() : 0;
    }

    private ItemStack buscar(Mesa m, Mesa.Posicion p) {
        for (Slot s : m.fuentes) { ItemStack f = s.getItem(); if (!f.isEmpty() && p.ingrediente().test(f)) return f; }
        return ItemStack.EMPTY;
    }

    private String faltaDe(Mesa.Posicion p) {
        ItemStack[] it = p.ingrediente().getItems();
        return "Se acabó: " + (it.length > 0 ? Mesa.nombre(it[0]) : "un material");
    }

    /** Mete algo en la mochila y luego en el inventario; devuelve lo que no cupo. */
    private ItemStack guardar(Mesa m, ItemStack st) {
        for (Slot s : m.fuentes) {
            if (st.isEmpty()) break;
            ItemStack f = s.getItem();
            if (!f.isEmpty() && ItemStack.isSameItemSameComponents(f, st)) st = s.safeInsert(st);
        }
        for (Slot s : m.fuentes) {
            if (st.isEmpty()) break;
            if (s.getItem().isEmpty()) st = s.safeInsert(st);
        }
        return st;
    }

    /** Al terminar, lo que quedó cargado en la cuadrícula vuelve a la mochila o al inventario. */
    private void devolverSobrantes() {
        Mesa m = mesaGuardada;
        if (m == null) return;
        for (int i = 0; i < m.grilla.getContainerSize(); i++) {
            ItemStack it = m.grilla.getItem(i);
            if (it.isEmpty()) continue;
            m.grilla.setItem(i, guardar(m, it.copy()));
        }
        m.menu.slotsChanged(m.grilla);
    }

    private static void avisar(ServerPlayer j, int hechos, int total, int estado, String msg) {
        PacketDistributor.sendToPlayer(j, new Red.Avance(hechos, total, estado, msg));
    }

    /** Guarda la forma de la mesa al empezar (la cuadrícula se vacía entre tandas y ya no se reconoce sola). */
    static Trabajo conMesa(Trabajo t, Mesa m) { t.mesaGuardada = m; return t; }

    static void registrar(ServerPlayer j, Mesa m, int crafteos) {
        activos.put(j.getUUID(), conMesa(new Trabajo(j, m, Math.min(crafteos, MAXIMO)), m));
    }
}
