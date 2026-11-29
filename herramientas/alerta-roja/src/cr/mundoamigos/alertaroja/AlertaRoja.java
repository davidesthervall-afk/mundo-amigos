package cr.mundoamigos.alertaroja;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Alerta Roja: los mobs que te persiguen o te atacan brillan con un contorno rojo que se ve a través de los bloques.
 * Aggro Indicator ya le avisa al juego qué mobs te tienen en la mira; este mod lee esa lista y pinta el contorno.
 * Todo pasa en tu juego: el servidor y los demás jugadores no ven nada distinto.
 * NeoForge exige que esta clase tenga un solo constructor público.
 */
@Mod(value = "alertaroja", dist = Dist.CLIENT)
public final class AlertaRoja {
    private static final Logger LOG = LoggerFactory.getLogger("Alerta Roja");
    private static final String EQUIPO = "mundoamigos_alerta";
    private static final byte BRILLO = 0x40; // bandera 6 de Entity: "brillando"

    private final Set<UUID> marcados = new HashSet<>();
    private Field mapaAggro;
    private EntityDataAccessor<Byte> banderas;
    private boolean roto;

    public AlertaRoja(IEventBus busDelMod) {
        NeoForge.EVENT_BUS.addListener(this::cadaTick);
    }

    private void cadaTick(ClientTickEvent.Post evento) {
        if (roto) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel nivel = mc.level;
        if (nivel == null || mc.player == null) {
            marcados.clear();
            return;
        }
        try {
            Set<UUID> enLaMira = leerAggro();
            Scoreboard tabla = nivel.getScoreboard();
            PlayerTeam equipo = equipo(tabla);
            Set<UUID> ahora = new HashSet<>();
            for (Entity ent : nivel.entitiesForRendering()) {
                UUID id = ent.getUUID();
                if (enLaMira.contains(id) && ent.isAlive()) {
                    ahora.add(id);
                    brillo(ent, true);
                    if (tabla.getPlayersTeam(ent.getScoreboardName()) == null) {
                        tabla.addPlayerToTeam(ent.getScoreboardName(), equipo);
                    }
                } else if (marcados.contains(id)) {
                    boolean efecto = ent instanceof LivingEntity vivo && vivo.hasEffect(MobEffects.GLOWING);
                    if (!efecto) brillo(ent, false);
                    if (tabla.getPlayersTeam(ent.getScoreboardName()) == equipo) {
                        tabla.removePlayerFromTeam(ent.getScoreboardName(), equipo);
                    }
                }
            }
            marcados.clear();
            marcados.addAll(ahora);
        } catch (Throwable t) {
            roto = true;
            LOG.error("Alerta Roja se desactivó por un error", t);
        }
    }

    /** UUID de los mobs que te tienen en la mira, según Aggro Indicator. */
    @SuppressWarnings("unchecked")
    private Set<UUID> leerAggro() throws ReflectiveOperationException {
        if (mapaAggro == null) {
            Class<?> c = Class.forName("io.github.raverbury.aggroindicator.client.AlertRenderer");
            mapaAggro = c.getDeclaredField("entityUuidSet");
            mapaAggro.setAccessible(true);
        }
        Map<UUID, ?> mapa = (Map<UUID, ?>) mapaAggro.get(null);
        return mapa == null ? Collections.emptySet() : new HashSet<>(mapa.keySet());
    }

    /** Equipo local (solo en tu juego) de color rojo: el contorno toma el color del equipo. */
    private static PlayerTeam equipo(Scoreboard tabla) {
        PlayerTeam equipo = tabla.getPlayerTeam(EQUIPO);
        if (equipo == null) {
            equipo = tabla.addPlayerTeam(EQUIPO);
            equipo.setColor(ChatFormatting.RED);
        }
        return equipo;
    }

    @SuppressWarnings("unchecked")
    private void brillo(Entity ent, boolean encendido) throws ReflectiveOperationException {
        if (banderas == null) {
            Field f = Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID");
            f.setAccessible(true);
            banderas = (EntityDataAccessor<Byte>) f.get(null);
        }
        byte actual = ent.getEntityData().get(banderas);
        byte nuevo = (byte) (encendido ? actual | BRILLO : actual & ~BRILLO);
        if (nuevo != actual) ent.getEntityData().set(banderas, nuevo);
    }
}
