package dao;

import sockets.ConexionBD;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Modulo E - Seguridad, Usuarios/Roles (RBAC), Auditoria y Visitas.
 */
public class AdminDAO {

    public static String listarRoles() {
        List<String> filas = new ArrayList<>();
        String sql = "SELECT r.nombre, r.descripcion, "
                + "(SELECT COUNT(*) FROM usuarios u WHERE u.id_rol = r.id_rol AND u.activo = TRUE) AS usuarios_activos "
                + "FROM roles r ORDER BY r.nombre";
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String desc = rs.getString("descripcion");
                filas.add("- " + rs.getString("nombre")
                        + " | Usuarios activos: " + rs.getInt("usuarios_activos")
                        + (desc != null && !desc.isBlank() ? " | " + desc : ""));
            }
        } catch (SQLException e) {
            return "Error BD al listar roles: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay roles registrados.";
        }
        return "--- ROLES DEL SISTEMA (RBAC) ---\n" + String.join("\n", filas);
    }

    public static String listarPermisos(String filtroRolOAll) {
        String f = filtroRolOAll == null ? "" : filtroRolOAll.trim();
        boolean porRol = !f.isEmpty() && !"*".equals(f);
        List<String> filas = new ArrayList<>();

        try (Connection con = ConexionBD.getConnection()) {
            if (!ConexionBD.tablaExiste(con, "permisos")) {
                return "INFO: La tabla permisos no existe en este esquema.";
            }
            if (porRol) {
                UUID idRol = buscarRolId(con, f);
                if (idRol == null) {
                    return "Error: No existe el rol '" + f + "'. Use LISROL.";
                }
                String sql = "SELECT p.nombre, p.descripcion FROM rol_permiso rp "
                        + "JOIN permisos p ON p.id_permiso = rp.id_permiso "
                        + "WHERE rp.id_rol = ? ORDER BY p.nombre";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setObject(1, idRol);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            filas.add("- " + rs.getString("nombre") + " | " + rs.getString("descripcion"));
                        }
                    }
                }
                if (filas.isEmpty()) {
                    return "INFO: El rol '" + f + "' no tiene permisos asignados.";
                }
                return "--- PERMISOS DEL ROL '" + f + "' ---\n" + String.join("\n", filas);
            }

            String sql = "SELECT p.nombre, p.descripcion, "
                    + "(SELECT COUNT(*) FROM rol_permiso rp WHERE rp.id_permiso = p.id_permiso) AS roles_con_permiso "
                    + "FROM permisos p ORDER BY p.nombre";
            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("- " + rs.getString("nombre")
                            + " (Roles: " + rs.getInt("roles_con_permiso") + ") | " + rs.getString("descripcion"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar permisos: " + e.getMessage();
        }
        return filas.isEmpty() ? "INFO: No hay permisos registrados."
                : "--- PERMISOS DEL SISTEMA (RBAC) ---\n" + String.join("\n", filas);
    }

    public static String registrarRol(String nombre, String descripcion, String permisosCsv) {
        if (nombre == null || nombre.isBlank()) {
            return "Error: El nombre del rol es obligatorio.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idRol = UUID.randomUUID();
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO roles (id_rol, nombre, descripcion) VALUES (?, ?, ?)")) {
                    ps.setObject(1, idRol);
                    ps.setString(2, nombre.trim());
                    ps.setString(3, (descripcion == null || descripcion.isBlank()) ? null : descripcion.trim());
                    ps.executeUpdate();
                }
                int asignados = 0;
                if (permisosCsv != null && !permisosCsv.isBlank() && ConexionBD.tablaExiste(con, "rol_permiso")) {
                    for (String permNom : permisosCsv.split(",")) {
                        String p = permNom.trim();
                        if (p.isEmpty()) continue;
                        try (PreparedStatement psP = con.prepareStatement(
                                "SELECT id_permiso FROM permisos WHERE LOWER(nombre) = LOWER(?) LIMIT 1")) {
                            psP.setString(1, p);
                            try (ResultSet rs = psP.executeQuery()) {
                                if (rs.next()) {
                                    try (PreparedStatement psIns = con.prepareStatement(
                                            "INSERT INTO rol_permiso (id_rol, id_permiso) VALUES (?, ?) ON CONFLICT DO NOTHING")) {
                                        psIns.setObject(1, idRol);
                                        psIns.setObject(2, rs.getObject(1));
                                        asignados += psIns.executeUpdate();
                                    }
                                }
                            }
                        }
                    }
                }
                con.commit();
                return "Exito: Rol '" + nombre.trim() + "' creado correctamente (permisos asignados: " + asignados + ").";
            } catch (SQLException e) {
                con.rollback();
                if ("23505".equals(e.getSQLState())) {
                    return "Error: Ya existe un rol con ese nombre.";
                }
                return "Error BD al crear rol: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String asignarPermisoRol(String nombreRol, String nombrePermiso, String accion) {
        if (nombreRol == null || nombreRol.isBlank() || nombrePermiso == null || nombrePermiso.isBlank()) {
            return "Error: Debe indicar nombre del rol y nombre del permiso.";
        }
        String acc = (accion == null || accion.isBlank()) ? "AGREGAR" : accion.trim().toUpperCase();
        if (!"AGREGAR".equals(acc) && !"QUITAR".equals(acc)) {
            return "Error: La accion debe ser AGREGAR o QUITAR.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            UUID idRol = buscarRolId(con, nombreRol.trim());
            if (idRol == null) {
                return "Error: Rol '" + nombreRol.trim() + "' no encontrado.";
            }
            UUID idPerm = null;
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT id_permiso FROM permisos WHERE LOWER(nombre) = LOWER(?) LIMIT 1")) {
                ps.setString(1, nombrePermiso.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) idPerm = (UUID) rs.getObject(1);
                }
            }
            if (idPerm == null) {
                return "Error: Permiso '" + nombrePermiso.trim() + "' no encontrado. Use LISPERM.";
            }
            if ("QUITAR".equals(acc)) {
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM rol_permiso WHERE id_rol = ? AND id_permiso = ?")) {
                    ps.setObject(1, idRol);
                    ps.setObject(2, idPerm);
                    int n = ps.executeUpdate();
                    return n > 0 ? "Exito: Permiso '" + nombrePermiso.trim() + "' quitado del rol '" + nombreRol.trim() + "'."
                            : "INFO: Ese permiso no estaba asignado al rol.";
                }
            } else {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO rol_permiso (id_rol, id_permiso) VALUES (?, ?) ON CONFLICT DO NOTHING")) {
                    ps.setObject(1, idRol);
                    ps.setObject(2, idPerm);
                    ps.executeUpdate();
                }
                return "Exito: Permiso '" + nombrePermiso.trim() + "' asignado al rol '" + nombreRol.trim() + "'.";
            }
        } catch (SQLException e) {
            return "Error BD al actualizar permisos del rol: " + e.getMessage();
        }
    }

    public static String cambiarEstadoUsuario(String ci, String activoStr) {
        if (ci == null || ci.isBlank()) {
            return "Error: El CI del usuario es obligatorio.";
        }
        boolean activar = activoStr != null && ("true".equalsIgnoreCase(activoStr.trim())
                || "1".equals(activoStr.trim()) || "si".equalsIgnoreCase(activoStr.trim()));
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "UPDATE usuarios SET activo = ?, updated_at = CURRENT_TIMESTAMP WHERE ci = ?")) {
            ps.setBoolean(1, activar);
            ps.setString(2, ci.trim());
            int n = ps.executeUpdate();
            if (n == 0) {
                return "Error: No existe ningun usuario con CI " + ci.trim() + ".";
            }
            return "Exito: Usuario con CI " + ci.trim() + (activar ? " ACTIVADO." : " DESACTIVADO.");
        } catch (SQLException e) {
            return "Error BD al cambiar estado de usuario: " + e.getMessage();
        }
    }

    public static String actualizarPasswordUsuario(String ci, String nuevoPassword) {
        if (ci == null || ci.isBlank() || nuevoPassword == null || nuevoPassword.trim().length() < 6) {
            return "Error: Debe indicar el CI y una contrasena de al menos 6 caracteres.";
        }
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "UPDATE usuarios SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE ci = ?")) {
            ps.setString(1, hashSha256(nuevoPassword.trim()));
            ps.setString(2, ci.trim());
            int n = ps.executeUpdate();
            if (n == 0) {
                return "Error: No existe ningun usuario con CI " + ci.trim() + ".";
            }
            return "Exito: Contrasena actualizada para el usuario con CI " + ci.trim() + ".";
        } catch (IllegalStateException e) {
            return "Error de seguridad: " + e.getMessage();
        } catch (SQLException e) {
            return "Error BD al actualizar contrasena: " + e.getMessage();
        }
    }

    public static String listarUsuarios(String filtro) {
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT u.ci, u.nombres, u.apellidos, u.email, u.telefono, u.activo, r.nombre AS rol "
                + "FROM usuarios u JOIN roles r ON r.id_rol = u.id_rol "
                + (filtrar
                ? "WHERE u.ci ILIKE ? OR u.nombres ILIKE ? OR u.apellidos ILIKE ? OR r.nombre ILIKE ? "
                : "")
                + "ORDER BY r.nombre, u.nombres LIMIT 30";

        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                String p = "%" + f + "%";
                ps.setString(1, p);
                ps.setString(2, p);
                ps.setString(3, p);
                ps.setString(4, p);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("CI: " + rs.getString("ci")
                            + " | " + rs.getString("nombres") + " " + rs.getString("apellidos")
                            + " | Rol: " + rs.getString("rol")
                            + " | Email: " + rs.getString("email")
                            + " | Tel: " + (rs.getString("telefono") != null ? rs.getString("telefono") : "—")
                            + " | Estado: " + (rs.getBoolean("activo") ? "ACTIVO" : "INACTIVO"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar usuarios: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No se encontraron usuarios" + (filtrar ? " para '" + f + "'." : ".");
        }
        return "--- USUARIOS DEL PERSONAL (RBAC) ---\n" + String.join("\n", filas);
    }

    public static String registrarUsuario(String ci, String nombres, String apellidos, String email,
                                          String telefono, String nombreRol, String passwordPlano) {
        if (ci == null || ci.isBlank() || nombres == null || nombres.isBlank()
                || apellidos == null || apellidos.isBlank() || email == null || email.isBlank()
                || nombreRol == null || nombreRol.isBlank()) {
            return "Error: CI, nombres, apellidos, email y rol son obligatorios.";
        }
        String pass = (passwordPlano == null || passwordPlano.isBlank()) ? "fich2026" : passwordPlano.trim();

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idRol = buscarRolId(con, nombreRol.trim());
                if (idRol == null) {
                    con.rollback();
                    return "Error: No existe el rol '" + nombreRol.trim() + "'. Use LISROL para ver los disponibles.";
                }

                UUID idUsuario = UUID.randomUUID();
                String sql = "INSERT INTO usuarios (id_usuario, id_rol, nombres, apellidos, ci, email, telefono, password_hash, activo) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, TRUE)";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setObject(1, idUsuario);
                    ps.setObject(2, idRol);
                    ps.setString(3, nombres.trim());
                    ps.setString(4, apellidos.trim());
                    ps.setString(5, ci.trim());
                    ps.setString(6, email.trim().toLowerCase());
                    ps.setString(7, (telefono == null || telefono.isBlank()) ? null : telefono.trim());
                    ps.setString(8, hashSha256(pass));
                    ps.executeUpdate();
                }

                if (ConexionBD.tablaExiste(con, "usuario_rol")) {
                    try (PreparedStatement psUr = con.prepareStatement(
                            "INSERT INTO usuario_rol (id_usuario, id_rol) VALUES (?, ?) ON CONFLICT DO NOTHING")) {
                        psUr.setObject(1, idUsuario);
                        psUr.setObject(2, idRol);
                        psUr.executeUpdate();
                    }
                }

                con.commit();
                return "Exito: Usuario " + nombres.trim() + " " + apellidos.trim()
                        + " (CI: " + ci.trim() + ") creado con rol '" + nombreRol.trim() + "'.";
            } catch (IllegalStateException e) {
                con.rollback();
                return "Error de seguridad: " + e.getMessage();
            } catch (SQLException e) {
                con.rollback();
                if ("23505".equals(e.getSQLState())) {
                    return "Error: Ya existe un usuario con ese CI o correo electronico.";
                }
                return "Error BD al crear usuario: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String actualizarUsuario(String ci, String nuevoRol, String activoStr, String telefono) {
        if (ci == null || ci.isBlank()) {
            return "Error: El CI del usuario es obligatorio.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idUsuario = null;
                UUID idRolActual = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT id_usuario, id_rol FROM usuarios WHERE ci = ? FOR UPDATE")) {
                    ps.setString(1, ci.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idUsuario = (UUID) rs.getObject("id_usuario");
                            idRolActual = (UUID) rs.getObject("id_rol");
                        }
                    }
                }
                if (idUsuario == null) {
                    con.rollback();
                    return "Error: No existe ningun usuario con CI " + ci.trim() + ".";
                }

                UUID idRolNuevo = idRolActual;
                if (nuevoRol != null && !nuevoRol.isBlank()) {
                    idRolNuevo = buscarRolId(con, nuevoRol.trim());
                    if (idRolNuevo == null) {
                        con.rollback();
                        return "Error: Rol '" + nuevoRol.trim() + "' no encontrado. Use LISROL.";
                    }
                }

                Boolean activo = null;
                if (activoStr != null && !activoStr.isBlank()) {
                    if ("true".equalsIgnoreCase(activoStr.trim()) || "1".equals(activoStr.trim())
                            || "activo".equalsIgnoreCase(activoStr.trim()) || "si".equalsIgnoreCase(activoStr.trim())) {
                        activo = Boolean.TRUE;
                    } else if ("false".equalsIgnoreCase(activoStr.trim()) || "0".equals(activoStr.trim())
                            || "inactivo".equalsIgnoreCase(activoStr.trim()) || "no".equalsIgnoreCase(activoStr.trim())) {
                        activo = Boolean.FALSE;
                    } else {
                        con.rollback();
                        return "Error: El valor de estado activo debe ser true/false (o activo/inactivo).";
                    }
                }

                String sql = "UPDATE usuarios SET id_rol = ?, "
                        + "activo = COALESCE(?, activo), "
                        + "telefono = COALESCE(?, telefono), "
                        + "updated_at = CURRENT_TIMESTAMP "
                        + "WHERE id_usuario = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setObject(1, idRolNuevo);
                    if (activo == null) ps.setNull(2, java.sql.Types.BOOLEAN);
                    else ps.setBoolean(2, activo);
                    ps.setString(3, (telefono == null || telefono.isBlank()) ? null : telefono.trim());
                    ps.setObject(4, idUsuario);
                    ps.executeUpdate();
                }

                if (nuevoRol != null && !nuevoRol.isBlank() && ConexionBD.tablaExiste(con, "usuario_rol")) {
                    try (PreparedStatement psUr = con.prepareStatement(
                            "INSERT INTO usuario_rol (id_usuario, id_rol) VALUES (?, ?) ON CONFLICT DO NOTHING")) {
                        psUr.setObject(1, idUsuario);
                        psUr.setObject(2, idRolNuevo);
                        psUr.executeUpdate();
                    }
                }

                con.commit();
                return "Exito: Usuario con CI " + ci.trim() + " actualizado correctamente.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al actualizar usuario: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String listarAuditoria(String filtro) {
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT a.accion, a.recurso, a.resultado, a.ip, a.detalle, a.created_at, "
                + "u.ci, u.nombres "
                + "FROM auditoria a LEFT JOIN usuarios u ON u.id_usuario = a.id_usuario "
                + (filtrar
                ? "WHERE a.accion ILIKE ? OR a.recurso ILIKE ? OR UPPER(a.resultado) = UPPER(?) OR COALESCE(u.ci,'') = ? OR a.ip ILIKE ? "
                : "")
                + "ORDER BY a.created_at DESC LIMIT 25";

        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                String p = "%" + f + "%";
                ps.setString(1, p);
                ps.setString(2, p);
                ps.setString(3, f);
                ps.setString(4, f);
                ps.setString(5, p);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String actor = rs.getString("ci") != null
                            ? rs.getString("nombres") + " (" + rs.getString("ci") + ")"
                            : rs.getString("ip");
                    filas.add("[" + rs.getTimestamp("created_at") + "] "
                            + rs.getString("resultado") + " | " + rs.getString("accion")
                            + " (" + rs.getString("recurso") + ") | Actor: " + actor
                            + (rs.getString("detalle") != null ? " | " + rs.getString("detalle") : ""));
                }
            }
        } catch (SQLException e) {
            return "Error BD al consultar auditoria: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay registros en la bitacora de auditoria" + (filtrar ? " para '" + f + "'." : ".");
        }
        return "--- BITACORA DE AUDITORIA (ULTIMOS 25) ---\n" + String.join("\n", filas);
    }

    public static String listarVisitas(String filtro) {
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        StringBuilder sb = new StringBuilder("--- CONTADOR DE VISITAS DEL PORTAL WEB ---\n");
        try (Connection con = ConexionBD.getConnection()) {
            try (PreparedStatement psTot = con.prepareStatement("SELECT COUNT(*) FROM visitas");
                 ResultSet rsTot = psTot.executeQuery()) {
                if (rsTot.next()) {
                    sb.append("Total acumulado de visitas: ").append(rsTot.getInt(1)).append("\n");
                }
            }

            String sql = "SELECT pagina, COUNT(*) AS total, MAX(fecha) AS ultima_fecha "
                    + "FROM visitas "
                    + (filtrar ? "WHERE pagina ILIKE ? " : "")
                    + "GROUP BY pagina ORDER BY total DESC LIMIT 25";
            List<String> filas = new ArrayList<>();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                if (filtrar) {
                    ps.setString(1, "%" + f + "%");
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        filas.add("- " + rs.getString("pagina")
                                + " | Visitas: " + rs.getInt("total")
                                + " | Ultima fecha: " + rs.getDate("ultima_fecha"));
                    }
                }
            }
            if (filas.isEmpty()) {
                sb.append("Sin visitas registradas").append(filtrar ? " para '" + f + "'." : ".");
            } else {
                sb.append(String.join("\n", filas));
            }
        } catch (SQLException e) {
            return "Error BD al consultar visitas: " + e.getMessage();
        }
        return sb.toString();
    }

    private static UUID buscarRolId(Connection con, String nombreRol) throws SQLException {
        String sql = "SELECT id_rol FROM roles WHERE LOWER(nombre) = LOWER(?) OR LOWER(nombre) LIKE LOWER(?) LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombreRol);
            ps.setString(2, "%" + nombreRol + "%");
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (UUID) rs.getObject(1) : null;
            }
        }
    }

    private static String hashSha256(String texto) {
        // Laravel Hash::check() requiere un hash BCrypt; nunca guardar SHA-256 plano.
        String bcrypt = generarBcryptConPhp(texto);
        if (bcrypt == null) {
            throw new IllegalStateException(
                    "No se pudo generar BCrypt. Verifique que PHP CLI este instalado y disponible en PATH.");
        }
        return bcrypt;
    }

    private static String generarBcryptConPhp(String passwordPlano) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "php", "-r", "echo password_hash($argv[1], PASSWORD_BCRYPT);", passwordPlano
            );
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String salida = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            int exit = p.waitFor();
            if (exit == 0 && (salida.startsWith("$2y$") || salida.startsWith("$2a$") || salida.startsWith("$2b$"))) {
                return salida;
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
