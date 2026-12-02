package dao;

import sockets.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Modulo D y E - Archivo Fisico por Gabinetes, Sugerencias, Prestamos y Reportes Filtrados.
 */
public class ArchivoDAO {

    public static String consultarUbicacion(String criterio) {
        if (criterio == null || criterio.isBlank()) {
            return "Error: Debe indicar un codigo de expediente, CI o '*' para listar ubicaciones.";
        }
        String c = criterio.trim();
        boolean listarTodos = "*".equals(c);

        String sql = "SELECT e.codigo_expediente, p.ci, p.nombres, p.apellidos, car.codigo, car.plan, "
                + "ua.gabinete, ua.cajon, ua.posicion, ua.estado "
                + "FROM ubicaciones_archivo ua "
                + "JOIN expedientes e ON e.id_expediente = ua.id_expediente "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + "JOIN carreras car ON car.id_carrera = e.id_carrera "
                + (listarTodos
                ? ""
                : "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR p.ci = ? OR UPPER(ua.gabinete) = UPPER(?) ")
                + "ORDER BY ua.gabinete, ua.cajon, ua.posicion LIMIT 30";

        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (!listarTodos) {
                ps.setString(1, c);
                ps.setString(2, c);
                ps.setString(3, c);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("Exp: " + rs.getString("codigo_expediente")
                            + " | CI: " + rs.getString("ci") + " (" + rs.getString("nombres") + " " + rs.getString("apellidos") + ")"
                            + " | Gabinete: " + rs.getString("gabinete")
                            + " | Cajon/Letra: " + rs.getString("cajon")
                            + " | Posicion: " + rs.getString("posicion")
                            + " | Estado: " + rs.getString("estado"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al consultar archivo fisico: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No se encontraron ubicaciones fisicas" + (listarTodos ? "." : " para '" + c + "'.");
        }
        return "--- ARCHIVO FISICO POR GABINETES ---\n" + String.join("\n", filas);
    }

    /**
     * SUGARC: Calcula automaticamente gabinete, letra de apellido y proxima posicion libre.
     */
    public static String sugerirUbicacion(String codigoExpOCi) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank()) {
            return "Error: Debe indicar el codigo de expediente o CI.";
        }
        String sql = "SELECT e.codigo_expediente, c.codigo, c.plan, c.nombre AS carrera, p.apellidos, p.nombres "
                + "FROM expedientes e "
                + "JOIN carreras c ON c.id_carrera = e.id_carrera "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?) OR p.ci = ? "
                + "ORDER BY e.fecha_registro DESC LIMIT 1";
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            String k = codigoExpOCi.trim();
            ps.setString(1, k);
            ps.setString(2, k);
            ps.setString(3, k);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "Error: No se encontro expediente para '" + k + "'.";
                }
                String[] sug = calcularSugerencia(con, rs.getString("codigo"), rs.getString("plan"), rs.getString("apellidos"));
                return "--- SUGERENCIA DE ARCHIVO FISICO ---\n"
                        + "Expediente: " + rs.getString("codigo_expediente") + "\n"
                        + "Postulante: " + rs.getString("nombres") + " " + rs.getString("apellidos") + "\n"
                        + "Carrera: " + rs.getString("carrera") + "\n"
                        + "Gabinete sugerido: " + sug[0] + "\n"
                        + "Cajon / Letra sugerida: " + sug[1] + "\n"
                        + "Proxima posicion libre: " + sug[2] + "\n"
                        + "Comando sugerido: INSARC[\"" + rs.getString("codigo_expediente") + "\",\"" + sug[0] + "\",\"" + sug[1] + "\",\"" + sug[2] + "\"]";
            }
        } catch (SQLException e) {
            return "Error BD al sugerir ubicacion: " + e.getMessage();
        }
    }

    public static String registrarUbicacion(String codigoExpediente, String gabinete, String cajon, String posicion) {
        return guardarUbicacion(codigoExpediente, gabinete, cajon, posicion, false);
    }

    public static String moverUbicacion(String codigoExpediente, String gabinete, String cajon, String posicion) {
        return guardarUbicacion(codigoExpediente, gabinete, cajon, posicion, true);
    }

    private static String guardarUbicacion(String codigoExpediente, String gabinete, String cajon, String posicion, boolean soloMover) {
        if (codigoExpediente == null || codigoExpediente.isBlank()
                || gabinete == null || gabinete.isBlank()
                || cajon == null || cajon.isBlank()
                || posicion == null || posicion.isBlank()) {
            return "Error: Debe indicar codigo de expediente, gabinete, cajon/letra y posicion.";
        }
        String gab = gabinete.trim();
        String caj = cajon.trim();
        String pos = posicion.trim();
        if (gab.length() > 20 || caj.length() > 20 || pos.length() > 20) {
            return "Error: Gabinete, cajon y posicion no deben exceder los 20 caracteres.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            UUID idExp = buscarExpedienteId(con, codigoExpediente.trim());
            if (idExp == null) {
                return "Error: No se encontro expediente para '" + codigoExpediente.trim() + "'.";
            }

            if (soloMover) {
                String estadoActual = null;
                try (PreparedStatement psChk = con.prepareStatement(
                        "SELECT estado FROM ubicaciones_archivo WHERE id_expediente = ?")) {
                    psChk.setObject(1, idExp);
                    try (ResultSet rs = psChk.executeQuery()) {
                        if (rs.next()) estadoActual = rs.getString("estado");
                    }
                }
                if (estadoActual == null) {
                    return "Error: El expediente aun no tiene ubicacion registrada. Use INSARC primero.";
                }
                if ("PRESTADO".equals(estadoActual)) {
                    return "Error: No se puede mover de gabinete una carpeta que actualmente esta PRESTADA.";
                }
            }

            String sql = "INSERT INTO ubicaciones_archivo (id_expediente, gabinete, cajon, posicion, estado, updated_at) "
                    + "VALUES (?, ?, ?, ?, 'EN_ARCHIVO', CURRENT_TIMESTAMP) "
                    + "ON CONFLICT (id_expediente) DO UPDATE SET "
                    + "gabinete = EXCLUDED.gabinete, cajon = EXCLUDED.cajon, "
                    + "posicion = EXCLUDED.posicion, updated_at = CURRENT_TIMESTAMP";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setObject(1, idExp);
                ps.setString(2, gab);
                ps.setString(3, caj);
                ps.setString(4, pos);
                ps.executeUpdate();
            }
            return "Exito: Expediente '" + codigoExpediente.trim() + "' "
                    + (soloMover ? "reubicado" : "archivado")
                    + " en Gabinete " + gab + " / Cajon " + caj + " / Posicion " + pos + ".";
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                return "Error: Esa ubicacion (gabinete/cajon/posicion) ya esta ocupada por otro expediente.";
            }
            return "Error BD al guardar ubicacion: " + e.getMessage();
        }
    }

    public static String listarPrestamos(String filtro) {
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT pr.id_prestamo, e.codigo_expediente, p.ci, pr.prestado_a, pr.motivo, "
                + "pr.fecha_prestamo, pr.fecha_devolucion, pr.estado "
                + "FROM prestamos_expediente pr "
                + "JOIN expedientes e ON e.id_expediente = pr.id_expediente "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + (filtrar
                ? "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR p.ci = ? OR UPPER(pr.estado) = UPPER(?) "
                : "")
                + "ORDER BY pr.fecha_prestamo DESC LIMIT 30";

        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                ps.setString(1, f);
                ps.setString(2, f);
                ps.setString(3, f);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("ID: " + rs.getObject("id_prestamo")
                            + " | Exp: " + rs.getString("codigo_expediente") + " (CI: " + rs.getString("ci") + ")"
                            + " | Prestado a: " + rs.getString("prestado_a")
                            + " | Motivo: " + (rs.getString("motivo") != null ? rs.getString("motivo") : "—")
                            + " | Estado: " + rs.getString("estado"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar prestamos: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay prestamos registrados" + (filtrar ? " para '" + f + "'." : ".");
        }
        return "--- PRESTAMOS DE CARPETAS ---\n" + String.join("\n", filas);
    }

    public static String registrarPrestamo(String codigoExpediente, String prestadoA, String motivo) {
        if (codigoExpediente == null || codigoExpediente.isBlank() || prestadoA == null || prestadoA.isBlank()) {
            return "Error: Debe indicar codigo de expediente (o CI) y nombre del solicitante del prestamo.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idExp = buscarExpedienteId(con, codigoExpediente.trim());
                if (idExp == null) {
                    con.rollback();
                    return "Error: No se encontro expediente para '" + codigoExpediente.trim() + "'.";
                }

                String estadoArchivo = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT estado FROM ubicaciones_archivo WHERE id_expediente = ? FOR UPDATE")) {
                    ps.setObject(1, idExp);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            estadoArchivo = rs.getString("estado");
                        }
                    }
                }
                if (estadoArchivo == null) {
                    con.rollback();
                    return "Error: El expediente no tiene ubicacion fisica registrada. Registrela primero con INSARC.";
                }
                if ("PRESTADO".equals(estadoArchivo)) {
                    con.rollback();
                    return "Error: El expediente ya se encuentra PRESTADO.";
                }

                UUID idPrestamo = UUID.randomUUID();
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO prestamos_expediente (id_prestamo, id_expediente, prestado_a, motivo, estado) "
                                + "VALUES (?, ?, ?, ?, 'PRESTADO')")) {
                    ps.setObject(1, idPrestamo);
                    ps.setObject(2, idExp);
                    ps.setString(3, prestadoA.trim());
                    ps.setString(4, (motivo == null || motivo.isBlank()) ? "Consulta administrativa" : motivo.trim());
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE ubicaciones_archivo SET estado = 'PRESTADO', updated_at = CURRENT_TIMESTAMP "
                                + "WHERE id_expediente = ?")) {
                    ps.setObject(1, idExp);
                    ps.executeUpdate();
                }

                con.commit();
                return "Exito: Prestamo registrado (ID: " + idPrestamo + ") para '" + prestadoA.trim() + "'.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al registrar prestamo: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String registrarDevolucion(String idPrestamo) {
        if (!ConexionBD.esUuidValido(idPrestamo)) {
            return "Error: El ID de prestamo debe ser un UUID valido (consultelo con LISPRE).";
        }
        UUID prestamoUuid = UUID.fromString(idPrestamo.trim());

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idExp = null;
                String estado = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT id_expediente, estado FROM prestamos_expediente WHERE id_prestamo = ? FOR UPDATE")) {
                    ps.setObject(1, prestamoUuid);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idExp = (UUID) rs.getObject("id_expediente");
                            estado = rs.getString("estado");
                        }
                    }
                }
                if (idExp == null) {
                    con.rollback();
                    return "Error: No existe un prestamo con ID " + prestamoUuid + ".";
                }
                if ("DEVUELTO".equals(estado)) {
                    con.rollback();
                    return "INFO: El prestamo " + prestamoUuid + " ya fue devuelto anteriormente.";
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE prestamos_expediente SET estado = 'DEVUELTO', fecha_devolucion = CURRENT_TIMESTAMP "
                                + "WHERE id_prestamo = ?")) {
                    ps.setObject(1, prestamoUuid);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE ubicaciones_archivo SET estado = 'EN_ARCHIVO', updated_at = CURRENT_TIMESTAMP "
                                + "WHERE id_expediente = ?")) {
                    ps.setObject(1, idExp);
                    ps.executeUpdate();
                }

                con.commit();
                return "Exito: Devolucion registrada para prestamo " + prestamoUuid + ". Carpeta devuelta a EN_ARCHIVO.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al registrar devolucion: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String generarReporteGeneral() {
        return generarReporteFiltrado("*", "*", "*");
    }

    /**
     * REPFIN: Reporte Financiero (ordenes por estado, recibos por estado, recaudacion validada y por concepto).
     */
    public static String generarReporteFinanciero(String gestionFiltro, String carreraFiltro) {
        String gF = normFiltro(gestionFiltro);
        String cF = normFiltro(carreraFiltro);
        StringBuilder sb = new StringBuilder("--- REPORTE FINANCIERO DE ADMISION (FICH - UAGRM) ---\n");
        String where = "WHERE (? IS NULL OR UPPER(g.nombre) = UPPER(?)) "
                + "AND (? IS NULL OR UPPER(c.codigo) = UPPER(?) OR UPPER(c.codigo || '-' || c.plan) = UPPER(?) OR LOWER(c.nombre) LIKE LOWER(?)) ";
        try (Connection con = ConexionBD.getConnection()) {
            sb.append("[Ordenes de Pago por Estado]\n");
            String sqlOrd = "SELECT op.estado, COUNT(*) AS cant, COALESCE(SUM(op.monto_total), 0) AS monto "
                    + "FROM ordenes_pago op "
                    + "JOIN expedientes e ON e.id_expediente = op.id_expediente "
                    + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + "JOIN carreras c ON c.id_carrera = e.id_carrera " + where + "GROUP BY op.estado ORDER BY op.estado";
            try (PreparedStatement ps = con.prepareStatement(sqlOrd)) {
                bindFin(ps, gF, cF);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        sb.append("  - ").append(rs.getString("estado")).append(": ")
                          .append(rs.getInt("cant")).append(" ordenes | Bs. ").append(rs.getBigDecimal("monto")).append("\n");
                    }
                }
            }

            sb.append("\n[Recibos de Caja por Estado]\n");
            String sqlRec = "SELECT r.estado, COUNT(*) AS cant, COALESCE(SUM(r.monto), 0) AS monto "
                    + "FROM recibos r "
                    + "JOIN ordenes_pago op ON op.id_orden_pago = r.id_orden_pago "
                    + "JOIN expedientes e ON e.id_expediente = op.id_expediente "
                    + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + "JOIN carreras c ON c.id_carrera = e.id_carrera " + where + "GROUP BY r.estado ORDER BY r.estado";
            java.math.BigDecimal recaudado = java.math.BigDecimal.ZERO;
            try (PreparedStatement ps = con.prepareStatement(sqlRec)) {
                bindFin(ps, gF, cF);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String est = rs.getString("estado");
                        java.math.BigDecimal mon = rs.getBigDecimal("monto");
                        if ("VALIDADO".equals(est)) recaudado = mon;
                        sb.append("  - ").append(est).append(": ")
                          .append(rs.getInt("cant")).append(" recibos | Bs. ").append(mon).append("\n");
                    }
                }
            }
            sb.append("Monto total recaudado (VALIDADO): Bs. ").append(recaudado).append("\n");

            sb.append("\n[Recaudacion por Concepto (Ordenes PAGADAS)]\n");
            String sqlCon = "SELECT cp.nombre, COUNT(*) AS cant, COALESCE(SUM(d.monto), 0) AS monto "
                    + "FROM detalle_orden_pago d "
                    + "JOIN conceptos_pago cp ON cp.id_concepto = d.id_concepto "
                    + "JOIN ordenes_pago op ON op.id_orden_pago = d.id_orden_pago "
                    + "JOIN expedientes e ON e.id_expediente = op.id_expediente "
                    + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + "JOIN carreras c ON c.id_carrera = e.id_carrera "
                    + where + "AND op.estado = 'PAGADA' GROUP BY cp.nombre ORDER BY monto DESC LIMIT 15";
            try (PreparedStatement ps = con.prepareStatement(sqlCon)) {
                bindFin(ps, gF, cF);
                try (ResultSet rs = ps.executeQuery()) {
                    boolean any = false;
                    while (rs.next()) {
                        any = true;
                        sb.append("  - ").append(rs.getString("nombre")).append(": ")
                          .append(rs.getInt("cant")).append(" | Bs. ").append(rs.getBigDecimal("monto")).append("\n");
                    }
                    if (!any) sb.append("  - (sin cobros registrados)");
                }
            }
        } catch (SQLException e) {
            return "Error BD al generar reporte financiero: " + e.getMessage();
        }
        return sb.toString();
    }

    /**
     * REPACC: Reporte de Accesos, Visitas Web, Logins exitosos/fallidos y eventos de seguridad.
     */
    public static String generarReporteAccesos(String diasStr) {
        int dias = 7;
        if (diasStr != null && !diasStr.isBlank() && !"*".equals(diasStr.trim())) {
            try {
                dias = Math.max(1, Math.min(365, Integer.parseInt(diasStr.trim())));
            } catch (NumberFormatException ignored) {
            }
        }
        StringBuilder sb = new StringBuilder("--- REPORTE DE ACCESOS Y AUDITORIA (Ultimos " + dias + " dias) ---\n");
        try (Connection con = ConexionBD.getConnection()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM visitas WHERE fecha >= CURRENT_DATE - (? || ' days')::interval")) {
                ps.setInt(1, dias);
                try (ResultSet rs = ps.executeQuery()) {
                    sb.append("Visitas web en los ultimos ").append(dias).append(" dias: ")
                      .append(rs.next() ? rs.getInt(1) : 0).append("\n");
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM auditoria WHERE LOWER(accion) = 'login' AND created_at >= CURRENT_TIMESTAMP - (? || ' days')::interval")) {
                ps.setInt(1, dias);
                try (ResultSet rs = ps.executeQuery()) {
                    sb.append("Logins exitosos: ").append(rs.next() ? rs.getInt(1) : 0).append("\n");
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM auditoria WHERE LOWER(accion) = 'login_fallido' AND resultado = 'FALLO' AND created_at >= CURRENT_TIMESTAMP - (? || ' days')::interval")) {
                ps.setInt(1, dias);
                try (ResultSet rs = ps.executeQuery()) {
                    sb.append("Logins fallidos: ").append(rs.next() ? rs.getInt(1) : 0).append("\n");
                }
            }
            sb.append("\n[Visitas por Pagina]\n");
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT pagina, COUNT(*) AS tot FROM visitas GROUP BY pagina ORDER BY tot DESC LIMIT 10");
                 ResultSet rs = ps.executeQuery()) {
                boolean any = false;
                while (rs.next()) {
                    any = true;
                    sb.append("  - ").append(rs.getString("pagina")).append(": ").append(rs.getInt("tot")).append("\n");
                }
                if (!any) sb.append("  - (sin visitas registradas)\n");
            }
            sb.append("\n[Ultimos 10 Eventos de Auditoria]\n");
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT accion, resultado, ip, created_at FROM auditoria ORDER BY created_at DESC LIMIT 10");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sb.append("  - [").append(rs.getTimestamp("created_at")).append("] ")
                      .append(rs.getString("resultado")).append(" | ")
                      .append(rs.getString("accion")).append(" (").append(rs.getString("ip")).append(")\n");
                }
            }
        } catch (SQLException e) {
            return "Error BD al generar reporte de accesos: " + e.getMessage();
        }
        return sb.toString();
    }

    /**
     * BUSCAR: Busqueda global en postulantes, expedientes, carreras y ordenes de pago.
     */
    public static String buscarGlobal(String termino) {
        if (termino == null || termino.isBlank()) {
            return "Error: Debe indicar un termino de busqueda (CI, nombre, codigo de expediente u orden).";
        }
        String t = "%" + termino.trim() + "%";
        StringBuilder sb = new StringBuilder("--- BUSQUEDA GLOBAL: '" + termino.trim() + "' ---\n");
        int total = 0;
        try (Connection con = ConexionBD.getConnection()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT ci, nombres, apellidos FROM postulantes WHERE ci ILIKE ? OR nombres ILIKE ? OR apellidos ILIKE ? LIMIT 5")) {
                ps.setString(1, t);
                ps.setString(2, t);
                ps.setString(3, t);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;
                        sb.append("[POSTULANTE] CI: ").append(rs.getString("ci"))
                          .append(" | ").append(rs.getString("nombres")).append(" ").append(rs.getString("apellidos")).append("\n");
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT e.codigo_expediente, e.codigo_preregistro, e.estado, p.ci, p.nombres, p.apellidos "
                            + "FROM expedientes e JOIN postulantes p ON p.id_postulante = e.id_postulante "
                            + "WHERE e.codigo_expediente ILIKE ? OR COALESCE(e.codigo_preregistro,'') ILIKE ? OR p.ci ILIKE ? LIMIT 5")) {
                ps.setString(1, t);
                ps.setString(2, t);
                ps.setString(3, t);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;
                        sb.append("[EXPEDIENTE] ").append(rs.getString("codigo_expediente"))
                          .append(rs.getString("codigo_preregistro") != null ? " (" + rs.getString("codigo_preregistro") + ")" : "")
                          .append(" | ").append(rs.getString("nombres")).append(" ").append(rs.getString("apellidos"))
                          .append(" | Estado: ").append(rs.getString("estado")).append("\n");
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT codigo, plan, nombre FROM carreras WHERE nombre ILIKE ? OR codigo ILIKE ? LIMIT 5")) {
                ps.setString(1, t);
                ps.setString(2, t);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;
                        sb.append("[CARRERA] ").append(rs.getString("codigo")).append("-").append(rs.getString("plan"))
                          .append(" | ").append(rs.getString("nombre")).append("\n");
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT op.numero_orden, op.estado, op.monto_total, r.numero_recibo "
                            + "FROM ordenes_pago op LEFT JOIN recibos r ON r.id_orden_pago = op.id_orden_pago "
                            + "WHERE op.numero_orden ILIKE ? OR COALESCE(r.numero_recibo,'') ILIKE ? LIMIT 5")) {
                ps.setString(1, t);
                ps.setString(2, t);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;
                        sb.append("[ORDEN] ").append(rs.getString("numero_orden"))
                          .append(" | Bs. ").append(rs.getBigDecimal("monto_total"))
                          .append(" | Estado: ").append(rs.getString("estado"))
                          .append(rs.getString("numero_recibo") != null ? " | Recibo: " + rs.getString("numero_recibo") : "").append("\n");
                    }
                }
            }
        } catch (SQLException e) {
            return "Error BD en busqueda global: " + e.getMessage();
        }
        if (total == 0) {
            return "INFO: No se encontraron coincidencias para '" + termino.trim() + "'.";
        }
        return sb.append("Total encontrados: ").append(total).toString();
    }

    private static void bindFin(PreparedStatement ps, String gF, String cF) throws SQLException {
        ps.setString(1, gF);
        ps.setString(2, gF);
        ps.setString(3, cF);
        ps.setString(4, cF);
        ps.setString(5, cF);
        ps.setString(6, cF == null ? null : "%" + cF + "%");
    }

    /**
     * REPORTE con filtros opcionales: gestion, carrera y estado.
     */
    public static String generarReporteFiltrado(String gestionFiltro, String carreraFiltro, String estadoFiltro) {
        String gF = normFiltro(gestionFiltro);
        String cF = normFiltro(carreraFiltro);
        String eF = normFiltro(estadoFiltro);

        String tituloFiltros = "";
        if (gF != null || cF != null || eF != null) {
            tituloFiltros = " [Filtros: Gestion=" + (gF == null ? "*" : gF)
                    + ", Carrera=" + (cF == null ? "*" : cF)
                    + ", Estado=" + (eF == null ? "*" : eF) + "]";
        }

        StringBuilder sb = new StringBuilder("--- REPORTE DE ADMISION Y REGISTRO (FICH - UAGRM)" + tituloFiltros + " ---\n");
        String where = "WHERE (? IS NULL OR UPPER(g.nombre) = UPPER(?)) "
                + "AND (? IS NULL OR UPPER(c.codigo) = UPPER(?) OR UPPER(c.codigo || '-' || c.plan) = UPPER(?) OR LOWER(c.nombre) LIKE LOWER(?)) "
                + "AND (? IS NULL OR UPPER(e.estado) = UPPER(?)) ";

        try (Connection con = ConexionBD.getConnection()) {
            sb.append("Postulantes totales: ").append(contar(con, "SELECT COUNT(*) FROM postulantes")).append("\n");

            String sqlTotalExp = "SELECT COUNT(*) FROM expedientes e "
                    + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + "JOIN carreras c ON c.id_carrera = e.id_carrera " + where;
            try (PreparedStatement ps = con.prepareStatement(sqlTotalExp)) {
                bindFiltrosReporte(ps, gF, cF, eF);
                try (ResultSet rs = ps.executeQuery()) {
                    sb.append("Expedientes filtrados: ").append(rs.next() ? rs.getInt(1) : 0).append("\n");
                }
            }

            sb.append("\n[Expedientes por Estado]\n");
            String sqlEst = "SELECT e.estado, COUNT(*) AS total FROM expedientes e "
                    + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + "JOIN carreras c ON c.id_carrera = e.id_carrera "
                    + where + "GROUP BY e.estado ORDER BY total DESC";
            try (PreparedStatement ps = con.prepareStatement(sqlEst)) {
                bindFiltrosReporte(ps, gF, cF, eF);
                try (ResultSet rs = ps.executeQuery()) {
                    boolean any = false;
                    while (rs.next()) {
                        any = true;
                        sb.append("  - ").append(rs.getString("estado")).append(": ").append(rs.getInt("total")).append("\n");
                    }
                    if (!any) sb.append("  - (sin registros)\n");
                }
            }

            sb.append("\n[Expedientes por Carrera (Top 10)]\n");
            String sqlCar = "SELECT c.codigo, c.plan, c.nombre, COUNT(e.id_expediente) AS total "
                    + "FROM carreras c LEFT JOIN expedientes e ON e.id_carrera = c.id_carrera "
                    + "LEFT JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + "WHERE c.activo = TRUE "
                    + "AND (? IS NULL OR g.nombre IS NULL OR UPPER(g.nombre) = UPPER(?)) "
                    + "AND (? IS NULL OR UPPER(c.codigo) = UPPER(?) OR UPPER(c.codigo || '-' || c.plan) = UPPER(?) OR LOWER(c.nombre) LIKE LOWER(?)) "
                    + "AND (? IS NULL OR e.estado IS NULL OR UPPER(e.estado) = UPPER(?)) "
                    + "GROUP BY c.id_carrera, c.codigo, c.plan, c.nombre ORDER BY total DESC, c.nombre LIMIT 10";
            try (PreparedStatement ps = con.prepareStatement(sqlCar)) {
                bindFiltrosReporte(ps, gF, cF, eF);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String cp = rs.getString("codigo")
                                + (rs.getString("plan") != null && !rs.getString("plan").isBlank() ? "-" + rs.getString("plan") : "");
                        sb.append("  - ").append(cp).append(" ").append(rs.getString("nombre"))
                          .append(": ").append(rs.getInt("total")).append("\n");
                    }
                }
            }

            sb.append("\n[Pagos y Archivo]\n");
            String sqlPag = "SELECT op.estado, COUNT(*) AS cant, COALESCE(SUM(op.monto_total), 0) AS monto "
                    + "FROM ordenes_pago op "
                    + "JOIN expedientes e ON e.id_expediente = op.id_expediente "
                    + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + "JOIN carreras c ON c.id_carrera = e.id_carrera "
                    + where + "GROUP BY op.estado ORDER BY op.estado";
            try (PreparedStatement ps = con.prepareStatement(sqlPag)) {
                bindFiltrosReporte(ps, gF, cF, eF);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        sb.append("  - Ordenes ").append(rs.getString("estado")).append(": ")
                          .append(rs.getInt("cant")).append(" (Bs. ").append(rs.getBigDecimal("monto")).append(")\n");
                    }
                }
            }

            sb.append("  - Carpetas archivadas: ").append(contar(con, "SELECT COUNT(*) FROM ubicaciones_archivo")).append("\n");
            sb.append("  - Prestamos activos: ").append(contar(con, "SELECT COUNT(*) FROM prestamos_expediente WHERE estado = 'PRESTADO'"));
        } catch (SQLException e) {
            return "Error BD al generar reporte: " + e.getMessage();
        }
        return sb.toString();
    }

    static String[] calcularSugerencia(Connection con, String carCod, String plan, String apellidos) throws SQLException {
        String gab = (carCod == null ? "GEN" : carCod.trim())
                + (plan != null && !plan.isBlank() ? "-" + plan.trim() : "");
        if (gab.length() > 20) gab = gab.substring(0, 20);

        String letra = "S";
        if (apellidos != null && !apellidos.isBlank()) {
            String norm = java.text.Normalizer.normalize(apellidos.trim(), java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "");
            if (!norm.isBlank()) {
                char ch = Character.toUpperCase(norm.charAt(0));
                if (ch >= 'A' && ch <= 'Z') letra = String.valueOf(ch);
            }
        }
        String cajon = letra;

        int maxNum = 0;
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT posicion FROM ubicaciones_archivo WHERE gabinete = ? AND (cajon = ? OR cajon = ?)")) {
            ps.setString(1, gab);
            ps.setString(2, cajon);
            ps.setString(3, "Letra " + cajon);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String pos = rs.getString(1);
                    if (pos != null) {
                        String digits = pos.replaceAll("\\D+", "");
                        if (!digits.isEmpty()) {
                            try {
                                int n = Integer.parseInt(digits);
                                if (n > maxNum) maxNum = n;
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
            }
        }
        String posicion = String.format("C-%02d", maxNum + 1);
        return new String[]{gab, cajon, posicion};
    }

    private static String normFiltro(String s) {
        if (s == null) return null;
        String t = s.trim();
        return (t.isEmpty() || "*".equals(t) || "-".equals(t)) ? null : t;
    }

    private static void bindFiltrosReporte(PreparedStatement ps, String gF, String cF, String eF) throws SQLException {
        ps.setString(1, gF);
        ps.setString(2, gF);
        ps.setString(3, cF);
        ps.setString(4, cF);
        ps.setString(5, cF);
        ps.setString(6, cF == null ? null : "%" + cF + "%");
        ps.setString(7, eF);
        ps.setString(8, eF);
    }

    private static UUID buscarExpedienteId(Connection con, String criterio) throws SQLException {
        String sql = "SELECT e.id_expediente FROM expedientes e "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?) OR p.ci = ? "
                + "ORDER BY e.fecha_registro DESC LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, criterio);
            ps.setString(2, criterio);
            ps.setString(3, criterio);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (UUID) rs.getObject(1) : null;
            }
        }
    }

    private static int contar(Connection con, String sql) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
