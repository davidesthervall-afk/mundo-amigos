# Mundo Amigos

Modpack de Minecraft Java **1.21.1** con **NeoForge** para el servidor de los amigos.
Los mods se instalan y se actualizan solos: nadie tiene que tocar carpetas.

## Para jugar (amigos)

Solo se hace una vez:

1. Descarga **[Instalar.bat](https://davidesthervall-afk.github.io/mundo-amigos/instalador/Instalar.bat)** y ábrelo con doble clic.
   - Si Windows muestra *"Windows protegió su PC"*, toca **Más información** → **Ejecutar de todas formas**.
2. Se abre **Prism Launcher** con la instancia **Mundo Amigos** ya agregada.
3. Inicia sesión con tu **cuenta de Microsoft** (el botón de cuentas, arriba a la derecha).
4. Selecciona **Mundo Amigos** y dale a **Iniciar**.

Cada vez que abras el juego, primero aparece una ventanita que descarga los mods nuevos y borra los que ya no se usan. Después abre Minecraft normal.

**Si el instalador no funciona:** instala Prism Launcher desde [prismlauncher.org](https://prismlauncher.org), descarga [MundoAmigos.zip](https://davidesthervall-afk.github.io/mundo-amigos/instalador/MundoAmigos.zip) y arrástralo a la ventana de Prism.

## Qué trae el modpack

Mods de utilidad para avanzar más rápido. No cambian el estilo de Minecraft.

| Para qué | Mods |
|---|---|
| Moverse | **Waystones**: piedras para teletransportarse entre lugares que ya descubriste. Aparecen en el mapa. **Elytra Slot** (élitra y armadura de pecho a la vez), **Better Climbing** (subir escaleras más rápido) |
| Explorar | **Nature's Compass** (brújula que busca biomas), **Explorer's Compass** (brújula que busca estructuras), **Comforts** (sacos de dormir que no cambian tu punto de aparición), **Lootr** (cada uno tiene su propio botín en los cofres) |
| Mundo | **Geophilic** (biomas mejorados), **ChoiceTheorem's Overhauled Village** (aldeas nuevas por bioma), **YUNG's Cave Biomes** (cuevas nuevas), **Creeper Overhaul** (creepers distintos por bioma). Se ven en las zonas que todavía no se han explorado. |
| Minar y talar | **FTB Ultimine**: mantén presionada la tecla de arriba a la izquierda, al lado del 1, y rompe una veta o un árbol entero de un golpe. Gasta hambre. **Just Hammers**: martillos que rompen 3 × 3 bloques. |
| Inventario | **Sophisticated Backpacks** (mochilas), **Sophisticated Storage** (cofres que se mejoran), **Client Sort** (ordenar con un clic), **Mouse Tweaks**, **Carry On** (Shift + clic derecho con la mano vacía para cargar un cofre lleno), **Trash Slot** |
| Equipo y base | **Tool Belt** (cinturón para cambiar de herramienta rápido), **Iron Furnaces** (hornos más rápidos por nivel), **Torchmaster** (antorcha gigante que evita monstruos), **Easy Anvils** (sin el "demasiado caro"), **Easy Magic** (la mesa de encantar guarda el lapislázuli), **Visual Workbench** (los objetos se quedan en la mesa de crafteo), **Artifacts** (accesorios que se encuentran explorando) |
| Información | **Xaero's Minimap y World Map**, **JEI** (recetas de todo), **Just Enough Resources** (dónde salen los minerales), **Jade** (qué estás mirando), **AppleSkin**, **Enchantment Descriptions**, **Durability Tooltip**, **Pick Up Notifier**, **Item Highlighter**, **Overflowing Bars**, **Chat Heads**, **Just Zoom**, **Polymorph**, **Controlling** (buscador de teclas) |
| Si mueres | **Corpse**: tus cosas quedan en un cuerpo donde moriste. **Charm of Undying**: el tótem funciona desde una ranura de accesorios. |
| Se ve mejor | **Iris** (shaders opcionales: solo si tu PC aguanta), **Legendary Tooltips**, **Item Borders** |
| Vanilla mejorado (van en el servidor, no descargas nada) | **RightClickHarvest** (clic derecho cosecha y resiembra), **Leaves Be Gone**, **Double Doors**, **Easy Elytra Takeoff**, **NetherPortalFix**, **Smarter Farmers**, **Infinite Trading**, **Villager Death Messages**, **Healing Campfire** (la fogata cura), **Village Spawn Point** (el mundo empieza en una aldea), **Dynamic Lights** (la antorcha en la mano ilumina) |
| Vanilla mejorado (en tu PC, muy ligeros) | **Shulker Box Tooltip**, **Cut Through** (golpear a través del pasto), **Grind Enchantments** (pasar encantamientos a libros con la piedra de afilar), **Bad Wither No Cookie** |
| Rendimiento (no se notan) | Sodium, Sodium Extra, Lithium, ModernFix, FerriteCore, Entity Culling, ImmediatelyFast, Clumps, Default Options (teclas del pack sin choques), Let Me Despawn, AI Improvements, Alternate Current, Neruina |

## Teclas útiles

| Tecla | Qué hace |
|---|---|
| Mantener la tecla de al lado del 1 | FTB Ultimine: romper una veta o un árbol entero |
| **B** | Abrir la mochila |
| **R** / **V** | Cinturón de herramientas: abrir / usar la ranura |
| **M** | Mapa completo |
| **N** / **U** | Crear un punto en el mapa / ver la lista de puntos |
| **J** | Historial de muertes (dónde quedó tu cuerpo) |
| **R** / **U** con el inventario abierto | JEI: ver la receta / ver los usos del objeto |

Si cambias una tecla en **Opciones → Controles**, se queda como la dejaste.

## Para administrar los mods (David)

Doble clic en **`Administrar mods.bat`**: menú para agregar, quitar, ver y actualizar mods. Cada cambio se publica solo en GitHub y les llega a todos la próxima vez que abran el juego.

| Archivo | Qué hace |
|---|---|
| `pack.toml`, `index.toml`, `mods/` | El modpack en formato [packwiz](https://packwiz.infra.link) (esto es lo que lee el juego) |
| `herramientas/` | Scripts para administrar los mods y generar el instalador |
| `instalador/` | Lo que descargan los amigos: `Instalar.bat` y `MundoAmigos.zip` |
