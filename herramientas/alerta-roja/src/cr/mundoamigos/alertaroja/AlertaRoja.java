package cr.mundoamigos.alertaroja;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Alerta Roja: reemplaza el signo de Aggro Indicator por un "!" rojo en pixel art
 * que brilla y se mueve. Aggro Indicator dibuja su icono sin luz, así que se ve
 * igual de fuerte de día que en una cueva; aquí solo se cambia la imagen, cuadro por cuadro.
 * NeoForge exige que esta clase tenga un solo constructor público.
 */
@Mod(value = "alertaroja", dist = Dist.CLIENT)
public final class AlertaRoja {
    private static final int LADO = Dibujo.LADO;
    private final Dibujo dibujo = new Dibujo();
    private final int[] cuadro = new int[LADO * LADO];
    private DynamicTexture textura;

    public AlertaRoja(IEventBus busDelMod) {
        NeoForge.EVENT_BUS.addListener(this::cadaCuadro);
    }

    private void cadaCuadro(RenderFrameEvent.Pre evento) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getTextureManager() == null) return;
        if (textura == null) {
            textura = new DynamicTexture(new NativeImage(LADO, LADO, true));
            for (int i = 0; i < 3; i++) {
                mc.getTextureManager().register(
                    ResourceLocation.fromNamespaceAndPath("aggroindicator", "textures/alert_icon_" + i + ".png"), textura);
            }
        }
        dibujo.dibujar(cuadro, (Util.getMillis() % 600000L) / 1000.0);
        NativeImage img = textura.getPixels();
        for (int y = 0; y < LADO; y++) {
            for (int x = 0; x < LADO; x++) img.setPixelRGBA(x, y, cuadro[y * LADO + x]);
        }
        textura.upload();
    }
}