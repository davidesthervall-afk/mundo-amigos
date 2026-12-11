package cr.mundoamigos.mundobros;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Si el jugador marcó Litematica al instalar el pack, la primera vez le deja
 * lo mismo que tiene David: la configuración (teclas con coma, colocación fácil,
 * sin bloqueo de errores, protocolo v3 que el servidor entiende), los planos de
 * la Academia y el mundo "Academia Litematica" nuevo, sin nada jugado.
 * Nunca pisa un archivo que ya exista.
 */
final class Litematica {
    private Litematica() {}

    static void preparar() {
        try {
            if (!ModList.get().isLoaded("litematica")) return;
            Path juego = FMLPaths.GAMEDIR.get();
            try (InputStream lista = abrir("litematica-lista.txt")) {
                if (lista == null) return;
                BufferedReader r = new BufferedReader(new InputStreamReader(lista, StandardCharsets.UTF_8));
                String linea;
                boolean mundoNuevo = !Files.exists(juego.resolve("saves/Academia Litematica"));
                while ((linea = r.readLine()) != null) {
                    linea = linea.strip();
                    if (linea.isEmpty()) continue;
                    if (linea.startsWith("saves/") && !mundoNuevo) continue;
                    Path destino = juego.resolve(linea);
                    if (Files.exists(destino)) continue;
                    try (InputStream in = abrir("litematica/" + linea)) {
                        if (in == null) continue;
                        Files.createDirectories(destino.getParent());
                        Files.copy(in, destino);
                    }
                }
            }
        } catch (Throwable e) {
            com.mojang.logging.LogUtils.getLogger().warn("Mundo Bros: no se pudieron preparar los archivos de Litematica", e);
        }
    }

    private static InputStream abrir(String ruta) {
        return Litematica.class.getResourceAsStream("/mundobros_extras/" + ruta);
    }
}
