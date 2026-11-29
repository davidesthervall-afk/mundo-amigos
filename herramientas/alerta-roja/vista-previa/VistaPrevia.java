import cr.mundoamigos.alertaroja.AlertaRoja;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

/** Genera un GIF de Alerta Roja sobre fondo oscuro, con el mismo código que usa el juego. */
public class VistaPrevia {
    public static void main(String[] args) throws Exception {
        AlertaRoja alerta = new AlertaRoja();
        int lado = 112, zoom = 3, cuadros = 60;
        double paso = 4.8 / cuadros; // 4.8 s: dos destellos completos
        ImageWriter w = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(new File(args[0]))) {
            w.setOutput(out);
            w.prepareWriteSequence(null);
            for (int i = 0; i < cuadros; i++) {
                int[] px = new int[lado * lado];
                alerta.dibujar(px, i * paso);
                BufferedImage img = new BufferedImage(lado * zoom, lado * zoom, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                g.setColor(new Color(14, 16, 22));
                g.fillRect(0, 0, img.getWidth(), img.getHeight());
                for (int y = 0; y < lado; y++) {
                    for (int x = 0; x < lado; x++) {
                        int c = px[y * lado + x];
                        int a = (c >>> 24) & 255, b = (c >> 16) & 255, gr = (c >> 8) & 255, r = c & 255;
                        if (a == 0) continue;
                        float f = a / 255f;
                        g.setColor(new Color((int) (r * f + 14 * (1 - f)), (int) (gr * f + 16 * (1 - f)), (int) (b * f + 22 * (1 - f))));
                        g.fillRect(x * zoom, y * zoom, zoom, zoom);
                    }
                }
                g.dispose();
                ImageTypeSpecifier tipo = ImageTypeSpecifier.createFromRenderedImage(img);
                IIOMetadata meta = w.getDefaultImageMetadata(tipo, null);
                String f = meta.getNativeMetadataFormatName();
                IIOMetadataNode raiz = (IIOMetadataNode) meta.getAsTree(f);
                IIOMetadataNode gce = new IIOMetadataNode("GraphicControlExtension");
                gce.setAttribute("disposalMethod", "none");
                gce.setAttribute("userInputFlag", "FALSE");
                gce.setAttribute("transparentColorFlag", "FALSE");
                gce.setAttribute("delayTime", String.valueOf((int) Math.round(paso * 100)));
                gce.setAttribute("transparentColorIndex", "0");
                raiz.appendChild(gce);
                IIOMetadataNode apps = new IIOMetadataNode("ApplicationExtensions");
                IIOMetadataNode app = new IIOMetadataNode("ApplicationExtension");
                app.setAttribute("applicationID", "NETSCAPE");
                app.setAttribute("authenticationCode", "2.0");
                app.setUserObject(new byte[]{1, 0, 0});
                apps.appendChild(app);
                raiz.appendChild(apps);
                meta.setFromTree(f, raiz);
                w.writeToSequence(new IIOImage(img, null, meta), null);
            }
            w.endWriteSequence();
        }
    }
}
