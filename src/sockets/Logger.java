package sockets;

import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.Date;

public class Logger {
    public static void escribirAccess(String mensaje) {
        escribir("access.log", mensaje);
    }
    
    public static void escribirError(String mensaje) {
        escribir("error.log", mensaje);
    }
    
    private static void escribir(String archivo, String mensaje) {
        try (FileWriter fw = new FileWriter(archivo, true);
             PrintWriter pw = new PrintWriter(fw)) {
            pw.println(new Date() + " | " + mensaje);
        } catch (Exception e) {
            System.out.println("No se pudo escribir log: " + e.getMessage());
        }
    }
}