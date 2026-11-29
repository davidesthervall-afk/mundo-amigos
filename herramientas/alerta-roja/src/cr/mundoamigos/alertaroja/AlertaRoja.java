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
 */
@Mod(value = "alertaroja", dist = Dist.CLIENT)
public final class AlertaRoja {
    // 28 x 28 pixeles grandes; cada uno mide 4 x 4 en la textura de 112 x 112 (el tamaño del icono original)
    private static final int CUADRICULA = 28;
    private static final int ESCALA = 4;
    private static final int LADO = CUADRICULA * ESCALA;

    // # cuerpo, h brillo, s sombra
    private static final String[] FORMA = {
        "", "", "", "",
        "           #hh###           ",
        "          #hh#####s         ",
        "          #h######s         ",
        "          ########s         ",
        "          ########s         ",
        "          #######ss         ",
        "           ######s          ",
        "           ######s          ",
        "           #####ss          ",
        "            ####s           ",
        "            ###ss           ",
        "             #s             ",
        "", "",
        "           #h####           ",
        "           #####s           ",
        "            ###s            ",
        "             #s             ",
    };

    private final char[][] forma = new char[CUADRICULA][CUADRICULA];
    private final float[][] distancia = new float[CUADRICULA][CUADRICULA];
    private DynamicTexture textura;

    public AlertaRoja(IEventBus busDelMod) {
        this();
        NeoForge.EVENT_BUS.addListener(this::cadaCuadro);
    }

    /** Solo prepara la forma (la vista previa lo usa sin Minecraft). */
    public AlertaRoja() {
        for (int y = 0; y < CUADRICULA; y++) {
            for (int x = 0; x < CUADRICULA; x++) {
                String fila = y < FORMA.length ? FORMA[y] : "";
                forma[y][x] = x < fila.length() ? fila.charAt(x) : ' ';
            }
        }
        // Distancia de cada pixel vacío al signo, para el halo
        for (int y = 0; y < CUADRICULA; y++) {
            for (int x = 0; x < CUADRICULA; x++) {
                float mejor = 99f;
                for (int v = 0; v < CUADRICULA; v++) {
                    for (int u = 0; u < CUADRICULA; u++) {
                        if (forma[v][u] != ' ') {
                            float d = (float) Math.sqrt((u - x) * (u - x) + (v - y) * (v - y));
                            if (d < mejor) mejor = d;
                        }
                    }
                }
                distancia[y][x] = mejor;
            }
        }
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
        int[] cuadro = new int[LADO * LADO];
        dibujar(cuadro, (Util.getMillis() % 600000L) / 1000.0);
        NativeImage img = textura.getPixels();
        for (int y = 0; y < LADO; y++) {
            for (int x = 0; x < LADO; x++) img.setPixelRGBA(x, y, cuadro[y * LADO + x]);
        }
        textura.upload();
    }

    /** Pinta el cuadro del segundo t en colores ABGR (lo usa también la vista previa). */
    public void dibujar(int[] img, double t) {
        // Latido: 0 apagado ... 1 encendido
        double latido = 0.5 + 0.5 * Math.sin(t * 2 * Math.PI / 1.1);
        // Se mueve 1 pixel arriba y abajo, como respirando
        int salto = (int) Math.round(Math.sin(t * 2 * Math.PI / 1.6));
        // Destello que cruza el signo en diagonal cada 2.4 s
        double destello = ((t % 2.4) / 2.4) * 46 - 8;
        double radio = 2.8 + 0.8 * latido;
        double alfaHalo = 0.45 + 0.45 * latido;

        for (int y = 0; y < CUADRICULA; y++) {
            for (int x = 0; x < CUADRICULA; x++) {
                int fy = y + salto;
                char c = (fy >= 0 && fy < CUADRICULA) ? forma[fy][x] : ' ';
                int color;
                if (c == ' ') {
                    float d = (fy >= 0 && fy < CUADRICULA) ? distancia[fy][x] : 99f;
                    double a = d < radio ? alfaHalo * Math.pow(1 - d / radio, 1.4) : 0;
                    a = Math.floor(a * 5) / 5; // escalones, para que el halo también se vea pixelado
                    color = argb((int) (a * 255), 255, 24, 24);
                } else {
                    int[] base;
                    if (c == 'h') base = mezcla(new int[]{255, 110, 80}, new int[]{255, 190, 160}, latido);
                    else if (c == 's') base = mezcla(new int[]{110, 8, 20}, new int[]{150, 14, 26}, latido);
                    else base = mezcla(new int[]{196, 18, 28}, new int[]{255, 36, 36}, latido);
                    double banda = Math.abs((x + fy) - destello);
                    if (banda < 2.5 && c != 's') base = mezcla(base, new int[]{255, 214, 200}, 0.75 * (1 - banda / 2.5));
                    color = argb(255, base[0], base[1], base[2]);
                }
                for (int py = 0; py < ESCALA; py++) {
                    for (int px = 0; px < ESCALA; px++) {
                        img[(y * ESCALA + py) * LADO + x * ESCALA + px] = color;
                    }
                }
            }
        }
    }

    private static int[] mezcla(int[] a, int[] b, double f) {
        return new int[]{
            (int) (a[0] + (b[0] - a[0]) * f), (int) (a[1] + (b[1] - a[1]) * f), (int) (a[2] + (b[2] - a[2]) * f)};
    }

    // NativeImage guarda los colores como ABGR
    private static int argb(int a, int r, int g, int b) {
        return (a << 24) | (b << 16) | (g << 8) | r;
    }
}
