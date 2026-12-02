package sockets;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cliente POP3 por sockets TCP (puerto 110) para leer correos entrantes,
 * delegar el asunto al Parser y responder por SMTP.
 */
public class ClientePOP {

    private static final Pattern RFC2047_PATTERN = Pattern.compile("=\\?([^?]+)\\?([BQ])\\?([^?]+)\\?=", Pattern.CASE_INSENSITIVE);

    public static void procesarCorreos() {
        String host = Config.getMailHost();
        int puerto = Config.getPop3Port();
        String user = Config.getMailUser();
        String pass = Config.getMailPass();

        try (Socket skCliente = new Socket(host, puerto);
             BufferedReader entrada = new BufferedReader(new InputStreamReader(skCliente.getInputStream(), StandardCharsets.ISO_8859_1));
             DataOutputStream salida = new DataOutputStream(skCliente.getOutputStream())) {

            skCliente.setSoTimeout(15000);
            leerRespuesta(entrada); // Saludo +OK

            enviarComando(salida, "USER " + user);
            leerRespuesta(entrada);

            enviarComando(salida, "PASS " + pass);
            String respPass = leerRespuesta(entrada);
            if (!respPass.startsWith("+OK")) {
                Logger.escribirError("POP3 autenticacion fallida: " + respPass);
                return;
            }

            enviarComando(salida, "STAT");
            String respSTAT = leerRespuesta(entrada);
            if (!respSTAT.startsWith("+OK")) {
                Logger.escribirError("POP3 STAT invalido: " + respSTAT);
                return;
            }
            int total = Integer.parseInt(respSTAT.trim().split("\\s+")[1]);
            System.out.println("Correos en bandeja: " + total);

            for (int n = 1; n <= total; n++) {
                enviarComando(salida, "RETR " + n);
                String respRetr = leerRespuesta(entrada);
                if (!respRetr.startsWith("+OK")) {
                    continue;
                }
                String correo = getMultiline(entrada);

                String subject = decodificarHeader(sacarCabecera(correo, "Subject:"));
                String from = sacarCorreo(correo);

                if (subject == null || from == null) {
                    enviarComando(salida, "DELE " + n);
                    leerRespuesta(entrada);
                    continue;
                }

                // Ignorar correos de respuesta para evitar bucles infinitos
                if (subject.toUpperCase().startsWith("RE:") || from.equalsIgnoreCase(Config.getMailFrom())) {
                    enviarComando(salida, "DELE " + n);
                    leerRespuesta(entrada);
                    continue;
                }

                System.out.println("Procesando -> From: " + from + " | Subject: " + subject);
                String respuesta = Parser.procesarComando(subject, from);
                Logger.escribirAccess("From: " + from + " | Subject: " + subject);

                ClienteSMTP.enviar(from, "RE: " + subject, respuesta);

                enviarComando(salida, "DELE " + n);
                leerRespuesta(entrada);
            }

            enviarComando(salida, "QUIT");
            leerRespuesta(entrada);
        } catch (Exception e) {
            System.out.println("Error POP3: " + e.getMessage());
            Logger.escribirError("Error POP3: " + e.getMessage());
        }
    }

    private static void enviarComando(DataOutputStream salida, String cmd) throws IOException {
        salida.write((cmd + "\r\n").getBytes(StandardCharsets.US_ASCII));
        salida.flush();
    }

    private static String leerRespuesta(BufferedReader entrada) throws IOException {
        String line = entrada.readLine();
        return line == null ? "" : line;
    }

    static String sacarCabecera(String correo, String clave) {
        String[] lineas = correo.split("\n");
        StringBuilder valor = null;
        for (String l : lineas) {
            if (l.trim().isEmpty()) {
                break; // Fin de cabeceras MIME
            }
            if (valor != null) {
                if (l.startsWith(" ") || l.startsWith("\t")) {
                    valor.append(" ").append(l.trim());
                    continue;
                } else {
                    break;
                }
            }
            if (l.toLowerCase().startsWith(clave.toLowerCase())) {
                valor = new StringBuilder(l.substring(clave.length()).trim());
            }
        }
        return valor == null ? null : valor.toString();
    }

    static String sacarCorreo(String correo) {
        String linea = sacarCabecera(correo, "From:");
        if (linea == null) return null;
        int i = linea.indexOf('<');
        int j = linea.indexOf('>');
        if (i >= 0 && j > i) return linea.substring(i + 1, j).trim();
        return linea.trim();
    }

    static String decodificarHeader(String texto) {
        if (texto == null) return null;
        Matcher m = RFC2047_PATTERN.matcher(texto);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String charset = m.group(1);
            String encoding = m.group(2).toUpperCase();
            String encoded = m.group(3);
            String decoded = encoded;
            try {
                if ("B".equals(encoding)) {
                    byte[] bytes = Base64.getDecoder().decode(encoded);
                    decoded = new String(bytes, charset);
                } else if ("Q".equals(encoding)) {
                    decoded = decodificarQuotedPrintable(encoded, charset);
                }
            } catch (Exception ignored) {
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(decoded));
        }
        m.appendTail(sb);
        return sb.toString().trim();
    }

    private static String decodificarQuotedPrintable(String s, String charset) throws Exception {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '_') {
                baos.write(' ');
            } else if (c == '=' && i + 2 < s.length()) {
                int hex = Integer.parseInt(s.substring(i + 1, i + 3), 16);
                baos.write(hex);
                i += 2;
            } else {
                baos.write((byte) c);
            }
        }
        return baos.toString(charset);
    }

    static protected String getMultiline(BufferedReader in) throws IOException {
        StringBuilder lines = new StringBuilder();
        while (true) {
            String line = in.readLine();
            if (line == null) throw new IOException("Server closed.");
            if (line.equals(".")) break;
            if (line.length() > 0 && line.charAt(0) == '.') line = line.substring(1);
            lines.append(line).append("\n");
        }
        return lines.toString();
    }
}
