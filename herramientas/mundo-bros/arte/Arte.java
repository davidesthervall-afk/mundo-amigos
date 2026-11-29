import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * Genera todo el arte de la guía de Mundo Bros en estilo pixel art.
 * Uso: java Arte.java <carpeta assets/mundobros/textures> <carpeta textures de Modonomicon>
 */
public class Arte {
    static String OUT, MODO;
    static final int L = 256;      // pixeles "lógicos"
    static final int ESC = 2;      // cada pixel lógico mide 2x2 en la textura de 512

    public static void main(String[] a) throws Exception {
        OUT = a[0]; MODO = a[1];
        new File(OUT + "/gui/fondos").mkdirs();
        new File(OUT + "/gui/imagenes").mkdirs();
        new File(OUT + "/item").mkdirs();
        Letra.cargar(MODO + "/font/ascii.png");

        amanecer(); pergamino(); madera(); cosmos(); nether(); aurora();
        marcos();
        libro();
        portada();
        teclas("teclas_basicas", new String[]{"W", "A", "S", "D", "ESPACIO", "SHIFT", "CTRL"});
        teclas("teclas_inventario", new String[]{"E", "Q", "F", "1-9", "T", "TAB"});
        teclas("teclas_mods", new String[]{"B", "R", "V", "G", "M", "N", "Y"});
        teclas("teclas_extra", new String[]{"H", "J", "Z", "L", "F5", "F2", "F6"});
        System.out.println("Arte listo en " + OUT);
    }

    // ---------- Ruido repetible (sin costuras) ----------
    static int hash(int x, int y, int s) {
        int h = x * 374761393 + y * 668265263 + s * 982451653;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }
    static double valor(int x, int y, int p, int s) { return (hash(Math.floorMod(x, p), Math.floorMod(y, p), s) & 0xFFFF) / 65535.0; }
    static double suave(double t) { return t * t * (3 - 2 * t); }
    /** Ruido con periodo p celdas sobre un lienzo de tamaño L: se repite sin costuras. */
    static double ruido(double x, double y, int p, int s) {
        double fx = x / L * p, fy = y / L * p;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
        double tx = suave(fx - ix), ty = suave(fy - iy);
        double a = valor(ix, iy, p, s), b = valor(ix + 1, iy, p, s), c = valor(ix, iy + 1, p, s), d = valor(ix + 1, iy + 1, p, s);
        return (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * ty;
    }
    static double fbm(double x, double y, int p, int oct, int s) {
        double v = 0, amp = 0.5, tot = 0;
        for (int i = 0; i < oct; i++) { v += ruido(x, y, p << i, s + i * 31) * amp; tot += amp; amp *= 0.5; }
        return v / tot;
    }

    // ---------- Color ----------
    static int rgb(String hex) { return Integer.parseInt(hex.substring(1), 16); }
    static int mezcla(int c1, int c2, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (r << 16) | (g << 8) | b;
    }
    static int argb(int a, int c) { return (Math.max(0, Math.min(255, a)) << 24) | (c & 0xFFFFFF); }
    static final int[][] BAYER = {{0, 8, 2, 10}, {12, 4, 14, 6}, {3, 11, 1, 9}, {15, 7, 13, 5}};
    /** Degradado con escalones y tramado, como en los juegos de pixel art. */
    static int degradado(int[] paleta, double t, int x, int y) {
        t = Math.max(0, Math.min(0.9999, t)) * (paleta.length - 1);
        int i = (int) t; double f = t - i;
        return f * 16 > BAYER[y & 3][x & 3] + 0.5 ? paleta[Math.min(i + 1, paleta.length - 1)] : paleta[i];
    }
    static int[] paleta(String... hex) { int[] p = new int[hex.length]; for (int i = 0; i < hex.length; i++) p[i] = rgb(hex[i]); return p; }

    static BufferedImage lienzo() { return new BufferedImage(L, L, BufferedImage.TYPE_INT_ARGB); }
    static void guardar(BufferedImage img, String ruta, int escala) throws Exception {
        BufferedImage o = new BufferedImage(img.getWidth() * escala, img.getHeight() * escala, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < o.getHeight(); y++) for (int x = 0; x < o.getWidth(); x++) o.setRGB(x, y, img.getRGB(x / escala, y / escala));
        File f = new File(OUT + "/" + ruta); f.getParentFile().mkdirs(); ImageIO.write(o, "png", f);
    }
    static void punto(BufferedImage img, int x, int y, int c) { img.setRGB(Math.floorMod(x, img.getWidth()), Math.floorMod(y, img.getHeight()), c); }
    static void brillo(BufferedImage img, int x, int y, int c, boolean cruz) {
        punto(img, x, y, argb(255, c));
        if (cruz) { int s = argb(150, c); punto(img, x + 1, y, s); punto(img, x - 1, y, s); punto(img, x, y + 1, s); punto(img, x, y - 1, s); }
    }

    // ---------- Fondos (cada uno: base opaca + capas con transparencia que se mueven a distinta velocidad) ----------
    static void amanecer() throws Exception {
        int[] cielo = paleta("#1b2350", "#2e2f6b", "#55407e", "#8a4f86", "#c25f78", "#e47d64", "#f2a36c", "#f7c98d", "#fbe2b3");
        BufferedImage base = lienzo();
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            double t = y / (double) L + (fbm(x, y, 4, 3, 7) - 0.5) * 0.12;
            base.setRGB(x, y, argb(255, degradado(cielo, t, x, y)));
        }
        // colinas lejanas abajo, repetibles a lo ancho
        for (int x = 0; x < L; x++) {
            int alto1 = (int) (L * 0.80 + Math.sin(x * 2 * Math.PI / L * 2) * 7 + fbm(x, 0, 8, 2, 3) * 12);
            int alto2 = (int) (L * 0.88 + Math.sin(x * 2 * Math.PI / L * 3 + 1) * 6 + fbm(x, 9, 8, 2, 5) * 10);
            for (int y = alto1; y < L; y++) base.setRGB(x, y, argb(255, y < alto2 ? rgb("#6b4a7a") : rgb("#3d2d55")));
            for (int y = alto2; y < L; y++) base.setRGB(x, y, argb(255, mezcla(rgb("#2b2245"), rgb("#1b1630"), (y - alto2) / 30.0)));
        }
        guardar(base, "gui/fondos/amanecer_0.png", ESC);

        BufferedImage nubes = lienzo();
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            double n = fbm(x * 1.0, y * 2.2, 4, 4, 11);
            if (n > 0.56 && y < L * 0.72) {
                double luz = fbm(x, y - 3, 4, 4, 11) - n; // borde superior más claro
                int c = luz < -0.01 ? rgb("#fff1e6") : (n > 0.63 ? rgb("#f6c2b4") : rgb("#e9a3a3"));
                nubes.setRGB(x, y, argb(n > 0.6 ? 235 : 150, c));
            }
        }
        guardar(nubes, "gui/fondos/amanecer_1.png", ESC);

        BufferedImage luces = lienzo(); Random r = new Random(5);
        for (int i = 0; i < 70; i++) brillo(luces, r.nextInt(L), r.nextInt(L), r.nextBoolean() ? rgb("#ffe9a8") : rgb("#fff6dc"), r.nextInt(5) == 0);
        guardar(luces, "gui/fondos/amanecer_2.png", ESC);
    }

    static void pergamino() throws Exception {
        int[] papel = paleta("#b8925a", "#cfac72", "#dec08a", "#e9d3a2", "#f1e0b7");
        BufferedImage base = lienzo();
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            double n = fbm(x, y, 4, 5, 21), fibra = ruido(x * 3, y * 0.4, 16, 22);
            base.setRGB(x, y, argb(255, degradado(papel, 0.25 + n * 0.85 - fibra * 0.1, x, y)));
        }
        guardar(base, "gui/fondos/pergamino_0.png", ESC);

        BufferedImage curvas = lienzo();
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            double n = fbm(x, y, 2, 3, 40) * 9;
            if (n - Math.floor(n) < 0.07) curvas.setRGB(x, y, argb(80, rgb("#7a4f24")));
        }
        Random r = new Random(9);
        for (int i = 0; i < 26; i++) { // arbolitos y marcas del mapa
            int x = r.nextInt(L), y = r.nextInt(L);
            if (r.nextInt(4) == 0) { int c = argb(200, rgb("#9c2f22")); punto(curvas, x, y, c); punto(curvas, x + 1, y + 1, c); punto(curvas, x - 1, y - 1, c); punto(curvas, x + 1, y - 1, c); punto(curvas, x - 1, y + 1, c); }
            else { int c = argb(170, rgb("#4f6b2c")); punto(curvas, x, y - 2, c); punto(curvas, x - 1, y - 1, c); punto(curvas, x, y - 1, c); punto(curvas, x + 1, y - 1, c); punto(curvas, x, y, argb(170, rgb("#6b4a22"))); }
        }
        guardar(curvas, "gui/fondos/pergamino_1.png", ESC);

        BufferedImage rejilla = lienzo();
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++)
            if ((x % 32 == 0 || y % 32 == 0) && ((x + y) & 3) < 2) rejilla.setRGB(x, y, argb(45, rgb("#5a3a1a")));
        guardar(rejilla, "gui/fondos/pergamino_2.png", ESC);
    }

    static void madera() throws Exception {
        int[] nogal = paleta("#24150c", "#311d10", "#3f2615", "#4e301b", "#5f3b22");
        BufferedImage base = lienzo();
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            int tabla = y / 32; double desf = valor(tabla, 0, 8, 61) * L;
            double veta = fbm(x + desf, y * 6, 2, 4, 60 + tabla), anillo = Math.sin((x + desf) * 0.09 + veta * 9) * 0.5 + 0.5;
            int c = degradado(nogal, 0.2 + veta * 0.6 + anillo * 0.2, x, y);
            if (y % 32 == 0) c = rgb("#140b06");
            if (y % 32 == 1) c = mezcla(c, rgb("#7a5133"), 0.35);
            int junta = (int) (valor(tabla, 1, 8, 63) * L);
            if (x == junta) c = rgb("#140b06");
            if ((x == junta + 4 || x == junta - 4) && (y % 32 == 6 || y % 32 == 25)) c = rgb("#8a8a8a");
            base.setRGB(x, y, argb(255, c));
        }
        guardar(base, "gui/fondos/madera_0.png", ESC);
        BufferedImage polvo = lienzo(); Random r = new Random(13);
        for (int i = 0; i < 90; i++) punto(polvo, r.nextInt(L), r.nextInt(L), argb(60 + r.nextInt(60), rgb("#f5d9a8")));
        guardar(polvo, "gui/fondos/madera_1.png", ESC);
    }

    static void cosmos() throws Exception {
        BufferedImage base = lienzo();
        int[] fondo = paleta("#05060f", "#0a0f24", "#101a3a", "#14284d");
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            double n = fbm(x, y, 3, 5, 70), m = fbm(x, y, 3, 4, 71);
            int c = degradado(fondo, n * 0.9, x, y);
            if (n > 0.55) c = mezcla(c, rgb("#1f6f78"), (n - 0.55) * 2.2);
            if (m > 0.58) c = mezcla(c, rgb("#5b2a86"), (m - 0.58) * 2.4);
            base.setRGB(x, y, argb(255, c));
        }
        guardar(base, "gui/fondos/cosmos_0.png", ESC);
        Random r = new Random(17);
        BufferedImage chicas = lienzo();
        for (int i = 0; i < 260; i++) punto(chicas, r.nextInt(L), r.nextInt(L), argb(90 + r.nextInt(120), r.nextInt(3) == 0 ? rgb("#a9d8ff") : rgb("#ffffff")));
        guardar(chicas, "gui/fondos/cosmos_1.png", ESC);
        BufferedImage grandes = lienzo();
        for (int i = 0; i < 22; i++) brillo(grandes, r.nextInt(L), r.nextInt(L), r.nextInt(3) == 0 ? rgb("#ffe6a3") : rgb("#dff4ff"), true);
        guardar(grandes, "gui/fondos/cosmos_2.png", ESC);
    }

    static void nether() throws Exception {
        BufferedImage base = lienzo();
        int[] roca = paleta("#150608", "#230a0c", "#341012", "#471719", "#5a2020");
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            double n = fbm(x, y, 4, 5, 80), v = Math.abs(fbm(x, y, 4, 3, 81) - 0.5);
            int c = degradado(roca, n, x, y);
            if (v < 0.007) c = rgb("#ffd23f"); else if (v < 0.014) c = rgb("#ff8a1f"); else if (v < 0.024) c = mezcla(c, rgb("#c2401c"), 0.7); else if (v < 0.04) c = mezcla(c, rgb("#7a2014"), 0.45);
            base.setRGB(x, y, argb(255, c));
        }
        guardar(base, "gui/fondos/nether_0.png", ESC);
        BufferedImage brasas = lienzo(); Random r = new Random(19);
        for (int i = 0; i < 80; i++) { int x = r.nextInt(L), y = r.nextInt(L); punto(brasas, x, y, argb(230, rgb("#ffb347"))); if (r.nextBoolean()) punto(brasas, x, y + 1, argb(140, rgb("#ff5e1a"))); }
        guardar(brasas, "gui/fondos/nether_1.png", ESC);
    }

    static void aurora() throws Exception {
        BufferedImage base = lienzo();
        int[] noche = paleta("#040812", "#071226", "#0b1c36", "#0f2843", "#123548");
        Random r = new Random(23);
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) base.setRGB(x, y, argb(255, degradado(noche, y / (double) L + (fbm(x, y, 4, 3, 90) - 0.5) * 0.1, x, y)));
        for (int i = 0; i < 160; i++) punto(base, r.nextInt(L), r.nextInt((int) (L * 0.8)), argb(255, mezcla(rgb("#0b1c36"), rgb("#ffffff"), 0.4 + r.nextDouble() * 0.6)));
        guardar(base, "gui/fondos/aurora_0.png", ESC);
        BufferedImage luz = lienzo();
        for (int y = 0; y < L; y++) for (int x = 0; x < L; x++) {
            for (int b = 0; b < 2; b++) {
                double centro = L * (0.28 + b * 0.3) + Math.sin(x * 2 * Math.PI / L * (1 + b) + b) * 8 + (fbm(x, b * 50, 6, 4, 91 + b) - 0.5) * 70;
                double d = (y - centro) / (14.0 + b * 4);
                if (d > -1 && d < 2.5) {
                    double cort = Math.pow(Math.max(0, ruido(x * 4, b * 9, 32, 95 + b)), 2);
                    double a = (d < 0 ? 1 + d : 1 - d / 2.5) * (0.45 + cort * 0.55);
                    int c = mezcla(rgb("#3dffa8"), rgb("#7a5cff"), (d + 1) / 3.5 + b * 0.2);
                    int prev = luz.getRGB(x, y) >>> 24;
                    a = Math.floor(a * 6) / 6;
                    if (a * 200 > prev) luz.setRGB(x, y, argb((int) (a * 200), c));
                }
            }
        }
        guardar(luz, "gui/fondos/aurora_1.png", ESC);
        BufferedImage brillos = lienzo();
        for (int i = 0; i < 18; i++) brillo(brillos, r.nextInt(L), r.nextInt((int) (L * 0.7)), rgb("#e8fff4"), true);
        guardar(brillos, "gui/fondos/aurora_2.png", ESC);
    }

    // ---------- Marco del libro en nogal y oro ----------
    static void marcos() throws Exception {
        int[] mapa = paleta("#120a05", "#2a170b", "#4a2a12", "#7a4a1c", "#b07a2c", "#e0b04a", "#fff0b0");
        for (String n : new String[]{"book_frame", "book_frame_top_overlay", "book_frame_bottom_overlay", "book_frame_left_overlay", "book_frame_right_overlay"}) {
            BufferedImage img = ImageIO.read(new File(MODO + "/gui/" + n + ".png"));
            for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
                int c = img.getRGB(x, y), a = c >>> 24;
                if (a == 0) continue;
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                double lum = (r * 0.3 + g * 0.59 + b * 0.11) / 255.0;
                int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
                if (max - min < 12 && lum < 0.2) continue; // el fondo oscuro del centro se queda igual
                double t = Math.min(1, lum * 1.35);
                int idx = (int) (t * (mapa.length - 1));
                img.setRGB(x, y, argb(a, mezcla(mapa[idx], mapa[Math.min(idx + 1, mapa.length - 1)], t * (mapa.length - 1) - idx)));
            }
            File f = new File(OUT + "/gui/" + n + ".png"); ImageIO.write(img, "png", f);
        }
    }

    // ---------- Portada del libro (objeto en el inventario) ----------
    static void libro() throws Exception {
        String[] px = {
            "................",
            "...KKKKKKKKKKK..",
            "..KrRRRRRRRRRRK.",
            "..KrGRRRRRRRRGRK",
            "..KrRRRRYYRRRRRK",
            "..KrRRRYOOYRRRRK",
            "..KrRRYOEEOYRRRK",
            "..KrRRYOEEOYRRRK",
            "..KrRRRYOOYRRRRK",
            "..KrRRRRYYRRRRRK",
            "..KrRRRRRRRRRRRK",
            "..KrGRRRRRRRRGRK",
            "..KrRRRRRRRRRRWK",
            "..KKKKKKKKKKKWWK",
            "...KWWWWWWWWWWK.",
            "....KKKKKKKKKK..",
        };
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char c = px[y].charAt(x); int col;
            switch (c) {
                case 'K': col = rgb("#2a0c0c"); break;
                case 'r': col = rgb("#5e1111"); break;
                case 'R': col = (x + y) % 5 == 0 ? rgb("#a3242a") : rgb("#8e1d22"); break;
                case 'G': col = rgb("#f0c24b"); break;
                case 'Y': col = rgb("#d99a2b"); break;
                case 'O': col = rgb("#ffe27a"); break;
                case 'E': col = rgb("#3ee38c"); break;
                case 'W': col = rgb("#efe6cf"); break;
                default: continue;
            }
            img.setRGB(x, y, argb(255, col));
        }
        ImageIO.write(img, "png", new File(OUT + "/item/guia.png"));
    }

    // ---------- Imagen de bienvenida con el título ----------
    static void portada() throws Exception {
        int W = 200, H = 125;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        int[] cielo = paleta("#1b2350", "#3b3474", "#7a4a86", "#c25f78", "#ec8a63", "#f6b97c", "#fbe2b3");
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) img.setRGB(x, y, argb(255, degradado(cielo, y / (double) H * 1.1, x, y)));
        // sol
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) { double d = Math.hypot(x - 150, y - 82); if (d < 13) img.setRGB(x, y, argb(255, d < 10 ? rgb("#fff3c4") : rgb("#ffd27a"))); }
        // montañas y colinas
        for (int x = 0; x < W; x++) {
            int m = (int) (78 + Math.abs(((x * 0.9) % 60) - 30) * 0.9 - fbm(x, 3, 8, 2, 5) * 10);
            for (int y = m; y < H; y++) img.setRGB(x, y, argb(255, mezcla(rgb("#5a3f78"), rgb("#3c2b5a"), (y - m) / 20.0)));
            int c = (int) (98 + Math.sin(x * 0.05) * 5 + fbm(x, 7, 8, 2, 6) * 6);
            for (int y = c; y < H; y++) img.setRGB(x, y, argb(255, y == c ? rgb("#7fbf4a") : mezcla(rgb("#3f7a2c"), rgb("#1f3d18"), (y - c) / 25.0)));
        }
        // casita y árboles
        rect(img, 40, 92, 16, 10, rgb("#a8743f")); rect(img, 46, 97, 4, 5, rgb("#5a3a1a")); rect(img, 42, 94, 3, 3, rgb("#ffe08a"));
        for (int i = 0; i < 10; i++) rect(img, 38 + i, 91 - i / 2, 20 - i * 2, 1, rgb("#7a2f22"));
        arbol(img, 22, 96); arbol(img, 70, 99); arbol(img, 176, 100); arbol(img, 112, 103);
        // título encima de la escena ampliada al doble (la letra queda nítida)
        BufferedImage grande = new BufferedImage(W * 2, H * 2, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < H * 2; y++) for (int x = 0; x < W * 2; x++) grande.setRGB(x, y, img.getRGB(x / 2, y / 2));
        Letra.escribir(grande, "MUNDO BROS", W, 26, 2, rgb("#ffd34d"), rgb("#8a4a10"), rgb("#2a1406"), true);
        Letra.escribir(grande, "Gu\u00eda para los nuevos", W, 74, 1, rgb("#fff3dc"), rgb("#c98f5a"), rgb("#2a1406"), true);
        ImageIO.write(grande, "png", new File(OUT + "/gui/imagenes/portada.png"));
    }
    static void rect(BufferedImage img, int x0, int y0, int w, int h, int c) { for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) if (x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight()) img.setRGB(x, y, argb(255, c)); }
    static void arbol(BufferedImage img, int x, int y) {
        rect(img, x - 1, y - 6, 2, 7, rgb("#5a3a1a"));
        for (int dy = -14; dy < -4; dy++) for (int dx = -6; dx <= 6; dx++) if (dx * dx + (dy + 9) * (dy + 9) * 1.4 < 34) img.setRGB(x + dx, y + dy, argb(255, (dx + dy) % 3 == 0 ? rgb("#2f6b26") : rgb("#3f8a30")));
    }
    static void guardarTal(BufferedImage img, String ruta, int escala) throws Exception {
        BufferedImage o = new BufferedImage(img.getWidth() * escala, img.getHeight() * escala, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < o.getHeight(); y++) for (int x = 0; x < o.getWidth(); x++) o.setRGB(x, y, img.getRGB(x / escala, y / escala));
        ImageIO.write(o, "png", new File(OUT + "/" + ruta));
    }

    // ---------- Teclas dibujadas ----------
    static void teclas(String nombre, String[] ks) throws Exception {
        int W = 300, H = 96;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        int x = 4, y = 6, alto = 34;
        for (String k : ks) {
            int ancho = Math.max(alto, Letra.ancho(k, 1) + 12);
            if (x + ancho > W - 4) { x = 4; y += alto + 8; }
            // sombra, lados y cara de la tecla
            rect(img, x + 1, y + 3, ancho, alto, rgb("#3b2414"));
            rect(img, x, y, ancho, alto, rgb("#6e5233"));
            rect(img, x + 1, y + 1, ancho - 2, alto - 4, rgb("#f3e6c4"));
            rect(img, x + 1, y + 1, ancho - 2, 1, rgb("#fffaf0"));
            rect(img, x + 2, y + alto - 4, ancho - 4, 2, rgb("#cdb88a"));
            Letra.escribir(img, k, x + ancho / 2, y + 7, 1, rgb("#3a2410"), -1, -1, true);
            x += ancho + 6;
        }
        guardarTal(img, "gui/imagenes/" + nombre + ".png", 1);
    }

    // ---------- Letra pixelada (la misma fuente que usa el libro) ----------
    static class Letra {
        static BufferedImage hoja; static int celda;
        static void cargar(String ruta) throws Exception { hoja = ImageIO.read(new File(ruta)); celda = hoja.getWidth() / 16; }
        static int anchoGlifo(char c) {
            if (c == ' ') return celda / 4;
            char b = base(c); int cx = (b % 16) * celda, cy = (b / 16) * celda, max = -1;
            for (int x = 0; x < celda; x++) for (int y = 0; y < celda; y++) if ((hoja.getRGB(cx + x, cy + y) >>> 24) > 0) max = Math.max(max, x);
            return max + 1;
        }
        static char base(char c) {
            switch (c) { case 'á': return 'a'; case 'é': return 'e'; case 'í': return 'i'; case 'ó': return 'o'; case 'ú': return 'u'; case 'ñ': return 'n'; default: return c; }
        }
        // la hoja tiene glifos de 16px; se dibujan a la mitad (8px) por escala
        static int ancho(String s, int esc) { int w = 0; for (char c : s.toCharArray()) w += (anchoGlifo(c) + 2) * esc; return w; }
        static void escribir(BufferedImage img, String s, int centroX, int y, int esc, int color, int sombra, int borde, boolean centrado) {
            int x = centrado ? centroX - ancho(s, esc) / 2 : centroX;
            if (borde != -1) for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) if (dx != 0 || dy != 0) dibujar(img, s, x + dx * esc, y + dy * esc, esc, borde, -1);
            if (sombra != -1) dibujar(img, s, x + esc, y + esc, esc, sombra, -1);
            dibujar(img, s, x, y, esc, color, color);
        }
        static void dibujar(BufferedImage img, String s, int x, int y, int esc, int color, int brilloSup) {
            for (char c : s.toCharArray()) {
                char b = base(c); int cx = (b % 16) * celda, cy = (b / 16) * celda, aw = anchoGlifo(c);
                for (int gy = 0; gy < celda; gy++) for (int gx = 0; gx < celda; gx++) {
                    if ((hoja.getRGB(cx + gx, cy + gy) >>> 24) == 0) continue;
                    int col = color;
                    if (brilloSup != -1 && gy < celda / 2) col = mezcla(color, rgb("#fff6c8"), 0.35);
                    for (int sy = 0; sy < esc; sy++) for (int sx = 0; sx < esc; sx++) {
                        int px = x + gx * esc + sx, py = y + gy * esc + sy;
                        if (px >= 0 && py >= 0 && px < img.getWidth() && py < img.getHeight()) img.setRGB(px, py, argb(255, col));
                    }
                }
                if (b != c) { // tilde dibujada encima
                    int ax = x + (aw / 2 - 1) * esc, ay = y + 1 * esc;
                    for (int sy = 0; sy < esc * 2; sy++) for (int sx = 0; sx < esc * 3; sx++) {
                        int px = ax + sx + (c == 'ñ' ? -esc : 0), py = ay + sy + (c == 'ñ' ? 0 : -sx / 2);
                        if (px >= 0 && py >= 0 && px < img.getWidth() && py < img.getHeight()) img.setRGB(px, py, argb(255, color));
                    }
                }
                x += (aw + 2) * esc;
            }
        }
    }
}
