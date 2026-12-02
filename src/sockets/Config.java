package sockets;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Centraliza la configuracion de base de datos, correo POP3/SMTP y daemon.
 * Prioridad: Variables de entorno -> config.properties -> valores por defecto.
 */
public final class Config {
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream is = new FileInputStream("config.properties")) {
            PROPS.load(is);
        } catch (IOException ignored) {
            // Si no existe config.properties en el directorio de trabajo, usa defaults/env.
        }
    }

    private Config() {
    }

    private static String get(String envKey, String propKey, String defaultValue) {
        String env = System.getenv(envKey);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        String prop = PROPS.getProperty(propKey);
        if (prop != null && !prop.isBlank()) {
            return prop.trim();
        }
        return defaultValue;
    }

    public static String getDbUrl() {
        return get("DB_URL", "db.url", "jdbc:postgresql://db.tecnoweb.org.bo:5432/db_grupo03cc");
    }

    public static String getDbUser() {
        return get("DB_USER", "db.user", "grupo03cc");
    }

    public static String getDbPass() {
        return get("DB_PASS", "db.pass", "");
    }

    public static String getMailHost() {
        return get("MAIL_HOST", "mail.host", "mail.tecnoweb.org.bo");
    }

    public static int getPop3Port() {
        return Integer.parseInt(get("MAIL_POP3_PORT", "mail.pop3.port", "110"));
    }

    public static int getSmtpPort() {
        return Integer.parseInt(get("MAIL_SMTP_PORT", "mail.smtp.port", "25"));
    }

    public static String getMailUser() {
        return get("MAIL_USER", "mail.user", "grupo03cc");
    }

    public static String getMailPass() {
        return get("MAIL_PASS", "mail.pass", "");
    }

    public static String getMailFrom() {
        return get("MAIL_FROM", "mail.from", "grupo03cc@tecnoweb.org.bo");
    }

    public static long getPollIntervalMs() {
        return Long.parseLong(get("DAEMON_POLL_MS", "daemon.poll.ms", "10000"));
    }

    public static int getLocalWebmailPort() {
        return Integer.parseInt(get("LOCAL_WEBMAIL_PORT", "local.webmail.port", "8090"));
    }

    public static boolean esModoCorreoLocal() {
        String h = getMailHost().toLowerCase();
        return "127.0.0.1".equals(h) || "localhost".equals(h);
    }
}
