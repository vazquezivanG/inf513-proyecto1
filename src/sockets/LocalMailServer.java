package sockets;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Servidor de Correo Local (POP3 + SMTP + Webmail HTTP) para pruebas locales
 * mientras el servidor externo mail.tecnoweb.org.bo habilita la IP de relay.
 */
public class LocalMailServer {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final AtomicInteger SEQ = new AtomicInteger(1);

    private static final List<IncomingMail> POP3_QUEUE = Collections.synchronizedList(new ArrayList<>());
    private static final List<ReplyMail> CLIENT_INBOX = Collections.synchronizedList(new ArrayList<>());

    private static volatile boolean started = false;

    private static class IncomingMail {
        final String from;
        final String to;
        final String subject;
        final String body;

        IncomingMail(String from, String to, String subject, String body) {
            this.from = from;
            this.to = to;
            this.subject = subject;
            this.body = body;
        }

        String toRawMime() {
            return "From: <" + from + ">\r\n"
                    + "To: <" + to + ">\r\n"
                    + "Subject: " + subject + "\r\n"
                    + "Content-Type: text/plain; charset=UTF-8\r\n\r\n"
                    + (body == null ? "" : body) + "\r\n";
        }
    }

    private static class ReplyMail {
        final int id;
        final String from;
        final String to;
        final String subject;
        final String time;
        final String html;
        final String text;

        ReplyMail(int id, String from, String to, String subject, String time, String html, String text) {
            this.id = id;
            this.from = from;
            this.to = to;
            this.subject = subject;
            this.time = time;
            this.html = html;
            this.text = text;
        }
    }

    public static synchronized void iniciarSiNoEstaActivo(int popPort, int smtpPort, int webPort) {
        if (started) return;
        started = true;

        Thread tPop = new Thread(() -> runPop3(popPort), "LocalPOP3");
        tPop.setDaemon(true);
        tPop.start();

        Thread tSmtp = new Thread(() -> runSmtp(smtpPort), "LocalSMTP");
        tSmtp.setDaemon(true);
        tSmtp.start();

        Thread tWeb = new Thread(() -> runWebmail(webPort), "LocalWebmail");
        tWeb.setDaemon(true);
        tWeb.start();

        System.out.println("=== MODO CORREO LOCAL ACTIVO ===");
        System.out.println("  POP3 local: 127.0.0.1:" + popPort);
        System.out.println("  SMTP local: 127.0.0.1:" + smtpPort);
        System.out.println("  Webmail UI: http://127.0.0.1:" + webPort);
    }

    public static void encolarCorreoEntrante(String from, String subject, String body) {
        String remitente = (from == null || from.isBlank()) ? "vazquezivan560@gmail.com" : from.trim();
        String asunto = subject == null ? "" : subject.trim();
        POP3_QUEUE.add(new IncomingMail(remitente, Config.getMailFrom(), asunto, body));
    }

    private static void runPop3(int port) {
        try (ServerSocket srv = new ServerSocket(port, 50, java.net.InetAddress.getByName("127.0.0.1"))) {
            while (true) {
                Socket cli = srv.accept();
                Thread t = new Thread(() -> handlePop3Client(cli));
                t.setDaemon(true);
                t.start();
            }
        } catch (IOException e) {
            System.out.println("Error LocalPOP3: " + e.getMessage());
        }
    }

    private static void handlePop3Client(Socket cli) {
        try (cli;
             BufferedReader in = new BufferedReader(new InputStreamReader(cli.getInputStream(), StandardCharsets.ISO_8859_1));
             OutputStream out = cli.getOutputStream()) {
            writeAscii(out, "+OK Local POP3 server ready\r\n");
            Set<Integer> toDelete = new HashSet<>();
            List<IncomingMail> snapshot;
            synchronized (POP3_QUEUE) {
                snapshot = new ArrayList<>(POP3_QUEUE);
            }

            String line;
            while ((line = in.readLine()) != null) {
                String cmd = line.trim();
                String up = cmd.toUpperCase();
                if (up.startsWith("USER ")) {
                    writeAscii(out, "+OK\r\n");
                } else if (up.startsWith("PASS ")) {
                    writeAscii(out, "+OK Logged in.\r\n");
                } else if ("STAT".equals(up)) {
                    int totalBytes = 0;
                    for (IncomingMail m : snapshot) totalBytes += m.toRawMime().length();
                    writeAscii(out, "+OK " + snapshot.size() + " " + totalBytes + "\r\n");
                } else if (up.startsWith("RETR ")) {
                    int idx = Integer.parseInt(cmd.substring(5).trim()) - 1;
                    if (idx < 0 || idx >= snapshot.size()) {
                        writeAscii(out, "-ERR no such message\r\n");
                    } else {
                        String raw = snapshot.get(idx).toRawMime();
                        writeAscii(out, "+OK " + raw.length() + " octets\r\n");
                        StringBuilder stuffed = new StringBuilder();
                        for (String l : raw.replace("\r\n", "\n").split("\n", -1)) {
                            if (l.startsWith(".")) stuffed.append(".");
                            stuffed.append(l).append("\r\n");
                        }
                        stuffed.append(".\r\n");
                        out.write(stuffed.toString().getBytes(StandardCharsets.UTF_8));
                        out.flush();
                    }
                } else if (up.startsWith("DELE ")) {
                    int idx = Integer.parseInt(cmd.substring(5).trim()) - 1;
                    if (idx >= 0 && idx < snapshot.size()) {
                        toDelete.add(idx);
                        writeAscii(out, "+OK Marked to be deleted\r\n");
                    } else {
                        writeAscii(out, "-ERR no such message\r\n");
                    }
                } else if ("QUIT".equals(up)) {
                    synchronized (POP3_QUEUE) {
                        for (int idx : toDelete) {
                            POP3_QUEUE.remove(snapshot.get(idx));
                        }
                    }
                    writeAscii(out, "+OK Logging out.\r\n");
                    break;
                } else {
                    writeAscii(out, "-ERR unknown command\r\n");
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void runSmtp(int port) {
        try (ServerSocket srv = new ServerSocket(port, 50, java.net.InetAddress.getByName("127.0.0.1"))) {
            while (true) {
                Socket cli = srv.accept();
                Thread t = new Thread(() -> handleSmtpClient(cli));
                t.setDaemon(true);
                t.start();
            }
        } catch (IOException e) {
            System.out.println("Error LocalSMTP: " + e.getMessage());
        }
    }

    private static void handleSmtpClient(Socket cli) {
        try (cli;
             BufferedReader in = new BufferedReader(new InputStreamReader(cli.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = cli.getOutputStream()) {
            writeAscii(out, "220 localhost LocalSMTP ESMTP ready\r\n");
            String mailFrom = "";
            String rcptTo = "";
            boolean inData = false;
            StringBuilder dataBuf = new StringBuilder();

            String line;
            while ((line = in.readLine()) != null) {
                if (inData) {
                    if (".".equals(line)) {
                        inData = false;
                        guardarRespuestaSmtp(mailFrom, rcptTo, dataBuf.toString());
                        dataBuf.setLength(0);
                        writeAscii(out, "250 2.0.0 Message accepted for delivery\r\n");
                    } else {
                        dataBuf.append(line.startsWith("..") ? line.substring(1) : line).append("\n");
                    }
                    continue;
                }
                String up = line.trim().toUpperCase();
                if (up.startsWith("HELO") || up.startsWith("EHLO")) {
                    writeAscii(out, "250 localhost Hello\r\n");
                } else if (up.startsWith("MAIL FROM:")) {
                    mailFrom = limpiarCorreo(line.substring(10));
                    writeAscii(out, "250 2.1.0 Sender ok\r\n");
                } else if (up.startsWith("RCPT TO:")) {
                    rcptTo = limpiarCorreo(line.substring(8));
                    writeAscii(out, "250 2.1.5 Recipient ok\r\n");
                } else if ("DATA".equals(up)) {
                    inData = true;
                    writeAscii(out, "354 End data with <CR><LF>.<CR><LF>\r\n");
                } else if ("QUIT".equals(up)) {
                    writeAscii(out, "221 2.0.0 closing connection\r\n");
                    break;
                } else {
                    writeAscii(out, "250 OK\r\n");
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void guardarRespuestaSmtp(String mailFrom, String rcptTo, String rawData) {
        String subject = extraerHeader(rawData, "Subject:");
        String from = extraerHeader(rawData, "From:");
        if (from.isBlank()) from = mailFrom;
        String to = extraerHeader(rawData, "To:");
        if (to.isBlank()) to = rcptTo;

        String html = "";
        String text = rawData;

        Matcher mBoundary = Pattern.compile("boundary=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE).matcher(rawData);
        if (mBoundary.find()) {
            String boundary = mBoundary.group(1);
            String[] parts = rawData.split(Pattern.quote("--" + boundary));
            for (String part : parts) {
                int split = part.indexOf("\n\n");
                if (split < 0) continue;
                String headers = part.substring(0, split).toLowerCase();
                String content = part.substring(split + 2).trim();
                if (headers.contains("text/html")) {
                    html = content;
                } else if (headers.contains("text/plain")) {
                    text = content;
                }
            }
        } else {
            int split = rawData.indexOf("\n\n");
            if (split >= 0) {
                text = rawData.substring(split + 2).trim();
            }
        }

        if (html.isBlank()) {
            html = MailFormatter.aHtml(subject, text);
        }

        CLIENT_INBOX.add(0, new ReplyMail(
                SEQ.getAndIncrement(),
                from,
                to,
                subject,
                LocalTime.now().format(TIME_FMT),
                html,
                text
        ));
    }

    private static void runWebmail(int port) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
            server.createContext("/", LocalMailServer::handleIndex);
            server.createContext("/api/send", LocalMailServer::handleSend);
            server.createContext("/api/inbox", LocalMailServer::handleInbox);
            server.createContext("/api/clear", LocalMailServer::handleClear);
            server.setExecutor(null);
            server.start();
        } catch (IOException e) {
            System.out.println("Error LocalWebmail: " + e.getMessage());
        }
    }

    private static void handleIndex(HttpExchange ex) throws IOException {
        byte[] bytes = WEBMAIL_HTML.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void handleSend(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(405, -1);
            return;
        }
        String rawBody = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> form = parseForm(rawBody);
        String from = form.getOrDefault("from", "vazquezivan560@gmail.com");
        String subject = form.getOrDefault("subject", "").trim();
        String body = form.getOrDefault("body", "");

        if (subject.isBlank()) {
            sendJson(ex, 400, "{\"ok\":false,\"mensaje\":\"El asunto (comando) es obligatorio.\"}");
            return;
        }
        encolarCorreoEntrante(from, subject, body);
        sendJson(ex, 200, "{\"ok\":true,\"mensaje\":\"Correo encolado en POP3 local. El daemon lo procesara en segundos.\"}");
    }

    private static void handleInbox(HttpExchange ex) throws IOException {
        StringBuilder json = new StringBuilder("[");
        synchronized (CLIENT_INBOX) {
            for (int i = 0; i < CLIENT_INBOX.size(); i++) {
                ReplyMail m = CLIENT_INBOX.get(i);
                if (i > 0) json.append(",");
                json.append("{")
                    .append("\"id\":").append(m.id).append(",")
                    .append("\"from\":").append(jsonStr(m.from)).append(",")
                    .append("\"to\":").append(jsonStr(m.to)).append(",")
                    .append("\"subject\":").append(jsonStr(m.subject)).append(",")
                    .append("\"time\":").append(jsonStr(m.time)).append(",")
                    .append("\"html\":").append(jsonStr(m.html)).append(",")
                    .append("\"text\":").append(jsonStr(m.text))
                    .append("}");
            }
        }
        json.append("]");
        sendJson(ex, 200, json.toString());
    }

    private static void handleClear(HttpExchange ex) throws IOException {
        CLIENT_INBOX.clear();
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, b.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(b);
        }
    }

    private static Map<String, String> parseForm(String raw) {
        Map<String, String> map = new HashMap<>();
        for (String pair : raw.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static String extraerHeader(String raw, String prefix) {
        for (String line : raw.split("\n")) {
            if (line.trim().isEmpty()) break;
            if (line.toLowerCase().startsWith(prefix.toLowerCase())) {
                return line.substring(prefix.length()).trim();
            }
        }
        return "";
    }

    private static String limpiarCorreo(String s) {
        return s.replace("<", "").replace(">", "").trim();
    }

    private static void writeAscii(OutputStream out, String s) throws IOException {
        out.write(s.getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    private static String jsonStr(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t") + "\"";
    }

    private static final String WEBMAIL_HTML = """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8">
              <title>Webmail Local de Pruebas - Grupo 03CC (FICH)</title>
              <style>
                * { box-sizing: border-box; }
                body { margin: 0; font-family: 'Segoe UI', Arial, sans-serif; background: #eef2f7; color: #1e293b; }
                header { background: #0f3d6e; color: #fff; padding: 14px 24px; display: flex; justify-content: space-between; align-items: center; }
                header h1 { margin: 0; font-size: 18px; }
                header small { opacity: 0.85; font-size: 12px; }
                .grid { display: grid; grid-template-columns: 410px 1fr; gap: 18px; padding: 18px; max-width: 1440px; margin: 0 auto; }
                .card { background: #fff; border: 1px solid #d5dde7; border-radius: 10px; padding: 16px; box-shadow: 0 2px 6px rgba(15,61,110,0.06); }
                label { display: block; font-size: 12px; font-weight: 700; margin: 10px 0 4px; color: #334155; }
                input, textarea { width: 100%; padding: 9px 10px; border: 1px solid #cbd5e1; border-radius: 6px; font-family: inherit; font-size: 13px; }
                input[name="subject"] { font-family: Consolas, monospace; font-weight: 600; color: #0f3d6e; }
                button { background: #0f3d6e; color: #fff; border: none; padding: 10px 16px; border-radius: 6px; font-weight: 700; cursor: pointer; margin-top: 12px; }
                button:hover { background: #14508f; }
                button.sec { background: #64748b; padding: 7px 12px; font-size: 12px; margin-top: 0; }
                .chips { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
                .chip { background: #e8f0fe; color: #0f3d6e; border: 1px solid #c5d6f5; border-radius: 999px; padding: 4px 10px; font-size: 11px; font-family: Consolas, monospace; cursor: pointer; }
                .chip:hover { background: #d0e1fd; }
                .status { margin-top: 10px; font-size: 12px; color: #1b5e20; font-weight: 600; min-height: 18px; }
                .inbox-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
                .mail-item { border: 1px solid #cbd5e1; border-radius: 8px; margin-bottom: 14px; overflow: hidden; }
                .mail-meta { background: #f8fafc; padding: 10px 14px; border-bottom: 1px solid #e2e8f0; display: flex; justify-content: space-between; font-size: 12.5px; }
                .mail-meta b { color: #0f3d6e; }
                iframe.preview { width: 100%; border: none; min-height: 260px; background: #fff; }
              </style>
            </head>
            <body>
              <header>
                <div>
                  <h1>Buzón Local de Pruebas — Sistema Vía Mail (FICH UAGRM)</h1>
                  <small>Conectado a BD local de Proyecto 2 (admision_fich_local) · Simula envío y recepción POP3/SMTP</small>
                </div>
                <small>Para: grupo03cc@tecnoweb.org.bo</small>
              </header>
              <div class="grid">
                <div class="card">
                  <h3 style="margin-top:0;color:#0f3d6e;">Redactar Correo (Comando)</h3>
                  <form id="sendForm">
                    <label>De (Tu correo):</label>
                    <input type="email" name="from" id="from" value="vazquezivan560@gmail.com" required>
                    <label>Para:</label>
                    <input type="text" value="grupo03cc@tecnoweb.org.bo" disabled>
                    <label>Asunto (Subject — Comando):</label>
                    <input type="text" name="subject" id="subject" placeholder='Ej: HELP o LISCAR["*"]' required>
                    <div class="chips">
                      <span class="chip" onclick="setCmd('HELP')">HELP</span>
                      <span class="chip" onclick='setCmd(&quot;LISCAR[\\&quot;*\\&quot;]&quot;)'>LISCAR["*"]</span>
                      <span class="chip" onclick='setCmd(&quot;LISPOST[\\&quot;*\\&quot;]&quot;)'>LISPOST["*"]</span>
                      <span class="chip" onclick='setCmd(&quot;CONEXP[\\&quot;99990072\\&quot;]&quot;)'>CONEXP["99990072"]</span>
                      <span class="chip" onclick='setCmd(&quot;VERPOST[\\&quot;99990072\\&quot;]&quot;)'>VERPOST</span>
                      <span class="chip" onclick='setCmd(&quot;BUSCAR[\\&quot;9999\\&quot;]&quot;)'>BUSCAR</span>
                      <span class="chip" onclick='setCmd(&quot;LISDOC[\\&quot;EXP-2027-9002\\&quot;]&quot;)'>LISDOC</span>
                      <span class="chip" onclick='setCmd(&quot;SEGEXP[\\&quot;EXP-2027-9003\\&quot;]&quot;)'>SEGEXP</span>
                      <span class="chip" onclick='setCmd(&quot;SUGARC[\\&quot;EXP-2027-9002\\&quot;]&quot;)'>SUGARC</span>
                      <span class="chip" onclick='setCmd(&quot;LISORD[\\&quot;*\\&quot;]&quot;)'>LISORD["*"]</span>
                      <span class="chip" onclick='setCmd(&quot;LISPERM[\\&quot;*\\&quot;]&quot;)'>LISPERM</span>
                      <span class="chip" onclick='setCmd(&quot;LISUSU[\\&quot;*\\&quot;]&quot;)'>LISUSU["*"]</span>
                      <span class="chip" onclick='setCmd(&quot;REGISTRARME[\\&quot;8877665\\&quot;,\\&quot;Evans\\&quot;,\\&quot;Balcazar\\&quot;,\\&quot;Administrador\\&quot;,\\&quot;admin123\\&quot;]&quot;)'>REGISTRARME</span>
                      <span class="chip" onclick='setCmd(&quot;LISAUD[\\&quot;*\\&quot;]&quot;)'>LISAUD["*"]</span>
                      <span class="chip" onclick='setCmd(&quot;REPFIN[\\&quot;*\\&quot;]&quot;)'>REPFIN</span>
                      <span class="chip" onclick='setCmd(&quot;REPACC[\\&quot;7\\&quot;]&quot;)'>REPACC</span>
                      <span class="chip" onclick='setCmd(&quot;REPORTE[\\&quot;*\\&quot;]&quot;)'>REPORTE["*"]</span>
                    </div>
                    <label>Cuerpo (opcional):</label>
                    <textarea name="body" id="body" rows="2" placeholder="Opcional..."></textarea>
                    <button type="submit">Enviar Correo de Prueba</button>
                    <div class="status" id="status"></div>
                  </form>
                </div>

                <div class="card">
                  <div class="inbox-head">
                    <h3 style="margin:0;color:#0f3d6e;">Bandeja de Respuestas Recibidas (<span id="count">0</span>)</h3>
                    <div>
                      <button class="sec" onclick="loadInbox()">Actualizar</button>
                      <button class="sec" onclick="clearInbox()">Limpiar</button>
                    </div>
                  </div>
                  <div id="inbox"></div>
                </div>
              </div>

              <script>
                let lastIds = '';
                function setCmd(cmd) { document.getElementById('subject').value = cmd; }
                document.getElementById('sendForm').addEventListener('submit', async (e) => {
                  e.preventDefault();
                  const form = new URLSearchParams(new FormData(e.target));
                  const res = await fetch('/api/send', { method: 'POST', body: form });
                  const data = await res.json();
                  document.getElementById('status').textContent = data.mensaje || '';
                  setTimeout(loadInbox, 1500);
                });
                async function clearInbox() {
                  await fetch('/api/clear', { method: 'POST' });
                  loadInbox();
                }
                async function loadInbox() {
                  const res = await fetch('/api/inbox');
                  const list = await res.json();
                  document.getElementById('count').textContent = list.length;
                  const key = list.map(m => m.id).join(',');
                  if (key === lastIds) return;
                  lastIds = key;
                  const box = document.getElementById('inbox');
                  if (!list.length) {
                    box.innerHTML = '<p style="color:#64748b;font-size:13px;">Aún no hay respuestas. Envía un comando desde el formulario de la izquierda.</p>';
                    return;
                  }
                  box.innerHTML = '';
                  list.forEach(m => {
                    const div = document.createElement('div');
                    div.className = 'mail-item';
                    div.innerHTML = '<div class="mail-meta"><span><b>' + esc(m.subject) + '</b> · De: ' + esc(m.from) + ' → Para: ' + esc(m.to) + '</span><span>' + esc(m.time) + '</span></div>';
                    const ifr = document.createElement('iframe');
                    ifr.className = 'preview';
                    ifr.srcdoc = m.html || ('<pre>' + esc(m.text) + '</pre>');
                    ifr.onload = () => {
                      try {
                        const h = ifr.contentWindow.document.body.scrollHeight;
                        ifr.style.height = Math.min(Math.max(h + 24, 180), 620) + 'px';
                      } catch {}
                    };
                    div.appendChild(ifr);
                    box.appendChild(div);
                  });
                }
                function esc(s) {
                  return (s || '').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
                }
                loadInbox();
                setInterval(loadInbox, 2000);
              </script>
            </body>
            </html>
            """;
}
