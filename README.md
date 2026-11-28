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

## Para administrar los mods (David)

Doble clic en **`Administrar mods.bat`**: menú para agregar, quitar, ver y actualizar mods. Cada cambio se publica solo en GitHub y les llega a todos la próxima vez que abran el juego.

| Archivo | Qué hace |
|---|---|
| `pack.toml`, `index.toml`, `mods/` | El modpack en formato [packwiz](https://packwiz.infra.link) (esto es lo que lee el juego) |
| `herramientas/` | Scripts para administrar los mods y generar el instalador |
| `instalador/` | Lo que descargan los amigos: `Instalar.bat` y `MundoAmigos.zip` |
