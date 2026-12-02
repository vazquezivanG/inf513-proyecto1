package dao;

import sockets.ConexionBD;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Modulo A/C - Pagos y Recibos: conceptos de pago, ordenes secuenciales (Orden 1 -> Orden 2),
 * anulaciones, recibos y observaciones.
 */
public class PagoDAO {

    public static String listarConceptos() {
        List<String> filas = new ArrayList<>();
        String sql = "SELECT id_concepto, nombre, monto, activo FROM conceptos_pago ORDER BY activo DESC, nombre";
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                filas.add("- " + rs.getString("nombre")
                        + " | Monto: Bs. " + rs.getBigDecimal("monto")
                        + " | " + (rs.getBoolean("activo") ? "ACTIVO" : "INACTIVO")
                        + " | ID: " + rs.getObject("id_concepto"));
            }
        } catch (SQLException e) {
            return "Error BD al listar conceptos de pago: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No hay conceptos de pago registrados.";
        }
        return "--- CONCEPTOS DE PAGO ---\n" + String.join("\n", filas);
    }

    public static String registrarConcepto(String nombre, String montoStr) {
        if (nombre == null || nombre.isBlank() || montoStr == null || montoStr.isBlank()) {
            return "Error: Nombre y monto del concepto son obligatorios.";
        }
        try {
            BigDecimal monto = new BigDecimal(montoStr.trim());
            if (monto.compareTo(BigDecimal.ZERO) <= 0) {
                return "Error: El monto debe ser mayor a 0.";
            }
            try (Connection con = ConexionBD.getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "INSERT INTO conceptos_pago (nombre, monto, activo) VALUES (?, ?, TRUE)")) {
                ps.setString(1, nombre.trim());
                ps.setBigDecimal(2, monto);
                ps.executeUpdate();
            }
            return "Exito: Concepto '" + nombre.trim() + "' (Bs. " + monto + ") registrado.";
        } catch (NumberFormatException e) {
            return "Error: El monto '" + montoStr + "' no es un numero valido.";
        } catch (SQLException e) {
            return "Error BD al registrar concepto: " + e.getMessage();
        }
    }

    public static String actualizarConcepto(String nombreOId, String montoStr, String activoStr) {
        if (nombreOId == null || nombreOId.isBlank()) {
            return "Error: Debe indicar el nombre o UUID del concepto de pago.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            BigDecimal monto = (montoStr == null || montoStr.isBlank()) ? null : new BigDecimal(montoStr.trim());
            if (monto != null && monto.compareTo(BigDecimal.ZERO) <= 0) {
                return "Error: El monto debe ser mayor a 0.";
            }
            Boolean activo = null;
            if (activoStr != null && !activoStr.isBlank()) {
                if ("true".equalsIgnoreCase(activoStr.trim()) || "si".equalsIgnoreCase(activoStr.trim()) || "1".equals(activoStr.trim())) {
                    activo = Boolean.TRUE;
                } else if ("false".equalsIgnoreCase(activoStr.trim()) || "no".equalsIgnoreCase(activoStr.trim()) || "0".equals(activoStr.trim())) {
                    activo = Boolean.FALSE;
                } else {
                    return "Error: El estado activo debe ser true o false.";
                }
            }

            boolean porUuid = ConexionBD.esUuidValido(nombreOId);
            String sql = "UPDATE conceptos_pago SET "
                    + "monto = COALESCE(?, monto), "
                    + "activo = COALESCE(?, activo) "
                    + "WHERE " + (porUuid ? "id_concepto = ?" : "LOWER(nombre) = LOWER(?)");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                if (monto == null) ps.setNull(1, java.sql.Types.NUMERIC); else ps.setBigDecimal(1, monto);
                if (activo == null) ps.setNull(2, java.sql.Types.BOOLEAN); else ps.setBoolean(2, activo);
                if (porUuid) ps.setObject(3, UUID.fromString(nombreOId.trim())); else ps.setString(3, nombreOId.trim());
                int n = ps.executeUpdate();
                if (n == 0) {
                    return "Error: No se encontro ningun concepto para '" + nombreOId.trim() + "'.";
                }
            }
            return "Exito: Concepto '" + nombreOId.trim() + "' actualizado correctamente.";
        } catch (NumberFormatException e) {
            return "Error: El monto '" + montoStr + "' no es valido.";
        } catch (SQLException e) {
            return "Error BD al actualizar concepto: " + e.getMessage();
        }
    }

    public static String eliminarConcepto(String nombreOId) {
        if (nombreOId == null || nombreOId.isBlank()) {
            return "Error: Debe indicar el nombre o UUID del concepto de pago.";
        }
        boolean porUuid = ConexionBD.esUuidValido(nombreOId);
        String sql = "UPDATE conceptos_pago SET activo = FALSE WHERE "
                + (porUuid ? "id_concepto = ?" : "LOWER(nombre) = LOWER(?)");
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (porUuid) ps.setObject(1, UUID.fromString(nombreOId.trim()));
            else ps.setString(1, nombreOId.trim());
            int n = ps.executeUpdate();
            if (n == 0) {
                return "Error: No se encontro el concepto '" + nombreOId.trim() + "'.";
            }
            return "Exito: Concepto '" + nombreOId.trim() + "' desactivado correctamente.";
        } catch (SQLException e) {
            return "Error BD al desactivar concepto: " + e.getMessage();
        }
    }

    public static String listarOrdenes(String filtro) {
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT op.numero_orden, op.monto_total, op.estado, op.created_at, "
                + "e.codigo_expediente, p.ci, p.nombres, p.apellidos "
                + "FROM ordenes_pago op "
                + "JOIN expedientes e ON e.id_expediente = op.id_expediente "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + (filtrar
                ? "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(op.numero_orden) = UPPER(?) "
                + "OR p.ci = ? OR UPPER(op.estado) = UPPER(?) "
                : "")
                + "ORDER BY op.created_at DESC LIMIT 30";

        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                ps.setString(1, f);
                ps.setString(2, f);
                ps.setString(3, f);
                ps.setString(4, f);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("Orden: " + rs.getString("numero_orden")
                            + " | Exp: " + rs.getString("codigo_expediente")
                            + " | CI: " + rs.getString("ci") + " (" + rs.getString("nombres") + " " + rs.getString("apellidos") + ")"
                            + " | Total: Bs. " + rs.getBigDecimal("monto_total")
                            + " | Estado: " + rs.getString("estado"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar ordenes de pago: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No se encontraron ordenes de pago" + (filtrar ? " para '" + f + "'." : ".");
        }
        return "--- ORDENES DE PAGO ---\n" + String.join("\n", filas);
    }

    /**
     * INSORD: Genera orden de pago validando secuencia Orden 1 -> Orden 2 y modalidad FICH
     * (SEMESTRALIZADA, ANUALIZADA, MEDICINA) o por concepto directo.
     */
    public static String generarOrden(String codigoExpediente, String conceptoOEtapa) {
        return generarOrden(codigoExpediente, conceptoOEtapa, null);
    }

    public static String generarOrden(String codigoExpediente, String conceptoOEtapa, String montoONumeroReg) {
        if (codigoExpediente == null || codigoExpediente.isBlank()
                || conceptoOEtapa == null || conceptoOEtapa.isBlank()) {
            return "Error: Debe indicar el codigo de expediente (o CI) y el concepto o etapa (1 o 2).";
        }

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idExp = null;
                String codCar = "";
                String nomCar = "";
                String tipoCar = "SEMESTRAL";
                String estadoExp = "";
                String sqlExp = "SELECT e.id_expediente, e.estado, c.codigo, c.nombre, c.tipo "
                        + "FROM expedientes e JOIN postulantes p ON p.id_postulante = e.id_postulante "
                        + "JOIN carreras c ON c.id_carrera = e.id_carrera "
                        + "WHERE UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?) OR p.ci = ? "
                        + "ORDER BY e.fecha_registro DESC LIMIT 1 FOR UPDATE";
                try (PreparedStatement ps = con.prepareStatement(sqlExp)) {
                    String k = codigoExpediente.trim();
                    ps.setString(1, k);
                    ps.setString(2, k);
                    ps.setString(3, k);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idExp = (UUID) rs.getObject("id_expediente");
                            estadoExp = rs.getString("estado");
                            codCar = rs.getString("codigo");
                            nomCar = rs.getString("nombre");
                            tipoCar = rs.getString("tipo");
                        }
                    }
                }
                if (idExp == null) {
                    con.rollback();
                    return "Error: No se encontro expediente para '" + codigoExpediente.trim() + "'.";
                }
                if ("LISTO_REGISTRO".equals(estadoExp)) {
                    con.rollback();
                    return "Error: El expediente ya esta cerrado (LISTO_REGISTRO).";
                }

                String arg = conceptoOEtapa.trim();
                boolean esEtapa1 = "1".equals(arg) || "ORDEN1".equalsIgnoreCase(arg);
                boolean esEtapa2 = "2".equals(arg) || "ORDEN2".equalsIgnoreCase(arg)
                        || arg.toLowerCase().contains("matrícula") || arg.toLowerCase().contains("matricula")
                        || arg.toLowerCase().contains("valores");

                boolean esMedicina = "129".equals(codCar == null ? "" : codCar.trim())
                        || (nomCar != null && nomCar.toLowerCase().contains("medicina"));
                String modalidad = esMedicina ? "MEDICINA"
                        : ("ANUAL".equalsIgnoreCase(tipoCar) ? "ANUALIZADA" : "SEMESTRALIZADA");

                if (esEtapa2) {
                    boolean tieneOrden1Pagada = false;
                    try (PreparedStatement psChk = con.prepareStatement(
                            "SELECT EXISTS (SELECT 1 FROM ordenes_pago op "
                                    + "JOIN recibos r ON r.id_orden_pago = op.id_orden_pago "
                                    + "WHERE op.id_expediente = ? AND op.estado = 'PAGADA' AND r.estado = 'VALIDADO')")) {
                        psChk.setObject(1, idExp);
                        try (ResultSet rs = psChk.executeQuery()) {
                            tieneOrden1Pagada = rs.next() && rs.getBoolean(1);
                        }
                    }
                    if (!tieneOrden1Pagada) {
                        con.rollback();
                        return "Error: La Orden de Pago 2 (Valores/Matricula) solo se habilita cuando la Orden de Pago 1 ya fue PAGADA y su recibo VALIDADO.";
                    }
                }

                List<ItemOrden> items = new ArrayList<>();
                if (esEtapa1) {
                    if ("MEDICINA".equals(modalidad)) {
                        items.add(new ItemOrden("Orden 1 - Derecho de Carpeta / Curso Pre-Universitario (CUP Medicina)", new BigDecimal("700.00")));
                    } else if ("ANUALIZADA".equals(modalidad)) {
                        items.add(new ItemOrden("Orden 1 - Matricula Inicial (Anualizada)", new BigDecimal("300.00")));
                    } else {
                        items.add(new ItemOrden("Orden 1 - Matricula Inicial (Semestralizada)", new BigDecimal("300.00")));
                    }
                } else if ("2".equals(arg) || "ORDEN2".equalsIgnoreCase(arg)) {
                    if ("MEDICINA".equals(modalidad)) {
                        BigDecimal montoVar = null;
                        if (montoONumeroReg != null && !montoONumeroReg.isBlank()) {
                            try {
                                montoVar = new BigDecimal(montoONumeroReg.trim());
                            } catch (NumberFormatException ignored) {
                            }
                        }
                        if (montoVar == null || montoVar.compareTo(BigDecimal.ZERO) <= 0) {
                            con.rollback();
                            return "Error: En Medicina (CUP), la Orden 2 requiere indicar el monto variable > 0 Bs como 3er parametro: INSORD[\"" + codigoExpediente.trim() + "\",\"2\",\"500\"]";
                        }
                        items.add(new ItemOrden("Orden 2 - Inscripcion por Cupo / Mejor Nota (CUP Medicina)", montoVar));
                    } else {
                        BigDecimal mat = "ANUALIZADA".equals(modalidad) ? new BigDecimal("80.00") : new BigDecimal("40.00");
                        items.add(new ItemOrden("Matricula universitaria", mat));
                        items.add(new ItemOrden("Servicio fotografico", new BigDecimal("12.00")));
                        items.add(new ItemOrden("Servicio de orientacion vocacional", new BigDecimal("3.00")));
                        items.add(new ItemOrden("Actualizacion de datos personales", new BigDecimal("25.00")));
                        items.add(new ItemOrden("Aporte extraordinario club", new BigDecimal("20.00")));
                        items.add(new ItemOrden("Analisis de provincia - Facultad Chaco y otros aranceles", new BigDecimal("170.00")));
                    }
                } else {
                    UUID idCon = null;
                    String nomCon = null;
                    BigDecimal monCon = null;
                    boolean porUuid = ConexionBD.esUuidValido(arg);
                    String sqlCon = porUuid
                            ? "SELECT id_concepto, nombre, monto FROM conceptos_pago WHERE id_concepto = ? AND activo = TRUE"
                            : "SELECT id_concepto, nombre, monto FROM conceptos_pago WHERE LOWER(nombre) LIKE LOWER(?) AND activo = TRUE LIMIT 1";
                    try (PreparedStatement ps = con.prepareStatement(sqlCon)) {
                        if (porUuid) ps.setObject(1, UUID.fromString(arg));
                        else ps.setString(1, "%" + arg + "%");
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                idCon = (UUID) rs.getObject("id_concepto");
                                nomCon = rs.getString("nombre");
                                monCon = rs.getBigDecimal("monto");
                            }
                        }
                    }
                    if (idCon == null) {
                        con.rollback();
                        return "Error: No se encontro ningun concepto de pago activo para '" + arg + "'. Use LISCON.";
                    }
                    ItemOrden io = new ItemOrden(nomCon, monCon);
                    io.idConcepto = idCon;
                    items.add(io);
                }

                // Asegurar id_concepto para cada item (firstOrCreate como en Laravel PagosSecuenciales)
                BigDecimal total = BigDecimal.ZERO;
                for (ItemOrden io : items) {
                    if (io.idConcepto == null) {
                        try (PreparedStatement psFind = con.prepareStatement(
                                "SELECT id_concepto FROM conceptos_pago WHERE LOWER(nombre) = LOWER(?) AND monto = ? LIMIT 1")) {
                            psFind.setString(1, io.nombre);
                            psFind.setBigDecimal(2, io.monto);
                            try (ResultSet rs = psFind.executeQuery()) {
                                if (rs.next()) io.idConcepto = (UUID) rs.getObject(1);
                            }
                        }
                        if (io.idConcepto == null) {
                            io.idConcepto = UUID.randomUUID();
                            try (PreparedStatement psIns = con.prepareStatement(
                                    "INSERT INTO conceptos_pago (id_concepto, nombre, monto, activo) VALUES (?, ?, ?, TRUE)")) {
                                psIns.setObject(1, io.idConcepto);
                                psIns.setString(2, io.nombre.length() > 100 ? io.nombre.substring(0, 100) : io.nombre);
                                psIns.setBigDecimal(3, io.monto);
                                psIns.executeUpdate();
                            }
                        }
                    }
                    total = total.add(io.monto);
                }

                // Evitar duplicar orden pendiente para la misma etapa/primer concepto
                boolean yaPendiente = false;
                try (PreparedStatement psDup = con.prepareStatement(
                        "SELECT EXISTS (SELECT 1 FROM ordenes_pago op JOIN detalle_orden_pago d ON d.id_orden_pago = op.id_orden_pago "
                                + "WHERE op.id_expediente = ? AND op.estado = 'PENDIENTE' AND d.id_concepto = ?)")) {
                    psDup.setObject(1, idExp);
                    psDup.setObject(2, items.get(0).idConcepto);
                    try (ResultSet rs = psDup.executeQuery()) {
                        yaPendiente = rs.next() && rs.getBoolean(1);
                    }
                }
                if (yaPendiente) {
                    con.rollback();
                    return "Error: Ya existe una orden PENDIENTE para este expediente con '" + items.get(0).nombre + "'.";
                }

                String numeroOrden = generarNumeroOrden(con);
                UUID idOrden = UUID.randomUUID();
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO ordenes_pago (id_orden_pago, id_expediente, numero_orden, monto_total, estado) "
                                + "VALUES (?, ?, ?, ?, 'PENDIENTE')")) {
                    ps.setObject(1, idOrden);
                    ps.setObject(2, idExp);
                    ps.setString(3, numeroOrden);
                    ps.setBigDecimal(4, total);
                    ps.executeUpdate();
                }

                try (PreparedStatement psDet = con.prepareStatement(
                        "INSERT INTO detalle_orden_pago (id_orden_pago, id_concepto, monto) VALUES (?, ?, ?)")) {
                    for (ItemOrden io : items) {
                        psDet.setObject(1, idOrden);
                        psDet.setObject(2, io.idConcepto);
                        psDet.setBigDecimal(3, io.monto);
                        psDet.addBatch();
                    }
                    psDet.executeBatch();
                }

                // Guardar metadata secuencial en formularios.datos_json si aplica etapa 1 o 2
                if (esEtapa1 || esEtapa2) {
                    int etapa = esEtapa2 ? 2 : 1;
                    String metaPatch = "{\"pagos_secuenciales\":{\"" + idOrden + "\":{"
                            + "\"etapa_orden\":" + etapa + ","
                            + "\"modalidad_pago\":\"" + modalidad + "\""
                            + "}}}";
                    try (PreparedStatement psMeta = con.prepareStatement(
                            "UPDATE formularios SET datos_json = COALESCE(datos_json, '{}'::jsonb) || ?::jsonb WHERE id_expediente = ?")) {
                        psMeta.setString(1, metaPatch);
                        psMeta.setObject(2, idExp);
                        psMeta.executeUpdate();
                    }
                }

                con.commit();
                return "Exito: Orden de pago " + numeroOrden + " generada para '" + codigoExpediente.trim()
                        + "' (" + modalidad + ") | Total: Bs. " + total
                        + " | Conceptos: " + items.size() + " | Estado: PENDIENTE.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al generar orden de pago: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    private static class ItemOrden {
        UUID idConcepto;
        String nombre;
        BigDecimal monto;
        ItemOrden(String nombre, BigDecimal monto) {
            this.nombre = nombre;
            this.monto = monto;
        }
    }

    /**
     * ANUORD: Anula una orden de pago pendiente indicando el motivo.
     */
    public static String anularOrden(String numeroOrden, String motivo) {
        if (numeroOrden == null || numeroOrden.isBlank() || motivo == null || motivo.isBlank()) {
            return "Error: Debe indicar el numero de orden y el motivo de anulacion.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idOrden = null;
                String estado = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT id_orden_pago, estado FROM ordenes_pago WHERE UPPER(numero_orden) = UPPER(?) FOR UPDATE")) {
                    ps.setString(1, numeroOrden.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idOrden = (UUID) rs.getObject("id_orden_pago");
                            estado = rs.getString("estado");
                        }
                    }
                }
                if (idOrden == null) {
                    con.rollback();
                    return "Error: No existe la orden '" + numeroOrden.trim() + "'.";
                }
                if (!"PENDIENTE".equals(estado)) {
                    con.rollback();
                    return "Error: Solo se pueden anular ordenes en estado PENDIENTE (actual: " + estado + ").";
                }

                boolean tieneMotivo = ConexionBD.columnaExiste(con, "ordenes_pago", "motivo_anulacion");
                String sqlUpd = tieneMotivo
                        ? "UPDATE ordenes_pago SET estado = 'ANULADA', motivo_anulacion = ? WHERE id_orden_pago = ?"
                        : "UPDATE ordenes_pago SET estado = 'ANULADA' WHERE id_orden_pago = ?";
                try (PreparedStatement ps = con.prepareStatement(sqlUpd)) {
                    if (tieneMotivo) {
                        ps.setString(1, motivo.trim());
                        ps.setObject(2, idOrden);
                    } else {
                        ps.setObject(1, idOrden);
                    }
                    ps.executeUpdate();
                }

                con.commit();
                return "Exito: Orden " + numeroOrden.trim().toUpperCase() + " ANULADA. Motivo: " + motivo.trim();
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al anular orden: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    public static String listarRecibos(String filtro) {
        String f = filtro == null ? "" : filtro.trim();
        boolean filtrar = !f.isEmpty() && !"*".equals(f);

        String sql = "SELECT r.numero_recibo, r.fecha_recibo, r.monto, r.estado, "
                + "op.numero_orden, e.codigo_expediente, p.ci "
                + "FROM recibos r "
                + "JOIN ordenes_pago op ON op.id_orden_pago = r.id_orden_pago "
                + "JOIN expedientes e ON e.id_expediente = op.id_expediente "
                + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                + (filtrar
                ? "WHERE UPPER(r.numero_recibo) = UPPER(?) OR UPPER(op.numero_orden) = UPPER(?) "
                + "OR UPPER(e.codigo_expediente) = UPPER(?) OR p.ci = ? OR UPPER(r.estado) = UPPER(?) "
                : "")
                + "ORDER BY r.fecha_recibo DESC LIMIT 30";

        List<String> filas = new ArrayList<>();
        try (Connection con = ConexionBD.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (filtrar) {
                ps.setString(1, f);
                ps.setString(2, f);
                ps.setString(3, f);
                ps.setString(4, f);
                ps.setString(5, f);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    filas.add("Recibo: " + rs.getString("numero_recibo")
                            + " | Orden: " + rs.getString("numero_orden")
                            + " | Exp: " + rs.getString("codigo_expediente")
                            + " (CI: " + rs.getString("ci") + ")"
                            + " | Fecha: " + rs.getDate("fecha_recibo")
                            + " | Monto: Bs. " + rs.getBigDecimal("monto")
                            + " | Estado: " + rs.getString("estado"));
                }
            }
        } catch (SQLException e) {
            return "Error BD al listar recibos: " + e.getMessage();
        }

        if (filas.isEmpty()) {
            return "INFO: No se encontraron recibos" + (filtrar ? " para '" + f + "'." : ".");
        }
        return "--- RECIBOS REGISTRADOS ---\n" + String.join("\n", filas);
    }

    public static String registrarRecibo(String numeroOrden, String numeroRecibo, String montoStr) {
        return registrarRecibo(numeroOrden, numeroRecibo, montoStr, "VALIDADO");
    }

    public static String registrarRecibo(String numeroOrden, String numeroRecibo, String montoStr, String estadoInicial) {
        if (numeroOrden == null || numeroOrden.isBlank() || numeroRecibo == null || numeroRecibo.isBlank()) {
            return "Error: Debe indicar el numero de orden y el numero de recibo.";
        }
        String estRec = (estadoInicial == null || estadoInicial.isBlank()) ? "VALIDADO" : estadoInicial.trim().toUpperCase();
        if (!"VALIDADO".equals(estRec) && !"PENDIENTE".equals(estRec) && !"OBSERVADO".equals(estRec)) {
            return "Error: El estado inicial del recibo debe ser VALIDADO, PENDIENTE u OBSERVADO.";
        }

        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                UUID idOrden = null;
                BigDecimal montoOrden = null;
                String estadoOrden = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT id_orden_pago, monto_total, estado FROM ordenes_pago WHERE UPPER(numero_orden) = UPPER(?) FOR UPDATE")) {
                    ps.setString(1, numeroOrden.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idOrden = (UUID) rs.getObject("id_orden_pago");
                            montoOrden = rs.getBigDecimal("monto_total");
                            estadoOrden = rs.getString("estado");
                        }
                    }
                }
                if (idOrden == null) {
                    con.rollback();
                    return "Error: No existe la orden de pago '" + numeroOrden.trim() + "'.";
                }
                if ("ANULADA".equals(estadoOrden)) {
                    con.rollback();
                    return "Error: La orden " + numeroOrden.trim() + " esta ANULADA.";
                }
                if ("PAGADA".equals(estadoOrden)) {
                    con.rollback();
                    return "Error: La orden " + numeroOrden.trim() + " ya se encuentra PAGADA.";
                }

                BigDecimal monto = (montoStr == null || montoStr.isBlank())
                        ? montoOrden
                        : new BigDecimal(montoStr.trim());
                if (monto.compareTo(BigDecimal.ZERO) <= 0) {
                    con.rollback();
                    return "Error: El monto del recibo debe ser mayor a 0.";
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO recibos (id_orden_pago, numero_recibo, fecha_recibo, monto, estado, fecha_validacion) "
                                + "VALUES (?, ?, ?, ?, ?, CASE WHEN ? = 'VALIDADO' THEN CURRENT_TIMESTAMP ELSE NULL END)")) {
                    ps.setObject(1, idOrden);
                    ps.setString(2, numeroRecibo.trim().toUpperCase());
                    ps.setDate(3, Date.valueOf(LocalDate.now()));
                    ps.setBigDecimal(4, monto);
                    ps.setString(5, estRec);
                    ps.setString(6, estRec);
                    ps.executeUpdate();
                }

                if ("VALIDADO".equals(estRec)) {
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE ordenes_pago SET estado = 'PAGADA' WHERE id_orden_pago = ?")) {
                        ps.setObject(1, idOrden);
                        ps.executeUpdate();
                    }
                }

                con.commit();
                return "Exito: Recibo " + numeroRecibo.trim().toUpperCase() + " registrado (" + estRec + ") para orden "
                        + numeroOrden.trim() + " (Bs. " + monto + ")."
                        + ("VALIDADO".equals(estRec) ? " Orden marcada como PAGADA." : " Use VALREC para validarlo.");
            } catch (NumberFormatException e) {
                con.rollback();
                return "Error: El monto '" + montoStr + "' no es un numero valido.";
            } catch (SQLException e) {
                con.rollback();
                if ("23505".equals(e.getSQLState())) {
                    return "Error: El numero de recibo ya existe o la orden ya posee un recibo registrado.";
                }
                return "Error BD al registrar recibo: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    /**
     * OBSREC: Observa un recibo existente, lo marca OBSERVADO, devuelve la orden a PENDIENTE y genera alerta.
     */
    public static String observarRecibo(String numeroReciboOOrden, String motivo) {
        if (numeroReciboOOrden == null || numeroReciboOOrden.isBlank() || motivo == null || motivo.isBlank()) {
            return "Error: Debe indicar el numero de recibo (o numero de orden) y el motivo de observacion.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                String sqlFind = "SELECT r.id_recibo, r.numero_recibo, op.id_orden_pago, op.id_expediente "
                        + "FROM recibos r JOIN ordenes_pago op ON op.id_orden_pago = r.id_orden_pago "
                        + "WHERE UPPER(r.numero_recibo) = UPPER(?) OR UPPER(op.numero_orden) = UPPER(?) FOR UPDATE";
                UUID idRecibo = null;
                String numRec = null;
                UUID idOrden = null;
                UUID idExp = null;
                try (PreparedStatement ps = con.prepareStatement(sqlFind)) {
                    ps.setString(1, numeroReciboOOrden.trim());
                    ps.setString(2, numeroReciboOOrden.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idRecibo = (UUID) rs.getObject("id_recibo");
                            numRec = rs.getString("numero_recibo");
                            idOrden = (UUID) rs.getObject("id_orden_pago");
                            idExp = (UUID) rs.getObject("id_expediente");
                        }
                    }
                }
                if (idRecibo == null) {
                    con.rollback();
                    return "Error: No se encontro recibo para '" + numeroReciboOOrden.trim() + "'.";
                }

                boolean tieneMotivo = ConexionBD.columnaExiste(con, "recibos", "motivo_observacion");
                String sqlUpd = tieneMotivo
                        ? "UPDATE recibos SET estado = 'OBSERVADO', motivo_observacion = ?, fecha_validacion = CURRENT_TIMESTAMP WHERE id_recibo = ?"
                        : "UPDATE recibos SET estado = 'OBSERVADO', fecha_validacion = CURRENT_TIMESTAMP WHERE id_recibo = ?";
                try (PreparedStatement ps = con.prepareStatement(sqlUpd)) {
                    if (tieneMotivo) {
                        ps.setString(1, motivo.trim());
                        ps.setObject(2, idRecibo);
                    } else {
                        ps.setObject(1, idRecibo);
                    }
                    ps.executeUpdate();
                }

                try (PreparedStatement psOrd = con.prepareStatement(
                        "UPDATE ordenes_pago SET estado = 'PENDIENTE' WHERE id_orden_pago = ?")) {
                    psOrd.setObject(1, idOrden);
                    psOrd.executeUpdate();
                }

                try (PreparedStatement psAl = con.prepareStatement(
                        "INSERT INTO alertas (id_expediente, tipo, mensaje, resuelta) VALUES (?, 'RECIBO_OBSERVADO', ?, FALSE)")) {
                    psAl.setObject(1, idExp);
                    psAl.setString(2, "Recibo " + numRec + " observado: " + motivo.trim());
                    psAl.executeUpdate();
                }

                con.commit();
                return "Exito: Recibo " + numRec + " marcado como OBSERVADO. Motivo: " + motivo.trim();
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al observar recibo: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    /**
     * VALREC: Valida un recibo pendiente/observado si coincide el monto y marca la orden como PAGADA.
     */
    public static String validarRecibo(String numReciboOOrden) {
        if (numReciboOOrden == null || numReciboOOrden.isBlank()) {
            return "Error: Debe indicar el numero de recibo o numero de orden.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                String sql = "SELECT r.id_recibo, r.numero_recibo, r.monto, r.estado AS est_rec, "
                        + "op.id_orden_pago, op.numero_orden, op.monto_total, op.estado AS est_ord "
                        + "FROM recibos r JOIN ordenes_pago op ON op.id_orden_pago = r.id_orden_pago "
                        + "WHERE UPPER(r.numero_recibo) = UPPER(?) OR UPPER(op.numero_orden) = UPPER(?) FOR UPDATE";
                UUID idRec = null;
                String numRec = null;
                BigDecimal mRec = null;
                String estRec = null;
                UUID idOrd = null;
                String numOrd = null;
                BigDecimal mOrd = null;
                String estOrd = null;
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, numReciboOOrden.trim());
                    ps.setString(2, numReciboOOrden.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idRec = (UUID) rs.getObject("id_recibo");
                            numRec = rs.getString("numero_recibo");
                            mRec = rs.getBigDecimal("monto");
                            estRec = rs.getString("est_rec");
                            idOrd = (UUID) rs.getObject("id_orden_pago");
                            numOrd = rs.getString("numero_orden");
                            mOrd = rs.getBigDecimal("monto_total");
                            estOrd = rs.getString("est_ord");
                        }
                    }
                }
                if (idRec == null) {
                    con.rollback();
                    return "Error: No se encontro recibo para '" + numReciboOOrden.trim() + "'.";
                }
                if ("ANULADA".equals(estOrd)) {
                    con.rollback();
                    return "Error: No se puede validar un recibo cuya orden (" + numOrd + ") esta ANULADA.";
                }
                if ("VALIDADO".equals(estRec)) {
                    con.rollback();
                    return "INFO: El recibo " + numRec + " ya estaba VALIDADO.";
                }
                if (mRec.compareTo(mOrd) != 0) {
                    con.rollback();
                    return "Error: El monto del recibo (Bs. " + mRec + ") difiere del total de la orden (Bs. " + mOrd
                            + "). Corrijalo primero con CORREC.";
                }

                try (PreparedStatement psUpd = con.prepareStatement(
                        "UPDATE recibos SET estado = 'VALIDADO', motivo_observacion = NULL, fecha_validacion = CURRENT_TIMESTAMP WHERE id_recibo = ?")) {
                    psUpd.setObject(1, idRec);
                    psUpd.executeUpdate();
                }
                try (PreparedStatement psOrd = con.prepareStatement(
                        "UPDATE ordenes_pago SET estado = 'PAGADA' WHERE id_orden_pago = ?")) {
                    psOrd.setObject(1, idOrd);
                    psOrd.executeUpdate();
                }
                con.commit();
                return "Exito: Recibo " + numRec + " VALIDADO. Orden " + numOrd + " actualizada a PAGADA.";
            } catch (SQLException e) {
                con.rollback();
                return "Error BD al validar recibo: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
    }

    /**
     * CORREC: Corrige numero y/o monto de un recibo pendiente u observado antes de validarlo.
     */
    public static String corregirRecibo(String numReciboActual, String nuevoNumero, String nuevoMontoStr) {
        if (numReciboActual == null || numReciboActual.isBlank()) {
            return "Error: Debe indicar el numero de recibo actual.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            UUID idRec = null;
            String estado = null;
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT id_recibo, estado FROM recibos WHERE UPPER(numero_recibo) = UPPER(?) LIMIT 1")) {
                ps.setString(1, numReciboActual.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        idRec = (UUID) rs.getObject("id_recibo");
                        estado = rs.getString("estado");
                    }
                }
            }
            if (idRec == null) {
                return "Error: No existe el recibo '" + numReciboActual.trim() + "'.";
            }
            if ("VALIDADO".equals(estado)) {
                return "Error: No se puede corregir un recibo que ya fue VALIDADO.";
            }
            BigDecimal nuevoMonto = (nuevoMontoStr == null || nuevoMontoStr.isBlank() || "-".equals(nuevoMontoStr.trim()))
                    ? null : new BigDecimal(nuevoMontoStr.trim());
            if (nuevoMonto != null && nuevoMonto.compareTo(BigDecimal.ZERO) <= 0) {
                return "Error: El monto corregido debe ser mayor a 0.";
            }
            String numNew = (nuevoNumero == null || nuevoNumero.isBlank() || "-".equals(nuevoNumero.trim()))
                    ? null : nuevoNumero.trim().toUpperCase();
            if (numNew == null && nuevoMonto == null) {
                return "Error: Debe indicar un nuevo numero de recibo o un nuevo monto.";
            }

            try (PreparedStatement psUpd = con.prepareStatement(
                    "UPDATE recibos SET numero_recibo = COALESCE(?, numero_recibo), "
                            + "monto = COALESCE(?, monto), estado = 'PENDIENTE', motivo_observacion = NULL "
                            + "WHERE id_recibo = ?")) {
                psUpd.setString(1, numNew);
                if (nuevoMonto == null) psUpd.setNull(2, java.sql.Types.NUMERIC); else psUpd.setBigDecimal(2, nuevoMonto);
                psUpd.setObject(3, idRec);
                psUpd.executeUpdate();
            }
            return "Exito: Recibo '" + numReciboActual.trim() + "' corregido (estado PENDIENTE para nueva validacion).";
        } catch (NumberFormatException e) {
            return "Error: El monto '" + nuevoMontoStr + "' no es valido.";
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                return "Error: El nuevo numero de recibo ya existe en otra orden.";
            }
            return "Error BD al corregir recibo: " + e.getMessage();
        }
    }

    /**
     * SIMPAG: Simula el pago electronico publico de una orden pendiente (genera recibo SIM-...).
     */
    public static String simularPagoPublico(String ci, String codigoExp, String numeroOrden) {
        if (ci == null || ci.isBlank() || codigoExp == null || codigoExp.isBlank()
                || numeroOrden == null || numeroOrden.isBlank()) {
            return "Error: Debe indicar CI, codigo de expediente/pre-registro y numero de orden.";
        }
        try (Connection con = ConexionBD.getConnection()) {
            con.setAutoCommit(false);
            try {
                String sql = "SELECT op.id_orden_pago, op.numero_orden, op.monto_total, op.estado AS est_ord, e.estado AS est_exp "
                        + "FROM ordenes_pago op "
                        + "JOIN expedientes e ON e.id_expediente = op.id_expediente "
                        + "JOIN postulantes p ON p.id_postulante = e.id_postulante "
                        + "WHERE p.ci = ? AND (UPPER(e.codigo_expediente) = UPPER(?) OR UPPER(e.codigo_preregistro) = UPPER(?)) "
                        + "AND UPPER(op.numero_orden) = UPPER(?) LIMIT 1 FOR UPDATE";
                UUID idOrd = null;
                BigDecimal monto = null;
                String estOrd = null;
                String estExp = null;
                String numOrd = null;
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, ci.trim());
                    ps.setString(2, codigoExp.trim());
                    ps.setString(3, codigoExp.trim());
                    ps.setString(4, numeroOrden.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            idOrd = (UUID) rs.getObject("id_orden_pago");
                            numOrd = rs.getString("numero_orden");
                            monto = rs.getBigDecimal("monto_total");
                            estOrd = rs.getString("est_ord");
                            estExp = rs.getString("est_exp");
                        }
                    }
                }
                if (idOrd == null) {
                    con.rollback();
                    return "Error: No se encontro la orden '" + numeroOrden.trim() + "' para CI " + ci.trim() + " y codigo " + codigoExp.trim() + ".";
                }
                if ("LISTO_REGISTRO".equals(estExp)) {
                    con.rollback();
                    return "Error: El expediente ya se encuentra cerrado.";
                }
                if (!"PENDIENTE".equals(estOrd)) {
                    con.rollback();
                    return "Error: Solo se puede simular el pago de una orden PENDIENTE (actual: " + estOrd + ").";
                }
                String numSim = "SIM-" + LocalDate.now().toString().replace("-", "") + "-"
                        + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
                boolean tieneMotivo = ConexionBD.columnaExiste(con, "recibos", "motivo_observacion");
                String sqlIns = tieneMotivo
                        ? "INSERT INTO recibos (id_orden_pago, numero_recibo, fecha_recibo, monto, estado, motivo_observacion, fecha_validacion) "
                                + "VALUES (?, ?, CURRENT_DATE, ?, 'VALIDADO', 'PAGO SIMULADO ELECTRONICO - SIN VALOR REAL', CURRENT_TIMESTAMP)"
                        : "INSERT INTO recibos (id_orden_pago, numero_recibo, fecha_recibo, monto, estado, fecha_validacion) "
                                + "VALUES (?, ?, CURRENT_DATE, ?, 'VALIDADO', CURRENT_TIMESTAMP)";
                try (PreparedStatement ps = con.prepareStatement(sqlIns)) {
                    ps.setObject(1, idOrd);
                    ps.setString(2, numSim);
                    ps.setBigDecimal(3, monto);
                    ps.executeUpdate();
                }
                try (PreparedStatement psUpd = con.prepareStatement(
                        "UPDATE ordenes_pago SET estado = 'PAGADA' WHERE id_orden_pago = ?")) {
                    psUpd.setObject(1, idOrd);
                    psUpd.executeUpdate();
                }
                con.commit();
                return "Exito: Pago simulado completado para orden " + numOrd
                        + " | Recibo: " + numSim + " | Monto: Bs. " + monto + " | Estado: PAGADA (Simulacion academica).";
            } catch (SQLException e) {
                con.rollback();
                if ("23505".equals(e.getSQLState())) {
                    return "Error: La orden ya posee un recibo registrado en ventanilla.";
                }
                return "Error BD al simular pago: " + e.getMessage();
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            return "Error de conexion BD: " + e.getMessage();
        }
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

    private static String generarNumeroOrden(Connection con) throws SQLException {
        String anio = String.valueOf(Year.now().getValue());
        int siguiente = 1;

        if (ConexionBD.tablaExiste(con, "secuencias_ordenes_pago")) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT ultimo_numero FROM secuencias_ordenes_pago WHERE anio = ? FOR UPDATE")) {
                ps.setString(1, anio);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        siguiente = rs.getInt(1) + 1;
                        try (PreparedStatement psUpd = con.prepareStatement(
                                "UPDATE secuencias_ordenes_pago SET ultimo_numero = ? WHERE anio = ?")) {
                            psUpd.setInt(1, siguiente);
                            psUpd.setString(2, anio);
                            psUpd.executeUpdate();
                        }
                    } else {
                        try (PreparedStatement psIns = con.prepareStatement(
                                "INSERT INTO secuencias_ordenes_pago (anio, ultimo_numero) VALUES (?, ?)")) {
                            psIns.setString(1, anio);
                            psIns.setInt(2, siguiente);
                            psIns.executeUpdate();
                        }
                    }
                    return String.format("ORD-%s-%03d", anio, siguiente);
                }
            }
        }

        int max = 0;
        String patron = "ORD-" + anio + "-%";
        try (PreparedStatement ps = con.prepareStatement("SELECT numero_orden FROM ordenes_pago WHERE numero_orden LIKE ?")) {
            ps.setString(1, patron);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String val = rs.getString(1);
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
        return String.format("ORD-%s-%03d", anio, max + 1);
    }
}
