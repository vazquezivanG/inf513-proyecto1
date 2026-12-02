package sockets;

import java.util.Scanner;

/**
 * Utilidad de consola para probar comandos del sistema localmente sin esperar al servidor POP3/SMTP.
 * Uso: java ... sockets.ConsoleRunner [comando_unico]
 */
public class ConsoleRunner {
    public static void main(String[] args) {
        if (args != null && args.length > 0) {
            String comando = String.join(" ", args);
            System.out.println(">> " + comando);
            System.out.println(Parser.procesarComando(comando, "consola-local"));
            return;
        }

        System.out.println("=== MODO CONSOLA LOCAL - ADMISION Y REGISTRO FICH ===");
        System.out.println("BD: " + Config.getDbUrl());
        System.out.println("Escriba un comando (ej. HELP, LISCAR[\"*\"], list_carreras) o 'salir':");

        try (Scanner sc = new Scanner(System.in)) {
            while (true) {
                System.out.print("\ncomando> ");
                if (!sc.hasNextLine()) break;
                String linea = sc.nextLine().trim();
                if (linea.equalsIgnoreCase("salir") || linea.equalsIgnoreCase("exit")) {
                    break;
                }
                if (linea.isEmpty()) continue;
                System.out.println(Parser.procesarComando(linea, "consola-local"));
            }
        }
    }
}
