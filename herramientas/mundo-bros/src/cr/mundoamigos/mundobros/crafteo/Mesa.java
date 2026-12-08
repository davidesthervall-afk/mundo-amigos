package cr.mundoamigos.mundobros.crafteo;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Una cuadrícula de crafteo dentro de cualquier pantalla (mesa, 2x2 del inventario, Visual Workbench,
 * mejora de crafteo de Sophisticated). Lo usan igual el juego (vista previa) y el servidor (crafteo real).
 */
public final class Mesa {
    /** Una casilla de la cuadrícula que la receta necesita, con su ingrediente. */
    public record Posicion(int indice, Ingredient ingrediente) { }

    public final AbstractContainerMenu menu;
    public final ResultSlot resultado;
    public final int indiceResultado;
    public final CraftingContainer grilla;
    public final RecipeHolder<CraftingRecipe> receta;
    public final List<Posicion> posiciones;
    /** De dónde salen los materiales y adónde vuelven: primero la mochila, luego el inventario, la barra al final. */
    public final List<Slot> fuentes;
    public final ItemStack salida;

    private Mesa(AbstractContainerMenu menu, ResultSlot resultado, int indiceResultado, CraftingContainer grilla,
                 RecipeHolder<CraftingRecipe> receta, List<Posicion> posiciones, List<Slot> fuentes, ItemStack salida) {
        this.menu = menu; this.resultado = resultado; this.indiceResultado = indiceResultado; this.grilla = grilla;
        this.receta = receta; this.posiciones = posiciones; this.fuentes = fuentes; this.salida = salida;
    }

    public int porCrafteo() { return Math.max(1, salida.getCount()); }

    // ---------- encontrar la cuadrícula ----------
    private static Field campoGrilla;

    static CraftingContainer grillaDe(ResultSlot r) {
        try {
            if (campoGrilla == null) {
                for (Field f : ResultSlot.class.getDeclaredFields())
                    if (CraftingContainer.class.isAssignableFrom(f.getType())) { f.setAccessible(true); campoGrilla = f; }
            }
            return campoGrilla == null ? null : (CraftingContainer) campoGrilla.get(r);
        } catch (Exception e) { return null; }
    }

    /** Devuelve la mesa lista para repetir su receta, o null si no hay una receta que se pueda repetir. */
    @SuppressWarnings("unchecked")
    public static Mesa de(AbstractContainerMenu menu, Player jugador) {
        if (menu == null) return null;
        ResultSlot resultado = null; int idx = -1;
        for (int i = 0; i < menu.slots.size(); i++) if (menu.slots.get(i) instanceof ResultSlot r) { resultado = r; idx = i; break; }
        if (resultado == null) {
            // Mochilas de Sophisticated: las casillas de las mejoras van en otra lista, numeradas después de las normales
            List<Slot> extra = casillasDeMejoras(menu);
            int base = baseDeMejoras(menu);
            for (int i = 0; i < extra.size(); i++) if (extra.get(i) instanceof ResultSlot r) { resultado = r; idx = base + i; break; }
        }
        if (resultado == null || !resultado.hasItem()) return null;
        CraftingContainer grilla = grillaDe(resultado);
        if (grilla == null) return null;
        Level nivel = jugador.level();

        RecipeHolder<?> usada = resultado.container instanceof RecipeCraftingHolder h ? h.getRecipeUsed() : null;
        RecipeHolder<CraftingRecipe> receta = null;
        if (usada != null && usada.value() instanceof CraftingRecipe) receta = (RecipeHolder<CraftingRecipe>) usada;
        if (receta == null) receta = nivel.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grilla.asCraftInput(), nivel).orElse(null);
        if (receta == null) return null;
        CraftingRecipe r = receta.value();
        // Solo recetas normales: las especiales (reparar, mapas, fuegos artificiales, subir de nivel una mochila) no se repiten
        if (r.getClass() != ShapedRecipe.class && r.getClass() != ShapelessRecipe.class) return null;
        if (!r.matches(grilla.asCraftInput(), nivel)) return null;

        List<Posicion> pos = posiciones(r, grilla);
        if (pos == null || pos.isEmpty()) return null;
        return new Mesa(menu, resultado, idx, grilla, receta, pos, fuentes(menu, resultado, grilla), resultado.getItem().copy());
    }

    @SuppressWarnings("unchecked")
    private static List<Slot> casillasDeMejoras(AbstractContainerMenu menu) {
        try {
            for (Class<?> c = menu.getClass(); c != null && c != AbstractContainerMenu.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.getName().equals("upgradeSlots") && List.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        return (List<Slot>) f.get(menu);
                    }
                }
            }
        } catch (Exception ignorado) { }
        return List.of();
    }

    private static int baseDeMejoras(AbstractContainerMenu menu) {
        for (Class<?> c = menu.getClass(); c != null && c != AbstractContainerMenu.class; c = c.getSuperclass()) {
            try {
                var m = c.getDeclaredMethod("getInventorySlotsSize");
                m.setAccessible(true);
                return (Integer) m.invoke(menu);
            } catch (Exception ignorado) { }
        }
        return menu.slots.size();
    }

    private static List<Posicion> posiciones(CraftingRecipe r, CraftingContainer g) {
        int gw = g.getWidth();
        List<Posicion> lista = new ArrayList<>();
        if (r instanceof ShapedRecipe s) {
            CraftingInput.Positioned p = g.asPositionedCraftInput();
            int rw = s.getWidth(), rh = s.getHeight();
            List<Ingredient> ings = s.getIngredients();
            for (boolean espejo : new boolean[]{false, true}) {
                lista.clear(); boolean calza = true;
                for (int y = 0; y < rh && calza; y++) for (int x = 0; x < rw; x++) {
                    Ingredient ing = ings.get((espejo ? rw - 1 - x : x) + y * rw);
                    int i = (p.top() + y) * gw + p.left() + x;
                    ItemStack actual = g.getItem(i);
                    if (ing.isEmpty()) { if (!actual.isEmpty()) { calza = false; break; } continue; }
                    if (!ing.test(actual)) { calza = false; break; }
                    lista.add(new Posicion(i, ing));
                }
                if (calza) return lista;
            }
            return null;
        }
        // Sin forma: cada casilla con algo se queda con el ingrediente que le tocó
        List<Ingredient> libres = new ArrayList<>(r.getIngredients());
        for (int i = 0; i < g.getContainerSize(); i++) {
            ItemStack actual = g.getItem(i);
            if (actual.isEmpty()) continue;
            Ingredient elegido = null;
            for (Ingredient ing : libres) if (ing.test(actual)) { elegido = ing; break; }
            if (elegido == null) return null;
            libres.remove(elegido);
            lista.add(new Posicion(i, elegido));
        }
        return libres.stream().allMatch(Ingredient::isEmpty) ? lista : null;
    }

    private static boolean esMochila(Slot s) {
        for (Class<?> c = s.getClass(); c != null; c = c.getSuperclass()) if (c.getName().endsWith("StorageInventorySlot")) return true;
        return false;
    }

    private static List<Slot> fuentes(AbstractContainerMenu menu, ResultSlot resultado, Container grilla) {
        List<Slot> mochila = new ArrayList<>(), principal = new ArrayList<>(), barra = new ArrayList<>();
        for (Slot s : menu.slots) {
            if (s == resultado || s.container == grilla) continue;
            if (esMochila(s)) mochila.add(s);
            else if (s.container instanceof Inventory) {
                int i = s.getContainerSlot();
                if (i >= 9 && i < 36) principal.add(s); else if (i < 9) barra.add(s); // armadura y mano izquierda no se tocan
            }
        }
        List<Slot> todo = new ArrayList<>(mochila); todo.addAll(principal); todo.addAll(barra);
        return todo;
    }

    // ---------- cálculos de la vista previa ----------
    /** Cuántas veces se puede craftear con lo que hay en la cuadrícula y en las fuentes (sin pasarse de límite). */
    public int crafteosPosibles(int limite) {
        // agrupa las casillas por ingrediente igual
        Map<Ingredient, Integer> grupos = new HashMap<>();
        for (Posicion p : posiciones) {
            Ingredient clave = grupos.keySet().stream().filter(k -> mismo(k, p.ingrediente())).findFirst().orElse(p.ingrediente());
            grupos.merge(clave, 1, Integer::sum);
        }
        long max = limite;
        for (var e : grupos.entrySet()) max = Math.min(max, disponible(e.getKey()) / e.getValue());
        return (int) Math.max(0, max);
    }

    /** Lo que falta para hacer n crafteos: texto "3 × Tabla de roble", o vacío si alcanza. */
    public List<String> faltantes(int n) {
        Map<Ingredient, Integer> grupos = new HashMap<>();
        for (Posicion p : posiciones) {
            Ingredient clave = grupos.keySet().stream().filter(k -> mismo(k, p.ingrediente())).findFirst().orElse(p.ingrediente());
            grupos.merge(clave, 1, Integer::sum);
        }
        List<String> lista = new ArrayList<>();
        for (var e : grupos.entrySet()) {
            long falta = (long) n * e.getValue() - disponible(e.getKey());
            if (falta > 0) {
                ItemStack[] it = e.getKey().getItems();
                lista.add(falta + " × " + (it.length > 0 ? nombre(it[0]) : "?"));
            }
        }
        return lista;
    }

    long disponible(Ingredient ing) {
        long n = 0;
        for (Posicion p : posiciones) { ItemStack s = grilla.getItem(p.indice()); if (mismo(p.ingrediente(), ing) && ing.test(s)) n += s.getCount(); }
        for (Slot s : fuentes) { ItemStack it = s.getItem(); if (!it.isEmpty() && ing.test(it)) n += it.getCount(); }
        return n;
    }

    /** Cuántos crafteos caben en las fuentes (la mochila primero y el inventario). */
    public int crafteosQueCaben() {
        long espacio = 0;
        for (Slot s : fuentes) {
            ItemStack it = s.getItem();
            int max = Math.min(s.getMaxStackSize(salida), salida.getMaxStackSize());
            if (it.isEmpty()) espacio += max;
            else if (ItemStack.isSameItemSameComponents(it, salida)) espacio += Math.max(0, max - it.getCount());
        }
        return (int) Math.min(Integer.MAX_VALUE, espacio / porCrafteo());
    }

    /** Nombre limpio del objeto (sin los íconos que otros mods le agregan al nombre). */
    public static String nombre(ItemStack st) {
        return net.minecraft.network.chat.Component.translatable(st.getDescriptionId()).getString();
    }

    static boolean mismo(Ingredient a, Ingredient b) {
        if (a == b) return true;
        ItemStack[] x = a.getItems(), y = b.getItems();
        if (x.length != y.length) return false;
        for (int i = 0; i < x.length; i++) if (!ItemStack.isSameItem(x[i], y[i])) return false;
        return true;
    }
}
