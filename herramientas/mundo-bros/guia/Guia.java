import com.google.gson.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Genera la guía de Mundo Bros para Modonomicon: libro, categorías, entradas y textos en español.
 * Las fichas de los mods salen de catalogo/fichas-pack.json, así la guía crece sola con el pack.
 *
 * Uso: java -cp gson.jar Guia.java <raíz del repo> <carpeta src del mod> <items.txt>
 */
public class Guia {
    static final String NS = "mundobros", LIBRO = "guia";
    static Path DATA, LANG_DIR;
    static final Map<String, String> LANG = new LinkedHashMap<>();
    static Set<String> ITEMS;
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    // ---------- Colores del texto ----------
    static final String ORO = "[#](b8860b)", ROJO = "[#](b3261e)", VERDE = "[#](2e7d32)", AZUL = "[#](1f5fa8)", FIN = "[#]()";
    static String tecla(String k) { return "[#](7a3e0c)**[" + k + "]**" + FIN; }
    static String br(String... lineas) { return String.join("\\\n", lineas); }
    static String parrafos(String... ps) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ps.length; i++) {
            if (i > 0) b.append(ps[i].startsWith("- ") ? "\\\n\n" : "\\\n\\\n"); // antes de una lista basta una línea vacía
            b.append(ps[i]);
        }
        return b.toString();
    }
    static String lista(String... items) { StringBuilder b = new StringBuilder(); for (String i : items) b.append("- ").append(i).append("\n"); return b.append("\n").toString(); }

    public static void main(String[] a) throws Exception {
        Path repo = Paths.get(a[0]), src = Paths.get(a[1]);
        ITEMS = new HashSet<>(Files.readAllLines(Paths.get(a[2]))); ITEMS.add(NS + ":guia");
        DATA = src.resolve("data/" + NS + "/modonomicon/books/" + LIBRO);
        LANG_DIR = src.resolve("assets/" + NS + "/lang");
        borrar(DATA);
        Files.createDirectories(DATA); Files.createDirectories(LANG_DIR);

        libro();
        bienvenida();
        primerosPasos();
        teclas();
        modsUtiles(repo);
        loBonito(repo);
        peligros(repo);

        LANG.put("", ""); // Tool Belt traduce la clave vacía con un texto que aparecía en el libro
        LANG.put("item.mundobros.guia", "Guía de Mundo Bros");
        LANG.put("key.categories.mundobros", "Mundo Bros");
        LANG.put("key.mundobros.guia", "Abrir la guía");
        LANG.put("gui.mundobros.guia", "Guía de Mundo Bros");
        LANG.put("gui.mundobros.guia.corto", "Guía");
        for (String idioma : new String[]{"es_mx", "es_es", "es_ar", "en_us"})
            Files.writeString(LANG_DIR.resolve(idioma + ".json"), GSON.toJson(LANG), StandardCharsets.UTF_8);
        System.out.println("Guía generada: " + contar(DATA) + " archivos, " + LANG.size() + " textos.");
    }

    // ---------- Libro ----------
    static void libro() throws Exception {
        JsonObject b = obj(
            "name", t("book.name", "Guía de Mundo Bros"),
            "tooltip", t("book.tooltip", "Todo lo que necesitas para empezar"),
            "description", t("book.description", "Presiona H o el botón del inventario para abrirla cuando quieras."),
            "generate_book_item", false,
            "custom_book_item", NS + ":guia",
            "default_title_color", 0x6b2e0a,
            "default_text_color", 0x2b1d10,
            "frame_texture", NS + ":textures/gui/book_frame.png",
            "book_text_offset_x", 5, "book_text_offset_width", -5,
            "turn_page_sound", "minecraft:item.book.page_turn", "allow_open_book_with_invalid_links", true, "display_mode", "node");
        for (String lado : new String[]{"top", "bottom", "left", "right"}) {
            JsonObject o = new JsonObject();
            boolean vertical = lado.equals("left") || lado.equals("right");
            o.addProperty("frame_width", vertical ? (lado.equals("left") ? 7 : 8) : 72);
            o.addProperty("frame_height", vertical ? 70 : (lado.equals("top") ? 7 : 8));
            o.addProperty("frame_x_offset", lado.equals("left") ? 3 : lado.equals("right") ? -4 : 0);
            o.addProperty("frame_y_offset", lado.equals("top") ? 4 : lado.equals("bottom") ? -4 : 0);
            o.addProperty("texture", NS + ":textures/gui/book_frame_" + lado + "_overlay.png");
            o.addProperty("texture_width", 256); o.addProperty("texture_height", 256);
            b.add(lado + "_frame_overlay", o);
        }
        escribir(DATA.resolve("book.json"), b);
    }

    // ---------- Categorías ----------
    static void categoria(String id, String nombre, String icono, int orden, String fondo, int capas, double[] velocidades, int scrollX, int scrollY) throws Exception {
        JsonObject c = obj("name", t("cat." + id, nombre), "sort_number", orden, "display_mode", "node",
            "background_width", 512, "background_height", 512, "max_scroll_x", scrollX, "max_scroll_y", scrollY);
        c.add("icon", iconoObj(icono));
        JsonArray arr = new JsonArray();
        for (int i = 0; i < capas; i++) {
            JsonObject l = new JsonObject();
            l.addProperty("background", NS + ":textures/gui/fondos/" + fondo + "_" + i + ".png");
            l.addProperty("speed", velocidades[i]);
            if (i == capas - 1 && capas > 2) l.addProperty("vanish_zoom", 0.85);
            arr.add(l);
        }
        c.add("background_parallax_layers", arr);
        escribir(DATA.resolve("categories/" + id + ".json"), c);
    }

    // ---------- Entradas ----------
    static class E {
        String cat, id, nombre, desc, icono; int x, y; List<String> padres = new ArrayList<>(); List<JsonObject> paginas = new ArrayList<>(); String abreCategoria;
        int fondo = 0;
        E(String cat, String id, String nombre, String desc, String icono, int x, int y) { this.cat = cat; this.id = id; this.nombre = nombre; this.desc = desc; this.icono = icono; this.x = x; this.y = y; }
        E padre(String... p) { padres.addAll(Arrays.asList(p)); return this; }
        E fondo(int f) { fondo = f; return this; }
        String clave(String sufijo) { return "e." + cat + "." + id + "." + sufijo; }
        E texto(String titulo, String texto) {
            int n = paginas.size();
            JsonObject p = obj("type", "modonomicon:text", "text", t(clave(n + ".t"), texto));
            if (titulo != null) p.addProperty("title", t(clave(n + ".titulo"), titulo));
            paginas.add(p); return this;
        }
        E imagen(String titulo, String archivo, String texto) {
            int n = paginas.size();
            JsonObject p = obj("type", "modonomicon:image", "border", true);
            JsonArray im = new JsonArray(); im.add(NS + ":textures/gui/imagenes/" + archivo + ".png"); p.add("images", im);
            if (titulo != null) p.addProperty("title", t(clave(n + ".titulo"), titulo));
            if (texto != null) p.addProperty("text", t(clave(n + ".t"), texto));
            paginas.add(p); return this;
        }
        E foco(String item, String titulo, String texto) {
            int n = paginas.size();
            JsonObject it = new JsonObject(); it.addProperty("item", icono(item, "minecraft:book"));
            JsonObject p = obj("type", "modonomicon:spotlight", "text", t(clave(n + ".t"), texto));
            p.add("item", it);
            if (titulo != null) p.addProperty("title", t(clave(n + ".titulo"), titulo));
            paginas.add(p); return this;
        }
        E criatura(String entidad, String nombre, String texto, double escala) {
            int n = paginas.size();
            JsonObject p = obj("type", "modonomicon:entity", "entity_id", entidad, "scale", escala, "text", t(clave(n + ".t"), texto));
            if (nombre != null) p.addProperty("name", t(clave(n + ".nombre"), nombre));
            paginas.add(p); return this;
        }
        E receta(String receta, String titulo, String texto) {
            int n = paginas.size();
            JsonObject p = obj("type", "modonomicon:crafting_recipe", "recipe_id_1", receta);
            if (titulo != null) p.addProperty("title1", t(clave(n + ".titulo"), titulo));
            if (texto != null) p.addProperty("text", t(clave(n + ".t"), texto));
            paginas.add(p); return this;
        }
        E abre(String categoria) { abreCategoria = categoria; return this; }
        void guardar() throws Exception {
            int dx = cat.equals("primeros_pasos") ? -12 : cat.equals("teclas") ? -6 : cat.equals("mods") ? -12 : 0;
            JsonObject o = obj("category", cat, "name", t(clave("nombre"), nombre), "x", x + dx, "y", y);
            o.add("icon", iconoObj(icono));
            if (desc != null) o.addProperty("description", t(clave("desc"), desc));
            if (fondo != 0) o.addProperty("background_v_index", fondo);
            if (!padres.isEmpty()) {
                JsonArray ps = new JsonArray();
                for (String p : padres) { JsonObject po = new JsonObject(); po.addProperty("entry", p.contains("/") ? p : cat + "/" + p); ps.add(po); }
                o.add("parents", ps);
            }
            if (abreCategoria != null) o.addProperty("category_to_open", abreCategoria);
            else { JsonArray arr = new JsonArray(); paginas.forEach(arr::add); o.add("pages", arr); }
            escribir(DATA.resolve("entries/" + cat + "/" + id + ".json"), o);
        }
    }

    // ===================== 1. Bienvenida =====================
    static void bienvenida() throws Exception {
        String c = "bienvenida";
        categoria(c, "Bienvenida", NS + ":guia", 0, "amanecer", 3, new double[]{0.5, 0.8, 1.2}, 260, 140);
        new E(c, "inicio", "Bienvenido a Mundo Bros", "Empieza aquí", NS + ":guia", 0, 0)
            .imagen(null, "portada", null)
            .texto("¡Hola, nuevo Bro!", parrafos(
                "Este libro te explica todo lo que tiene el servidor: los mods, las teclas, cómo empezar y qué hacer si algo sale mal.",
                "Cada " + ORO + "ícono" + FIN + " del mapa es una página. Haz clic en uno para leerlo y usa las flechas para pasar de página.",
                "Las pestañas de la izquierda cambian de sección."))
            .guardar();
        new E(c, "como_usar", "Cómo usar la guía", "Ábrela cuando quieras", "minecraft:spyglass", -3, 2).padre("inicio")
            .texto("Ábrela cuando quieras", parrafos(
                "Hay tres formas de abrir esta guía:",
                lista("Presiona " + tecla("H") + " en cualquier momento.",
                    "El botón de libro sobre tu " + ORO + "inventario" + FIN + ".",
                    "El botón " + ORO + "Guía de Mundo Bros" + FIN + " del menú de pausa (Esc).")))
            .texto("Moverte por el libro", parrafos(
                lista("Arrastra con el mouse para mover el mapa.",
                    "La rueda del mouse acerca y aleja.",
                    "El ícono de lupa busca cualquier palabra.",
                    "Esc o clic derecho vuelve atrás."),
                "Los íconos que ya leíste se ven más claros, así sabes qué te falta."))
            .guardar();
        new E(c, "reglas", "Reglas", "Lo único obligatorio", "minecraft:writable_book", 3, 2).padre("inicio")
            .texto("Reglas de Mundo Bros", lista(
                "No rompas ni tomes lo que es de otro.",
                "PvP sí, pero no mates a quien está construyendo o no quiere pelear.",
                "Pregunta antes de construir pegado a otra casa.",
                "Nada de trampas, hacks ni duplicar objetos.",
                "Ayuda a los nuevos: todos fuimos nuevos."))
            .texto("Si hay un problema", parrafos(
                "Habla con " + ORO + "Twice7512" + FIN + " (David), que administra el servidor.",
                "Si te mataron o te robaron, cuéntalo con calma: el servidor guarda un registro de lo que pasa."))
            .guardar();
        new E(c, "servidor", "Cómo funciona el servidor", "Spawn, dormir, muertes y más", "minecraft:bell", -3, 5).padre("como_usar")
            .texto("El servidor", parrafos(
                "El servidor se " + VERDE + "enciende solo" + FIN + " cuando alguien entra y se apaga solo cuando nadie juega. Si al entrar dice que está cargando, espera uno o dos minutos y vuelve a intentar.",
                "Para entrar, usa el botón " + ORO + "Entrar a Mundo Bros" + FIN + " de la pantalla de inicio."))
            .texto("Reglas del mundo", lista(
                "Todos aparecen en la " + ORO + "aldea del spawn" + FIN + ".",
                "Con la " + VERDE + "mitad de los conectados" + FIN + " durmiendo, se hace de día.",
                "Presiona " + tecla("Tab") + " para ver la lista de jugadores y cuántas veces murió cada uno.",
                "La vida de cada jugador se ve debajo de su nombre.",
                "Los objetos se apilan hasta " + ORO + "32 768" + FIN + " en una casilla.",
                "Los Phantoms están apagados: puedes pasar noches sin dormir."))
            .guardar();
        new E(c, "primer_dia", "Tu primer día", "Ve a Primeros pasos", "minecraft:wooden_axe", 3, 5).padre("reglas").abre("primeros_pasos").guardar();
        new E(c, "kit", "Tu kit de inicio", "Lo que te regalamos", "minecraft:wooden_pickaxe", 0, 7).padre("servidor", "primer_dia")
            .texto("Tu kit", parrafos(
                "La primera vez que entras recibes:",
                lista("Esta guía.", "Un hacha y un pico de madera.", "16 panes.", "32 antorchas."),
                "Solo se entrega una vez, así que no lo pierdas al primer creeper."))
            .guardar();
    }

    // ===================== 2. Primeros pasos =====================
    static void primerosPasos() throws Exception {
        String c = "primeros_pasos";
        categoria(c, "Primeros pasos", "minecraft:wooden_axe", 1, "pergamino", 3, new double[]{0.6, 0.85, 1.0}, 420, 200);
        new E(c, "madera", "1. Madera", "Lo primero de todo", "minecraft:oak_log", 0, 0)
            .foco("minecraft:oak_log", "Consigue madera", parrafos(
                "Golpea el tronco de un árbol con tu hacha. Con " + ORO + "TreeChop" + FIN + " el árbol entero cae cuando terminas de talarlo.",
                "Si te agachas (" + tecla("Shift") + ") rompes un solo bloque, para no tumbar un árbol de tu casa."))
            .guardar();
        new E(c, "mesa", "2. Mesa de crafteo", "Para fabricar todo", "minecraft:crafting_table", 3, 0).padre("madera")
            .receta("minecraft:crafting_table", "Mesa de crafteo", "Convierte troncos en tablas y haz tu mesa.")
            .texto("¿Cómo se hace algo?", parrafos(
                "Abre tu inventario con " + tecla("E") + ". A la derecha aparece la lista de " + ORO + "JEI" + FIN + " con todos los objetos.",
                lista("Pasa el mouse sobre un objeto y presiona " + tecla("R") + " para ver su receta.",
                    tecla("U") + " muestra para qué sirve.",
                    "Escribe en la barra de abajo para buscar.")))
            .guardar();
        new E(c, "refugio", "3. Un refugio", "Antes de que oscurezca", "minecraft:oak_door", 6, 0).padre("mesa")
            .texto("Tu primera noche", parrafos(
                "Los monstruos salen de noche y en lugares oscuros. Haz una casita, pon una puerta y " + ORO + "antorchas" + FIN + " adentro y alrededor.",
                "Los mobs que te persiguen se marcan con un " + ROJO + "contorno rojo" + FIN + ", aunque estén detrás de una pared."))
            .guardar();
        new E(c, "cama", "4. Cama", "Duerme y guarda tu punto", "minecraft:red_bed", 9, -2).padre("refugio")
            .foco("minecraft:red_bed", "La cama", parrafos(
                "Necesitas 3 lanas (de ovejas) y 3 tablas. Al dormir, " + VERDE + "apareces ahí" + FIN + " si mueres.",
                "Los " + ORO + "sacos de dormir" + FIN + " de Comforts sirven para dormir lejos sin cambiar tu punto de aparición."))
            .guardar();
        new E(c, "comida", "5. Comida", "No te mueras de hambre", "minecraft:bread", 9, 2).padre("refugio")
            .texto("Comer bien", parrafos(
                "Con " + ORO + "AppleSkin" + FIN + " ves cuánto llena cada comida en tu barra de hambre.",
                "Siembra trigo, zanahorias o papas. Con " + ORO + "clic derecho" + FIN + " cosechas y se vuelve a sembrar solo.",
                "Una " + ORO + "fogata" + FIN + " encendida te cura poco a poco si estás cerca."))
            .guardar();
        new E(c, "piedra", "6. Piedra y carbón", "Herramientas mejores", "minecraft:stone_pickaxe", 12, 0).padre("cama", "comida")
            .texto("A la piedra", parrafos(
                "Con tu pico de madera saca piedra y haz herramientas de piedra: duran mucho más.",
                "Busca " + ORO + "carbón" + FIN + " para antorchas. Los minerales " + VERDE + "brillan" + FIN + " un poco, así se ven mejor en las cuevas."))
            .guardar();
        new E(c, "hierro", "7. Hierro", "El gran salto", "minecraft:iron_ingot", 15, 0).padre("piedra")
            .texto("Hierro", parrafos(
                "Funde el hierro en un horno. Los " + ORO + "Iron Furnaces" + FIN + " son hornos mejorados que funden mucho más rápido.",
                "Con " + ORO + "VeinMiner" + FIN + " rompes una veta completa: agáchate (" + tecla("Shift") + ") y rompe un mineral."))
            .guardar();
        new E(c, "mochila", "Mochila", "Más espacio", "sophisticatedbackpacks:backpack", 15, -3).padre("hierro")
            .foco("sophisticatedbackpacks:backpack", "Tu mochila", parrafos(
                "Se fabrica con cuero y un cofre. Póntela y ábrela con " + tecla("B") + " sin quitártela.",
                "Mejórala con hierro, oro y diamante para que tenga más espacio, y agrégale mejoras como recoger objetos solo."))
            .guardar();
        new E(c, "martillo", "Martillos", "Minar 3 x 3", "justhammers:iron_hammer", 15, 3).padre("hierro")
            .foco("justhammers:iron_hammer", "Martillos", "Rompen 3 x 3 bloques de un golpe: perfectos para túneles. Se ven en JEI con " + tecla("R") + ".")
            .guardar();
        new E(c, "waystones", "Waystones", "Viajar al instante", "waystones:waystone", 18, -3).padre("mochila")
            .foco("waystones:waystone", "Waystones", parrafos(
                "Piedras de teletransporte. Toca una que encuentres en una aldea para guardarla.",
                "Desde cualquier otra Waystone puedes viajar a las que ya guardaste. También se pueden fabricar."))
            .guardar();
        new E(c, "diamante", "8. Diamante", "Lo más valioso", "minecraft:diamond", 18, 0).padre("hierro")
            .texto("Diamantes", parrafos(
                "Están en lo más profundo, cerca de la lava. Lleva cubetas de agua y bloques para taparla.",
                "Con " + ORO + "Just Enough Resources" + FIN + " (en JEI) ves a qué altura sale cada mineral."))
            .guardar();
        new E(c, "encantar", "9. Encantamientos", "Herramientas mágicas", "minecraft:enchanting_table", 21, -2).padre("diamante")
            .texto("Encantar", parrafos(
                "La mesa de encantar " + ORO + "guarda el lapislázuli" + FIN + " (Easy Magic) y el yunque no se pone \"demasiado caro\" (Easy Anvils).",
                "Las herramientas encantadas tienen un " + ORO + "borde brillante" + FIN + ", y al pasar el mouse sobre un libro ves qué hace cada encantamiento."))
            .guardar();
        new E(c, "nether", "10. El Nether", "La dimensión de fuego", "minecraft:obsidian", 21, 2).padre("diamante")
            .texto("El Nether", parrafos(
                "Haz un marco de obsidiana de 4 x 5 y enciéndelo. Ve con armadura y comida.",
                "Lleva bloques: la lava está por todos lados. " + ROJO + "No pongas camas allá" + FIN + ": explotan."))
            .guardar();
        new E(c, "end", "11. El End", "El jefe final", "minecraft:ender_eye", 24, 0).padre("encantar", "nether")
            .criatura("minecraft:ender_dragon", "El dragón", "Lanza ojos de Ender para encontrar la fortaleza. Vayan en grupo: el dragón es duro.", 0.12)
            .guardar();
    }

    // ===================== 3. Teclas =====================
    static void teclas() throws Exception {
        String c = "teclas";
        categoria(c, "Teclas", "minecraft:observer", 2, "madera", 2, new double[]{0.7, 1.0}, 200, 120);
        new E(c, "basicas", "Lo básico", "Moverte por el mundo", "minecraft:leather_boots", 0, 0)
            .imagen("Moverte", "teclas_basicas", null)
            .texto("Lo básico", lista(
                tecla("W") + tecla("A") + tecla("S") + tecla("D") + " caminar",
                tecla("Espacio") + " saltar",
                tecla("Shift") + " agacharte (no te caes de los bordes)",
                tecla("Ctrl") + " correr",
                "Clic izquierdo: golpear o romper",
                "Clic derecho: usar o poner bloques"))
            .guardar();
        new E(c, "inventario", "Inventario", "Objetos y chat", "minecraft:chest", 3, 0).padre("basicas")
            .imagen("Inventario y chat", "teclas_inventario", null)
            .texto("Inventario y chat", lista(
                tecla("E") + " inventario",
                tecla("Q") + " tirar un objeto",
                tecla("F") + " pasar a la otra mano",
                tecla("1") + " a " + tecla("9") + " cambiar de casilla",
                tecla("T") + " chat, " + tecla("/") + " comandos",
                tecla("Tab") + " jugadores y muertes"))
            .texto("Trucos del mouse", lista(
                "Arrastra con clic derecho para repartir objetos.",
                "Rueda del mouse sobre un objeto: lo pasa de a uno.",
                "Clic central (rueda): ordena el cofre o la mochila.",
                tecla("Shift") + " + clic: manda el objeto al otro lado.",
                "Basurero: la casilla de basura del inventario borra objetos."))
            .guardar();
        new E(c, "mods", "Teclas de los mods", "Mochila, mapa y más", "sophisticatedbackpacks:backpack", 6, 0).padre("inventario")
            .imagen("Mods", "teclas_mods", null)
            .texto("Teclas de los mods", lista(
                tecla("B") + " abrir la mochila",
                tecla("R") + " cinturón de herramientas, " + tecla("V") + " usar su casilla",
                tecla("G") + " accesorios (anillos, amuletos)",
                tecla("M") + " mapa completo",
                tecla("N") + " marcar un punto en el mapa",
                tecla("Y") + " lista de puntos marcados"))
            .guardar();
        new E(c, "extra", "Extras", "Guía, zoom, cámara", "minecraft:spyglass", 9, 0).padre("mods")
            .imagen("Extras", "teclas_extra", null)
            .texto("Extras", lista(
                tecla("H") + " esta guía",
                tecla("J") + " dónde quedó tu cuerpo al morir",
                tecla("Z") + " zoom (mantén presionado)",
                tecla("L") + " logros",
                tecla("F5") + " cambiar la cámara",
                tecla("F2") + " captura de pantalla",
                tecla("F6") + " volver a ver la intro"))
            .guardar();
        new E(c, "cambiar", "Cambiar teclas", "A tu gusto", "minecraft:lever", 12, 0).padre("extra")
            .texto("Cambiar una tecla", parrafos(
                "Ve a Opciones > Controles > Asignar teclas. Arriba hay un " + ORO + "buscador" + FIN + ": escribe \"mochila\" o \"mapa\" para encontrar la tecla rápido.",
                "Si una tecla sale en " + ROJO + "rojo" + FIN + ", está repetida con otra acción."))
            .guardar();
    }

    // ===================== 4. Mods útiles (desde el catálogo) =====================
    static final Map<String, String> ICONOS = new HashMap<>();
    static {
        String[][] m = {
            {"waystones", "waystones:waystone"}, {"natures-compass", "naturescompass:naturescompass"}, {"explorers-compass", "explorerscompass:explorerscompass"},
            {"comforts", "comforts:sleeping_bag_red"}, {"sophisticated-backpacks", "sophisticatedbackpacks:backpack"}, {"sophisticated-storage", "sophisticatedstorage:chest"},
            {"carry-on", "minecraft:chest"}, {"trashslot", "minecraft:lava_bucket"}, {"mouse-tweaks", "minecraft:hopper"}, {"clientsort", "minecraft:barrel"},
            {"shulkerboxtooltip", "minecraft:shulker_box"}, {"sensible-stackables", "minecraft:cobblestone"}, {"iron-furnaces", "ironfurnaces:iron_furnace"},
            {"torchmaster", "torchmaster:megatorch"}, {"easy-anvils", "minecraft:anvil"}, {"easy-magic", "minecraft:enchanting_table"}, {"artifacts", "artifacts:night_vision_goggles"},
            {"tool-belt", "toolbelt:belt"}, {"visual-workbench", "minecraft:crafting_table"}, {"grind-enchantments", "minecraft:grindstone"}, {"just-hammers", "justhammers:iron_hammer"},
            {"leaves-be-gone", "minecraft:oak_leaves"}, {"treechop", "minecraft:iron_axe"}, {"veinminer", "minecraft:iron_pickaxe"}, {"rightclickharvest", "minecraft:wheat"},
            {"smarter-farmers-farmers-replant", "minecraft:carrot"}, {"infinite-trading", "minecraft:emerald"}, {"jei", "minecraft:knowledge_book"}, {"jade", "minecraft:spyglass"},
            {"just-enough-resources-jer", "minecraft:diamond_ore"}, {"appleskin", "minecraft:golden_apple"}, {"enchantment-descriptions", "minecraft:enchanted_book"},
            {"controlling", "minecraft:lever"}, {"chat-heads", "minecraft:player_head"}, {"polymorph", "minecraft:crafting_table"}, {"item-highlighter", "minecraft:glow_ink_sac"},
            {"just-zoom", "minecraft:spyglass"}, {"overflowing-bars", "minecraft:golden_apple"}, {"diorama-map", "minecraft:filled_map"}, {"loot-journal", "minecraft:writable_book"},
            {"lootr", "lootr:lootr_chest"}, {"geophilic", "minecraft:oak_sapling"}, {"yungs-cave-biomes", "minecraft:pointed_dripstone"}, {"village-spawn-point", "minecraft:bell"},
            {"travelers-compass", "minecraft:recovery_compass"}, {"better-village", "minecraft:hay_block"}, {"yungs-better-mineshafts", "minecraft:rail"},
            {"yungs-better-nether-fortresses", "minecraft:nether_bricks"}, {"elytra-slot", "minecraft:elytra"}, {"better-climbing", "minecraft:ladder"}, {"double-doors", "minecraft:oak_door"},
            {"easy-elytra-takeoff", "minecraft:firework_rocket"}, {"netherportalfix", "minecraft:obsidian"}, {"quicker-connect-button", "minecraft:compass"},
            {"corpse", "minecraft:skeleton_skull"}, {"charm-of-undying", "minecraft:totem_of_undying"}, {"healing-campfire", "minecraft:campfire"}, {"alerta-roja", "minecraft:redstone_torch"},
            {"iris", "minecraft:ender_eye"}, {"lambdynamiclights", "minecraft:torch"}, {"fallingleavesforge", "minecraft:oak_leaves"}, {"clear-water", "minecraft:water_bucket"},
            {"glowing-emissive-ores-definitive-edition", "minecraft:diamond_ore"}, {"ambientsounds", "minecraft:jukebox"}, {"extrasoundsforge", "minecraft:note_block"},
            {"continuity", "minecraft:glass"}, {"3dskinlayers", "minecraft:leather_chestplate"}, {"jacaranda", "minecraft:enchanted_golden_apple"}, {"subtle-effects", "minecraft:glowstone_dust"},
            {"visuality-forge", "minecraft:amethyst_shard"}, {"bettergrassify", "minecraft:grass_block"}, {"fwa", "minecraft:chest"}, {"reimagined-intro", "minecraft:painting"},
            {"immersive-hotbar", "minecraft:iron_sword"}, {"immersive-armor-hud", "minecraft:iron_chestplate"}, {"aggroindicator", "minecraft:zombie_head"},
            {"cinematic-respawn", "minecraft:recovery_compass"}, {"fancy-toasts", "minecraft:goat_horn"}, {"distinct-potions", "minecraft:potion"}, {"stylish-effects", "minecraft:brewing_stand"},
            {"item-borders", "minecraft:gold_ingot"}, {"chatanimation", "minecraft:oak_sign"}, {"blur-plus", "minecraft:tinted_glass"}, {"particular-reforged", "minecraft:blaze_powder"}, {"modelfix", "minecraft:scaffolding"}, {"loading-backgrounds", "minecraft:map"}, {"better-world-loading", "minecraft:clock"}, {"rrls", "minecraft:ender_pearl"}, {"yungs-menu-tweaks", "minecraft:oak_hanging_sign"}, {"dark-window-bar", "minecraft:black_stained_glass"}, {"smooth-gui", "minecraft:feather"}, {"minecraft-cursor", "minecraft:arrow"}, {"satisfying-buttons", "minecraft:stone_button"}, {"clean-tooltips", "minecraft:paper"}, {"raised", "minecraft:piston"}, {"beautified-chat-client", "minecraft:name_tag"}, {"lambdynamiclights", "minecraft:lantern"},
            {"enhanced-boss-bars-mod", "minecraft:dragon_head"}, {"cubes-without-borders", "minecraft:item_frame"}, {"no_fog", "minecraft:white_stained_glass"},
        };
        for (String[] p : m) ICONOS.put(p[0], p[1]);
    }
    static final String[][] GRUPOS_UTILES = {
        {"moverse", "Moverse", "minecraft:compass"}, {"explorar", "Explorar", "minecraft:map"}, {"inventario", "Inventario", "minecraft:chest"},
        {"herramientas", "Equipo y base", "minecraft:anvil"}, {"minar", "Minar y granja", "minecraft:iron_pickaxe"}, {"informacion", "Información", "minecraft:knowledge_book"},
    };

    static void modsUtiles(Path repo) throws Exception {
        String c = "mods";
        categoria(c, "Mods útiles", "minecraft:chest", 3, "aurora", 3, new double[]{0.5, 0.8, 1.15}, 520, 260);
        JsonArray fichas = fichas(repo);
        Map<String, String> nombres = nombres(repo);
        int gx = 0;
        for (String[] g : GRUPOS_UTILES) {
            List<JsonObject> deGrupo = new ArrayList<>();
            for (JsonElement el : fichas) {
                JsonObject f = el.getAsJsonObject(); String cat = f.get("c").getAsString();
                if (cat.equals(g[0]) || (g[0].equals("minar") && cat.equals("granja"))) deGrupo.add(f);
            }
            if (g[0].equals("minar")) { deGrupo.add(sintetica("treechop", "Talar un árbol entero.", "Golpea el tronco hasta que caiga todo el árbol.", "Agáchate (Shift) para romper un solo bloque."));
                deGrupo.add(sintetica("veinminer", "Rompe una veta entera de mineral.", "Agáchate (Shift) y rompe un mineral.", "Por defecto funciona solo con minerales.")); }
            new E(c, "g_" + g[0], g[1], deGrupo.size() + " mods", g[2], gx, 0).fondo(1)
                .texto(g[1], parrafos("Toca los íconos de abajo para ver qué hace cada mod de este grupo.", "Hay " + deGrupo.size() + " en total."))
                .guardar();
            int i = 0;
            for (JsonObject f : deGrupo) {
                int col = i % 2, fila = i / 2;
                ficha(c, f, nombres, gx - 1 + col * 2, 3 + fila * 2, "g_" + g[0]);
                i++;
            }
            gx += 5;
        }
    }

    static void loBonito(Path repo) throws Exception {
        String c = "bonito";
        categoria(c, "Lo que se ve y suena", "minecraft:painting", 4, "cosmos", 3, new double[]{0.45, 0.8, 1.2}, 360, 220);
        JsonArray fichas = fichas(repo); Map<String, String> nombres = nombres(repo);
        new E(c, "intro", "Lo bonito del pack", "Todo lo visual", "minecraft:painting", 0, 0).fondo(1)
            .texto("Lo que se ve y suena", parrafos(
                "Estos mods no cambian cómo se juega: hacen que todo se vea y suene mejor.",
                "Casi todos funcionan solos. Si alguno no te gusta, la mayoría se puede ajustar en Opciones > Mods."))
            .guardar();
        int i = 0;
        for (JsonElement el : fichas) {
            JsonObject f = el.getAsJsonObject();
            if (!f.get("c").getAsString().equals("visual")) continue;
            int col = i % 8, fila = i / 8;
            ficha(c, f, nombres, (col - 4) * 2 + 1, 3 + fila * 2, null);
            i++;
        }
    }

    static void peligros(Path repo) throws Exception {
        String c = "peligros";
        categoria(c, "Peligros y muerte", "minecraft:skeleton_skull", 5, "nether", 2, new double[]{0.6, 1.1}, 260, 160);
        new E(c, "alerta", "Mobs que te persiguen", "El contorno rojo", "minecraft:redstone_torch", 0, 0)
            .criatura("minecraft:zombie", "Te vio", "Cuando un mob te persigue o te ataca, se pinta con un " + ROJO + "contorno rojo" + FIN + " que se ve a través de las paredes. Si deja de seguirte, se apaga.", 0.9)
            .guardar();
        new E(c, "morir", "Si mueres", "Tu cuerpo te espera", "minecraft:skeleton_skull", 3, 2).padre("alerta")
            .texto("Si mueres", parrafos(
                "Tus cosas no se riegan por el suelo: quedan guardadas en tu " + ORO + "cuerpo" + FIN + ", justo donde moriste.",
                lista("Solo " + VERDE + "tú" + FIN + " puedes abrirlo.", "Presiona " + tecla("J") + " para ver dónde quedó.", "Ve rápido, sobre todo si moriste en lava.")))
            .guardar();
        new E(c, "totem", "Tótem de la inmortalidad", "Una segunda vida", "minecraft:totem_of_undying", 6, 0).padre("alerta")
            .foco("minecraft:totem_of_undying", "Tótem", "Lo sueltan los evocadores de las mansiones. Ponlo en la casilla de " + ORO + "accesorios" + FIN + " (" + tecla("G") + ") y te salva de morir sin ocupar tu mano.")
            .guardar();
        new E(c, "creeper", "Creepers", "¡Psssss!", "minecraft:creeper_head", -3, 2).padre("alerta")
            .criatura("minecraft:creeper", "Creeper", "Se acerca sin hacer ruido y explota. Si escuchas el siseo, " + ROJO + "aléjate" + FIN + " o golpéalo para empujarlo.", 0.9)
            .guardar();
        new E(c, "pvp", "PvP", "Pelear con otros", "minecraft:iron_sword", 0, 4).padre("morir", "creeper")
            .texto("PvP", parrafos(
                "En el servidor se puede pelear entre jugadores. La vida de cada uno sale debajo de su nombre.",
                "Respeta la regla: " + ORO + "no ataques a quien está construyendo o no quiere pelear" + FIN + "."))
            .guardar();
        new E(c, "curarse", "Curarte", "Recupera vida", "minecraft:campfire", 6, 4).padre("totem")
            .texto("Curarte", lista(
                "Come para que la vida suba sola (mira tu barra de hambre).",
                "Quédate cerca de una " + ORO + "fogata" + FIN + " encendida.",
                "Las pociones de curación y regeneración ayudan en peleas."))
            .guardar();
    }

    // ---------- Ficha de un mod ----------
    static JsonObject sintetica(String s, String que, String uso1, String uso2) {
        JsonObject f = new JsonObject(); f.addProperty("s", s); f.addProperty("que", que);
        JsonArray u = new JsonArray(); u.add(uso1); u.add(uso2); f.add("uso", u); return f;
    }
    static void ficha(String cat, JsonObject f, Map<String, String> nombres, int x, int y, String padre) throws Exception {
        String s = f.get("s").getAsString();
        String nombre = nombres.getOrDefault(s, s);
        String que = f.has("que") && !f.get("que").isJsonNull() ? f.get("que").getAsString() : "";
        List<String> usos = new ArrayList<>();
        if (f.has("uso") && f.get("uso").isJsonArray()) for (JsonElement u : f.getAsJsonArray("uso")) usos.add(u.getAsString());
        String teclaTxt = f.has("tecla") && !f.get("tecla").isJsonNull() ? "\\\n\\\nTecla: " + tecla(f.get("tecla").getAsString()) : "";
        String id = s.replaceAll("[^a-z0-9_]", "_");
        E e = new E(cat, id, nombre, corto(que), ICONOS.getOrDefault(s, cat.equals("bonito") ? "minecraft:painting" : "minecraft:book"), x, y);
        if (padre != null) e.padre(padre);
        String texto = que + (usos.isEmpty() ? "" : "\\\n\\\n" + ORO + "Cómo se usa" + FIN + "\\\n\n" + lista(usos.toArray(new String[0]))) + teclaTxt;
        e.texto(nombre, texto).guardar();
    }
    static String corto(String s) { return s.length() <= 48 ? s : s.substring(0, 45).replaceAll("\\s+\\S*$", "") + "…"; }

    // ---------- Utilidades ----------
    static JsonArray fichas(Path repo) throws Exception { return JsonParser.parseString(Files.readString(repo.resolve("catalogo/fichas-pack.json"), StandardCharsets.UTF_8)).getAsJsonArray(); }
    static Map<String, String> nombres(Path repo) throws Exception {
        Map<String, String> m = new HashMap<>();
        try (var st = Files.list(repo.resolve("mods"))) {
            for (Path p : (Iterable<Path>) st::iterator) {
                String f = p.getFileName().toString(); if (!f.endsWith(".pw.toml")) continue;
                for (String l : Files.readAllLines(p)) if (l.startsWith("name = ")) { m.put(f.replace(".pw.toml", ""), l.substring(8, l.length() - 1).replaceAll(" \\(.*\\)$", "").replace(" - Forge", "")); break; }
            }
        }
        m.put("alerta-roja", "Alerta Roja"); m.put("treechop", "TreeChop"); m.put("veinminer", "VeinMiner");
        return m;
    }
    static String icono(String id, String respaldo) {
        if (id.endsWith(".png")) return id;
        if (ITEMS.contains(id)) return id;
        System.out.println("  ícono sin modelo, uso " + respaldo + ": " + id);
        return respaldo;
    }
    static JsonObject iconoObj(String id) { JsonObject o = new JsonObject(); o.addProperty("item", icono(id, "minecraft:book")); return o; }
    static String t(String clave, String texto) { String k = "book." + NS + "." + LIBRO + "." + clave; LANG.put(k, texto); return k; }
    static JsonObject obj(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            Object v = kv[i + 1]; String k = (String) kv[i];
            if (v instanceof Number n) o.addProperty(k, n); else if (v instanceof Boolean b) o.addProperty(k, b); else o.addProperty(k, String.valueOf(v));
        }
        return o;
    }
    static void escribir(Path p, JsonObject o) throws Exception { Files.createDirectories(p.getParent()); Files.writeString(p, GSON.toJson(o), StandardCharsets.UTF_8); }
    static void borrar(Path p) throws Exception { if (!Files.exists(p)) return; try (var w = Files.walk(p)) { w.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); } }
    static long contar(Path p) throws Exception { try (var w = Files.walk(p)) { return w.filter(Files::isRegularFile).count(); } }
}
