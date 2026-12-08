package cr.mundoamigos.mundobros.crafteo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * El panelito debajo de cualquier mesa de crafteo: [−][cantidad][+][Máx][Craftear].
 * Se escribe cuántos objetos se quieren (no crafteos) y el servidor hace lo justo.
 * Los botones no se le agregan a la pantalla: el panel los dibuja y les pasa el mouse y el teclado,
 * así las teclas 1-9 y la E no hacen cosas raras mientras se escribe.
 */
public final class Panel {
    private static Panel actual;
    // Lo que manda el servidor
    private static boolean trabajando;
    private static int hechos, total;
    private static String aviso = "";
    private static int colorAviso;
    private static long avisoHasta;
    /** Panel abierto o escondido (se recuerda entre partidas). */
    private static boolean abierto;
    private static final String PASTILLA = "▸ Cantidad";

    private static final int GRIS = 0xFFA8A8B3, VERDE = 0xFF8FD99A, AMBAR = 0xFFF2C46D, ROJO = 0xFFEF8A80;
    private static final int ALTO = 34;

    private final AbstractContainerScreen<?> pantalla;
    private final Caja caja;
    private final Button cerrar, menos, mas, maximo, craftear, cancelar;
    private final List<AbstractWidget> fila, filaTrabajo;
    private int x, y, ancho, ancho1;
    private int px, py, pw, ph; // la pastillita para abrir
    private Mesa mesa;
    private ItemStack salidaVista = ItemStack.EMPTY;
    private int aHacer;
    private String info = "";
    private int colorInfo = GRIS;
    private int ticks;
    private boolean yaDibujado;

    private Panel(AbstractContainerScreen<?> pantalla) {
        this.pantalla = pantalla;
        Font f = Minecraft.getInstance().font;
        caja = new Caja(f);
        caja.setMaxLength(6);
        caja.setFilter(s -> s.matches("\\d*"));
        caja.setResponder(s -> calcular());
        cerrar = Button.builder(Component.literal("▾"), b -> abrir(false)).size(11, 11).build();
        cerrar.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Esconder")));
        menos = Button.builder(Component.literal("−"), b -> cambiar(false)).size(12, 14).build();
        mas = Button.builder(Component.literal("+"), b -> cambiar(true)).size(12, 14).build();
        maximo = Button.builder(Component.literal("Máx"), b -> alMaximo()).size(22, 14).build();
        craftear = Button.builder(Component.literal("Craftear"), b -> pedir()).size(50, 14).build();
        cancelar = Button.builder(Component.literal("Cancelar"), b -> PacketDistributor.sendToServer(new Red.Cancelar(0))).size(50, 14).build();
        fila = List.of(cerrar, menos, caja, mas, maximo, craftear);
        filaTrabajo = List.of(cancelar);
    }

    // ---------------- registro de eventos ----------------
    public static void registrar() {
        Red.alRecibirAvance = Panel::alAvance;
        abierto = leerAbierto();
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, e -> {
            if (e.getScreen() instanceof AbstractContainerScreen<?> s) {
                Panel viejo = actual;
                actual = new Panel(s);
                if (viejo != null && viejo.pantalla == s) { actual.caja.setValue(viejo.caja.getValue()); actual.salidaVista = viejo.salidaVista; }
                actual.recalcular();
            } else actual = null;
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Closing.class, e -> {
            if (actual != null && e.getScreen() == actual.pantalla) {
                if (trabajando) PacketDistributor.sendToServer(new Red.Cancelar(0));
                actual = null;
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            Panel p = actual;
            if (p == null) return;
            if (Minecraft.getInstance().screen != p.pantalla) { actual = null; return; }
            if (++p.ticks % 4 == 0) p.recalcular();
            p.caja.tick();
        });
        NeoForge.EVENT_BUS.addListener(ContainerScreenEvent.Render.Background.class, e -> {
            Panel p = actual;
            if (p != null && e.getContainerScreen() == p.pantalla && p.visible()) { p.dibujar(e.getGuiGraphics(), e.getMouseX(), e.getMouseY()); p.yaDibujado = true; }
        });
        // Algunas pantallas (las mochilas) no avisan cuándo dibujan el fondo: entonces se dibuja al final
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Post.class, e -> {
            Panel p = actual;
            if (p == null || e.getScreen() != p.pantalla) return;
            if (!p.yaDibujado && p.visible()) p.dibujar(e.getGuiGraphics(), e.getMouseX(), e.getMouseY());
            p.yaDibujado = false;
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonPressed.Pre.class, e -> {
            Panel p = actual;
            if (p == null || e.getScreen() != p.pantalla || !p.visible()) return;
            if (!p.desplegado()) {
                if (p.sobrePastilla(e.getMouseX(), e.getMouseY())) {
                    abrir(true);
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    e.setCanceled(true);
                }
                return;
            }
            boolean sobreCaja = p.caja.visible && p.caja.isMouseOver(e.getMouseX(), e.getMouseY());
            if (!sobreCaja) p.caja.setFocused(false);
            for (AbstractWidget w : p.activos()) {
                if (w.visible && w.isMouseOver(e.getMouseX(), e.getMouseY())) {
                    if (w == p.caja) p.caja.setFocused(true);
                    w.mouseClicked(e.getMouseX(), e.getMouseY(), e.getButton());
                    e.setCanceled(true);
                    return;
                }
            }
            if (p.dentro(e.getMouseX(), e.getMouseY())) e.setCanceled(true); // un clic en el fondo del panel no suelta el objeto que llevas
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseScrolled.Pre.class, e -> {
            Panel p = actual;
            if (p == null || e.getScreen() != p.pantalla || !p.visible() || !p.desplegado() || trabajando) return;
            if (!p.dentro(e.getMouseX(), e.getMouseY()) || e.getScrollDeltaY() == 0) return;
            p.cambiar(e.getScrollDeltaY() > 0);
            e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.KeyPressed.Pre.class, e -> {
            Panel p = actual;
            if (p == null || e.getScreen() != p.pantalla || !p.caja.isFocused()) return;
            int k = e.getKeyCode();
            if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) p.pedir();
            else if (k == GLFW.GLFW_KEY_ESCAPE) p.caja.setFocused(false);
            else if (k == GLFW.GLFW_KEY_UP) p.cambiar(true);
            else if (k == GLFW.GLFW_KEY_DOWN) p.cambiar(false);
            else p.caja.keyPressed(k, e.getScanCode(), e.getModifiers());
            e.setCanceled(true); // que la E no cierre y los números no muevan objetos
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.CharacterTyped.Pre.class, e -> {
            Panel p = actual;
            if (p == null || e.getScreen() != p.pantalla || !p.caja.isFocused()) return;
            p.caja.charTyped(e.getCodePoint(), e.getModifiers());
            e.setCanceled(true);
        });
    }

    private static void alAvance(Red.Avance a) {
        hechos = a.hechos(); total = a.total();
        if (a.estado() == Red.AVANCE) { trabajando = true; return; }
        trabajando = false;
        Panel p = actual;
        int por = p != null && !p.salidaVista.isEmpty() ? Math.max(1, p.salidaVista.getCount()) : 1;
        String nombre = p != null && !p.salidaVista.isEmpty() ? Mesa.nombre(p.salidaVista) : "";
        if (a.mensaje().isEmpty()) { aviso = "✔ Listo: salieron " + (a.hechos() * por) + " " + nombre; colorAviso = VERDE; }
        else if (a.total() > 0) { aviso = a.mensaje() + " · se hicieron " + (a.hechos() * por) + " de " + (a.total() * por); colorAviso = AMBAR; }
        else { aviso = a.mensaje(); colorAviso = AMBAR; }
        avisoHasta = System.currentTimeMillis() + 5000;
        if (p != null) p.recalcular();
    }

    // ---------------- estado ----------------
    private static boolean servidorLoTiene() {
        var c = Minecraft.getInstance().getConnection();
        return c != null && c.hasChannel(Red.Pedir.TYPE);
    }

    private boolean visible() { return trabajando || mesa != null || System.currentTimeMillis() < avisoHasta; }

    private boolean desplegado() { return abierto || trabajando; }

    private boolean sobrePastilla(double mx, double my) { return mx >= px && mx < px + pw && my >= py && my < py + ph; }

    private static void abrir(boolean si) {
        abierto = si;
        Panel p = actual;
        if (p != null && !si) p.caja.setFocused(false);
        try {
            java.nio.file.Files.writeString(archivo(), "crafteo_abierto=" + si + "\n");
        } catch (Exception ignorado) { }
    }

    private static java.nio.file.Path archivo() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("mundobros-cliente.txt");
    }

    private static boolean leerAbierto() {
        try { return java.nio.file.Files.readString(archivo()).contains("crafteo_abierto=true"); } catch (Exception e) { return false; }
    }

    private List<AbstractWidget> activos() { return trabajando ? filaTrabajo : fila; }

    private boolean dentro(double mx, double my) {
        return (mx >= x && mx < x + ancho1 && my >= y && my < y + 19) || (mx >= x && mx < x + ancho && my >= y + 18 && my < y + ALTO);
    }

    private void recalcular() {
        var mc = Minecraft.getInstance();
        Mesa m = null;
        if (mc.player != null && servidorLoTiene()) {
            m = Mesa.de(pantalla.getMenu(), mc.player);
            if (m != null && !m.resultado.isActive()) m = null; // pestaña de crafteo de la mochila cerrada
        }
        mesa = m;
        if (m != null && !ItemStack.isSameItemSameComponents(salidaVista, m.salida)) {
            salidaVista = m.salida.copy();
            caja.setValue(String.valueOf(m.porCrafteo()));
        }
        calcular();
    }

    private int pedido() {
        try { return caja.getValue().isEmpty() ? 0 : Integer.parseInt(caja.getValue()); } catch (NumberFormatException e) { return 0; }
    }

    private void calcular() {
        aHacer = 0;
        if (mesa == null) { info = ""; craftear.active = false; return; }
        int por = mesa.porCrafteo();
        int pedido = pedido();
        Font f = Minecraft.getInstance().font;
        if (pedido <= 0) {
            info = "Escribe cuántos quieres"; colorInfo = GRIS;
        } else {
            int crafteos = (int) Math.min(Trabajo.MAXIMO, ((long) pedido + por - 1) / por);
            int posibles = mesa.crafteosPosibles(crafteos);
            aHacer = Math.min(crafteos, posibles);
            if (posibles < crafteos) {
                List<String> faltan = mesa.faltantes(crafteos);
                info = "Faltan " + String.join(", ", faltan); colorInfo = AMBAR;
                if (posibles > 0) info += " · alcanza para " + (posibles * por);
            } else {
                int salen = crafteos * por;
                info = "= " + crafteos + (crafteos == 1 ? " crafteo" : " crafteos") + " · salen " + salen; colorInfo = GRIS;
                if (pedido >= Trabajo.MAXIMO * por) { info = "Máximo " + (Trabajo.MAXIMO * por) + " de una vez"; colorInfo = AMBAR; }
            }
            if (aHacer > 0 && mesa.crafteosQueCaben() < aHacer) { info = "Ojo: puede que no quepa todo; para solo si se llena"; colorInfo = AMBAR; }
        }
        craftear.active = aHacer > 0 && !trabajando;

    }

    private void cambiar(boolean subir) {
        if (mesa == null && salidaVista.isEmpty()) return;
        int por = mesa != null ? mesa.porCrafteo() : Math.max(1, salidaVista.getCount());
        int paso = Screen.hasShiftDown() ? 10 : 1;
        int v = pedido();
        long n;
        if (subir) n = (v % por != 0) ? ((long) (v / por + 1) + paso - 1) * por : ((long) v / por + paso) * por;
        else n = (v % por != 0) ? ((long) (v / por) - (paso - 1)) * por : ((long) v / por - paso) * por;
        n = Math.max(por, Math.min(n, (long) Trabajo.MAXIMO * por));
        n = Math.min(n, 999_999);
        caja.setValue(String.valueOf(n));
    }

    private void alMaximo() {
        if (mesa == null) return;
        int n = Math.min(mesa.crafteosPosibles(Trabajo.MAXIMO), mesa.crafteosQueCaben());
        if (n <= 0) { aviso = "No alcanza para ninguno"; colorAviso = AMBAR; avisoHasta = System.currentTimeMillis() + 3000; return; }
        caja.setValue(String.valueOf(Math.min(999_999, (long) n * mesa.porCrafteo())));
    }

    private void pedir() {
        calcular();
        if (trabajando || mesa == null || aHacer <= 0) return;
        PacketDistributor.sendToServer(new Red.Pedir(pantalla.getMenu().containerId, aHacer));
        trabajando = true; hechos = 0; total = aHacer; aviso = ""; avisoHasta = 0;
        caja.setFocused(false);
    }

    // ---------------- dibujo ----------------
    private void ubicar() {
        int gl = pantalla.getGuiLeft(), gt = pantalla.getGuiTop(), alto = pantalla.getYSize();
        x = gl;
        y = gt + alto + 3;
        if (y + ALTO > pantalla.height - 2) y = Math.max(2, gt - ALTO - 3);
        int cx = x + 3, cy = y + 3;
        // La fila de botones mide 137: así no tapa la casilla de basura (TrashSlot), que cuelga bajo el inventario
        menos.setPosition(cx, cy);
        caja.setPosition(cx + 13, cy + 1); caja.setWidth(29); caja.setHeight(12);
        mas.setPosition(cx + 43, cy);
        maximo.setPosition(cx + 57, cy);
        craftear.setPosition(cx + 81, cy);
        cancelar.setPosition(cx + 81, cy);
        ancho1 = 137;
        Font f = Minecraft.getInstance().font;
        int texto = f.width(textoAbajo()) + 22;
        ancho = Math.max(ancho1, Math.min(texto, 320));
        cerrar.setPosition(x + ancho - 14, y + 20);
        pw = f.width(PASTILLA) + 10; ph = 13; px = x; py = y;
    }

    private String textoAbajo() {
        if (trabajando) return "";
        if (System.currentTimeMillis() < avisoHasta && !aviso.isEmpty()) return aviso;
        return info;
    }

    private void dibujar(GuiGraphics g, int mx, int my) {
        ubicar();
        Font f = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(0, 0, 50);
        if (!desplegado()) {
            boolean encima = sobrePastilla(mx, my);
            g.fill(px, py, px + pw, py + ph, encima ? 0xE8202028 : 0xD0121216);
            g.renderOutline(px, py, pw, ph, encima ? 0x70FFFFFF : 0x38FFFFFF);
            g.drawString(f, PASTILLA, px + 5, py + 3, encima ? 0xFFFFFFFF : GRIS, false);
            g.pose().popPose();
            return;
        }
        // Fondo en forma de L: arriba angosto (botones), abajo tan ancho como el texto
        int borde = 0x40FFFFFF, a2 = y + 18;
        g.fill(x, y, x + ancho1, a2, 0xE0121216);
        g.fill(x, a2, x + ancho, y + ALTO, 0xE0121216);
        g.hLine(x, x + ancho1 - 1, y, borde);
        g.vLine(x, y, y + ALTO - 1, borde);
        g.hLine(x, x + ancho - 1, y + ALTO - 1, borde);
        g.vLine(x + ancho - 1, (ancho > ancho1 ? a2 : y), y + ALTO - 1, borde);
        if (ancho > ancho1) { g.vLine(x + ancho1 - 1, y, a2, borde); g.hLine(x + ancho1 - 1, x + ancho - 1, a2, borde); }
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        if (trabajando) {
            int bx = x + 3, by = y + 3, bw = 76, bh = 14;
            g.fill(bx, by, bx + bw, by + bh, 0xFF26262C);
            int lleno = total > 0 ? (int) ((long) bw * Math.min(hechos, total) / total) : 0;
            g.fill(bx, by, bx + lleno, by + bh, 0xFF5FB874);
            String t = hechos + " / " + total;
            g.drawString(f, t, bx + (bw - f.width(t)) / 2, by + 3, 0xFFFFFFFF, true);
            cancelar.render(g, mx, my, pt);
            g.drawString(f, "Crafteando…", x + 4, y + 22, GRIS, false);
        } else {
            for (AbstractWidget w : fila) w.render(g, mx, my, pt);
            String t = textoAbajo();
            int color = System.currentTimeMillis() < avisoHasta && !aviso.isEmpty() ? colorAviso : colorInfo;
            if (!t.isEmpty()) g.drawString(f, f.plainSubstrByWidth(t, ancho - 22), x + 4, y + 22, color, false);
        }
        g.pose().popPose();
    }

    /** Caja de número: al hacerle clic se selecciona todo para escribir encima. */
    static final class Caja extends EditBox {
        Caja(Font f) { super(f, 0, 0, 38, 12, Component.literal("Cantidad")); }

        @Override
        public void onClick(double mx, double my) {
            super.onClick(mx, my);
            moveCursorToEnd(false);
            setHighlightPos(0);
        }

        void tick() { }
    }
}
