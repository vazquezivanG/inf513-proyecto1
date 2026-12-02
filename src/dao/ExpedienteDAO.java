package dao;

import sockets.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Modulo B y D - Expedientes, Pre-registros, Formularios UAGRM, Documentos, Alertas y Cierre/Reapertura.
 */
public class ExpedienteDAO {

    private static final Set<String> ESTADOS_EXPEDIENTE = Set.of(
            "PRE_REGISTRADO", "OBSERVADO", "APROBADO", "LISTO_REGISTRO"
    );

    private static final Set<String> ESTADOS_DOCUMENTO = Set.of(
            "PENDIENTE", "RECIBIDO", "VALIDADO", "OBSERVADO"
    );

    public static String listarExpedientes(String filtro) {
        List<String> filas = new ArrayList<>();
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT e.codigo_expediente, e.codigo_preregistro, e.origen, e.estado, "
                + "e.fecha_registro, p.ci, p.nombres, p.apellidos, c.codigo AS car_cod, c.plan, c.nombre AS carrera, "
                + "g.nombre AS gestion "
                + "FROM expedientes e "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + "JOIN carreras c ON c.id_carrera = e.id_carrera "
                + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                + (filtrar
                ? "WHERE UPPER(e.estado) = UPPER(?) OR UPPER(e.origen) = UPPER(?) "
                + "OR p.ci ILIKE ? OR c.codigo ILIKE ? OR c.nombre ILIKE ? "
                : "")
                + "ORDER BY e.fecha_registro DESC LIMIT 30";

        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                ps.setString(1, f);
                ps.setString(2, f);
                ps.setString(3, "%" + f + "%");
                ps.setString(4, "%" + f + "%");
                ps.setString(5, "%" + f + "%");
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String pre = rs.getString("codigo_preregistro");
                    String codPlan = rs.getString("car_cod")
                            + (rs.getString("plan") != null && !rs.getString("plan").isBlank()
                            ? "-" + rs.getString("plan") : "");
                    filas.add(rs.getString("codigo_expediente")
                            + (pre != null ? " (Pre: " + pre + ")" : "")
                            + " | CI: " + rs.getString("ci") + " - " + rs.getString("nombres") + " " + rs.getString("apellidos")
                            + " | Carrera: " + codPlan + " " + rs.getString("carrera")
                            + " | Gestion: " + rs.getString("gestion")
                            + " | Origen: " + rs.getString("origen")
                            + " | Estado: " + rs.getString("estado"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar expedientes: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No se encontraron expedientes" + (filtrar ? " para '" + f + "'." : ".");
        }
        return "--- LISTADO DE EXPEDIENTES ---\n" + String.join("\n", filas);
    }

    public static String consultarExpediente(String criterio) {
        if (criterio == null || criterio.isBlank()) {
            return "Error: Debe indicar un C.I., codigo de expediente o codigo de pre-registro.";
        }
        String c = criterio.trim();

        List<String> resultados = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection()) {
            boolean tieneTipoTramite = ConexionBD.columnaExiste(con, "expedientes", "id_tipo_tramite")
                    && ConexionBD.tablaExiste(con, "tipos_tramite");
            boolean tieneObsForm = ConexionBD.columnaExiste(con, "formularios", "observacion");

            String sql = "SELECT e.id_expediente, e.codigo_expediente, e.codigo_preregistro, e.origen, e.estado, "
                    + "e.fecha_registro, e.fecha_cierre, "
                    + "p.ci, p.nombres, p.apellidos, p.email, p.telefono, "
                    + "car.codigo AS car_cod, car.plan, car.nombre AS carrera, "
                    + "g.nombre AS gestion, "
                    + (tieneTipoTramite ? "tt.nombre AS tramite, " : "'Tramite Oficial de Ingreso Libre' AS tramite, ")
                    + "f.estado AS estado_form, "
                    + (tieneObsForm ? "f.observacion AS obs_form, " : "NULL AS obs_form, ")
                    + "(SELECT COUNT(*) FROM documentos_recibidos d WHERE d.id_expediente = e.id_expediente) AS total_docs, "
                    + "(SELECT COUNT(*) FROM documentos_recibidos d WHERE d.id_expediente = e.id_expediente AND d.estado = 'VALIDADO') AS docs_val, "
                    + "(SELECT COUNT(*) FROM documentos_recibidos d WHERE d.id_expediente = e.id_expediente AND d.estado = 'OBSERVADO') AS docs_obs, "
                    + "(SELECT COUNT(*) FROM ordenes_pago op WHERE op.id_expediente = e.id_expediente AND op.estado = 'PAGADA') AS ordenes_pagadas, "
                    + "(SELECT COUNT(*) FROM ordenes_pago op WHERE op.id_expediente = e.id_expediente AND op.estado = 'PENDIENTE') AS ordenes_pend, "
                    + "(SELECT COUNT(*) FROM alertas al WHERE al.id_expediente = e.id_expediente AND al.resuelta = FALSE) AS alertas_abiertas, "
                    + "ua.gabinete, ua.cajon, ua.posicion, ua.estado AS estado_archivo "
                    + "FROM expedientes e "
                    + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                    + "JOIN carreras car ON car.id_carrera = e.id_carrera "
                    + "JOIN gestiones g ON g.id_gestion = e.id_gestion "
                    + (tieneTipoTramite ? "JOIN tipos_tramite tt ON tt.id_tipo_tramite = e.id_tipo_tramite " : "")
                    + "LEFT JOIN formularios f ON f.id_expediente = e.id_expediente "
                    + "LEFT JOIN ubicaciones_archivo ua ON ua.id_expediente = e.id_expediente "
                    + "WHERE p.ci = ? OR UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?) "
                    + "ORDER BY e.fecha_registro DESC";

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, c);
                ps.setString(2, c);
                ps.setString(3, c);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID idExp = (UUID) rs.getObject("id_expediente");
                        String codPlan = rs.getString("car_cod")
                                + (rs.getString("plan") != null && !rs.getString("plan").isBlank()
                                ? "-" + rs.getString("plan") : "");
                        int totDocs = rs.getInt("total_docs");
                        int docsVal = rs.getInt("docs_val");
                        int docsObs = rs.getInt("docs_obs");
                        int ordPag = rs.getInt("ordenes_pagadas");
                        int ordPend = rs.getInt("ordenes_pend");
                        String estExp = rs.getString("estado");
                        String obsForm = rs.getString("obs_form");
                        boolean archivado = rs.getString("gabinete") != null;

                        StringBuilder sb = new StringBuilder();
                        sb.append("Expediente: ").append(rs.getString("codigo_expediente"));
                        if (rs.getString("codigo_preregistro") != null) {
                            sb.append(" | Pre-registro: ").append(rs.getString("codigo_preregistro"));
                        }
                        sb.append("\nPostulante: ").append(rs.getString("nombres")).append(" ").append(rs.getString("apellidos"))
                          .append(" (CI: ").append(rs.getString("ci")).append(")")
                          .append("\nCarrera: ").append(codPlan).append(" - ").append(rs.getString("carrera"))
                          .append(" | Gestion: ").append(rs.getString("gestion"))
                          .append("\nTramite: ").append(rs.getString("tramite"))
                          .append(" | Origen: ").append(rs.getString("origen"))
                          .append(" | Estado: ").append(estExp)
                          .append(" | Formulario: ").append(rs.getString("estado_form") != null ? rs.getString("estado_form") : "PENDIENTE");
                        if (obsForm != null && !obsForm.isBlank()) {
                            sb.append(" (Obs: ").append(obsForm).append(")");
                        }
                        sb.append("\nDocumentos validados: ").append(docsVal).append("/").append(totDocs)
                          .append(" (Observados: ").append(docsObs).append(")")
                          .append(" | Ordenes pagadas: ").append(ordPag)
                          .append(" | Ordenes pendientes: ").append(ordPend)
                          .append(" | Alertas abiertas: ").append(rs.getInt("alertas_abiertas"));
                        if (archivado) {
                            sb.append("\nArchivo fisico: Gabinete ").append(rs.getString("gabinete"))
                              .append(" / Cajon ").append(rs.getString("cajon"))
                              .append(" / Posicion ").append(rs.getString("posicion"))
                              .append(" (").append(rs.getString("estado_archivo")).append(")");
                        } else {
                            sb.append("\nArchivo fisico: Sin ubicacion asignada");
                        }
                        boolean docsOk = totDocs > 0 && docsObs == 0 && docsVal == totDocs;
                        boolean pagosOk = ordPag >= 2 && ordPend == 0;
                        sb.append("\nLinea de tiempo (5 etapas):");
                        sb.append("\n  [OK] 1. Pre-Registro recibido (").append(rs.getTimestamp("fecha_registro")).append(")");
                        sb.append("\n  [").append(docsOk ? "OK" : "PEND").append("] 2. Documentacion (").append(docsVal).append("/").append(totDocs).append(" validados)");
                        sb.append("\n  [").append(pagosOk ? "OK" : "PEND").append("] 3. Pagos secuenciales (Ordenes pagadas: ").append(ordPag).append("/2)");
                        sb.append("\n  [").append(archivado ? "OK" : "PEND").append("] 4. Archivo fisico (").append(archivado ? "EN_ARCHIVO" : "Pendiente").append(")");
                        sb.append("\n  [").append("LISTO_REGISTRO".equals(estExp) ? "OK" : "PEND").append("] 5. Listo para Registro (").append(estExp).append(")");
                        resultados.add(sb.toString());
                    }
                }
            }
        } catch (SQLException e) {
            return "Error BD al consultar expediente: " + e.getMessage();
        }

        if (resultados.isEmpty()) {
            return "INFO: No se encontro ningun expediente para '" + c + "'.";
        }
        return "--- CONSULTA DE EXPEDIENTE ---\n" + String.join("\n-----------------------------\n", resultados);
    }

    public static String registrarExpediente(String codigoExplicito, String ci, String carreraFiltro,
                                             String gestionFiltro, String origen) {
        if (ci == null || ci.isBlank()) {
            return "Error: El C.I. del postulante es obligatorio.";
        }
        if (carreraFiltro == null || carreraFiltro.isBlank()) {
            return "Error: Debe indicar el codigo o nombre de la carrera (ej. 187-4).";
        }
        String origenNorm = (origen == null || origen.isBlank()) ? "VENTANILLA" : origen.trim().toUpperCase();
        if (!"WEB".equals(origenNorm) && !"VENTANILLA".equals(origenNorm)) {
            return "Error: El origen debe ser WEB o VENTANILLA.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idPostulante = buscarPostulanteId(con, ci.trim());
                if (idPostulante == null) {
                    con.rollback();
                    return "Error: No existe un postulante con CI " + ci.trim()
                            + ". Registrelo primero con INSPOST o add_postulante.";
                }

                CarreraMatch carrera = buscarCarrera(con, carreraFiltro.trim());
                if (carrera.error != null) {
                    con.rollback();
                    return carrera.error;
                }

                UUID idGestion = buscarGestionId(con, gestionFiltro);
                if (idGestion == null) {
                    con.rollback();
                    return "Error: No se encontro una gestion academica activa"
                            + (gestionFiltro != null && !gestionFiltro.isBlank() ? " con nombre '" + gestionFiltro + "'." : ".");
                }

                boolean tieneTipoTramite = ConexionBD.columnaExiste(con, "expedientes", "id_tipo_tramite")
                        && ConexionBD.tablaExiste(con, "tipos_tramite");
                UUID idTipoTramite = null;
                if (tieneTipoTramite) {
                    idTipoTramite = buscarTipoTramiteId(con);
                    if (idTipoTramite == null) {
                        con.rollback();
                        return "Error: No existe ningun tipo de tramite activo configurado.";
                    }
                }

                String anio = String.valueOf(Year.now().getValue());
                String codExpediente = (codigoExplicito != null && !codigoExplicito.isBlank())
                        ? codigoExplicito.trim().toUpperCase()
                        : siguienteCodigo(con, "EXP", anio);
                String codPreregistro = "WEB".equals(origenNorm) ? siguienteCodigo(con, "PRE", anio) : null;

                UUID idExpediente = UUID.randomUUID();
                boolean tieneSnapshot = ConexionBD.columnaExiste(con, "expedientes", "requisitos_snapshot");
                String snapshotJson = tieneSnapshot ? construirSnapshotJson(con, carrera.id, idTipoTramite) : null;

                String sqlExp = "INSERT INTO expedientes (id_expediente, id_postulante, id_carrera, id_gestion"
                        + (tieneTipoTramite ? ", id_tipo_tramite" : "")
                        + (tieneSnapshot ? ", requisitos_snapshot" : "")
                        + ", codigo_expediente, codigo_preregistro, origen, estado) "
                        + "VALUES (?, ?, ?, ?"
                        + (tieneTipoTramite ? ", ?" : "")
                        + (tieneSnapshot ? ", ?::json" : "")
                        + ", ?, ?, ?, 'PRE_REGISTRADO')";
                try (PreparedStatement ps = con.prepareStatement(sqlExp)) {
                    int idx = 1;
                    ps.setObject(idx++, idExpediente);
                    ps.setObject(idx++, idPostulante);
                    ps.setObject(idx++, carrera.id);
                    ps.setObject(idx++, idGestion);
                    if (tieneTipoTramite) ps.setObject(idx++, idTipoTramite);
                    if (tieneSnapshot) ps.setString(idx++, snapshotJson);
                    ps.setString(idx++, codExpediente);
                    ps.setString(idx++, codPreregistro);
                    ps.setString(idx, origenNorm);
                    ps.executeUpdate();
                }

                String sqlForm = "INSERT INTO formularios (id_expediente, datos_json, estado) VALUES (?, ?::jsonb, 'PENDIENTE')";
                try (PreparedStatement ps = con.prepareStatement(sqlForm)) {
                    ps.setObject(1, idExpediente);
                    ps.setString(2, "{\"canal\":\"" + origenNorm + "\"}");
                    ps.executeUpdate();
                }

                int docsCreados = poblarDocumentosRequeridos(con, idExpediente, carrera.id, idTipoTramite);

                con.commit();
                return "Exito: Expediente " + codExpediente
                        + (codPreregistro != null ? " (Pre-registro: " + codPreregistro + ")" : "")
                        + " creado para CI " + ci.trim() + " en " + carrera.etiqueta
                        + " | Estado: PRE_REGISTRADO | Requisitos generados: " + docsCreados + ".";
            } catch (SQLException e) {
                con.rollback();
                if ("23505".equals(e.getSQLState())) {
                    return "Error: Ya existe un expediente con ese codigo.";
                }
                return "Error BD al registrar expediente: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    /**
     * FOREXP: Formaliza un Pre-Registro web a expediente oficial de ventanilla,
     * congela snapshot de requisitos si existe la columna y opcionalmente asigna gabinete sugerido.
     */
    public static String formalizarExpediente(String codigoPreOCi, String asignarGabineteStr) {
        if (codigoPreOCi == null || codigoPreOCi.isBlank()) {
            return "Error: Debe indicar el codigo de pre-registro (PRE-...), expediente o CI.";
        }
        boolean asignarGabinete = "true".equalsIgnoreCase(asignarGabineteStr == null ? "" : asignarGabineteStr.trim())
                || "si".equalsIgnoreCase(asignarGabineteStr == null ? "" : asignarGabineteStr.trim());

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                boolean tieneTipoTramite = ConexionBD.columnaExiste(con, "expedientes", "id_tipo_tramite");
                String sqlFind = "SELECT e.id_expediente, e.codigo_expediente, e.codigo_preregistro, e.estado, "
                        + "e.id_carrera" + (tieneTipoTramite ? ", e.id_tipo_tramite" : ", NULL::uuid AS id_tipo_tramite")
                        + ", c.codigo AS car_cod, c.plan, p.apellidos "
                        + "FROM expedientes e "
                        + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                        + "JOIN carreras c ON c.id_carrera = e.id_carrera "
                        + "WHERE UPPER(e.codigo_preregistro) = UPPER(?) OR UPPER(e.codigo_expediente) = UPPER(?) OR p.ci = ? "
                        + "ORDER BY e.fecha_registro DESC LIMIT 1 FOR UPDATE";
                UUID idExp = null;
                String codExp = null;
                String estado = null;
                UUID idCarrera = null;
                UUID idTramite = null;
                String carCod = null;
                String plan = null;
                String apellidos = null;

                try (PreparedStatement ps = con.prepareStatement(sqlFind)) {
                    String k = codigoPreOCi.trim();
                    ps.setString(1, k);
                    ps.setString(2, k);
                    ps.setString(3, k);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idExp = (UUID) rs.getObject("id_expediente");
                            codExp = rs.getString("codigo_expediente");
                            estado = rs.getString("estado");
                            idCarrera = (UUID) rs.getObject("id_carrera");
                            idTramite = (UUID) rs.getObject("id_tipo_tramite");
                            carCod = rs.getString("car_cod");
                            plan = rs.getString("plan");
                            apellidos = rs.getString("apellidos");
                        }
                    }
                }
                if (idExp == null) {
                    con.rollback();
                    return "Error: No se encontro expediente/pre-registro para '" + codigoPreOCi.trim() + "'.";
                }
                if ("LISTO_REGISTRO".equals(estado)) {
                    con.rollback();
                    return "Error: El expediente " + codExp + " ya se encuentra cerrado (LISTO_REGISTRO).";
                }

                String nuevoCodExp = (codExp != null && codExp.startsWith("EXP-"))
                        ? codExp
                        : siguienteCodigo(con, "EXP", String.valueOf(Year.now().getValue()));

                boolean tieneSnapshot = ConexionBD.columnaExiste(con, "expedientes", "requisitos_snapshot");
                if (tieneSnapshot) {
                    String snapshotJson = construirSnapshotJson(con, idCarrera, idTramite);
                    try (PreparedStatement psUpd = con.prepareStatement(
                            "UPDATE expedientes SET codigo_expediente = ?, origen = 'VENTANILLA', "
                                    + "requisitos_snapshot = COALESCE(requisitos_snapshot, ?::json) "
                                    + "WHERE id_expediente = ?")) {
                        psUpd.setString(1, nuevoCodExp);
                        psUpd.setString(2, snapshotJson);
                        psUpd.setObject(3, idExp);
                        psUpd.executeUpdate();
                    }
                } else {
                    try (PreparedStatement psUpd = con.prepareStatement(
                            "UPDATE expedientes SET codigo_expediente = ?, origen = 'VENTANILLA' WHERE id_expediente = ?")) {
                        psUpd.setString(1, nuevoCodExp);
                        psUpd.setObject(2, idExp);
                        psUpd.executeUpdate();
                    }
                }

                int docsAgregados = sincronizarDocumentosFaltantes(con, idExp, idCarrera, idTramite);
                String msgGab = "";
                if (asignarGabinete) {
                    String[] sug = ArchivoDAO.calcularSugerencia(con, carCod, plan, apellidos);
                    try (PreparedStatement psGab = con.prepareStatement(
                            "INSERT INTO ubicaciones_archivo (id_expediente, gabinete, cajon, posicion, estado, updated_at) "
                                    + "VALUES (?, ?, ?, ?, 'EN_ARCHIVO', CURRENT_TIMESTAMP) ON CONFLICT (id_expediente) DO NOTHING")) {
                        psGab.setObject(1, idExp);
                        psGab.setString(2, sug[0]);
                        psGab.setString(3, sug[1]);
                        psGab.setString(4, sug[2]);
                        int ins = psGab.executeUpdate();
                        if (ins > 0) {
                            msgGab = " | Archivo asignado: Gabinete " + sug[0] + " / " + sug[1] + " / " + sug[2];
                        }
                    }
                }

                con.commit();
                return "Exito: Pre-registro formalizado como expediente oficial " + nuevoCodExp
                        + " (Origen: VENTANILLA | Documentos sincronizados: +" + docsAgregados + ")" + msgGab + ".";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al formalizar expediente: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String actualizarEstadoExpediente(String codigoOCi, String nuevoEstado) {
        if (codigoOCi == null || codigoOCi.isBlank() || nuevoEstado == null || nuevoEstado.isBlank()) {
            return "Error: Debe indicar el codigo de expediente (o CI) y el nuevo estado.";
        }
        String estadoNorm = nuevoEstado.trim().toUpperCase();
        if (!ESTADOS_EXPEDIENTE.contains(estadoNorm)) {
            return "Error: Estado '" + estadoNorm + "' invalido. Valores permitidos: "
                    + String.join(", ", ESTADOS_EXPEDIENTE);
        }

        try (Connection con = ConexionBD.getConnection()) {
            ExpedienteRef ref = buscarExpedienteRef(con, codigoOCi.trim());
            if (ref == null) {
                return "Error: No se encontro expediente para '" + codigoOCi.trim() + "'.";
            }

            String sqlUpd = "LISTO_REGISTRO".equals(estadoNorm)
                    ? "UPDATE expedientes SET estado = ?, fecha_cierre = CURRENT_TIMESTAMP WHERE id_expediente = ?"
                    : "UPDATE expedientes SET estado = ?, fecha_cierre = NULL WHERE id_expediente = ?";
            try (PreparedStatement psUpd = con.prepareStatement(sqlUpd)) {
                psUpd.setString(1, estadoNorm);
                psUpd.setObject(2, ref.id);
                psUpd.executeUpdate();
            }
            return "Exito: Expediente " + ref.codigo + " actualizado a estado " + estadoNorm + ".";
        } catch (SQLException e) {
            return "Error BD al actualizar expediente: " + e.getMessage();
        }
    }

    /**
     * MODFORM: Actualiza datos dentro de formularios.datos_json (telefono, direccion, colegio, formaIngreso).
     */
    public static String actualizarFormulario(String codigoExpOCi, String telefono, String direccion,
                                              String colegio, String formaIngreso) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank()) {
            return "Error: Debe indicar el codigo de expediente o CI.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                ExpedienteRef ref = buscarExpedienteRef(con, codigoExpOCi.trim());
                if (ref == null) {
                    con.rollback();
                    return "Error: No se encontro expediente para '" + codigoExpOCi.trim() + "'.";
                }

                String patchJson = "{"
                        + "\"forma_ingreso\":" + jsonStrOrNull(formaIngreso) + ","
                        + "\"telefono\":" + jsonStrOrNull(telefono) + ","
                        + "\"direccion_actual\":{\"direccion_completa\":" + jsonStrOrNull(direccion) + "},"
                        + "\"datos_personales\":{\"celular\":" + jsonStrOrNull(telefono) + "},"
                        + "\"unidad_educativa\":{\"nombre_unidad_educativa\":" + jsonStrOrNull(colegio) + "},"
                        + "\"colegio_procedencia\":" + jsonStrOrNull(colegio)
                        + "}";

                boolean tieneObsForm = ConexionBD.columnaExiste(con, "formularios", "observacion");
                String sqlForm = "INSERT INTO formularios (id_expediente, datos_json, estado"
                        + (tieneObsForm ? ", observacion" : "")
                        + ") VALUES (?, ?::jsonb, 'PENDIENTE'"
                        + (tieneObsForm ? ", NULL" : "")
                        + ") ON CONFLICT (id_expediente) DO UPDATE SET "
                        + "datos_json = COALESCE(formularios.datos_json, '{}'::jsonb) || EXCLUDED.datos_json, "
                        + "estado = 'PENDIENTE'"
                        + (tieneObsForm ? ", observacion = NULL" : "");
                try (PreparedStatement ps = con.prepareStatement(sqlForm)) {
                    ps.setObject(1, ref.id);
                    ps.setString(2, patchJson);
                    ps.executeUpdate();
                }

                // Sincronizar campos basicos con postulantes si se enviaron
                boolean tieneDirPost = ConexionBD.columnaExiste(con, "postulantes", "direccion_actual");
                try (PreparedStatement psPost = con.prepareStatement(
                        "UPDATE postulantes SET "
                                + "telefono = COALESCE(?, telefono), "
                                + "colegio_procedencia = COALESCE(?, colegio_procedencia)"
                                + (tieneDirPost ? ", direccion_actual = COALESCE(?, direccion_actual)" : "")
                                + " WHERE id_postulante = (SELECT id_postulante FROM expedientes WHERE id_expediente = ?)")) {
                    int idx = 1;
                    psPost.setString(idx++, vacioANull(telefono));
                    psPost.setString(idx++, vacioANull(colegio));
                    if (tieneDirPost) psPost.setString(idx++, vacioANull(direccion));
                    psPost.setObject(idx, ref.id);
                    psPost.executeUpdate();
                }

                try (PreparedStatement psAl = con.prepareStatement(
                        "UPDATE alertas SET resuelta = TRUE WHERE id_expediente = ? AND tipo = 'FORMULARIO_OBSERVADO' AND resuelta = FALSE")) {
                    psAl.setObject(1, ref.id);
                    psAl.executeUpdate();
                }

                con.commit();
                return "Exito: Datos del formulario UAGRM actualizados para el expediente " + ref.codigo + ".";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al actualizar formulario: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    /**
     * VALFORM: Aprueba u observa el formulario de un expediente.
     */
    public static String validarFormulario(String codigoExpOCi, String nuevoEstado, String observacion) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank() || nuevoEstado == null || nuevoEstado.isBlank()) {
            return "Error: Debe indicar el codigo de expediente (o CI) y el estado (APROBADO u OBSERVADO).";
        }
        String est = nuevoEstado.trim().toUpperCase();
        if (!"APROBADO".equals(est) && !"OBSERVADO".equals(est) && !"PENDIENTE".equals(est)) {
            return "Error: Estado de formulario invalido. Permitidos: APROBADO, OBSERVADO, PENDIENTE.";
        }
        if ("OBSERVADO".equals(est) && (observacion == null || observacion.isBlank())) {
            return "Error: Para observar un formulario debe indicar el motivo de observacion.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                ExpedienteRef ref = buscarExpedienteRef(con, codigoExpOCi.trim());
                if (ref == null) {
                    con.rollback();
                    return "Error: No se encontro expediente para '" + codigoExpOCi.trim() + "'.";
                }

                String sql = "INSERT INTO formularios (id_expediente, datos_json, estado, observacion) "
                        + "VALUES (?, '{}'::jsonb, ?, ?) "
                        + "ON CONFLICT (id_expediente) DO UPDATE SET estado = EXCLUDED.estado, observacion = EXCLUDED.observacion";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setObject(1, ref.id);
                    ps.setString(2, est);
                    ps.setString(3, vacioANull(observacion));
                    ps.executeUpdate();
                }

                if ("OBSERVADO".equals(est)) {
                    try (PreparedStatement psAl = con.prepareStatement(
                            "INSERT INTO alertas (id_expediente, tipo, mensaje, resuelta) VALUES (?, 'FORMULARIO_OBSERVADO', ?, FALSE)")) {
                        psAl.setObject(1, ref.id);
                        psAl.setString(2, "Formulario observado: " + observacion.trim());
                        psAl.executeUpdate();
                    }
                } else if ("APROBADO".equals(est)) {
                    try (PreparedStatement psRes = con.prepareStatement(
                            "UPDATE alertas SET resuelta = TRUE WHERE id_expediente = ? AND tipo = 'FORMULARIO_OBSERVADO' AND resuelta = FALSE")) {
                        psRes.setObject(1, ref.id);
                        psRes.executeUpdate();
                    }
                }

                con.commit();
                return "Exito: Formulario del expediente " + ref.codigo + " marcado como " + est + ".";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al validar formulario: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String listarDocumentos(String codigoExpOCi) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank()) {
            return "Error: Debe indicar el codigo de expediente o CI.";
        }
        String key = codigoExpOCi.trim();
        boolean tieneSnapshotCol = false;
        try (Connection con = ConexionBD.getConnection()) {
            tieneSnapshotCol = ConexionBD.columnaExiste(con, "documentos_recibidos", "nombre_requisito_snapshot");
        } catch (SQLException ignored) {
        }

        String sql = "SELECT d.id_documento, "
                + (tieneSnapshotCol ? "COALESCE(r.nombre, d.nombre_requisito_snapshot, 'Adicional')" : "COALESCE(r.nombre, 'Adicional')")
                + " AS requisito, d.recibido_fisico, d.estado, d.observacion, e.codigo_expediente "
                + "FROM documentos_recibidos d "
                + "JOIN expedientes e ON e.id_expediente = d.id_expediente "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + "LEFT JOIN requisitos r ON r.id_requisito = d.id_requisito "
                + "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?) OR p.ci = ? "
                + "ORDER BY r.obligatorio DESC NULLS LAST, requisito";

        List<String> filas = new ArrayList<>();
        String codExp = key;
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, key);
            ps.setString(2, key);
            ps.setString(3, key);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    codExp = rs.getString("codigo_expediente");
                    String obs = rs.getString("observacion");
                    filas.add("ID: " + rs.getObject("id_documento")
                            + " | Requisito: " + rs.getString("requisito")
                            + " | Fisico: " + (rs.getBoolean("recibido_fisico") ? "SI" : "NO")
                            + " | Estado: " + rs.getString("estado")
                            + (obs != null && !obs.isBlank() ? " | Obs: " + obs : ""));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar documentos: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay documentos registrados para '" + key + "'.";
        }
        return "--- DOCUMENTOS DEL EXPEDIENTE " + codExp + " ---\n" + String.join("\n", filas);
    }

    /**
     * INSDOC: Agrega un documento adicional fuera de la lista estandar de la carrera.
     */
    public static String agregarDocumentoAdicional(String codigoExpOCi, String nombreDocumento, String recibidoFisicoStr) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank() || nombreDocumento == null || nombreDocumento.isBlank()) {
            return "Error: Debe indicar codigo de expediente (o CI) y nombre del documento adicional.";
        }
        boolean fisico = "true".equalsIgnoreCase(recibidoFisicoStr == null ? "" : recibidoFisicoStr.trim())
                || "si".equalsIgnoreCase(recibidoFisicoStr == null ? "" : recibidoFisicoStr.trim());

        try (Connection con = ConexionBD.getConnection()) {
            ExpedienteRef ref = buscarExpedienteRef(con, codigoExpOCi.trim());
            if (ref == null) {
                return "Error: No se encontro expediente para '" + codigoExpOCi.trim() + "'.";
            }

            boolean soportaAdicional = ConexionBD.columnaExiste(con, "documentos_recibidos", "es_adicional")
                    && ConexionBD.columnaExiste(con, "documentos_recibidos", "nombre_requisito_snapshot");

            UUID idDoc = UUID.randomUUID();
            if (soportaAdicional) {
                String sql = "INSERT INTO documentos_recibidos (id_documento, id_expediente, id_requisito, "
                        + "nombre_requisito_snapshot, obligatorio_snapshot, recibido_fisico, es_adicional, estado) "
                        + "VALUES (?, ?, NULL, ?, FALSE, ?, TRUE, ?)";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setObject(1, idDoc);
                    ps.setObject(2, ref.id);
                    ps.setString(3, nombreDocumento.trim());
                    ps.setBoolean(4, fisico);
                    ps.setString(5, fisico ? "VALIDADO" : "PENDIENTE");
                    ps.executeUpdate();
                }
            } else {
                // Fallback para esquema sin es_adicional: crear o reutilizar requisito opcional
                UUID idReq = buscarOCrearRequisitoAdicional(con, nombreDocumento.trim());
                String sql = "INSERT INTO documentos_recibidos (id_documento, id_expediente, id_requisito, recibido_fisico, estado) "
                        + "VALUES (?, ?, ?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setObject(1, idDoc);
                    ps.setObject(2, ref.id);
                    ps.setObject(3, idReq);
                    ps.setBoolean(4, fisico);
                    ps.setString(5, fisico ? "VALIDADO" : "PENDIENTE");
                    ps.executeUpdate();
                }
            }

            return "Exito: Documento adicional '" + nombreDocumento.trim() + "' agregado al expediente "
                    + ref.codigo + " (ID: " + idDoc + ").";
        } catch (SQLException e) {
            return "Error BD al agregar documento adicional: " + e.getMessage();
        }
    }

    public static String marcarDocumentoRecibido(String idDocumento, String recibidoStr) {
        if (!ConexionBD.esUuidValido(idDocumento)) {
            return "Error: El ID de documento debe ser un UUID valido (consultelo con LISDOC).";
        }
        boolean recibido = recibidoStr == null || recibidoStr.isBlank()
                || "true".equalsIgnoreCase(recibidoStr.trim()) || "si".equalsIgnoreCase(recibidoStr.trim())
                || "1".equals(recibidoStr.trim());
        UUID docUuid = UUID.fromString(idDocumento.trim());
        try (Connection con = ConexionBD.getConnection()) {
            String estadoActual = null;
            try (PreparedStatement psChk = con.prepareStatement("SELECT estado FROM documentos_recibidos WHERE id_documento = ?")) {
                psChk.setObject(1, docUuid);
                try (ResultSet rs = psChk.executeQuery()) {
                    if (rs.next()) estadoActual = rs.getString(1);
                }
            }
            if (estadoActual == null) {
                return "Error: No existe ningun documento con ID " + docUuid + ".";
            }
            String nuevoEstado = recibido ? "RECIBIDO" : ("VALIDADO".equals(estadoActual) ? "VALIDADO" : "PENDIENTE");
            String sql = "UPDATE documentos_recibidos SET recibido_fisico = ?, estado = ?, "
                    + "observacion = CASE WHEN ? THEN NULL ELSE observacion END WHERE id_documento = ?";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setBoolean(1, recibido);
                ps.setString(2, nuevoEstado);
                ps.setBoolean(3, recibido);
                ps.setObject(4, docUuid);
                ps.executeUpdate();
            }
            return "Exito: Documento " + docUuid + " marcado como "
                    + (recibido ? "RECIBIDO fisicamente." : "NO recibido (" + nuevoEstado + ").");
        } catch (SQLException e) {
            return "Error BD al marcar recepcion de documento: " + e.getMessage();
        }
    }

    public static String validarDocumento(String idDocumento, String nuevoEstado, String observacion) {
        if (!ConexionBD.esUuidValido(idDocumento)) {
            return "Error: El ID de documento debe ser un UUID valido (consultelo con LISDOC).";
        }
        String estNorm = nuevoEstado == null ? "" : nuevoEstado.trim().toUpperCase();
        if (!ESTADOS_DOCUMENTO.contains(estNorm)) {
            return "Error: Estado de documento invalido. Permitidos: " + String.join(", ", ESTADOS_DOCUMENTO);
        }
        if ("OBSERVADO".equals(estNorm) && (observacion == null || observacion.isBlank())) {
            return "Error: Para observar un documento debe indicar el motivo de la observacion.";
        }

        UUID docUuid = UUID.fromString(idDocumento.trim());
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idExpediente = null;
                try (PreparedStatement psCheck = con.prepareStatement(
                        "SELECT id_expediente FROM documentos_recibidos WHERE id_documento = ?")) {
                    psCheck.setObject(1, docUuid);
                    try (ResultSet rs = psCheck.executeQuery()) {
                        if (rs.next()) {
                            idExpediente = (UUID) rs.getObject("id_expediente");
                        }
                    }
                }
                if (idExpediente == null) {
                    con.rollback();
                    return "Error: No existe ningun documento con ID " + docUuid + ".";
                }

                boolean recibidoFisico = "VALIDADO".equals(estNorm) || "RECIBIDO".equals(estNorm);
                String sqlUpd = "UPDATE documentos_recibidos SET estado = ?, "
                        + "recibido_fisico = CASE WHEN ? THEN TRUE ELSE recibido_fisico END, "
                        + "observacion = ?, fecha_validacion = CURRENT_TIMESTAMP WHERE id_documento = ?";
                try (PreparedStatement ps = con.prepareStatement(sqlUpd)) {
                    ps.setString(1, estNorm);
                    ps.setBoolean(2, recibidoFisico);
                    ps.setString(3, (observacion == null || observacion.isBlank()) ? null : observacion.trim());
                    ps.setObject(4, docUuid);
                    ps.executeUpdate();
                }

                if ("OBSERVADO".equals(estNorm)) {
                    try (PreparedStatement psAlerta = con.prepareStatement(
                            "INSERT INTO alertas (id_expediente, tipo, mensaje, resuelta) VALUES (?, 'DOCUMENTO_OBSERVADO', ?, FALSE)")) {
                        psAlerta.setObject(1, idExpediente);
                        psAlerta.setString(2, "Documento observado (" + docUuid + "): " + observacion.trim());
                        psAlerta.executeUpdate();
                    }
                } else if ("VALIDADO".equals(estNorm)) {
                    try (PreparedStatement psRes = con.prepareStatement(
                            "UPDATE alertas SET resuelta = TRUE WHERE id_expediente = ? AND tipo = 'DOCUMENTO_OBSERVADO' "
                                    + "AND resuelta = FALSE AND (mensaje LIKE ? OR NOT EXISTS (SELECT 1 FROM documentos_recibidos d WHERE d.id_expediente = ? AND d.estado = 'OBSERVADO'))")) {
                        psRes.setObject(1, idExpediente);
                        psRes.setString(2, "%" + docUuid + "%");
                        psRes.setObject(3, idExpediente);
                        psRes.executeUpdate();
                    }
                }

                con.commit();
                return "Exito: Documento " + docUuid + " actualizado a estado " + estNorm + ".";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al validar documento: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String listarAlertas(String filtro) {
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT a.id_alerta, e.codigo_expediente, p.ci, a.tipo, a.mensaje, a.resuelta, a.created_at "
                + "FROM alertas a "
                + "JOIN expedientes e ON e.id_expediente = a.id_expediente "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + (filtrar
                ? "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR p.ci = ? "
                : "WHERE a.resuelta = FALSE ")
                + "ORDER BY a.created_at DESC LIMIT 30";

        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                ps.setString(1, f);
                ps.setString(2, f);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("ID: " + rs.getObject("id_alerta")
                            + " | [" + (rs.getBoolean("resuelta") ? "RESUELTA" : "ABIERTA") + "] "
                            + rs.getString("codigo_expediente") + " (CI: " + rs.getString("ci") + ")"
                            + " | " + rs.getString("tipo") + ": " + rs.getString("mensaje"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar alertas: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay alertas" + (filtrar ? " para '" + f + "'." : " abiertas.");
        }
        return "--- ALERTAS DE EXPEDIENTES ---\n" + String.join("\n", filas);
    }

    /**
     * RESALE: Marca una alerta administrativa como resuelta.
     */
    public static String resolverAlerta(String idAlerta) {
        if (!ConexionBD.esUuidValido(idAlerta)) {
            return "Error: El ID de alerta debe ser un UUID valido (consultelo con LISALE).";
        }
        UUID uuid = UUID.fromString(idAlerta.trim());
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE alertas SET resuelta = TRUE WHERE id_alerta = ?")) {
            ps.setObject(1, uuid);
            int n = ps.executeUpdate();
            if (n == 0) {
                return "Error: No existe una alerta con ID " + uuid + ".";
            }
            return "Exito: Alerta " + uuid + " marcada como RESUELTA.";
        } catch (SQLException e) {
            return "Error BD al resolver alerta: " + e.getMessage();
        }
    }

    /**
     * SEGEXP: Evalua el semaforo de 6 condiciones de cierre de un expediente.
     */
    public static String consultarSemaforo(String codigoExpOCi) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank()) {
            return "Error: Debe indicar el codigo de expediente o CI.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            ExpedienteRef ref = buscarExpedienteRef(con, codigoExpOCi.trim());
            if (ref == null) {
                return "Error: No se encontro expediente para '" + codigoExpOCi.trim() + "'.";
            }
            SemaforoEval ev = evaluarSemaforo(con, ref.id);
            StringBuilder sb = new StringBuilder("--- SEMAFORO DE CIERRE: " + ref.codigo + " (" + ref.estado + ") ---\n");
            sb.append("1. Formulario aprobado: ").append(ev.formularioOk ? "OK" : "FALTA").append("\n");
            sb.append("2. Requisitos obligatorios validados: ").append(ev.documentosOk ? "OK" : "FALTA").append("\n");
            sb.append("3. Sin documentos observados: ").append(ev.sinObservados ? "OK" : "FALTA").append("\n");
            sb.append("4. Pagos al dia (Orden pagada + recibo validado, 0 pendientes): ").append(ev.pagosOk ? "OK" : "FALTA").append("\n");
            sb.append("5. Ubicacion fisica EN_ARCHIVO: ").append(ev.archivoOk ? "OK" : "FALTA").append("\n");
            sb.append("6. Cero alertas abiertas: ").append(ev.alertasOk ? "OK" : "FALTA").append("\n");
            sb.append("Puede cerrar: ").append(ev.faltantes.isEmpty() ? "SI (use CEREXP)" : "NO. Falta: " + String.join(", ", ev.faltantes));
            return sb.toString();
        } catch (SQLException e) {
            return "Error BD al evaluar semaforo: " + e.getMessage();
        }
    }

    /**
     * CEREXP: Verifica las 6 condiciones y cierra el expediente a LISTO_REGISTRO.
     */
    public static String cerrarExpediente(String codigoExpOCi) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank()) {
            return "Error: Debe indicar el codigo de expediente o CI.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                ExpedienteRef ref = buscarExpedienteRef(con, codigoExpOCi.trim());
                if (ref == null) {
                    con.rollback();
                    return "Error: No se encontro expediente para '" + codigoExpOCi.trim() + "'.";
                }
                if ("LISTO_REGISTRO".equals(ref.estado)) {
                    con.rollback();
                    return "INFO: El expediente " + ref.codigo + " ya se encuentra cerrado (LISTO_REGISTRO).";
                }

                SemaforoEval ev = evaluarSemaforo(con, ref.id);
                if (!ev.faltantes.isEmpty()) {
                    con.rollback();
                    return "Error: No se puede cerrar el expediente " + ref.codigo
                            + ". Falta: " + String.join(", ", ev.faltantes) + ".";
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE expedientes SET estado = 'LISTO_REGISTRO', fecha_cierre = CURRENT_TIMESTAMP WHERE id_expediente = ?")) {
                    ps.setObject(1, ref.id);
                    ps.executeUpdate();
                }

                con.commit();
                return "Exito: Expediente " + ref.codigo + " cerrado con las 6 condiciones cumplidas. Estado: LISTO_REGISTRO.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al cerrar expediente: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    /**
     * REAEXP: Reabre un expediente cerrado (LISTO_REGISTRO -> APROBADO) registrando motivo.
     */
    public static String reabrirExpediente(String codigoExpOCi, String motivo) {
        if (codigoExpOCi == null || codigoExpOCi.isBlank() || motivo == null || motivo.trim().length() < 5) {
            return "Error: Debe indicar el codigo de expediente (o CI) y un motivo de al menos 5 caracteres.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            ExpedienteRef ref = buscarExpedienteRef(con, codigoExpOCi.trim());
            if (ref == null) {
                return "Error: No se encontro expediente para '" + codigoExpOCi.trim() + "'.";
            }
            if (!"LISTO_REGISTRO".equals(ref.estado)) {
                return "Error: Solo se puede reabrir un expediente en estado LISTO_REGISTRO (actual: " + ref.estado + ").";
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE expedientes SET estado = 'APROBADO', id_usuario_cierre = NULL, fecha_cierre = NULL WHERE id_expediente = ?")) {
                ps.setObject(1, ref.id);
                ps.executeUpdate();
            }
            return "Exito: Expediente " + ref.codigo + " reabierto a estado APROBADO. Motivo: " + motivo.trim();
        } catch (SQLException e) {
            return "Error BD al reabrir expediente: " + e.getMessage();
        }
    }

    /**
     * SUBSANAR: Subsanacion publica de documento observado o formulario observado desde correo.
     */
    public static String subsanarPublico(String ci, String codigoExp, String idDocOFormulario, String aclaracion) {
        if (ci == null || ci.isBlank() || codigoExp == null || codigoExp.isBlank()
                || idDocOFormulario == null || idDocOFormulario.isBlank()
                || aclaracion == null || aclaracion.isBlank()) {
            return "Error: Debe indicar CI, codigo de expediente/pre-registro, ID de documento (o FORMULARIO) y nota aclaratoria.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idExp = null;
                String estExp = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT e.id_expediente, e.estado FROM expedientes e JOIN postulantes p ON p.id_postulante = e.id_postulante "
                                + "WHERE p.ci = ? AND (UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?)) LIMIT 1 FOR UPDATE")) {
                    ps.setString(1, ci.trim());
                    ps.setString(2, codigoExp.trim());
                    ps.setString(3, codigoExp.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idExp = (UUID) rs.getObject("id_expediente");
                            estExp = rs.getString("estado");
                        }
                    }
                }
                if (idExp == null) {
                    con.rollback();
                    return "Error: No se encontro expediente que coincida con CI '" + ci.trim() + "' y codigo '" + codigoExp.trim() + "'.";
                }
                if ("LISTO_REGISTRO".equals(estExp)) {
                    con.rollback();
                    return "Error: El expediente ya esta cerrado (LISTO_REGISTRO) y no admite cambios.";
                }

                String objetivo = idDocOFormulario.trim();
                if ("FORMULARIO".equalsIgnoreCase(objetivo) || "FICHA".equalsIgnoreCase(objetivo)) {
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE formularios SET estado = 'PENDIENTE', observacion = ?, "
                                    + "datos_json = COALESCE(datos_json, '{}'::jsonb) || ?::jsonb "
                                    + "WHERE id_expediente = ? AND estado = 'OBSERVADO'")) {
                        ps.setString(1, "Aclaracion del postulante: " + aclaracion.trim());
                        ps.setString(2, "{\"aclaracion_postulante\":" + jsonStrOrNull(aclaracion) + "}");
                        ps.setObject(3, idExp);
                        if (ps.executeUpdate() == 0) {
                            con.rollback();
                            return "Error: La ficha del expediente no tiene observaciones pendientes.";
                        }
                    }
                    try (PreparedStatement psAl = con.prepareStatement(
                            "UPDATE alertas SET resuelta = TRUE WHERE id_expediente = ? AND tipo = 'FORMULARIO_OBSERVADO' AND resuelta = FALSE")) {
                        psAl.setObject(1, idExp);
                        psAl.executeUpdate();
                    }
                } else {
                    if (!ConexionBD.esUuidValido(objetivo)) {
                        con.rollback();
                        return "Error: Indique el UUID del documento observado o 'FORMULARIO'.";
                    }
                    UUID docId = UUID.fromString(objetivo);
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE documentos_recibidos SET estado = 'PENDIENTE', observacion = ? "
                                    + "WHERE id_documento = ? AND id_expediente = ? AND estado = 'OBSERVADO'")) {
                        ps.setString(1, "Aclaracion del postulante: " + aclaracion.trim());
                        ps.setObject(2, docId);
                        ps.setObject(3, idExp);
                        if (ps.executeUpdate() == 0) {
                            con.rollback();
                            return "Error: El documento indicado no existe en este expediente o no esta OBSERVADO.";
                        }
                    }
                    try (PreparedStatement psAl = con.prepareStatement(
                            "UPDATE alertas SET resuelta = TRUE WHERE id_expediente = ? AND tipo = 'DOCUMENTO_OBSERVADO' AND resuelta = FALSE")) {
                        psAl.setObject(1, idExp);
                        psAl.executeUpdate();
                    }
                }

                try (PreparedStatement psExp = con.prepareStatement(
                        "UPDATE expedientes SET estado = 'PRE_REGISTRADO' WHERE id_expediente = ? AND estado = 'OBSERVADO'")) {
                    psExp.setObject(1, idExp);
                    psExp.executeUpdate();
                }

                con.commit();
                return "Exito: Subsanacion enviada correctamente para " + codigoExp.trim().toUpperCase()
                        + ". Paso a revision en ventanilla.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al registrar subsanacion: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    // --- Helpers internos ---

    private static class ExpedienteRef {
        UUID id;
        String codigo;
        String estado;
    }

    private static ExpedienteRef buscarExpedienteRef(Connection con, String criterio) throws SQLException {
        String sql = "SELECT e.id_expediente, e.codigo_expediente, e.estado FROM expedientes e "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?) OR p.ci = ? "
                + "ORDER BY e.fecha_registro DESC LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, criterio);
            ps.setString(2, criterio);
            ps.setString(3, criterio);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    ExpedienteRef r = new ExpedienteRef();
                    r.id = (UUID) rs.getObject("id_expediente");
                    r.codigo = rs.getString("codigo_expediente");
                    r.estado = rs.getString("estado");
                    return r;
                }
            }
        }
        return null;
    }

    private static class SemaforoEval {
        boolean formularioOk;
        boolean documentosOk;
        boolean sinObservados;
        boolean pagosOk;
        boolean archivoOk;
        boolean alertasOk;
        List<String> faltantes = new ArrayList<>();
    }

    private static SemaforoEval evaluarSemaforo(Connection con, UUID idExp) throws SQLException {
        SemaforoEval ev = new SemaforoEval();
        ev.formularioOk = existe(con, "SELECT EXISTS (SELECT 1 FROM formularios WHERE id_expediente = ? AND estado = 'APROBADO')", idExp);

        boolean hayDocs = existe(con, "SELECT EXISTS (SELECT 1 FROM documentos_recibidos WHERE id_expediente = ?)", idExp);
        boolean soportaAdic = ConexionBD.columnaExiste(con, "documentos_recibidos", "es_adicional")
                && ConexionBD.columnaExiste(con, "documentos_recibidos", "obligatorio_snapshot");
        String sqlNoVal = soportaAdic
                ? "SELECT EXISTS (SELECT 1 FROM documentos_recibidos d LEFT JOIN requisitos r ON r.id_requisito = d.id_requisito "
                        + "WHERE d.id_expediente = ? AND COALESCE(d.obligatorio_snapshot, r.obligatorio, CASE WHEN d.es_adicional THEN FALSE ELSE TRUE END) = TRUE AND d.estado <> 'VALIDADO')"
                : "SELECT EXISTS (SELECT 1 FROM documentos_recibidos d LEFT JOIN requisitos r ON r.id_requisito = d.id_requisito "
                        + "WHERE d.id_expediente = ? AND COALESCE(r.obligatorio, TRUE) = TRUE AND d.estado <> 'VALIDADO')";
        boolean todosVal = !existe(con, sqlNoVal, idExp);
        ev.documentosOk = hayDocs && todosVal;
        ev.sinObservados = !existe(con, "SELECT EXISTS (SELECT 1 FROM documentos_recibidos WHERE id_expediente = ? AND estado = 'OBSERVADO')", idExp);

        boolean pagoValidado = existe(con,
                "SELECT EXISTS (SELECT 1 FROM ordenes_pago op JOIN recibos r ON r.id_orden_pago = op.id_orden_pago "
                        + "WHERE op.id_expediente = ? AND op.estado = 'PAGADA' AND r.estado = 'VALIDADO')", idExp);
        boolean ordPend = existe(con, "SELECT EXISTS (SELECT 1 FROM ordenes_pago WHERE id_expediente = ? AND estado = 'PENDIENTE')", idExp);
        boolean recPend = existe(con,
                "SELECT EXISTS (SELECT 1 FROM recibos r JOIN ordenes_pago op ON op.id_orden_pago = r.id_orden_pago "
                        + "WHERE op.id_expediente = ? AND op.estado IN ('PENDIENTE','PAGADA') AND r.estado IN ('PENDIENTE','OBSERVADO'))", idExp);
        ev.pagosOk = pagoValidado && !ordPend && !recPend;

        ev.archivoOk = existe(con, "SELECT EXISTS (SELECT 1 FROM ubicaciones_archivo WHERE id_expediente = ? AND estado = 'EN_ARCHIVO')", idExp);
        ev.alertasOk = !existe(con, "SELECT EXISTS (SELECT 1 FROM alertas WHERE id_expediente = ? AND resuelta = FALSE)", idExp);

        if (!ev.formularioOk) ev.faltantes.add("formulario aprobado");
        if (!ev.documentosOk) ev.faltantes.add("todos los requisitos obligatorios validados");
        if (!ev.sinObservados) ev.faltantes.add("ningun documento observado");
        if (!ev.pagosOk) ev.faltantes.add("orden pagada con recibo validado y sin pagos pendientes/observados");
        if (!ev.archivoOk) ev.faltantes.add("ubicacion fisica registrada y EN_ARCHIVO");
        if (!ev.alertasOk) ev.faltantes.add("ninguna alerta abierta");
        return ev;
    }

    private static boolean existe(Connection con, String sql, UUID param) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    private static UUID buscarPostulanteId(Connection con, String ci) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT id_postulante FROM postulantes WHERE ci = ?")) {
            ps.setString(1, ci);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (UUID) rs.getObject("id_postulante") : null;
            }
        }
    }

    private static class CarreraMatch {
        UUID id;
        String etiqueta;
        String error;
    }

    private static CarreraMatch buscarCarrera(Connection con, String filtro) throws SQLException {
        CarreraMatch m = new CarreraMatch();
        String sql = "SELECT id_carrera, codigo, plan, nombre FROM carreras WHERE activo = TRUE AND ("
                + "UPPER(codigo || '-' || plan) = UPPER(?) "
                + "OR UPPER(codigo) = UPPER(?) "
                + "OR LOWER(nombre) LIKE LOWER(?)"
                + ") ORDER BY codigo, plan";
        List<CarreraMatch> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, filtro);
            ps.setString(2, filtro);
            ps.setString(3, "%" + filtro + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CarreraMatch item = new CarreraMatch();
                    item.id = (UUID) rs.getObject("id_carrera");
                    String plan = rs.getString("plan");
                    item.etiqueta = rs.getString("codigo")
                            + (plan != null && !plan.isBlank() ? "-" + plan : "")
                            + " " + rs.getString("nombre");
                    lista.add(item);
                }
            }
        }
        if (lista.isEmpty()) {
            m.error = "Error: No se encontro ninguna carrera activa para '" + filtro + "'. Use LISCAR para ver codigos.";
            return m;
        }
        if (lista.size() > 1) {
            StringBuilder opts = new StringBuilder();
            for (CarreraMatch item : lista) {
                if (opts.length() > 0) opts.append(", ");
                opts.append(item.etiqueta);
            }
            m.error = "Error: El criterio '" + filtro + "' coincide con varias carreras (" + opts + "). Especifique codigo-plan (ej. 187-4).";
            return m;
        }
        return lista.get(0);
    }

    private static UUID buscarGestionId(Connection con, String nombre) throws SQLException {
        boolean tieneFiltro = nombre != null && !nombre.isBlank() && !"*".equals(nombre.trim());
        String sql = tieneFiltro
                ? "SELECT id_gestion FROM gestiones WHERE UPPER(nombre) = UPPER(?) ORDER BY activa DESC LIMIT 1"
                : "SELECT id_gestion FROM gestiones WHERE activa = TRUE ORDER BY created_at DESC LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            if (tieneFiltro) {
                ps.setString(1, nombre.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (UUID) rs.getObject("id_gestion") : null;
            }
        }
    }

    private static UUID buscarTipoTramiteId(Connection con) throws SQLException {
        String sql = "SELECT id_tipo_tramite FROM tipos_tramite WHERE activo = TRUE "
                + "ORDER BY CASE WHEN LOWER(nombre) LIKE '%ingreso libre%' THEN 0 ELSE 1 END, created_at ASC LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? (UUID) rs.getObject("id_tipo_tramite") : null;
        }
    }

    private static String siguienteCodigo(Connection con, String prefijo, String anio) throws SQLException {
        String col = "PRE".equals(prefijo) ? "codigo_preregistro" : "codigo_expediente";
        String patron = prefijo + "-" + anio + "-%";
        int max = 0;
        String sql = "SELECT " + col + " FROM expedientes WHERE " + col + " LIKE ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, patron);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String val = rs.getString(1);
                    if (val != null) {
                        int idx = val.lastIndexOf('-');
                        if (idx >= 0) {
                            try {
                                int n = Integer.parseInt(val.substring(idx + 1));
                                if (n > max) max = n;
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
            }
        }
        return String.format("%s-%s-%03d", prefijo, anio, max + 1);
    }

    private static List<UUID> obtenerRequisitosIds(Connection con, UUID idCarrera, UUID idTipoTramite) throws SQLException {
        List<UUID> reqIds = new ArrayList<>();
        if (ConexionBD.tablaExiste(con, "carrera_requisito")) {
            String sql = "SELECT cr.requisito_id FROM carrera_requisito cr "
                    + "JOIN requisitos r ON r.id_requisito = cr.requisito_id "
                    + "WHERE cr.carrera_id = ? AND r.activo = TRUE ORDER BY cr.orden";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setObject(1, idCarrera);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) reqIds.add((UUID) rs.getObject(1));
                }
            }
        }
        if (reqIds.isEmpty() && idTipoTramite != null && ConexionBD.tablaExiste(con, "tramite_requisito")) {
            String sql = "SELECT tr.id_requisito FROM tramite_requisito tr "
                    + "JOIN requisitos r ON r.id_requisito = tr.id_requisito "
                    + "WHERE tr.id_tipo_tramite = ? AND r.activo = TRUE";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setObject(1, idTipoTramite);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) reqIds.add((UUID) rs.getObject(1));
                }
            }
        }
        if (reqIds.isEmpty()) {
            String sql = "SELECT id_requisito FROM requisitos WHERE activo = TRUE AND obligatorio = TRUE ORDER BY nombre";
            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) reqIds.add((UUID) rs.getObject(1));
            }
        }
        return reqIds;
    }

    private static int poblarDocumentosRequeridos(Connection con, UUID idExpediente, UUID idCarrera, UUID idTipoTramite)
            throws SQLException {
        List<UUID> reqIds = obtenerRequisitosIds(con, idCarrera, idTipoTramite);
        boolean tieneSnap = ConexionBD.columnaExiste(con, "documentos_recibidos", "nombre_requisito_snapshot")
                && ConexionBD.columnaExiste(con, "documentos_recibidos", "obligatorio_snapshot");
        String sqlIns = tieneSnap
                ? "INSERT INTO documentos_recibidos (id_expediente, id_requisito, nombre_requisito_snapshot, obligatorio_snapshot, recibido_fisico, estado) "
                        + "SELECT ?, r.id_requisito, r.nombre, r.obligatorio, FALSE, 'PENDIENTE' FROM requisitos r WHERE r.id_requisito = ?"
                : "INSERT INTO documentos_recibidos (id_expediente, id_requisito, recibido_fisico, estado) VALUES (?, ?, FALSE, 'PENDIENTE')";
        try (PreparedStatement ps = con.prepareStatement(sqlIns)) {
            for (UUID reqId : reqIds) {
                ps.setObject(1, idExpediente);
                ps.setObject(2, reqId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return reqIds.size();
    }

    private static int sincronizarDocumentosFaltantes(Connection con, UUID idExpediente, UUID idCarrera, UUID idTipoTramite)
            throws SQLException {
        List<UUID> reqIds = obtenerRequisitosIds(con, idCarrera, idTipoTramite);
        boolean tieneSnap = ConexionBD.columnaExiste(con, "documentos_recibidos", "nombre_requisito_snapshot")
                && ConexionBD.columnaExiste(con, "documentos_recibidos", "obligatorio_snapshot");
        int agregados = 0;
        for (UUID reqId : reqIds) {
            boolean ya = false;
            try (PreparedStatement psChk = con.prepareStatement(
                    "SELECT EXISTS (SELECT 1 FROM documentos_recibidos WHERE id_expediente = ? AND id_requisito = ?)")) {
                psChk.setObject(1, idExpediente);
                psChk.setObject(2, reqId);
                try (ResultSet rs = psChk.executeQuery()) {
                    ya = rs.next() && rs.getBoolean(1);
                }
            }
            if (!ya) {
                String sqlIns = tieneSnap
                        ? "INSERT INTO documentos_recibidos (id_expediente, id_requisito, nombre_requisito_snapshot, obligatorio_snapshot, recibido_fisico, estado) "
                                + "SELECT ?, r.id_requisito, r.nombre, r.obligatorio, FALSE, 'PENDIENTE' FROM requisitos r WHERE r.id_requisito = ?"
                        : "INSERT INTO documentos_recibidos (id_expediente, id_requisito, recibido_fisico, estado) VALUES (?, ?, FALSE, 'PENDIENTE')";
                try (PreparedStatement psIns = con.prepareStatement(sqlIns)) {
                    psIns.setObject(1, idExpediente);
                    psIns.setObject(2, reqId);
                    psIns.executeUpdate();
                    agregados++;
                }
            }
        }
        return agregados;
    }

    private static String construirSnapshotJson(Connection con, UUID idCarrera, UUID idTipoTramite) throws SQLException {
        List<UUID> ids = obtenerRequisitosIds(con, idCarrera, idTipoTramite);
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("{\"id_requisito\":\"").append(ids.get(i)).append("\"}");
        }
        sb.append("]");
        return sb.toString();
    }

    private static UUID buscarOCrearRequisitoAdicional(Connection con, String nombre) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT id_requisito FROM requisitos WHERE LOWER(nombre) = LOWER(?) LIMIT 1")) {
            ps.setString(1, nombre);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return (UUID) rs.getObject(1);
            }
        }
        UUID id = UUID.randomUUID();
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO requisitos (id_requisito, nombre, descripcion, obligatorio, activo) "
                        + "VALUES (?, ?, 'Documento adicional', FALSE, TRUE)")) {
            ps.setObject(1, id);
            ps.setString(2, nombre.length() > 150 ? nombre.substring(0, 150) : nombre);
            ps.executeUpdate();
        }
        return id;
    }

    private static String vacioANull(String valor) {
        if (valor == null) return null;
        String t = valor.trim();
        return (t.isEmpty() || "-".equals(t) || "null".equalsIgnoreCase(t)) ? null : t;
    }

    private static String jsonStrOrNull(String valor) {
        String clean = vacioANull(valor);
        if (clean == null) return "null";
        String escaped = clean.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + escaped + "\"";
    }
}
