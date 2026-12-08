package cr.mundoamigos.mundobros;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Sala de espera propia para entrar a Mundo Bros cuando el servidor de exaroton está apagado.
 * Lee el estado en el puerto 25565 de exaroton, enciende el servidor con un intento de entrada
 * y entra solo cuando el servidor dice "Online". Reintenta si la primera conexión falla.
 */
public final class SalaEspera extends Screen {
    static final String HOST = "mundoamigos.exaroton.me";
    static SalaEspera actual;

    private enum Modo { REVISANDO, ENCENDIENDO, UNIENDO }

    private final Screen anterior;
    private final long inicio = Util.getMillis();
    private Modo modo = Modo.REVISANDO;
    private volatile String estado = "Revisando el servidor…";
    private volatile String detalle = "";
    private volatile boolean online, pingEnCurso;
    private boolean disparado, sonado;
    private int intentos, ticks, esperaReintento;
    private String ultimoMotivo = "";

    public SalaEspera(Screen anterior) {
        super(Component.literal("Entrando a Mundo Bros"));
        this.anterior = anterior;
        actual = this;
    }

    boolean activa() { return actual == this; }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Cancelar"), b -> cancelar())
            .bounds(width / 2 - 100, height - 40, 200, 20).build());
        if (ticks == 0) pedirEstado();
    }

    private void cancelar() {
        actual = null;
        minecraft.setScreen(anterior);
    }

    @Override
    public void onClose() { cancelar(); }

    @Override
    public boolean shouldCloseOnEsc() { return true; }

    // Ping al servidor real (el de verdad, por SRV): exaroton tarda hasta un minuto en
    // cambiar su propio estado a "Online", pero el servidor contesta en cuanto termina de cargar.
    private final ServerStatusPinger pinger = new ServerStatusPinger();
    private boolean pingRealEnCurso;
    private long pingRealDesde;

    private void pedirEstadoReal() {
        if (pingRealEnCurso && Util.getMillis() - pingRealDesde < 6000) return;
        pinger.removeAll();
        pingRealEnCurso = true; pingRealDesde = Util.getMillis();
        ServerData datos = new ServerData("Mundo Bros", HOST, ServerData.Type.OTHER);
        try {
            pinger.pingServer(datos, () -> {}, () -> {
                pingRealEnCurso = false;
                String v = datos.version == null ? "" : datos.version.getString().toLowerCase();
                // el proxy de exaroton contesta "Online/Loading/Offline"; el servidor de verdad, la versión del juego
                if (v.contains("1.21") && !v.matches(".*(online|loading|offline|starting|stopping|saving).*")) online = true;
            });
        } catch (Exception e) { pingRealEnCurso = false; }
    }

    @Override
    public void removed() { pinger.removeAll(); super.removed(); }

    @Override
    public void tick() {
        ticks++;
        pinger.tick();
        if (ticks % 60 == 0) pedirEstado();           // estado de exaroton cada 3 segundos (texto en pantalla)
        if (ticks % 30 == 15 && disparado && modo != Modo.UNIENDO) pedirEstadoReal(); // servidor real cada 1.5 s
        if (esperaReintento > 0 && --esperaReintento == 0) entrar();
        if (online && modo != Modo.UNIENDO && esperaReintento == 0) {
            if (!sonado) { sonado = true; minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.0F)); }
            esperaReintento = 10;                        // medio segundo y entra
            modo = Modo.UNIENDO;
            estado = "¡Listo! Entrando…";
        }
    }

    /** Llamado cuando una conexión termina en la pantalla de desconexión: volvemos aquí. */
    void alDesconectar(String motivo) {
        ultimoMotivo = motivo == null ? "" : motivo;
        if (modo == Modo.UNIENDO) {
            if (intentos >= 6) { estado = "No se pudo entrar"; detalle = "Prueba otra vez en un minuto. " + ultimoMotivo; modo = Modo.REVISANDO; online = false; return; }
            estado = "Reintentando…";
            esperaReintento = 100;                       // 5 s
        } else {
            modo = Modo.ENCENDIENDO;
            estado = "Encendiendo el servidor…";
        }
    }

    private void entrar() {
        intentos++;
        ServerData datos = new ServerData("Mundo Bros", HOST, ServerData.Type.OTHER);
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(HOST), datos, false, null);
    }

    /** Un intento de entrada por el puerto 25565 de exaroton: es lo que enciende el servidor. */
    private void encender() {
        disparado = true;
        modo = Modo.ENCENDIENDO;
        estado = "Encendiendo el servidor…";
        String dir = HOST + ":25565";
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(dir), new ServerData("Mundo Bros", dir, ServerData.Type.OTHER), false, null);
    }

    private void pedirEstado() {
        if (pingEnCurso) return;
        pingEnCurso = true;
        Util.backgroundExecutor().execute(() -> {
            try {
                JsonObject j = ping();
                String version = limpiar(j.getAsJsonObject("version").get("name").getAsString());
                String desc = j.has("description") ? limpiar(textoDe(j.get("description"))) : "";
                boolean esOnline = version.toLowerCase().contains("online");
                Minecraft.getInstance().execute(() -> alEstado(version, desc, esOnline));
            } catch (Exception e) {
                Minecraft.getInstance().execute(() -> { if (modo != Modo.UNIENDO) { estado = "Sin respuesta de exaroton"; detalle = "Revisa tu internet; sigo intentando."; } });
            } finally { pingEnCurso = false; }
        });
    }

    private void alEstado(String version, String desc, boolean esOnline) {
        if (!activa()) return;
        if (esOnline) { online = true; detalle = ""; return; }
        if (online) return;                              // el servidor real ya contestó: exaroton se quedó atrás
        if (modo != Modo.UNIENDO) { estado = version.isBlank() ? "Encendiendo el servidor…" : version; detalle = desc; }
        if (!disparado) encender();
    }

    // ---------- ping de estado (protocolo de la lista de servidores) ----------
    private static JsonObject ping() throws IOException {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(HOST, 25565), 4000);
            s.setSoTimeout(4000);
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream h = new DataOutputStream(b);
            varint(h, 0); varint(h, 767);
            byte[] hb = HOST.getBytes(StandardCharsets.UTF_8); varint(h, hb.length); h.write(hb);
            h.writeShort(25565); varint(h, 1);
            DataOutputStream o = new DataOutputStream(s.getOutputStream());
            varint(o, b.size()); o.write(b.toByteArray()); o.writeByte(1); o.writeByte(0); o.flush();
            DataInputStream in = new DataInputStream(s.getInputStream());
            leerVarint(in); leerVarint(in);
            byte[] js = new byte[leerVarint(in)]; in.readFully(js);
            return JsonParser.parseString(new String(js, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    private static void varint(DataOutputStream o, int v) throws IOException { while ((v & ~0x7F) != 0) { o.writeByte((v & 0x7F) | 0x80); v >>>= 7; } o.writeByte(v); }
    private static int leerVarint(DataInputStream in) throws IOException { int n = 0, s = 0, b; do { b = in.readByte(); n |= (b & 0x7F) << s; s += 7; } while ((b & 0x80) != 0 && s < 35); return n; }
    private static String textoDe(com.google.gson.JsonElement e) {
        if (e.isJsonPrimitive()) return e.getAsString();
        if (!e.isJsonObject()) return "";
        JsonObject o = e.getAsJsonObject(); StringBuilder sb = new StringBuilder(o.has("text") ? o.get("text").getAsString() : "");
        if (o.has("extra")) for (var x : o.getAsJsonArray("extra")) sb.append(textoDe(x));
        return sb.toString();
    }
    private static String limpiar(String s) { return s.replaceAll("§.", "").replace("●", "").trim(); }

    // ---------- dibujo ----------
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int cx = width / 2, y = height / 2 - 50;
        g.drawCenteredString(font, Component.literal("Mundo Bros").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), cx, y, 0xFFFFFF);
        String puntos = ".".repeat((int) ((Util.getMillis() / 400) % 4));
        g.drawCenteredString(font, Component.literal(estado + (online ? "" : puntos)), cx, y + 22, online ? 0x80FF20 : 0xFFFFFF);
        long seg = (Util.getMillis() - inicio) / 1000;
        g.drawCenteredString(font, Component.literal(String.format("Esperando %d:%02d", seg / 60, seg % 60)).withStyle(ChatFormatting.GRAY), cx, y + 38, 0xAAAAAA);
        // barra que avanza sola: el servidor suele tardar 1 a 2 minutos
        int w = 160, x0 = cx - w / 2, yb = y + 54;
        double p = online ? 1.0 : Math.min(0.95, seg / 120.0);
        g.fill(x0, yb, x0 + w, yb + 4, 0xFF2A2A2A);
        g.fill(x0, yb, x0 + (int) (w * p), yb + 4, online ? 0xFF80FF20 : 0xFFB996FF);
        int yd = yb + 14;
        for (var linea : font.split(Component.literal(detalle.isBlank() ? "Te meto solo en cuanto esté listo. Puedes dejar el juego así." : detalle).withStyle(ChatFormatting.GRAY), 300)) {
            g.drawCenteredString(font, linea, cx, yd, 0xAAAAAA); yd += 11;
        }
        if (intentos > 0 && modo == Modo.UNIENDO) g.drawCenteredString(font, Component.literal("Intento " + intentos + " de 6").withStyle(ChatFormatting.DARK_GRAY), cx, yd + 4, 0x777777);
    }
}
