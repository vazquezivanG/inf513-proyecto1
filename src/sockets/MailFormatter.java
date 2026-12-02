package sockets;

/**
 * Formatea respuestas de comandos y la guia HELP en formato HTML estilizado
 * para correos multipart/alternative (compatible con Gmail y Webmail local).
 */
public final class MailFormatter {

    private MailFormatter() {
    }

    public static String aHtml(String subject, String cuerpoTexto) {
        if (cuerpoTexto != null && cuerpoTexto.contains("=== SISTEMA DE ADMISION Y REGISTRO VIA MAIL")) {
            return generarAyudaHtml();
        }

        String texto = cuerpoTexto == null ? "" : cuerpoTexto;
        boolean esError = texto.startsWith("Error");
        boolean esExito = texto.startsWith("Exito");
        String badgeBg = esError ? "#fdecea" : (esExito ? "#e8f5e9" : "#e8f0fe");
        String badgeFg = esError ? "#b71c1c" : (esExito ? "#1b5e20" : "#0f3d6e");
        String badgeTxt = esError ? "ERROR" : (esExito ? "OPERACION EXITOSA" : "CONSULTA DE DATOS");

        return "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"></head>"
                + "<body style=\"font-family:'Segoe UI',Arial,sans-serif;background:#f4f6f9;margin:0;padding:18px;color:#1e293b;\">"
                + "<div style=\"max-width:820px;margin:0 auto;background:#ffffff;border:1px solid #d5dde7;border-radius:10px;overflow:hidden;\">"
                + "<div style=\"background:#0f3d6e;color:#ffffff;padding:14px 20px;\">"
                + "<div style=\"font-size:12px;opacity:0.85;\">FICH - UAGRM | Sistema Vía Mail (Grupo 03-CC)</div>"
                + "<div style=\"font-size:16px;font-weight:700;margin-top:3px;\">" + escaparHtml(subject == null ? "" : subject) + "</div>"
                + "</div>"
                + "<div style=\"padding:16px 20px;\">"
                + "<span style=\"display:inline-block;padding:4px 10px;border-radius:999px;font-size:11px;font-weight:700;"
                + "background:" + badgeBg + ";color:" + badgeFg + ";margin-bottom:12px;\">" + badgeTxt + "</span>"
                + "<pre style=\"background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:14px;"
                + "font-family:Consolas,monospace;font-size:13px;line-height:1.45;white-space:pre-wrap;margin:0;\">"
                + escaparHtml(texto)
                + "</pre>"
                + "</div>"
                + "<div style=\"background:#f8fafc;border-top:1px solid #e2e8f0;padding:10px 20px;font-size:11px;color:#64748b;\">"
                + "Respuesta automática generada por grupo03cc@tecnoweb.org.bo sobre la base de datos Admisión y Registro FICH."
                + "</div></div></body></html>";
    }

    public static String generarAyudaHtml() {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"></head>");
        sb.append("<body style=\"font-family:'Segoe UI',Arial,sans-serif;background:#f4f6f9;margin:0;padding:18px;color:#1e293b;\">");
        sb.append("<div style=\"max-width:960px;margin:0 auto;background:#ffffff;border:1px solid #d5dde7;border-radius:10px;overflow:hidden;\">");
        sb.append("<div style=\"background:#0f3d6e;color:#ffffff;padding:18px 22px;\">");
        sb.append("<div style=\"font-size:12px;opacity:0.85;\">UNIVERSIDAD AUTÓNOMA GABRIEL RENÉ MORENO · FACULTAD INTEGRAL DEL CHACO</div>");
        sb.append("<h2 style=\"margin:4px 0 0 0;font-size:19px;\">Guía de Comandos Vía Mail — Admisión y Registro (Grupo 03-CC)</h2>");
        sb.append("<p style=\"margin:6px 0 0 0;font-size:13px;opacity:0.9;\">Envíe el comando en el <b>Asunto (Subject)</b> a <code>grupo03cc@tecnoweb.org.bo</code> usando Formato A (<code>COMANDO[\"p1\"]</code>) o Formato B (<code>comando_accion</code>).</p>");
        sb.append("</div><div style=\"padding:18px 22px;\">");

        sb.append(seccionTabla("A. Catálogo Académico y Conceptos de Pago", new String[][]{
                {"LISCAR", "LISCAR[\"*\"]", "list_carreras", "Lista carreras activas, código-plan, régimen y cupos."},
                {"INSCAR", "INSCAR[\"Cod\",\"Plan\",\"Nombre\",\"SEMESTRAL|ANUAL\",\"Desc\"]", "add_carrera", "Registra una nueva carrera."},
                {"MODCAR", "MODCAR[\"Cod-Plan\",\"Nombre\",\"SEMESTRAL|ANUAL\",\"true|false\"]", "update_carrera", "Actualiza datos o estado de una carrera."},
                {"DELCAR", "DELCAR[\"Cod-Plan\"]", "del_carrera", "Desactiva o elimina una carrera sin expedientes."},
                {"LISGES", "LISGES[\"*\"]", "list_gestiones", "Lista gestiones académicas y cuál está activa."},
                {"INSGES", "INSGES[\"Nombre\",\"SEMESTRAL|ANUAL\",\"Ini\",\"Fin\",\"true\"]", "add_gestion", "Crea una nueva gestión académica (desactiva previas del mismo tipo)."},
                {"MODGES", "MODGES[\"Nombre\",\"true|false\",\"Ini\",\"Fin\"]", "update_gestion", "Activa/desactiva o edita fechas de gestión."},
                {"DELGES", "DELGES[\"NombreGestion\"]", "del_gestion", "Desactiva una gestión académica."},
                {"LISTRA", "LISTRA[\"*\"]", "list_tipos_tramite", "Lista tipos de trámite habilitados."},
                {"LISREQ", "LISREQ[\"*\"] o LISREQ[\"187-4\"]", "list_requisitos", "Lista requisitos generales o los exigidos por una carrera."},
                {"INSREQ", "INSREQ[\"Nombre\",\"Descripcion\",\"true|false\"]", "add_requisito", "Registra un nuevo requisito documental."},
                {"MODREQ", "MODREQ[\"NomOId\",\"NuevoNom\",\"Desc\",\"true\",\"true\"]", "update_requisito", "Edita nombre, descripción, obligatoriedad o estado."},
                {"DELREQ", "DELREQ[\"NombreOId\"]", "del_requisito", "Desactiva un requisito documental."},
                {"ASIGREQ", "ASIGREQ[\"187-4\",\"NombreReq\",\"AGREGAR|QUITAR\",\"1\",\"true\"]", "asignar_requisito", "Vincula o desvincula un requisito a una carrera."},
                {"LISCON", "LISCON[\"*\"]", "list_conceptos", "Lista conceptos de pago y montos vigentes."},
                {"INSCON", "INSCON[\"Nombre\",\"Monto\"]", "add_concepto", "Crea un concepto de pago."},
                {"MODCON", "MODCON[\"NombreOId\",\"Monto\",\"true|false\"]", "update_concepto", "Actualiza precio o estado de un concepto."},
                {"DELCON", "DELCON[\"NombreOId\"]", "del_concepto", "Desactiva un concepto de pago."}
        }));

        sb.append(seccionTabla("B. Postulantes, Expedientes, Formularios y Documentos", new String[][]{
                {"LISPER", "LISPER[\"*\"] o LISPER[\"CI/Nombre\"]", "list_personas", "Consulta personas mediante el modelo de postulantes."},
                {"INSPER", "INSPER[\"Registro\",\"Nombres\",\"Apellidos\",\"Tipo\",\"CI\",\"Telefono\",\"Email\"]", "add_persona", "Inserta una persona usando el formato de la consigna."},
                {"LISPOST", "LISPOST[\"*\"] o LISPOST[\"CI/Nombre\"]", "list_postulantes", "Lista o busca postulantes por CI o nombre."},
                {"VERPOST", "VERPOST[\"99990072\"]", "get_postulante", "Muestra ficha demográfica completa y expedientes del postulante."},
                {"INSPOST", "INSPOST[\"CI\",\"Nom\",\"Ape\",\"Email\",\"Tel\",\"Colegio\"]", "add_postulante", "Registra un nuevo postulante."},
                {"MODPOST", "MODPOST[\"CI\",\"Email\",\"Tel\",\"Colegio\"]", "update_postulante", "Actualiza contacto y colegio de un postulante."},
                {"DELPOST", "DELPOST[\"CI\"]", "del_postulante", "Elimina un postulante que no tenga expedientes."},
                {"LISEXP", "LISEXP[\"*\"] o LISEXP[\"OBSERVADO\"]", "list_expedientes", "Lista expedientes filtrados por estado, CI o carrera."},
                {"CONEXP", "CONEXP[\"99990072\"] o CONEXP[\"EXP-2027-9004\"]", "get_expediente", "Detalle completo + línea de tiempo de 5 etapas."},
                {"INSEXP", "INSEXP[\"CI\",\"187-4\",\"I/2027\",\"WEB|VENTANILLA\"]", "add_expediente", "Crea expediente, formulario, snapshot y requisitos."},
                {"FOREXP", "FOREXP[\"PRE-2027-0001\",\"true|false\"]", "formalizar_expediente", "Formaliza pre-registro web a expediente y asigna gabinete."},
                {"MODEXP", "MODEXP[\"CodigoExp\",\"APROBADO\"]", "update_expediente", "Cambia estado del expediente."},
                {"MODFORM", "MODFORM[\"CodigoExp\",\"Tel\",\"Dir\",\"Colegio\",\"Ingr\"]", "update_formulario", "Edita datos del formulario UAGRM (resuelve alerta)."},
                {"VALFORM", "VALFORM[\"CodigoExp\",\"APROBADO|OBSERVADO\",\"Obs\"]", "val_formulario", "Aprueba u observa la ficha del postulante."},
                {"LISDOC", "LISDOC[\"EXP-2027-9002\"]", "list_documentos", "Lista documentos de un expediente y sus UUID."},
                {"INSDOC", "INSDOC[\"CodigoExp\",\"NombreDoc\",\"true|false\"]", "add_documento", "Agrega un documento adicional opcional al expediente."},
                {"RECDOC", "RECDOC[\"ID_Doc\",\"true|false\"]", "recibir_documento", "Marca recepción física de un documento en ventanilla."},
                {"VALDOC", "VALDOC[\"ID_Doc\",\"VALIDADO|OBSERVADO\",\"Obs\"]", "val_documento", "Valida u observa un documento (genera/resuelve alerta)."},
                {"SUBSANAR", "SUBSANAR[\"CI\",\"CodigoExp\",\"ID_Doc|FORMULARIO\",\"Nota\"]", "subsanar_publico", "Envía aclaración pública para documento o ficha observada."}
        }));

        sb.append(seccionTabla("C. Pagos y Recibos (Control Secuencial Orden 1 → Orden 2)", new String[][]{
                {"LISORD", "LISORD[\"*\"] o LISORD[\"CodigoExp/CI\"]", "list_ordenes", "Lista órdenes de pago emitidas (ORD-YYYY-NNN)."},
                {"INSORD", "INSORD[\"CodigoExp\",\"1\" o \"2\" o \"Concepto\",\"MontoMed\"]", "add_orden", "Emite Orden 1 (300/700 Bs) o Orden 2 (270/310 Bs o Medicina) secuencial."},
                {"ANUORD", "ANUORD[\"ORD-2026-001\",\"Motivo\"]", "anular_orden", "Anula una orden pendiente indicando motivo."},
                {"LISREC", "LISREC[\"*\"] o LISREC[\"filtro\"]", "list_recibos", "Lista recibos registrados."},
                {"INSREC", "INSREC[\"ORD-2026-001\",\"REC-105\",\"300\",\"VALIDADO\"]", "add_recibo", "Registra recibo en ventanilla (VALIDADO o PENDIENTE)."},
                {"OBSREC", "OBSREC[\"REC-105\",\"Motivo\"]", "observar_recibo", "Observa un recibo y genera alerta."},
                {"VALREC", "VALREC[\"REC-105 o ORD-2026-001\"]", "validar_recibo", "Valida un recibo pendiente/observado si coincide el monto."},
                {"CORREC", "CORREC[\"REC-105\",\"NuevoRecibo\",\"NuevoMonto\"]", "corregir_recibo", "Corrige número o monto de un recibo antes de validarlo."},
                {"SIMPAG", "SIMPAG[\"CI\",\"CodigoExp\",\"ORD-2026-001\"]", "simular_pago", "Simula el pago electrónico académico desde el portal."}
        }));

        sb.append(seccionTabla("D. Archivo Físico, Alertas, Semáforo, Búsqueda y Cierre", new String[][]{
                {"CONARC", "CONARC[\"*\"] o CONARC[\"CodigoExp/CI\"]", "get_archivo", "Consulta ubicación física en gabinetes."},
                {"SUGARC", "SUGARC[\"EXP-2027-9002\"]", "sugerir_archivo", "Calcula gabinete, letra inicial y próxima posición libre (C-XX)."},
                {"INSARC", "INSARC[\"CodigoExp\",\"187-4\",\"M\",\"C-01\"]", "add_archivo", "Asigna ubicación física al expediente."},
                {"MODARC", "MODARC[\"CodigoExp\",\"Gab\",\"Cajon\",\"Pos\"]", "update_archivo", "Reubica una carpeta ya archivada."},
                {"LISPRE", "LISPRE[\"*\"] o LISPRE[\"PRESTADO\"]", "list_prestamos", "Lista préstamos de carpetas físicas."},
                {"INSPRE", "INSPRE[\"CodigoExp\",\"Solicitante\",\"Motivo\"]", "add_prestamo", "Registra préstamo de carpeta."},
                {"DEVPRE", "DEVPRE[\"ID_Prestamo\"]", "devolver_prestamo", "Registra devolución de carpeta al archivo."},
                {"LISALE", "LISALE[\"*\"] o LISALE[\"CodigoExp\"]", "list_alertas", "Lista alertas administrativas abiertas."},
                {"RESALE", "RESALE[\"ID_Alerta\"]", "resolver_alerta", "Marca una alerta como resuelta."},
                {"SEGEXP", "SEGEXP[\"EXP-2027-9003\"]", "semaforo_expediente", "Evalúa las 6 condiciones de cierre."},
                {"CEREXP", "CEREXP[\"EXP-2027-9003\"]", "cerrar_expediente", "Cierra el expediente a LISTO_REGISTRO si cumple todo."},
                {"REAEXP", "REAEXP[\"EXP-2027-9004\",\"Motivo\"]", "reabrir_expediente", "Reabre un expediente cerrado."},
                {"BUSCAR", "BUSCAR[\"9999\" o \"EXP-2027\"]", "search", "Búsqueda global en postulantes, expedientes, carreras y órdenes."}
        }));

        sb.append(seccionTabla("E. Seguridad (RBAC), Auditoría, Visitas y Reportes", new String[][]{
                {"LISROL", "LISROL[\"*\"]", "list_roles", "Lista roles del sistema y usuarios activos."},
                {"LISPERM", "LISPERM[\"*\"] o LISPERM[\"Encargado\"]", "list_permisos", "Lista permisos globales o asignados a un rol."},
                {"INSROL", "INSROL[\"NombreRol\",\"Desc\",\"ver_dashboard,ver_catalogo\"]", "add_rol", "Crea un rol RBAC y le asigna permisos iniciales."},
                {"MODROL", "MODROL[\"NombreRol\",\"ver_auditoria\",\"AGREGAR|QUITAR\"]", "asignar_permiso", "Agrega o quita permisos a un rol existente."},
                {"LISUSU", "LISUSU[\"*\"] o LISUSU[\"CI/Rol\"]", "list_usuarios", "Lista usuarios del personal administrativo."},
                {"INSUSU", "INSUSU[\"CI\",\"Nom\",\"Ape\",\"Email\",\"Tel\",\"Rol\",\"Pwd\"]", "add_usuario", "Crea un usuario administrativo con rol RBAC."},
                {"REGISTRARME", "REGISTRARME[\"CI\",\"Nom\",\"Ape\",\"Rol\",\"Pwd\"]", "registro", "Registra el correo remitente como usuario (visible y logueable en Web)."},
                {"MODUSU", "MODUSU[\"CI\",\"Rol\",\"true|false\",\"Tel\"]", "update_usuario", "Actualiza rol, estado o teléfono de usuario."},
                {"ESTUSU", "ESTUSU[\"CI\",\"true|false\"]", "estado_usuario", "Activa o desactiva rápidamente una cuenta."},
                {"MODPWD", "MODPWD[\"CI\",\"NuevoPassword\"]", "update_password", "Restablece la contraseña de un usuario (BCrypt)."},
                {"LISAUD", "LISAUD[\"*\"] o LISAUD[\"EXITO|FALLO\"]", "list_auditoria", "Consulta últimos 25 registros de bitácora."},
                {"LISVIS", "LISVIS[\"*\"] o LISVIS[\"pagina\"]", "list_visitas", "Consulta contador de visitas del portal web."},
                {"REPFIN", "REPFIN[\"*\"] o REPFIN[\"I/2027\",\"187-4\"]", "reporte_financiero", "Reporte financiero de órdenes, recibos y recaudación."},
                {"REPACC", "REPACC[\"7\"]", "reporte_accesos", "Reporte de visitas web, logins exitosos/fallidos y auditoría."},
                {"REPORTE", "REPORTE[\"*\"] o REPORTE[\"I/2027\",\"187-4\",\"APROBADO\"]", "reporte_admision", "Reporte estadístico operativo general o filtrado."}
        }));

        sb.append("</div></div></body></html>");
        return sb.toString();
    }

    private static String seccionTabla(String titulo, String[][] filas) {
        StringBuilder sb = new StringBuilder();
        sb.append("<h3 style=\"color:#0f3d6e;margin:18px 0 8px 0;font-size:15px;border-bottom:2px solid #e2e8f0;padding-bottom:4px;\">")
          .append(escaparHtml(titulo)).append("</h3>");
        sb.append("<table style=\"width:100%;border-collapse:collapse;font-size:12.5px;margin-bottom:10px;\">");
        sb.append("<thead><tr style=\"background:#0f3d6e;color:#ffffff;text-align:left;\">")
          .append("<th style=\"padding:7px 8px;width:90px;\">Comando</th>")
          .append("<th style=\"padding:7px 8px;width:300px;\">Sintaxis (Formato A)</th>")
          .append("<th style=\"padding:7px 8px;width:155px;\">Formato B</th>")
          .append("<th style=\"padding:7px 8px;\">Descripción</th>")
          .append("</tr></thead><tbody>");
        for (int i = 0; i < filas.length; i++) {
            String bg = (i % 2 == 0) ? "#ffffff" : "#f8fafc";
            sb.append("<tr style=\"background:").append(bg).append(";border-bottom:1px solid #e2e8f0;\">")
              .append("<td style=\"padding:6px 8px;font-weight:700;color:#0f3d6e;\">").append(escaparHtml(filas[i][0])).append("</td>")
              .append("<td style=\"padding:6px 8px;font-family:Consolas,monospace;font-size:11.5px;\">").append(escaparHtml(filas[i][1])).append("</td>")
              .append("<td style=\"padding:6px 8px;font-family:Consolas,monospace;font-size:11.5px;color:#334155;\">").append(escaparHtml(filas[i][2])).append("</td>")
              .append("<td style=\"padding:6px 8px;\">").append(escaparHtml(filas[i][3])).append("</td>")
              .append("</tr>");
        }
        sb.append("</tbody></table>");
        return sb.toString();
    }

    public static String escaparHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
