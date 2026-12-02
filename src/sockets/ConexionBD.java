package sockets;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Proveedor centralizado de conexiones JDBC a PostgreSQL y utilidades comunes
 * (verificacion de esquema, auditoria y manejo seguro de UUIDs).
 */
public class ConexionBD {

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                Config.getDbUrl(),
                Config.getDbUser(),
                Config.getDbPass()
        );
    }

    public static boolean tablaExiste(Connection con, String nombreTabla) {
        String sql = "SELECT EXISTS (SELECT 1 FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name = ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombreTabla);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public static boolean columnaExiste(Connection con, String nombreTabla, String nombreColumna) {
        String sql = "SELECT EXISTS (SELECT 1 FROM information_schema.columns "
                + "WHERE table_schema = 'public' AND table_name = ? AND column_name = ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombreTabla);
            ps.setString(2, nombreColumna);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public static boolean esUuidValido(String valor) {
        if (valor == null || valor.isBlank()) {
            return false;
        }
        try {
            UUID.fromString(valor.trim());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Registra un evento en la tabla auditoria sin interrumpir el flujo principal si falla.
     * Si el remitente coincide con un usuario registrado, vincula su id_usuario.
     */
    public static void registrarAuditoria(String accion, String recurso, String resultado, String remitente, String detalle) {
        String sql = "INSERT INTO auditoria (id_usuario, accion, recurso, resultado, ip, detalle) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = getConnection()) {
            UUID idUsuario = null;
            if (remitente != null && !remitente.isBlank() && remitente.contains("@")) {
                try (PreparedStatement psU = con.prepareStatement(
                        "SELECT id_usuario FROM usuarios WHERE LOWER(email) = LOWER(?) LIMIT 1")) {
                    psU.setString(1, remitente.trim());
                    try (ResultSet rs = psU.executeQuery()) {
                        if (rs.next()) {
                            idUsuario = (UUID) rs.getObject(1);
                        }
                    }
                } catch (SQLException ignored) {
                }
            }

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                if (idUsuario == null) {
                    ps.setNull(1, java.sql.Types.OTHER);
                } else {
                    ps.setObject(1, idUsuario);
                }
                ps.setString(2, truncar(accion, 100));
                ps.setString(3, truncar(recurso, 150));
                ps.setString(4, "EXITO".equalsIgnoreCase(resultado) ? "EXITO" : "FALLO");
                ps.setString(5, truncar(remitente == null || remitente.isBlank() ? "MAIL-DAEMON" : "MAIL:" + remitente, 45));
                ps.setString(6, detalle);
                ps.executeUpdate();
            }
        } catch (SQLException ignored) {
            // No bloquear la respuesta por correo si falla la bitacora.
        }
    }

    private static String truncar(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
