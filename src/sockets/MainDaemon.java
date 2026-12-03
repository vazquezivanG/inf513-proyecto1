package sockets;

/**
 * Punto de entrada del servicio Daemon via Mail para el Sistema de Admision y Registro FICH - UAGRM.
 * - Si mail.host es 127.0.0.1 / localhost, inicia automaticamente LocalMailServer (POP3/SMTP/Webmail local).
 * - Argumento "--once": procesa la bandeja una sola vez y termina.
 * - Argumento "--cli": modo prueba interactivo por consola.
 */
public class MainDaemon {
    private static final long INTERVALO_POP3_MS = 3000L;

    public static void main(String[] args) {
        if (args != null && args.length > 0 && "--cli".equalsIgnoreCase(args[0])) {
            ConsoleRunner.main(new String[0]);
            return;
        }
        if (args != null && args.length > 0 && "--once".equalsIgnoreCase(args[0])) {
            System.out.println("=== EJECUCION UNICA - GRUPO 03CC ===");
            ClientePOP.procesarCorreos();
            return;
        }

        if (Config.esModoCorreoLocal()) {
            LocalMailServer.iniciarSiNoEstaActivo(
                    Config.getPop3Port(),
                    Config.getSmtpPort(),
                    Config.getLocalWebmailPort()
            );
        }

        System.out.println("=== DAEMON INICIADO - GRUPO 03CC (ADMISION Y REGISTRO FICH - UAGRM) ===");
        System.out.println("Correo: " + Config.getMailFrom() + " (" + Config.getMailHost()
                + " POP3:" + Config.getPop3Port() + " / SMTP:" + Config.getSmtpPort() + ")");
        System.out.println("Base de datos: " + Config.getDbUrl());

        while (true) {
            try {
                ClientePOP.procesarCorreos();
            } catch (Exception e) {
                Logger.escribirError("Error en daemon: " + e.getMessage());
                System.out.println("Error en bucle: " + e.getMessage());
            }

            try {
                Thread.sleep(INTERVALO_POP3_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
