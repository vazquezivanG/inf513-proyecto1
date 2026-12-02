package dao;

import sockets.ConexionBD;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Modulo A - Catalogo Academico: CRUD de carreras, gestiones, tipos de tramite y requisitos.
 */
public class CatalogoDAO {

    public static String listarCarreras() {
        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection()) {
            boolean tieneTipo = ConexionBD.columnaExiste(con, "carreras", "tipo");
            boolean tieneCupo = ConexionBD.columnaExiste(con, "carrera_gestion", "cupo_maximo");

            String sql = "SELECT c.codigo, c.plan, c.nombre, c.activo"
                    + (tieneTipo ? ", c.tipo" : "")
                    + (tieneCupo ? ", cg.cupo_maximo" : "")
                    + " FROM carreras c "
                    + (tieneCupo
                    ? "LEFT JOIN carrera_gestion cg ON cg.id_carrera = c.id_carrera AND cg.activa = TRUE "
                    + "LEFT JOIN gestiones g ON g.id_gestion = cg.id_gestion AND g.activa = TRUE "
                    : "")
                    + "ORDER BY c.activo DESC, c.codigo, c.plan, c.nombre";

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String codPlan = rs.getString("codigo")
                            + (rs.getString("plan") != null && !rs.getString("plan").isBlank()
                            ? "-" + rs.getString("plan") : "");
                    StringBuilder linea = new StringBuilder();
                    linea.append("- ").append(codPlan).append(" | ").append(rs.getString("nombre"));
                    if (tieneTipo && rs.getString("tipo") != null) {
                        linea.append(" | Regimen: ").append(rs.getString("tipo"));
                    }
                    if (tieneCupo) {
                        int cupo = rs.getInt("cupo_maximo");
                        if (!rs.wasNull()) {
                            linea.append(" | Cupo: ").append(cupo);
                        }
                    }
                    linea.append(" | ").append(rs.getBoolean("activo") ? "ACTIVA" : "INACTIVA");
                    filas.add(linea.toString());
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar carreras: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay carreras registradas.";
        }
        return "--- CATALOGO DE CARRERAS (FICH - UAGRM) ---\n" + String.join("\n", filas);
    }

    public static String registrarCarrera(String codigo, String plan, String nombre, String tipo, String descripcion) {
        if (codigo == null || codigo.isBlank() || nombre == null || nombre.isBlank()) {
            return "Error: Codigo y nombre de carrera son obligatorios.";
        }
        String tipoNorm = (tipo == null || tipo.isBlank()) ? "SEMESTRAL" : tipo.trim().toUpperCase();
        if (!"SEMESTRAL".equals(tipoNorm) && !"ANUAL".equals(tipoNorm)) {
            return "Error: El regimen debe ser SEMESTRAL o ANUAL.";
        }
        String planNorm = plan == null ? "" : plan.trim();

        try (Connection con = ConexionBD.getConnection()) {
            boolean tieneTipo = ConexionBD.columnaExiste(con, "carreras", "tipo");
            boolean tieneDesc = ConexionBD.columnaExiste(con, "carreras", "descripcion");
            String sql = "INSERT INTO carreras (codigo, plan, nombre, activo"
                    + (tieneTipo ? ", tipo" : "")
                    + (tieneDesc ? ", descripcion" : "")
                    + ") VALUES (?, ?, ?, TRUE"
                    + (tieneTipo ? ", ?" : "")
                    + (tieneDesc ? ", ?" : "")
                    + ")";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                int idx = 1;
                ps.setString(idx++, codigo.trim());
                ps.setString(idx++, planNorm);
                ps.setString(idx++, nombre.trim());
                if (tieneTipo) ps.setString(idx++, tipoNorm);
                if (tieneDesc) ps.setString(idx, (descripcion == null || descripcion.isBlank()) ? null : descripcion.trim());
                ps.executeUpdate();
            }
            return "Exito: Carrera " + codigo.trim() + (planNorm.isEmpty() ? "" : "-" + planNorm)
                    + " (" + nombre.trim() + ") registrada correctamente.";
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                return "Error: Ya existe una carrera con ese nombre o combinacion codigo-plan.";
            }
            return "Error BD al registrar carrera: " + e.getMessage();
        }
    }

    public static String actualizarCarrera(String codigoOPlan, String nuevoNombre, String nuevoTipo, String activoStr) {
        if (codigoOPlan == null || codigoOPlan.isBlank()) {
            return "Error: Debe indicar el codigo o codigo-plan de la carrera.";
        }
        String tipoNorm = null;
        if (nuevoTipo != null && !nuevoTipo.isBlank()) {
            tipoNorm = nuevoTipo.trim().toUpperCase();
            if (!"SEMESTRAL".equals(tipoNorm) && !"ANUAL".equals(tipoNorm)) {
                return "Error: El regimen debe ser SEMESTRAL o ANUAL.";
            }
        }
        Boolean activo = parseBooleanNullable(activoStr);
        if (activoStr != null && !activoStr.isBlank() && activo == null) {
            return "Error: El estado activo debe ser true/false (o si/no).";
        }

        try (Connection con = ConexionBD.getConnection()) {
            UUID idCarrera = buscarCarreraId(con, codigoOPlan.trim());
            if (idCarrera == null) {
                return "Error: No se encontro la carrera '" + codigoOPlan.trim() + "'.";
            }
            boolean tieneTipo = ConexionBD.columnaExiste(con, "carreras", "tipo");
            String sql = "UPDATE carreras SET nombre = COALESCE(?, nombre), "
                    + "activo = COALESCE(?, activo)"
                    + (tieneTipo ? ", tipo = COALESCE(?, tipo)" : "")
                    + " WHERE id_carrera = ?";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                int idx = 1;
                ps.setString(idx++, vacioANull(nuevoNombre));
                if (activo == null) ps.setNull(idx++, java.sql.Types.BOOLEAN);
                else ps.setBoolean(idx++, activo);
                if (tieneTipo) ps.setString(idx++, tipoNorm);
                ps.setObject(idx, idCarrera);
                ps.executeUpdate();
            }
            return "Exito: Carrera '" + codigoOPlan.trim() + "' actualizada correctamente.";
        } catch (SQLException e) {
            return "Error BD al actualizar carrera: " + e.getMessage();
        }
    }

    public static String eliminarCarrera(String codigoOPlan) {
        if (codigoOPlan == null || codigoOPlan.isBlank()) {
            return "Error: Debe indicar el codigo o codigo-plan de la carrera.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            UUID idCarrera = buscarCarreraId(con, codigoOPlan.trim());
            if (idCarrera == null) {
                return "Error: No se encontro la carrera '" + codigoOPlan.trim() + "'.";
            }
            boolean tieneExp = false;
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT EXISTS (SELECT 1 FROM expedientes WHERE id_carrera = ?)")) {
                ps.setObject(1, idCarrera);
                try (ResultSet rs = ps.executeQuery()) {
                    tieneExp = rs.next() && rs.getBoolean(1);
                }
            }
            if (tieneExp) {
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE carreras SET activo = FALSE WHERE id_carrera = ?")) {
                    ps.setObject(1, idCarrera);
                    ps.executeUpdate();
                }
                return "Exito: La carrera '" + codigoOPlan.trim() + "' tiene expedientes asociados, por lo que fue DESACTIVADA.";
            } else {
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM carreras WHERE id_carrera = ?")) {
                    ps.setObject(1, idCarrera);
                    ps.executeUpdate();
                }
                return "Exito: Carrera '" + codigoOPlan.trim() + "' eliminada del catalogo.";
            }
        } catch (SQLException e) {
            return "Error BD al eliminar/desactivar carrera: " + e.getMessage();
        }
    }

    public static String listarGestiones() {
        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection()) {
            boolean tieneTipo = ConexionBD.columnaExiste(con, "gestiones", "tipo");
            String sql = "SELECT nombre, fecha_inicio, fecha_fin, activa"
                    + (tieneTipo ? ", tipo" : "")
                    + " FROM gestiones ORDER BY activa DESC, nombre DESC";

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StringBuilder linea = new StringBuilder();
                    linea.append("- ").append(rs.getString("nombre"));
                    if (tieneTipo && rs.getString("tipo") != null) {
                        linea.append(" (").append(rs.getString("tipo")).append(")");
                    }
                    linea.append(" | Estado: ").append(rs.getBoolean("activa") ? "ACTIVA" : "INACTIVA");
                    if (rs.getDate("fecha_inicio") != null || rs.getDate("fecha_fin") != null) {
                        linea.append(" | Periodo: ")
                             .append(rs.getDate("fecha_inicio") != null ? rs.getDate("fecha_inicio") : "?")
                             .append(" a ")
                             .append(rs.getDate("fecha_fin") != null ? rs.getDate("fecha_fin") : "?");
                    }
                    filas.add(linea.toString());
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar gestiones: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay gestiones registradas.";
        }
        return "--- GESTIONES ACADEMICAS ---\n" + String.join("\n", filas);
    }

    public static String registrarGestion(String nombre, String tipo, String fechaInicio, String fechaFin, String activaStr) {
        if (nombre == null || nombre.isBlank()) {
            return "Error: El nombre de la gestion es obligatorio (ej. II/2027).";
        }
        String tipoNorm = (tipo == null || tipo.isBlank()) ? "SEMESTRAL" : tipo.trim().toUpperCase();
        if (!"SEMESTRAL".equals(tipoNorm) && !"ANUAL".equals(tipoNorm)) {
            return "Error: El tipo de gestion debe ser SEMESTRAL o ANUAL.";
        }
        Boolean activa = parseBooleanNullable(activaStr);
        if (activa == null) activa = Boolean.TRUE;

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                boolean tieneTipo = ConexionBD.columnaExiste(con, "gestiones", "tipo");
                Date fIni = parseDateNullable(fechaInicio);
                Date fFin = parseDateNullable(fechaFin);
                if (activa && tieneTipo) {
                    try (PreparedStatement psDes = con.prepareStatement(
                            "UPDATE gestiones SET activa = FALSE WHERE activa = TRUE AND tipo = ?")) {
                        psDes.setString(1, tipoNorm);
                        psDes.executeUpdate();
                    }
                }
                String sql = "INSERT INTO gestiones (nombre, fecha_inicio, fecha_fin, activa"
                        + (tieneTipo ? ", tipo" : "")
                        + ") VALUES (?, ?, ?, ?"
                        + (tieneTipo ? ", ?" : "")
                        + ")";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    int idx = 1;
                    ps.setString(idx++, nombre.trim());
                    if (fIni == null) ps.setNull(idx++, java.sql.Types.DATE); else ps.setDate(idx++, fIni);
                    if (fFin == null) ps.setNull(idx++, java.sql.Types.DATE); else ps.setDate(idx++, fFin);
                    ps.setBoolean(idx++, activa);
                    if (tieneTipo) ps.setString(idx, tipoNorm);
                    ps.executeUpdate();
                }
                con.commit();
                return "Exito: Gestion '" + nombre.trim() + "' (" + tipoNorm + ") registrada.";
            } catch (SQLException e) {
                con.rollback();
                if ("23505".equals(e.getSQLState())) {
                    return "Error: Ya existe una gestion con ese nombre y tipo.";
                }
                return "Error BD al registrar gestion: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (IllegalArgumentException e) {
            return "Error: Formato de fecha invalido. Use YYYY-MM-DD.";
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String actualizarGestion(String nombre, String activaStr, String fechaInicio, String fechaFin) {
        if (nombre == null || nombre.isBlank()) {
            return "Error: El nombre de la gestion es obligatorio.";
        }
        Boolean activa = parseBooleanNullable(activaStr);
        if (activaStr != null && !activaStr.isBlank() && activa == null) {
            return "Error: El estado activa debe ser true/false.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                Date fIni = parseDateNullable(fechaInicio);
                Date fFin = parseDateNullable(fechaFin);
                boolean tieneTipo = ConexionBD.columnaExiste(con, "gestiones", "tipo");

                UUID idGestion = null;
                String tipoGestion = null;
                try (PreparedStatement psFind = con.prepareStatement(
                        "SELECT id_gestion" + (tieneTipo ? ", tipo" : "") + " FROM gestiones WHERE UPPER(nombre) = UPPER(?) LIMIT 1")) {
                    psFind.setString(1, nombre.trim());
                    try (ResultSet rs = psFind.executeQuery()) {
                        if (rs.next()) {
                            idGestion = (UUID) rs.getObject("id_gestion");
                            if (tieneTipo) tipoGestion = rs.getString("tipo");
                        }
                    }
                }
                if (idGestion == null) {
                    con.rollback();
                    return "Error: No se encontro la gestion '" + nombre.trim() + "'.";
                }

                if (Boolean.TRUE.equals(activa) && tieneTipo && tipoGestion != null) {
                    try (PreparedStatement psDes = con.prepareStatement(
                            "UPDATE gestiones SET activa = FALSE WHERE activa = TRUE AND tipo = ? AND id_gestion <> ?")) {
                        psDes.setString(1, tipoGestion);
                        psDes.setObject(2, idGestion);
                        psDes.executeUpdate();
                    }
                }

                String sql = "UPDATE gestiones SET "
                        + "activa = COALESCE(?, activa), "
                        + "fecha_inicio = COALESCE(?, fecha_inicio), "
                        + "fecha_fin = COALESCE(?, fecha_fin) "
                        + "WHERE id_gestion = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    if (activa == null) ps.setNull(1, java.sql.Types.BOOLEAN); else ps.setBoolean(1, activa);
                    if (fIni == null) ps.setNull(2, java.sql.Types.DATE); else ps.setDate(2, fIni);
                    if (fFin == null) ps.setNull(3, java.sql.Types.DATE); else ps.setDate(3, fFin);
                    ps.setObject(4, idGestion);
                    ps.executeUpdate();
                }
                con.commit();
                return "Exito: Gestion '" + nombre.trim() + "' actualizada.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al actualizar gestion: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (IllegalArgumentException e) {
            return "Error: Formato de fecha invalido. Use YYYY-MM-DD.";
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String eliminarGestion(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return "Error: Debe indicar el nombre de la gestion.";
        }
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "UPDATE gestiones SET activa = FALSE WHERE UPPER(nombre) = UPPER(?)")) {
            ps.setString(1, nombre.trim());
            int n = ps.executeUpdate();
            if (n == 0) {
                return "Error: No se encontro la gestion '" + nombre.trim() + "'.";
            }
            return "Exito: Gestion '" + nombre.trim() + "' desactivada correctamente.";
        } catch (SQLException e) {
            return "Error BD al desactivar gestion: " + e.getMessage();
        }
    }

    public static String listarTiposTramite() {
        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection()) {
            if (!ConexionBD.tablaExiste(con, "tipos_tramite")) {
                return "--- TIPOS DE TRAMITE ---\n- Tramite Oficial de Ingreso Libre | Estado: ACTIVO | Modalidad vigente en el catalogo FICH-UAGRM";
            }
            String sql = "SELECT nombre, descripcion, activo FROM tipos_tramite ORDER BY activo DESC, nombre";
            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String desc = rs.getString("descripcion");
                    filas.add("- " + rs.getString("nombre")
                            + " | Estado: " + (rs.getBoolean("activo") ? "ACTIVO" : "INACTIVO")
                            + (desc != null && !desc.isBlank() ? " | " + desc : ""));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar tipos de tramite: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay tipos de tramite registrados.";
        }
        return "--- TIPOS DE TRAMITE ---\n" + String.join("\n", filas);
    }

    public static String listarRequisitos(String filtroCarrera) {
        List<String> filas = new ArrayList<>();
        String filtro = filtroCarrera == null ? "" : filtroCarrera.trim();

        try (Connection con = ConexionBD.getConnection()) {
            boolean usarCarreraReq = !filtro.isEmpty() && !"*".equals(filtro)
                    && ConexionBD.tablaExiste(con, "carrera_requisito");

            if (usarCarreraReq) {
                String sql = "SELECT c.codigo, c.plan, c.nombre AS carrera, r.nombre, cr.obligatorio, cr.orden "
                        + "FROM carrera_requisito cr "
                        + "JOIN carreras c ON c.id_carrera = cr.carrera_id "
                        + "JOIN requisitos r ON r.id_requisito = cr.requisito_id "
                        + "WHERE r.activo = TRUE AND ("
                        + "UPPER(c.codigo) = UPPER(?) "
                        + "OR UPPER(c.codigo || '-' || c.plan) = UPPER(?) "
                        + "OR LOWER(c.nombre) LIKE LOWER(?)"
                        + ") ORDER BY cr.orden, r.nombre";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, filtro);
                    ps.setString(2, filtro);
                    ps.setString(3, "%" + filtro + "%");
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            filas.add(rs.getInt("orden") + ". " + rs.getString("nombre")
                                    + " (" + (rs.getBoolean("obligatorio") ? "Obligatorio" : "Opcional")
                                    + " - " + rs.getString("carrera") + ")");
                        }
                    }
                }
            }

            if (filas.isEmpty()) {
                String sql = "SELECT nombre, descripcion, obligatorio FROM requisitos "
                        + "WHERE activo = TRUE ORDER BY obligatorio DESC, nombre";
                try (PreparedStatement ps = con.prepareStatement(sql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String desc = rs.getString("descripcion");
                        filas.add("- " + rs.getString("nombre")
                                + " [" + (rs.getBoolean("obligatorio") ? "OBLIGATORIO" : "OPCIONAL") + "]"
                                + (desc != null && !desc.isBlank() ? " | " + desc : ""));
                    }
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar requisitos: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay requisitos activos registrados.";
        }
        String titulo = (!filtro.isEmpty() && !"*".equals(filtro))
                ? "--- REQUISITOS PARA '" + filtro + "' ---\n"
                : "--- REQUISITOS DE ADMISION ACTIVOS ---\n";
        return titulo + String.join("\n", filas);
    }

    public static String registrarRequisito(String nombre, String descripcion, String obligatorioStr) {
        if (nombre == null || nombre.isBlank()) {
            return "Error: El nombre del requisito es obligatorio.";
        }
        Boolean ob = parseBooleanNullable(obligatorioStr);
        if (ob == null) ob = Boolean.TRUE;

        String sql = "INSERT INTO requisitos (nombre, descripcion, obligatorio, activo) VALUES (?, ?, ?, TRUE)";
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombre.trim());
            ps.setString(2, vacioANull(descripcion));
            ps.setBoolean(3, ob);
            ps.executeUpdate();
            return "Exito: Requisito '" + nombre.trim() + "' registrado correctamente.";
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                return "Error: Ya existe un requisito con ese nombre.";
            }
            return "Error BD al registrar requisito: " + e.getMessage();
        }
    }

    public static String actualizarRequisito(String nombreOId, String nuevoNombre, String descripcion,
                                             String obligatorioStr, String activoStr) {
        if (nombreOId == null || nombreOId.isBlank()) {
            return "Error: Debe indicar el nombre o UUID del requisito.";
        }
        Boolean ob = parseBooleanNullable(obligatorioStr);
        if (obligatorioStr != null && !obligatorioStr.isBlank() && !"-".equals(obligatorioStr.trim()) && ob == null) {
            return "Error: El campo obligatorio debe ser true/false.";
        }
        Boolean act = parseBooleanNullable(activoStr);
        if (activoStr != null && !activoStr.isBlank() && !"-".equals(activoStr.trim()) && act == null) {
            return "Error: El campo activo debe ser true/false.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            UUID idReq = buscarRequisitoId(con, nombreOId.trim(), false);
            if (idReq == null) {
                return "Error: No se encontro el requisito '" + nombreOId.trim() + "'.";
            }
            String sql = "UPDATE requisitos SET "
                    + "nombre = COALESCE(?, nombre), "
                    + "descripcion = COALESCE(?, descripcion), "
                    + "obligatorio = COALESCE(?, obligatorio), "
                    + "activo = COALESCE(?, activo) "
                    + "WHERE id_requisito = ?";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, vacioANull(nuevoNombre));
                ps.setString(2, vacioANull(descripcion));
                if (ob == null) ps.setNull(3, java.sql.Types.BOOLEAN); else ps.setBoolean(3, ob);
                if (act == null) ps.setNull(4, java.sql.Types.BOOLEAN); else ps.setBoolean(4, act);
                ps.setObject(5, idReq);
                ps.executeUpdate();
            }
            return "Exito: Requisito '" + nombreOId.trim() + "' actualizado correctamente.";
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                return "Error: Ya existe otro requisito con ese nombre.";
            }
            return "Error BD al actualizar requisito: " + e.getMessage();
        }
    }

    public static String eliminarRequisito(String nombreOId) {
        if (nombreOId == null || nombreOId.isBlank()) {
            return "Error: Debe indicar el nombre o UUID del requisito.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            UUID idReq = buscarRequisitoId(con, nombreOId.trim(), false);
            if (idReq == null) {
                return "Error: No se encontro el requisito '" + nombreOId.trim() + "'.";
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE requisitos SET activo = FALSE WHERE id_requisito = ?")) {
                ps.setObject(1, idReq);
                ps.executeUpdate();
            }
            return "Exito: Requisito '" + nombreOId.trim() + "' desactivado correctamente.";
        } catch (SQLException e) {
            return "Error BD al desactivar requisito: " + e.getMessage();
        }
    }

    private static UUID buscarRequisitoId(Connection con, String criterio, boolean soloActivo) throws SQLException {
        if (ConexionBD.esUuidValido(criterio)) {
            return UUID.fromString(criterio.trim());
        }
        String sql = "SELECT id_requisito FROM requisitos WHERE LOWER(nombre) LIKE LOWER(?)"
                + (soloActivo ? " AND activo = TRUE" : "")
                + " ORDER BY CASE WHEN LOWER(nombre) = LOWER(?) THEN 0 ELSE 1 END, activo DESC LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, "%" + criterio + "%");
            ps.setString(2, criterio);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (UUID) rs.getObject(1) : null;
            }
        }
    }

    public static String asignarRequisitoCarrera(String codigoCarrera, String nombreRequisito, String accion, String ordenStr) {
        return asignarRequisitoCarrera(codigoCarrera, nombreRequisito, accion, ordenStr, "true");
    }

    public static String asignarRequisitoCarrera(String codigoCarrera, String nombreRequisito, String accion, String ordenStr, String obligatorioStr) {
        if (codigoCarrera == null || codigoCarrera.isBlank() || nombreRequisito == null || nombreRequisito.isBlank()) {
            return "Error: Debe indicar codigo-plan de carrera y nombre del requisito.";
        }
        String acc = (accion == null || accion.isBlank()) ? "AGREGAR" : accion.trim().toUpperCase();
        if (!"AGREGAR".equals(acc) && !"QUITAR".equals(acc)) {
            return "Error: La accion debe ser AGREGAR o QUITAR.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            if (!ConexionBD.tablaExiste(con, "carrera_requisito")) {
                return "Error: La tabla carrera_requisito no existe en esta base de datos.";
            }
            UUID idCarrera = buscarCarreraId(con, codigoCarrera.trim());
            if (idCarrera == null) {
                return "Error: No se encontro la carrera '" + codigoCarrera.trim() + "'.";
            }
            UUID idReq = null;
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT id_requisito FROM requisitos WHERE LOWER(nombre) LIKE LOWER(?) AND activo = TRUE LIMIT 1")) {
                ps.setString(1, "%" + nombreRequisito.trim() + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) idReq = (UUID) rs.getObject(1);
                }
            }
            if (idReq == null) {
                return "Error: No se encontro el requisito activo '" + nombreRequisito.trim() + "'.";
            }

            if ("QUITAR".equals(acc)) {
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM carrera_requisito WHERE carrera_id = ? AND requisito_id = ?")) {
                    ps.setObject(1, idCarrera);
                    ps.setObject(2, idReq);
                    int n = ps.executeUpdate();
                    return n > 0
                            ? "Exito: Requisito desvinculado de la carrera '" + codigoCarrera.trim() + "'."
                            : "INFO: Ese requisito no estaba asignado a la carrera '" + codigoCarrera.trim() + "'.";
                }
            } else {
                int orden = 1;
                if (ordenStr != null && !ordenStr.isBlank()) {
                    orden = Integer.parseInt(ordenStr.trim());
                }
                Boolean ob = parseBooleanNullable(obligatorioStr);
                if (ob == null) ob = Boolean.TRUE;
                String sql = "INSERT INTO carrera_requisito (carrera_id, requisito_id, obligatorio, orden, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) "
                        + "ON CONFLICT (carrera_id, requisito_id) DO UPDATE SET obligatorio = EXCLUDED.obligatorio, orden = EXCLUDED.orden, updated_at = CURRENT_TIMESTAMP";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setObject(1, idCarrera);
                    ps.setObject(2, idReq);
                    ps.setBoolean(3, ob);
                    ps.setInt(4, orden);
                    ps.executeUpdate();
                }
                return "Exito: Requisito '" + nombreRequisito.trim() + "' asignado a la carrera '"
                        + codigoCarrera.trim() + "' (orden " + orden + ").";
            }
        } catch (NumberFormatException e) {
            return "Error: El orden debe ser un numero entero.";
        } catch (SQLException e) {
            return "Error BD al asignar requisito: " + e.getMessage();
        }
    }

    private static UUID buscarCarreraId(Connection con, String filtro) throws SQLException {
        String sql = "SELECT id_carrera FROM carreras WHERE UPPER(codigo || '-' || plan) = UPPER(?) "
                + "OR UPPER(codigo) = UPPER(?) OR LOWER(nombre) LIKE LOWER(?) ORDER BY codigo, plan LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, filtro);
            ps.setString(2, filtro);
            ps.setString(3, "%" + filtro + "%");
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (UUID) rs.getObject(1) : null;
            }
        }
    }

    private static String vacioANull(String valor) {
        if (valor == null) return null;
        String t = valor.trim();
        return (t.isEmpty() || "-".equals(t) || "null".equalsIgnoreCase(t)) ? null : t;
    }

    private static Boolean parseBooleanNullable(String s) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim().toLowerCase();
        if (t.equals("true") || t.equals("1") || t.equals("si") || t.equals("activo") || t.equals("activa")) return Boolean.TRUE;
        if (t.equals("false") || t.equals("0") || t.equals("no") || t.equals("inactivo") || t.equals("inactiva")) return Boolean.FALSE;
        return null;
    }

    private static Date parseDateNullable(String s) {
        if (s == null || s.isBlank() || "-".equals(s.trim())) return null;
        return Date.valueOf(s.trim());
    }
}
