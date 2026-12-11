package cr.mundoamigos.mundobros;

import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.gui.book.BookAddress;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.DisconnectionDetails;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tecla H, botón de libro sobre el inventario y botón en el menú de pausa. */
@Mod(value = MundoBros.ID, dist = Dist.CLIENT)
public final class MundoBrosCliente {
    private static final Logger LOG = LoggerFactory.getLogger("Mundo Bros");
    private static final ResourceLocation LIBRO = ResourceLocation.fromNamespaceAndPath(MundoBros.ID, "guia");
    private static final KeyMapping TECLA = new KeyMapping("key.mundobros.guia", KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.mundobros");
    private BotonLibro botonInventario;

    public MundoBrosCliente(IEventBus busDelMod) {
        MundoBros.abrirGuia = MundoBrosCliente::abrir;
        Litematica.preparar();
        cr.mundoamigos.mundobros.crafteo.Panel.registrar();
        busDelMod.addListener(RegisterKeyMappingsEvent.class, e -> e.register(TECLA));
        // Paquete propio, siempre activo y encima de todo: quita el texto que Tool Belt le pone a la clave vacía
        busDelMod.addListener(AddPackFindersEvent.class, e -> {
            if (e.getPackType() == PackType.CLIENT_RESOURCES)
                e.addPackFinders(ResourceLocation.fromNamespaceAndPath(MundoBros.ID, "resourcepacks/arreglos"), PackType.CLIENT_RESOURCES,
                    Component.literal("Arreglos de Mundo Bros"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> { while (TECLA.consumeClick()) abrir(); });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, this::alAbrirPantalla);
        // Sala de espera: si una conexión que ella empezó termina en desconexión, se vuelve a la sala
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Opening.class, e -> {
            SalaEspera s = SalaEspera.actual;
            if (s != null && s.activa() && e.getNewScreen() instanceof DisconnectedScreen d) {
                s.alDesconectar(motivo(d));
                e.setNewScreen(s);
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> SalaEspera.actual = null);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Pre.class, e -> {
            // el libro de recetas mueve el inventario: el botón lo sigue
            if (botonInventario != null && e.getScreen() instanceof InventoryScreen inv) botonInventario.setPosition(inv.getGuiLeft() + 176 - 22, inv.getGuiTop() - 22);
        });
    }

    static void abrir() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        try {
            BookGuiManager.get().openBook(BookAddress.defaultFor(LIBRO));
        } catch (Throwable t) {
            LOG.error("No se pudo abrir la guía", t);
            mc.player.displayClientMessage(Component.literal("La guía todavía está cargando, intenta en unos segundos."), true);
        }
    }

    /** Texto del motivo de una desconexión (el campo es privado). */
    private static String motivo(DisconnectedScreen d) {
        try {
            for (var f : DisconnectedScreen.class.getDeclaredFields()) {
                if (f.getType() == DisconnectionDetails.class) { f.setAccessible(true); return ((DisconnectionDetails) f.get(d)).reason().getString(); }
            }
        } catch (Throwable t) { LOG.debug("Sin motivo de desconexión", t); }
        return "";
    }

    private void alAbrirPantalla(ScreenEvent.Init.Post e) {
        if (e.getScreen() instanceof TitleScreen inicio) {
            // Cambia el botón de Quicker Connect por la sala de espera, en el mismo lugar
            for (var w : java.util.List.copyOf(e.getListenersList())) {
                if (w instanceof AbstractWidget aw && aw.getMessage().getString().contains("Mundo Bros")) {
                    e.removeListener(w);
                    e.addListener(Button.builder(aw.getMessage(), b -> Minecraft.getInstance().setScreen(new SalaEspera(inicio)))
                        .bounds(aw.getX(), aw.getY(), aw.getWidth(), aw.getHeight()).build());
                    break;
                }
            }
            return;
        }
        if (e.getScreen() instanceof InventoryScreen inv) {
            botonInventario = new BotonLibro(inv.getGuiLeft() + 176 - 22, inv.getGuiTop() - 22);
            e.addListener(botonInventario);
        } else if (e.getScreen() instanceof PauseScreen pausa && pausa.showsPauseMenu()) {
            int abajo = 0, centro = pausa.width / 2;
            for (var w : e.getListenersList()) if (w instanceof AbstractWidget aw && aw.getWidth() >= 98) abajo = Math.max(abajo, aw.getY() + aw.getHeight());
            Button b = Button.builder(Component.translatable("gui.mundobros.guia"), x -> abrir())
                .bounds(centro - 102, abajo + 6, 204, 20).build();
            e.addListener(b);
        }
    }

    /** Botón cuadrado con el libro de la guía dibujado encima. */
    static final class BotonLibro extends Button {
        private final ItemStack icono = new ItemStack(MundoBros.GUIA.get());

        BotonLibro(int x, int y) {
            super(x, y, 20, 20, Component.empty(), b -> abrir(), DEFAULT_NARRATION);
            setTooltip(Tooltip.create(Component.translatable("gui.mundobros.guia")));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            super.renderWidget(g, mx, my, pt);
            g.renderItem(icono, getX() + 2, getY() + 2);
        }
    }
}
