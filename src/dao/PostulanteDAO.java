package dao;

import sockets.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Modulo de Postulantes: consulta, registro y actualizacion sobre la tabla postulantes.
 */
public class PostulanteDAO {

    public static String listarPostulantes(String filtro) {
        List<String> filas = new ArrayList<>();
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT ci, nombres, apellidos, email, telefono, colegio_procedencia "
                + "FROM postulantes "
                + (filtrar
                ? "WHERE ci ILIKE ? OR nombres ILIKE ? OR apellidos ILIKE ? "
                : "")
                + "ORDER BY created_at DESC LIMIT 30";

        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                String patron = "%" + f + "%";
                ps.setString(1, patron);
                ps.setString(2, patron);
                ps.setString(3, patron);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("CI: " + rs.getString("ci")
                            + " | " + rs.getString("nombres") + " " + rs.getString("apellidos")
                            + " | Email: " + nvl(rs.getString("email"))
                            + " | Tel: " + nvl(rs.getString("telefono"))
                            + " | Colegio: " + nvl(rs.getString("colegio_procedencia")));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar postulantes: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return filtrar
                    ? "INFO: No se encontraron postulantes para '" + f + "'."
                    : "INFO: No hay postulantes registrados.";
        }
        return "--- LISTADO DE POSTULANTES ---\n" + String.join("\n", filas);
    }

    public static String registrarPostulante(String ci, String nombres, String apellidos,
                                             String email, String telefono, String colegio) {
        if (ci == null || ci.trim().isEmpty()) {
            return "Error: El C.I. es obligatorio.";
        }
        if (nombres == null || nombres.trim().isEmpty() || apellidos == null || apellidos.trim().isEmpty()) {
            return "Error: Nombres y apellidos son obligatorios.";
        }

        String sql = "INSERT INTO postulantes (ci, nombres, apellidos, email, telefono, colegio_procedencia) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, ci.trim());
            ps.setString(2, nombres.trim());
            ps.setString(3, apellidos.trim());
            ps.setString(4, vacioANull(email));
            ps.setString(5, vacioANull(telefono));
            ps.setString(6, vacioANull(colegio));
            ps.executeUpdate();
            return "Exito: Postulante " + nombres.trim() + " " + apellidos.trim()
                    + " (CI: " + ci.trim() + ") registrado correctamente.";
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                return "Error: Ya existe un postulante registrado con el CI " + ci.trim() + ".";
            }
            return "Error BD al registrar postulante: " + e.getMessage();
        }
    }

    public static String actualizarPostulante(String ci, String email, String telefono, String colegio) {
        if (ci == null || ci.trim().isEmpty()) {
            return "Error: El C.I. es obligatorio para modificar un postulante.";
        }

        String sql = "UPDATE postulantes SET "
                + "email = COALESCE(?, email), "
                + "telefono = COALESCE(?, telefono), "
                + "colegio_procedencia = COALESCE(?, colegio_procedencia) "
                + "WHERE ci = ?";
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, vacioANull(email));
            ps.setString(2, vacioANull(telefono));
            ps.setString(3, vacioANull(colegio));
            ps.setString(4, ci.trim());

            int filas = ps.executeUpdate();
            if (filas == 0) {
                return "Error: No existe ningun postulante con el CI " + ci.trim() + ".";
            }
            return "Exito: Datos del postulante con CI " + ci.trim() + " actualizados correctamente.";
        } catch (SQLException e) {
            return "Error BD al actualizar postulante: " + e.getMessage();
        }
    }

    public static String verPostulante(String ciONombre) {
        if (ciONombre == null || ciONombre.isBlank()) {
            return "Error: Debe indicar el C.I. o nombre del postulante.";
        }
        String c = ciONombre.trim();
        String sql = "SELECT id_postulante, ci, nombres, apellidos, email, telefono, colegio_procedencia, "
                + "sexo, fecha_nacimiento, expedicion_ci, estado_civil, nacionalidad, direccion_actual "
                + "FROM postulantes WHERE ci = ? OR LOWER(nombres || ' ' || apellidos) LIKE LOWER(?) LIMIT 1";
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c);
            ps.setString(2, "%" + c + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "INFO: No se encontro ningun postulante para '" + c + "'.";
                }
                java.util.UUID idPost = (java.util.UUID) rs.getObject("id_postulante");
                StringBuilder sb = new StringBuilder("--- FICHA DEL POSTULANTE ---\n");
                sb.append("CI: ").append(rs.getString("ci"));
                if (rs.getString("expedicion_ci") != null) sb.append(" (").append(rs.getString("expedicion_ci")).append(")");
                sb.append("\nNombre completo: ").append(rs.getString("nombres")).append(" ").append(rs.getString("apellidos"));
                sb.append("\nEmail: ").append(nvl(rs.getString("email"))).append(" | Telefono: ").append(nvl(rs.getString("telefono")));
                sb.append("\nColegio: ").append(nvl(rs.getString("colegio_procedencia")));
                sb.append("\nSexo: ").append(nvl(rs.getString("sexo"))).append(" | Estado civil: ").append(nvl(rs.getString("estado_civil")));
                sb.append(" | Nac: ").append(rs.getDate("fecha_nacimiento") != null ? rs.getDate("fecha_nacimiento") : "—");
                sb.append("\nDireccion: ").append(nvl(rs.getString("direccion_actual")));
                sb.append("\nExpedientes:");
                String sqlExp = "SELECT e.codigo_expediente, e.codigo_preregistro, e.estado, car.codigo, car.plan, g.nombre AS gestion "
                        + "FROM expedientes e JOIN carreras car ON car.id_carrera = e.id_carrera "
                        + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                        + "WHERE e.id_postulante = ? ORDER BY e.fecha_registro DESC";
                boolean any = false;
                try (PreparedStatement psE = con.prepareStatement(sqlExp)) {
                    psE.setObject(1, idPost);
                    try (ResultSet rsE = psE.executeQuery()) {
                        while (rsE.next()) {
                            any = true;
                            sb.append("\n  - ").append(rsE.getString("codigo_expediente"))
                              .append(rsE.getString("codigo_preregistro") != null ? " (Pre: " + rsE.getString("codigo_preregistro") + ")" : "")
                              .append(" | ").append(rsE.getString("codigo")).append("-").append(rsE.getString("plan"))
                              .append(" | Gestion ").append(rsE.getString("gestion"))
                              .append(" | ").append(rsE.getString("estado"));
                        }
                    }
                }
                if (!any) sb.append(" (sin expedientes)");
                return sb.toString();
            }
        } catch (SQLException e) {
            return "Error BD al consultar postulante: " + e.getMessage();
        }
    }

    public static String eliminarPostulante(String ci) {
        if (ci == null || ci.isBlank()) {
            return "Error: Debe indicar el C.I. del postulante.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            java.util.UUID idPost = null;
            try (PreparedStatement ps = con.prepareStatement("SELECT id_postulante FROM postulantes WHERE ci = ?")) {
                ps.setString(1, ci.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) idPost = (java.util.UUID) rs.getObject(1);
                }
            }
            if (idPost == null) {
                return "Error: No existe ningun postulante con CI " + ci.trim() + ".";
            }
            try (PreparedStatement psChk = con.prepareStatement("SELECT EXISTS (SELECT 1 FROM expedientes WHERE id_postulante = ?)")) {
                psChk.setObject(1, idPost);
                try (ResultSet rs = psChk.executeQuery()) {
                    if (rs.next() && rs.getBoolean(1)) {
                        return "Error: No se puede eliminar el postulante con CI " + ci.trim() + " porque posee expedientes asociados.";
                    }
                }
            }
            try (PreparedStatement psDel = con.prepareStatement("DELETE FROM postulantes WHERE id_postulante = ?")) {
                psDel.setObject(1, idPost);
                psDel.executeUpdate();
            }
            return "Exito: Postulante con CI " + ci.trim() + " eliminado del registro.";
        } catch (SQLException e) {
            return "Error BD al eliminar postulante: " + e.getMessage();
        }
    }

    private static String vacioANull(String valor) {
        if (valor == null) return null;
        String t = valor.trim();
        return (t.isEmpty() || "-".equals(t) || "null".equalsIgnoreCase(t)) ? null : t;
    }

    private static String nvl(String valor) {
        return (valor == null || valor.isBlank()) ? "—" : valor;
    }
}
