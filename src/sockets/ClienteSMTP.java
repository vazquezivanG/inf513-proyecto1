package sockets;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Cliente SMTP por sockets TCP para enviar respuestas multipart/alternative (texto plano + HTML UTF-8).
 */
public class ClienteSMTP {

    public static void enviar(String receptor, String subject, String cuerpoTexto) {
        enviar(receptor, subject, cuerpoTexto, MailFormatter.aHtml(subject, cuerpoTexto));
    }

    public static void enviar(String receptor, String subject, String cuerpoTexto, String cuerpoHtml) {
        String host = Config.getMailHost();
        int puerto = Config.getSmtpPort();
        String emisor = Config.getMailFrom();

        try (Socket skCliente = new Socket(host, puerto);
             BufferedReader entrada = new BufferedReader(new InputStreamReader(skCliente.getInputStream(), StandardCharsets.ISO_8859_1));
             DataOutputStream salida = new DataOutputStream(skCliente.getOutputStream())) {

            skCliente.setSoTimeout(15000);
            verificarCodigo(leerRespuesta(entrada), "220", "Saludo SMTP");

            enviarLinea(salida, "HELO " + host);
            verificarCodigo(leerRespuesta(entrada), "250", "HELO");

            enviarLinea(salida, "MAIL FROM:<" + emisor + ">");
            verificarCodigo(leerRespuesta(entrada), "250", "MAIL FROM");

            enviarLinea(salida, "RCPT TO:<" + receptor + ">");
            verificarCodigo(leerRespuesta(entrada), "250", "RCPT TO");

            enviarLinea(salida, "DATA");
            verificarCodigo(leerRespuesta(entrada), "354", "DATA");

            String boundary = "----=_Part_" + UUID.randomUUID().toString().replace("-", "");
            StringBuilder mensaje = new StringBuilder();
            mensaje.append("From: ").append(emisor).append("\r\n");
            mensaje.append("To: ").append(receptor).append("\r\n");
            mensaje.append("Subject: ").append(subject).append("\r\n");
            mensaje.append("MIME-Version: 1.0\r\n");
            mensaje.append("Content-Type: multipart/alternative; boundary=\"").append(boundary).append("\"\r\n");
            mensaje.append("\r\n");

            // Parte 1: Texto plano UTF-8
            mensaje.append("--").append(boundary).append("\r\n");
            mensaje.append("Content-Type: text/plain; charset=UTF-8\r\n");
            mensaje.append("Content-Transfer-Encoding: 8bit\r\n\r\n");
            agregarConDotStuffing(mensaje, cuerpoTexto);

            // Parte 2: HTML UTF-8 (tabla estilizada para HELP y tarjetas para respuestas)
            mensaje.append("--").append(boundary).append("\r\n");
            mensaje.append("Content-Type: text/html; charset=UTF-8\r\n");
            mensaje.append("Content-Transfer-Encoding: 8bit\r\n\r\n");
            agregarConDotStuffing(mensaje, cuerpoHtml);

            mensaje.append("--").append(boundary).append("--\r\n");
            mensaje.append(".\r\n");

            salida.write(mensaje.toString().getBytes(StandardCharsets.UTF_8));
            salida.flush();
            verificarCodigo(leerRespuesta(entrada), "250", "Fin DATA");

            enviarLinea(salida, "QUIT");
            leerRespuesta(entrada);
            System.out.println("SMTP -> Respuesta enviada a " + receptor + " (" + subject + ")");
        } catch (Exception e) {
            System.out.println("Error SMTP: " + e.getMessage());
            Logger.escribirError("Error SMTP al enviar a " + receptor + ": " + e.getMessage());
        }
    }

    private static void agregarConDotStuffing(StringBuilder sb, String contenido) {
        String normalizado = (contenido == null ? "" : contenido).replace("\r\n", "\n").replace("\r", "\n");
        for (String linea : normalizado.split("\n", -1)) {
            if (linea.startsWith(".")) {
                sb.append(".");
            }
            sb.append(linea).append("\r\n");
        }
    }

    private static void verificarCodigo(String respuesta, String esperado, String paso) throws IOException {
        if (respuesta == null || !respuesta.startsWith(esperado)) {
            throw new IOException("Fallo en " + paso + " -> " + respuesta);
        }
    }

    private static void enviarLinea(DataOutputStream salida, String linea) throws IOException {
        salida.write((linea + "\r\n").getBytes(StandardCharsets.US_ASCII));
        salida.flush();
    }

    private static String leerRespuesta(BufferedReader entrada) throws IOException {
        String line = entrada.readLine();
        return line == null ? "" : line;
    }
}
