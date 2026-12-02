package sockets;

import dao.AdminDAO;
import dao.ArchivoDAO;
import dao.CatalogoDAO;
import dao.ExpedienteDAO;
import dao.PagoDAO;
import dao.PostulanteDAO;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interprete central de comandos recibidos por correo electronico (CommandProcessor).
 * Soporta sintaxis clasica TecnoWeb (COMANDO["p1","p2"]) y sintaxis snake_case (comando_accion).
 */
public class Parser {

    private static final Pattern BRACKET_PATTERN = Pattern.compile("^([A-Za-z0-9_]+)\\s*\\[(.*)\\]$");
    private static final Pattern QUOTED_PATTERN = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("HELP", "HELP"),
            Map.entry("AYUDA", "HELP"),

            // A. Catalogo Academico y Configuracion
            Map.entry("LISCAR", "LISCAR"),
            Map.entry("LIST_CARRERAS", "LISCAR"),
            Map.entry("INSCAR", "INSCAR"),
            Map.entry("ADD_CARRERA", "INSCAR"),
            Map.entry("MODCAR", "MODCAR"),
            Map.entry("UPDATE_CARRERA", "MODCAR"),
            Map.entry("DELCAR", "DELCAR"),
            Map.entry("ELICAR", "DELCAR"),
            Map.entry("DEL_CARRERA", "DELCAR"),

            Map.entry("LISGES", "LISGES"),
            Map.entry("LIST_GESTIONES", "LISGES"),
            Map.entry("INSGES", "INSGES"),
            Map.entry("ADD_GESTION", "INSGES"),
            Map.entry("MODGES", "MODGES"),
            Map.entry("UPDATE_GESTION", "MODGES"),
            Map.entry("DELGES", "DELGES"),
            Map.entry("ELIGES", "DELGES"),
            Map.entry("DEL_GESTION", "DELGES"),

            Map.entry("LISTRA", "LISTRA"),
            Map.entry("LIST_TIPOS_TRAMITE", "LISTRA"),

            Map.entry("LISREQ", "LISREQ"),
            Map.entry("LIST_REQUISITOS", "LISREQ"),
            Map.entry("INSREQ", "INSREQ"),
            Map.entry("ADD_REQUISITO", "INSREQ"),
            Map.entry("MODREQ", "MODREQ"),
            Map.entry("UPDATE_REQUISITO", "MODREQ"),
            Map.entry("DELREQ", "DELREQ"),
            Map.entry("ELIREQ", "DELREQ"),
            Map.entry("DEL_REQUISITO", "DELREQ"),
            Map.entry("ASIGREQ", "ASIGREQ"),
            Map.entry("ASIGNAR_REQUISITO", "ASIGREQ"),

            Map.entry("LISCON", "LISCON"),
            Map.entry("LIST_CONCEPTOS", "LISCON"),
            Map.entry("INSCON", "INSCON"),
            Map.entry("ADD_CONCEPTO", "INSCON"),
            Map.entry("MODCON", "MODCON"),
            Map.entry("UPDATE_CONCEPTO", "MODCON"),
            Map.entry("DELCON", "DELCON"),
            Map.entry("ELICON", "DELCON"),
            Map.entry("DEL_CONCEPTO", "DELCON"),

            // B. Postulantes, Expedientes, Pre-registro, Formularios y Documentos
            // Alias exigidos por la consigna del Proyecto #1.
            Map.entry("LISPER", "LISPER"),
            Map.entry("LIST_PERSONAS", "LISPER"),
            Map.entry("INSPER", "INSPER"),
            Map.entry("ADD_PERSONA", "INSPER"),
            Map.entry("LISPOST", "LISPOST"),
            Map.entry("LIST_POSTULANTES", "LISPOST"),
            Map.entry("VERPOST", "VERPOST"),
            Map.entry("CONPOST", "VERPOST"),
            Map.entry("GET_POSTULANTE", "VERPOST"),
            Map.entry("INSPOST", "INSPOST"),
            Map.entry("ADD_POSTULANTE", "INSPOST"),
            Map.entry("MODPOST", "MODPOST"),
            Map.entry("UPDATE_POSTULANTE", "MODPOST"),
            Map.entry("DELPOST", "DELPOST"),
            Map.entry("ELIPOST", "DELPOST"),
            Map.entry("DEL_POSTULANTE", "DELPOST"),

            Map.entry("LISEXP", "LISEXP"),
            Map.entry("LIST_EXPEDIENTES", "LISEXP"),
            Map.entry("CONEXP", "CONEXP"),
            Map.entry("GET_EXPEDIENTE", "CONEXP"),
            Map.entry("INSEXP", "INSEXP"),
            Map.entry("ADD_EXPEDIENTE", "INSEXP"),
            Map.entry("FOREXP", "FOREXP"),
            Map.entry("FORMALIZAR_EXPEDIENTE", "FOREXP"),
            Map.entry("MODEXP", "MODEXP"),
            Map.entry("UPDATE_EXPEDIENTE", "MODEXP"),

            Map.entry("MODFORM", "MODFORM"),
            Map.entry("UPDATE_FORMULARIO", "MODFORM"),
            Map.entry("VALFORM", "VALFORM"),
            Map.entry("VAL_FORMULARIO", "VALFORM"),

            Map.entry("LISDOC", "LISDOC"),
            Map.entry("LIST_DOCUMENTOS", "LISDOC"),
            Map.entry("INSDOC", "INSDOC"),
            Map.entry("ADD_DOCUMENTO", "INSDOC"),
            Map.entry("RECDOC", "RECDOC"),
            Map.entry("RECIBIR_DOCUMENTO", "RECDOC"),
            Map.entry("VALDOC", "VALDOC"),
            Map.entry("VAL_DOCUMENTO", "VALDOC"),
            Map.entry("SUBSANAR", "SUBSANAR"),
            Map.entry("SUBSANAR_PUBLICO", "SUBSANAR"),

            // C. Pagos y Recibos
            Map.entry("LISORD", "LISORD"),
            Map.entry("LIST_ORDENES", "LISORD"),
            Map.entry("INSORD", "INSORD"),
            Map.entry("ADD_ORDEN", "INSORD"),
            Map.entry("ANUORD", "ANUORD"),
            Map.entry("ANULAR_ORDEN", "ANUORD"),

            Map.entry("LISREC", "LISREC"),
            Map.entry("LIST_RECIBOS", "LISREC"),
            Map.entry("INSREC", "INSREC"),
            Map.entry("ADD_RECIBO", "INSREC"),
            Map.entry("OBSREC", "OBSREC"),
            Map.entry("OBSERVAR_RECIBO", "OBSREC"),
            Map.entry("VALREC", "VALREC"),
            Map.entry("VALIDAR_RECIBO", "VALREC"),
            Map.entry("CORREC", "CORREC"),
            Map.entry("CORREGIR_RECIBO", "CORREC"),
            Map.entry("SIMPAG", "SIMPAG"),
            Map.entry("SIMULAR_PAGO", "SIMPAG"),

            // D. Archivo Fisico, Alertas, Semaforo y Cierre
            Map.entry("CONARC", "CONARC"),
            Map.entry("GET_ARCHIVO", "CONARC"),
            Map.entry("SUGARC", "SUGARC"),
            Map.entry("SUGERIR_ARCHIVO", "SUGARC"),
            Map.entry("INSARC", "INSARC"),
            Map.entry("ADD_ARCHIVO", "INSARC"),
            Map.entry("MODARC", "MODARC"),
            Map.entry("UPDATE_ARCHIVO", "MODARC"),

            Map.entry("LISPRE", "LISPRE"),
            Map.entry("LIST_PRESTAMOS", "LISPRE"),
            Map.entry("INSPRE", "INSPRE"),
            Map.entry("ADD_PRESTAMO", "INSPRE"),
            Map.entry("DEVPRE", "DEVPRE"),
            Map.entry("DEVOLVER_PRESTAMO", "DEVPRE"),

            Map.entry("LISALE", "LISALE"),
            Map.entry("LIST_ALERTAS", "LISALE"),
            Map.entry("RESALE", "RESALE"),
            Map.entry("RESOLVER_ALERTA", "RESALE"),

            Map.entry("SEGEXP", "SEGEXP"),
            Map.entry("SEMAFORO_EXPEDIENTE", "SEGEXP"),
            Map.entry("CEREXP", "CEREXP"),
            Map.entry("CERRAR_EXPEDIENTE", "CEREXP"),
            Map.entry("REAEXP", "REAEXP"),
            Map.entry("REABRIR_EXPEDIENTE", "REAEXP"),
            Map.entry("BUSCAR", "BUSCAR"),
            Map.entry("SEARCH", "BUSCAR"),
            Map.entry("BUSQUEDA_GLOBAL", "BUSCAR"),

            // E. Seguridad (RBAC), Auditoria, Visitas y Reportes
            Map.entry("LISROL", "LISROL"),
            Map.entry("LIST_ROLES", "LISROL"),
            Map.entry("LISPERM", "LISPERM"),
            Map.entry("LIST_PERMISOS", "LISPERM"),
            Map.entry("INSROL", "INSROL"),
            Map.entry("ADD_ROL", "INSROL"),
            Map.entry("MODROL", "MODROL"),
            Map.entry("ASIPERM", "MODROL"),
            Map.entry("UPDATE_ROL", "MODROL"),
            Map.entry("ASIGNAR_PERMISO", "MODROL"),
            Map.entry("LISUSU", "LISUSU"),
            Map.entry("LIST_USUARIOS", "LISUSU"),
            Map.entry("INSUSU", "INSUSU"),
            Map.entry("ADD_USUARIO", "INSUSU"),
            Map.entry("REGISTRARME", "REGISTRARME"),
            Map.entry("REGISTRO", "REGISTRARME"),
            Map.entry("MODUSU", "MODUSU"),
            Map.entry("UPDATE_USUARIO", "MODUSU"),
            Map.entry("ESTUSU", "ESTUSU"),
            Map.entry("ELIUSU", "ESTUSU"),
            Map.entry("DEL_USUARIO", "ESTUSU"),
            Map.entry("ESTADO_USUARIO", "ESTUSU"),
            Map.entry("MODPWD", "MODPWD"),
            Map.entry("UPDATE_PASSWORD", "MODPWD"),
            Map.entry("LISAUD", "LISAUD"),
            Map.entry("LIST_AUDITORIA", "LISAUD"),
            Map.entry("LISVIS", "LISVIS"),
            Map.entry("LIST_VISITAS", "LISVIS"),
            Map.entry("REPFIN", "REPFIN"),
            Map.entry("REPORTE_FINANCIERO", "REPFIN"),
            Map.entry("REPACC", "REPACC"),
            Map.entry("REPORTE_ACCESOS", "REPACC"),
            Map.entry("REPORTE", "REPORTE"),
            Map.entry("REPORTE_ADMISION", "REPORTE")
    );

    public static String procesarComando(String subject, String remitente) {
        if (subject == null || subject.isBlank()) {
            return "Error: El asunto del correo esta vacio. Envie HELP para ver los comandos disponibles.";
        }

        String limpio = subject.trim();
        String rawCmd;
        List<String> params;

        Matcher bracketMatcher = BRACKET_PATTERN.matcher(limpio);
        if (bracketMatcher.matches()) {
            rawCmd = bracketMatcher.group(1).trim();
            params = extraerParametrosCorchetes(bracketMatcher.group(2));
        } else {
            String[] partes = limpio.split("\\s+", 2);
            rawCmd = partes[0].trim();
            String resto = partes.length > 1 ? partes[1].trim() : "";
            params = extraerParametrosLibres(resto);
        }

        String upperCmd = rawCmd.toUpperCase(Locale.ROOT);
        if (upperCmd.startsWith("UPDATE_POSTULANTE_") && upperCmd.length() > "UPDATE_POSTULANTE_".length()) {
            params.add(0, rawCmd.substring("UPDATE_POSTULANTE_".length()));
            upperCmd = "UPDATE_POSTULANTE";
        } else if (upperCmd.startsWith("UPDATE_EXPEDIENTE_") && upperCmd.length() > "UPDATE_EXPEDIENTE_".length()) {
            params.add(0, rawCmd.substring("UPDATE_EXPEDIENTE_".length()));
            upperCmd = "UPDATE_EXPEDIENTE";
        }

        String cmdCanonico = ALIASES.get(upperCmd);
        if (cmdCanonico == null) {
            Logger.escribirError("From: " + remitente + " | Comando desconocido: " + limpio);
            ConexionBD.registrarAuditoria("COMANDO_DESCONOCIDO", "mail", "FALLO", remitente, limpio);
            return "Error: Comando '" + rawCmd + "' no reconocido.\nEnvie HELP para consultar la guia de comandos.";
        }

        String respuesta = ejecutarCanonico(cmdCanonico, params, remitente);
        boolean esError = respuesta.startsWith("Error");
        String resultadoAuditoria = esError ? "FALLO" : "EXITO";
        if (esError) {
            Logger.escribirError("From: " + remitente + " | Cmd: " + cmdCanonico + " | " + respuesta.replace("\n", " "));
        } else {
            Logger.escribirAccess("From: " + remitente + " | Cmd: " + cmdCanonico + " | OK");
        }
        ConexionBD.registrarAuditoria(cmdCanonico, "mail", resultadoAuditoria, remitente, limpio);
        return respuesta;
    }

    private static String ejecutarCanonico(String cmd, List<String> p, String remitente) {
        switch (cmd) {
            case "HELP":
                return generarAyuda();

            // A. Catalogo y Conceptos
            case "LISCAR":
                return validarListaOpcional(p) ? CatalogoDAO.listarCarreras()
                        : "Error: Uso correcto: LISCAR[\"*\"] o list_carreras";
            case "INSCAR":
                if (p.size() < 3 || p.size() > 5) {
                    return "Error: INSCAR requiere 3 a 5 parametros: INSCAR[\"Codigo\",\"Plan\",\"Nombre\",\"SEMESTRAL|ANUAL\",\"Descripcion\"]";
                }
                return CatalogoDAO.registrarCarrera(p.get(0), p.get(1), p.get(2),
                        p.size() >= 4 ? p.get(3) : "SEMESTRAL", p.size() == 5 ? p.get(4) : null);
            case "MODCAR":
                if (p.size() != 4) {
                    return "Error: MODCAR requiere 4 parametros: MODCAR[\"Codigo-Plan\",\"Nombre\",\"SEMESTRAL|ANUAL\",\"true|false\"]";
                }
                return CatalogoDAO.actualizarCarrera(p.get(0), p.get(1), p.get(2), p.get(3));
            case "DELCAR":
                if (p.size() != 1) return "Error: DELCAR requiere 1 parametro: DELCAR[\"Codigo-Plan\"]";
                return CatalogoDAO.eliminarCarrera(p.get(0));

            case "LISGES":
                return validarListaOpcional(p) ? CatalogoDAO.listarGestiones()
                        : "Error: Uso correcto: LISGES[\"*\"] o list_gestiones";
            case "INSGES":
                if (p.size() < 2 || p.size() > 5) {
                    return "Error: INSGES requiere 2 a 5 parametros: INSGES[\"Nombre\",\"SEMESTRAL|ANUAL\",\"YYYY-MM-DD\",\"YYYY-MM-DD\",\"true|false\"]";
                }
                return CatalogoDAO.registrarGestion(p.get(0), p.get(1),
                        p.size() >= 3 ? p.get(2) : null, p.size() >= 4 ? p.get(3) : null,
                        p.size() == 5 ? p.get(4) : "true");
            case "MODGES":
                if (p.size() < 2 || p.size() > 4) {
                    return "Error: MODGES requiere 2 a 4 parametros: MODGES[\"Nombre\",\"true|false\",\"FechaIni\",\"FechaFin\"]";
                }
                return CatalogoDAO.actualizarGestion(p.get(0), p.get(1),
                        p.size() >= 3 ? p.get(2) : null, p.size() == 4 ? p.get(3) : null);
            case "DELGES":
                if (p.size() != 1) return "Error: DELGES requiere 1 parametro: DELGES[\"NombreGestion\"]";
                return CatalogoDAO.eliminarGestion(p.get(0));

            case "LISTRA":
                return validarListaOpcional(p) ? CatalogoDAO.listarTiposTramite()
                        : "Error: Uso correcto: LISTRA[\"*\"] o list_tipos_tramite";

            case "LISREQ":
                if (p.size() > 1) return "Error: LISREQ acepta 0 o 1 parametro: [\"*\" o \"187-4\"]";
                return CatalogoDAO.listarRequisitos(p.isEmpty() ? "*" : p.get(0));
            case "INSREQ":
                if (p.size() < 1 || p.size() > 3) {
                    return "Error: INSREQ requiere 1 a 3 parametros: INSREQ[\"Nombre\",\"Descripcion\",\"true|false\"]";
                }
                return CatalogoDAO.registrarRequisito(p.get(0),
                        p.size() >= 2 ? p.get(1) : "", p.size() == 3 ? p.get(2) : "true");
            case "MODREQ":
                if (p.size() < 2 || p.size() > 5) {
                    return "Error: MODREQ requiere 2 a 5 parametros: MODREQ[\"NombreOId\",\"NuevoNombre\",\"Descripcion\",\"true|false(obligatorio)\",\"true|false(activo)\"]";
                }
                return CatalogoDAO.actualizarRequisito(p.get(0), p.get(1),
                        p.size() >= 3 ? p.get(2) : null,
                        p.size() >= 4 ? p.get(3) : null,
                        p.size() == 5 ? p.get(4) : null);
            case "DELREQ":
                if (p.size() != 1) return "Error: DELREQ requiere 1 parametro: DELREQ[\"NombreOId\"]";
                return CatalogoDAO.eliminarRequisito(p.get(0));
            case "ASIGREQ":
                if (p.size() < 2 || p.size() > 5) {
                    return "Error: ASIGREQ requiere 2 a 5 parametros: ASIGREQ[\"187-4\",\"NombreRequisito\",\"AGREGAR|QUITAR\",\"Orden\",\"true|false\"]";
                }
                return CatalogoDAO.asignarRequisitoCarrera(p.get(0), p.get(1),
                        p.size() >= 3 ? p.get(2) : "AGREGAR",
                        p.size() >= 4 ? p.get(3) : "1",
                        p.size() == 5 ? p.get(4) : "true");

            case "LISCON":
                return validarListaOpcional(p) ? PagoDAO.listarConceptos()
                        : "Error: Uso correcto: LISCON[\"*\"] o list_conceptos";
            case "INSCON":
                if (p.size() != 2) return "Error: INSCON requiere 2 parametros: INSCON[\"Nombre\",\"Monto\"]";
                return PagoDAO.registrarConcepto(p.get(0), p.get(1));
            case "MODCON":
                if (p.size() != 3) return "Error: MODCON requiere 3 parametros: MODCON[\"NombreOId\",\"Monto\",\"true|false\"]";
                return PagoDAO.actualizarConcepto(p.get(0), p.get(1), p.get(2));
            case "DELCON":
                if (p.size() != 1) return "Error: DELCON requiere 1 parametro: DELCON[\"NombreOId\"]";
                return PagoDAO.eliminarConcepto(p.get(0));

            // B. Postulantes, Expedientes, Formularios y Documentos
            case "LISPER":
                if (p.size() > 1) return "Error: LISPER acepta 0 o 1 parametro: [\"*\" o \"CI/nombre\"]";
                return PostulanteDAO.listarPostulantes(p.isEmpty() ? "*" : p.get(0));
            case "INSPER":
                if (p.size() != 7) {
                    return "Error: INSPER requiere 7 parametros: INSPER[\"Registro\",\"Nombres\",\"Apellidos\",\"Tipo\",\"CI\",\"Telefono\",\"Email\"]";
                }
                // El modelo web usa postulantes como entidad de persona. Se conservan
                // Registro y Tipo en el campo descriptivo existente.
                String referenciaPersona = "Tipo: " + p.get(3).trim() + " | Registro: " + p.get(0).trim();
                return PostulanteDAO.registrarPostulante(p.get(4), p.get(1), p.get(2), p.get(6), p.get(5), referenciaPersona);
            case "LISPOST":
                if (p.size() > 1) return "Error: LISPOST acepta 0 o 1 parametro: [\"*\" o \"ci/nombre\"]";
                return PostulanteDAO.listarPostulantes(p.isEmpty() ? "*" : p.get(0));
            case "VERPOST":
                if (p.size() != 1) return "Error: VERPOST requiere 1 parametro: VERPOST[\"CI o Nombre\"]";
                return PostulanteDAO.verPostulante(p.get(0));
            case "INSPOST":
                if (p.size() != 5 && p.size() != 6) {
                    return "Error: INSPOST requiere 5 o 6 parametros: INSPOST[\"CI\",\"Nombres\",\"Apellidos\",\"Email\",\"Telefono\",\"Colegio\"]";
                }
                return PostulanteDAO.registrarPostulante(p.get(0), p.get(1), p.get(2), p.get(3), p.get(4),
                        p.size() == 6 ? p.get(5) : null);
            case "MODPOST":
                if (p.size() != 4) {
                    return "Error: MODPOST requiere 4 parametros: MODPOST[\"CI\",\"Email\",\"Telefono\",\"Colegio\"]";
                }
                return PostulanteDAO.actualizarPostulante(p.get(0), p.get(1), p.get(2), p.get(3));
            case "DELPOST":
                if (p.size() != 1) return "Error: DELPOST requiere 1 parametro: DELPOST[\"CI\"]";
                return PostulanteDAO.eliminarPostulante(p.get(0));

            case "LISEXP":
                if (p.size() > 1) return "Error: LISEXP acepta 0 o 1 parametro: [\"*\" o \"estado/ci/carrera\"]";
                return ExpedienteDAO.listarExpedientes(p.isEmpty() ? "*" : p.get(0));
            case "CONEXP":
                if (p.size() != 1) return "Error: CONEXP requiere 1 parametro: CONEXP[\"CI o CodigoExp/Pre\"]";
                return ExpedienteDAO.consultarExpediente(p.get(0));
            case "INSEXP":
                if (p.size() == 2) {
                    return ExpedienteDAO.registrarExpediente(null, p.get(0), p.get(1), null, "VENTANILLA");
                } else if (p.size() == 3) {
                    String first = p.get(0).trim().toUpperCase(Locale.ROOT);
                    if (first.startsWith("EXP-") || first.startsWith("PRE-")) {
                        return ExpedienteDAO.registrarExpediente(p.get(0), p.get(1), p.get(2), null, "VENTANILLA");
                    }
                    return ExpedienteDAO.registrarExpediente(null, p.get(0), p.get(1), p.get(2), "VENTANILLA");
                } else if (p.size() == 4) {
                    return ExpedienteDAO.registrarExpediente(null, p.get(0), p.get(1), p.get(2), p.get(3));
                }
                return "Error: INSEXP requiere 2 a 4 parametros: INSEXP[\"CI\",\"187-4\",\"I/2027\",\"WEB|VENTANILLA\"]";
            case "FOREXP":
                if (p.size() != 1 && p.size() != 2) {
                    return "Error: FOREXP requiere 1 o 2 parametros: FOREXP[\"PRE-2027-0001\",\"true|false\"]";
                }
                return ExpedienteDAO.formalizarExpediente(p.get(0), p.size() == 2 ? p.get(1) : "false");
            case "MODEXP":
                if (p.size() != 2) {
                    return "Error: MODEXP requiere 2 parametros: MODEXP[\"CodigoExp_o_CI\",\"PRE_REGISTRADO|OBSERVADO|APROBADO|LISTO_REGISTRO\"]";
                }
                return ExpedienteDAO.actualizarEstadoExpediente(p.get(0), p.get(1));

            case "MODFORM":
                if (p.size() != 5) {
                    return "Error: MODFORM requiere 5 parametros: MODFORM[\"CodigoExp_o_CI\",\"Telefono\",\"Direccion\",\"Colegio\",\"FormaIngreso\"]";
                }
                return ExpedienteDAO.actualizarFormulario(p.get(0), p.get(1), p.get(2), p.get(3), p.get(4));
            case "VALFORM":
                if (p.size() != 2 && p.size() != 3) {
                    return "Error: VALFORM requiere 2 o 3 parametros: VALFORM[\"CodigoExp_o_CI\",\"APROBADO|OBSERVADO\",\"Observacion\"]";
                }
                return ExpedienteDAO.validarFormulario(p.get(0), p.get(1), p.size() == 3 ? p.get(2) : "");

            case "LISDOC":
                if (p.size() != 1) return "Error: LISDOC requiere 1 parametro: LISDOC[\"CodigoExp o CI\"]";
                return ExpedienteDAO.listarDocumentos(p.get(0));
            case "INSDOC":
                if (p.size() != 2 && p.size() != 3) {
                    return "Error: INSDOC requiere 2 o 3 parametros: INSDOC[\"CodigoExp_o_CI\",\"NombreDocumento\",\"true|false\"]";
                }
                return ExpedienteDAO.agregarDocumentoAdicional(p.get(0), p.get(1), p.size() == 3 ? p.get(2) : "false");
            case "RECDOC":
                if (p.size() != 1 && p.size() != 2) {
                    return "Error: RECDOC requiere 1 o 2 parametros: RECDOC[\"ID_Documento\",\"true|false\"]";
                }
                return ExpedienteDAO.marcarDocumentoRecibido(p.get(0), p.size() == 2 ? p.get(1) : "true");
            case "VALDOC":
                if (p.size() != 2 && p.size() != 3) {
                    return "Error: VALDOC requiere 2 o 3 parametros: VALDOC[\"ID_Documento\",\"VALIDADO|OBSERVADO|RECIBIDO\",\"Observacion\"]";
                }
                return ExpedienteDAO.validarDocumento(p.get(0), p.get(1), p.size() == 3 ? p.get(2) : "");
            case "SUBSANAR":
                if (p.size() != 4) {
                    return "Error: SUBSANAR requiere 4 parametros: SUBSANAR[\"CI\",\"CodigoExp_o_Pre\",\"ID_Documento o FORMULARIO\",\"Aclaracion\"]";
                }
                return ExpedienteDAO.subsanarPublico(p.get(0), p.get(1), p.get(2), p.get(3));

            // C. Pagos y Recibos
            case "LISORD":
                if (p.size() > 1) return "Error: LISORD acepta 0 o 1 parametro: [\"*\" o \"CodigoExp/CI/Orden\"]";
                return PagoDAO.listarOrdenes(p.isEmpty() ? "*" : p.get(0));
            case "INSORD":
                if (p.size() != 2 && p.size() != 3) {
                    return "Error: INSORD requiere 2 o 3 parametros: INSORD[\"CodigoExp_o_CI\",\"Concepto_o_Etapa(1|2)\",\"Monto_o_NumReg(opcional)\"]";
                }
                return PagoDAO.generarOrden(p.get(0), p.get(1), p.size() == 3 ? p.get(2) : null);
            case "ANUORD":
                if (p.size() != 2) {
                    return "Error: ANUORD requiere 2 parametros: ANUORD[\"NumeroOrden\",\"Motivo\"]";
                }
                return PagoDAO.anularOrden(p.get(0), p.get(1));

            case "LISREC":
                if (p.size() > 1) return "Error: LISREC acepta 0 o 1 parametro: [\"*\" o \"filtro\"]";
                return PagoDAO.listarRecibos(p.isEmpty() ? "*" : p.get(0));
            case "INSREC":
                if (p.size() < 2 || p.size() > 4) {
                    return "Error: INSREC requiere 2 a 4 parametros: INSREC[\"NumeroOrden\",\"NumeroRecibo\",\"Monto\",\"VALIDADO|PENDIENTE\"]";
                }
                return PagoDAO.registrarRecibo(p.get(0), p.get(1),
                        p.size() >= 3 ? p.get(2) : null,
                        p.size() == 4 ? p.get(3) : "VALIDADO");
            case "OBSREC":
                if (p.size() != 2) {
                    return "Error: OBSREC requiere 2 parametros: OBSREC[\"NumeroRecibo_o_Orden\",\"Motivo\"]";
                }
                return PagoDAO.observarRecibo(p.get(0), p.get(1));
            case "VALREC":
                if (p.size() != 1) {
                    return "Error: VALREC requiere 1 parametro: VALREC[\"NumeroRecibo_o_Orden\"]";
                }
                return PagoDAO.validarRecibo(p.get(0));
            case "CORREC":
                if (p.size() < 2 || p.size() > 3) {
                    return "Error: CORREC requiere 2 o 3 parametros: CORREC[\"NumeroReciboActual\",\"NuevoNumero\",\"NuevoMonto\"]";
                }
                return PagoDAO.corregirRecibo(p.get(0), p.get(1), p.size() == 3 ? p.get(2) : null);
            case "SIMPAG":
                if (p.size() != 3) {
                    return "Error: SIMPAG requiere 3 parametros: SIMPAG[\"CI\",\"CodigoExp_o_Pre\",\"NumeroOrden\"]";
                }
                return PagoDAO.simularPagoPublico(p.get(0), p.get(1), p.get(2));

            // D. Archivo Fisico, Alertas, Semaforo y Cierre
            case "CONARC":
                if (p.size() > 1) return "Error: CONARC acepta 0 o 1 parametro: [\"*\" o \"CodigoExp/CI/Gabinete\"]";
                return ArchivoDAO.consultarUbicacion(p.isEmpty() ? "*" : p.get(0));
            case "SUGARC":
                if (p.size() != 1) return "Error: SUGARC requiere 1 parametro: SUGARC[\"CodigoExp_o_CI\"]";
                return ArchivoDAO.sugerirUbicacion(p.get(0));
            case "INSARC":
                if (p.size() != 4) {
                    return "Error: INSARC requiere 4 parametros: INSARC[\"CodigoExp_o_CI\",\"Gabinete\",\"Cajon_o_Letra\",\"Posicion\"]";
                }
                return ArchivoDAO.registrarUbicacion(p.get(0), p.get(1), p.get(2), p.get(3));
            case "MODARC":
                if (p.size() != 4) {
                    return "Error: MODARC requiere 4 parametros: MODARC[\"CodigoExp_o_CI\",\"NuevoGabinete\",\"NuevoCajon\",\"NuevaPosicion\"]";
                }
                return ArchivoDAO.moverUbicacion(p.get(0), p.get(1), p.get(2), p.get(3));

            case "LISPRE":
                if (p.size() > 1) return "Error: LISPRE acepta 0 o 1 parametro: [\"*\" o \"filtro\"]";
                return ArchivoDAO.listarPrestamos(p.isEmpty() ? "*" : p.get(0));
            case "INSPRE":
                if (p.size() != 2 && p.size() != 3) {
                    return "Error: INSPRE requiere 2 o 3 parametros: INSPRE[\"CodigoExp_o_CI\",\"PrestadoA\",\"Motivo\"]";
                }
                return ArchivoDAO.registrarPrestamo(p.get(0), p.get(1), p.size() == 3 ? p.get(2) : "");
            case "DEVPRE":
                if (p.size() != 1) return "Error: DEVPRE requiere 1 parametro: DEVPRE[\"ID_Prestamo\"]";
                return ArchivoDAO.registrarDevolucion(p.get(0));

            case "LISALE":
                if (p.size() > 1) return "Error: LISALE acepta 0 o 1 parametro: [\"*\" o \"CodigoExp/CI\"]";
                return ExpedienteDAO.listarAlertas(p.isEmpty() ? "*" : p.get(0));
            case "RESALE":
                if (p.size() != 1) return "Error: RESALE requiere 1 parametro: RESALE[\"ID_Alerta\"]";
                return ExpedienteDAO.resolverAlerta(p.get(0));

            case "SEGEXP":
                if (p.size() != 1) return "Error: SEGEXP requiere 1 parametro: SEGEXP[\"CodigoExp_o_CI\"]";
                return ExpedienteDAO.consultarSemaforo(p.get(0));
            case "CEREXP":
                if (p.size() != 1) return "Error: CEREXP requiere 1 parametro: CEREXP[\"CodigoExp_o_CI\"]";
                return ExpedienteDAO.cerrarExpediente(p.get(0));
            case "REAEXP":
                if (p.size() != 2) return "Error: REAEXP requiere 2 parametros: REAEXP[\"CodigoExp_o_CI\",\"Motivo\"]";
                return ExpedienteDAO.reabrirExpediente(p.get(0), p.get(1));
            case "BUSCAR":
                if (p.size() != 1) return "Error: BUSCAR requiere 1 parametro: BUSCAR[\"CI, Nombre, CodigoExp u Orden\"]";
                return ArchivoDAO.buscarGlobal(p.get(0));

            // E. Seguridad (RBAC), Auditoria, Visitas y Reportes
            case "LISROL":
                return validarListaOpcional(p) ? AdminDAO.listarRoles()
                        : "Error: Uso correcto: LISROL[\"*\"] o list_roles";
            case "LISPERM":
                if (p.size() > 1) return "Error: LISPERM acepta 0 o 1 parametro: [\"*\" o \"NombreRol\"]";
                return AdminDAO.listarPermisos(p.isEmpty() ? "*" : p.get(0));
            case "INSROL":
                if (p.isEmpty() || p.size() > 3) {
                    return "Error: INSROL requiere 1 a 3 parametros: INSROL[\"NombreRol\",\"Descripcion\",\"permiso1,permiso2\"]";
                }
                return AdminDAO.registrarRol(p.get(0), p.size() >= 2 ? p.get(1) : "", p.size() == 3 ? p.get(2) : "");
            case "MODROL":
                if (p.size() != 2 && p.size() != 3) {
                    return "Error: MODROL requiere 2 o 3 parametros: MODROL[\"NombreRol\",\"NombrePermiso\",\"AGREGAR|QUITAR\"]";
                }
                return AdminDAO.asignarPermisoRol(p.get(0), p.get(1), p.size() == 3 ? p.get(2) : "AGREGAR");
            case "LISUSU":
                if (p.size() > 1) return "Error: LISUSU acepta 0 o 1 parametro: [\"*\" o \"CI/Rol/Nombre\"]";
                return AdminDAO.listarUsuarios(p.isEmpty() ? "*" : p.get(0));
            case "INSUSU":
                if (p.size() != 6 && p.size() != 7) {
                    return "Error: INSUSU requiere 6 o 7 parametros: INSUSU[\"CI\",\"Nombres\",\"Apellidos\",\"Email\",\"Tel\",\"Rol\",\"Password\"]";
                }
                return AdminDAO.registrarUsuario(p.get(0), p.get(1), p.get(2), p.get(3), p.get(4), p.get(5),
                        p.size() == 7 ? p.get(6) : "admin123");
            case "REGISTRARME":
                if (p.size() < 3 || p.size() > 5) {
                    return "Error: REGISTRARME requiere 3 a 5 parametros: REGISTRARME[\"CI\",\"Nombres\",\"Apellidos\",\"Rol(opcional)\",\"Password(opcional)\"]";
                }
                if (remitente == null || remitente.isBlank() || !remitente.contains("@")) {
                    return "Error: No se pudo identificar un correo remitente valido para el registro.";
                }
                String rolReg = p.size() >= 4 && !p.get(3).isBlank() ? p.get(3) : "Administrador";
                String pwdReg = p.size() == 5 && !p.get(4).isBlank() ? p.get(4) : "admin123";
                return AdminDAO.registrarUsuario(p.get(0), p.get(1), p.get(2), remitente, null, rolReg, pwdReg)
                        + "\nYa puede iniciar sesion en el Sistema Web con CI: " + p.get(0).trim() + " y su password.";
            case "MODUSU":
                if (p.size() != 4) {
                    return "Error: MODUSU requiere 4 parametros: MODUSU[\"CI\",\"Rol\",\"true|false\",\"Telefono\"]";
                }
                return AdminDAO.actualizarUsuario(p.get(0), p.get(1), p.get(2), p.get(3));
            case "ESTUSU":
                if (p.size() != 1 && p.size() != 2) {
                    return "Error: ESTUSU requiere 1 o 2 parametros: ESTUSU[\"CI\",\"true|false\"]";
                }
                return AdminDAO.cambiarEstadoUsuario(p.get(0), p.size() == 2 ? p.get(1) : "false");
            case "MODPWD":
                if (p.size() != 2) {
                    return "Error: MODPWD requiere 2 parametros: MODPWD[\"CI\",\"NuevoPassword\"]";
                }
                return AdminDAO.actualizarPasswordUsuario(p.get(0), p.get(1));

            case "LISAUD":
                if (p.size() > 1) return "Error: LISAUD acepta 0 o 1 parametro: [\"*\" o \"Accion/CI/EXITO/FALLO\"]";
                return AdminDAO.listarAuditoria(p.isEmpty() ? "*" : p.get(0));
            case "LISVIS":
                if (p.size() > 1) return "Error: LISVIS acepta 0 o 1 parametro: [\"*\" o \"pagina\"]";
                return AdminDAO.listarVisitas(p.isEmpty() ? "*" : p.get(0));

            case "REPFIN":
                if (p.size() > 2) return "Error: REPFIN acepta 0 a 2 parametros: REPFIN[\"Gestion\",\"Carrera\"]";
                return ArchivoDAO.generarReporteFinanciero(
                        p.size() >= 1 ? p.get(0) : "*",
                        p.size() == 2 ? p.get(1) : "*");
            case "REPACC":
                if (p.size() > 1) return "Error: REPACC acepta 0 o 1 parametro: REPACC[\"Dias\"]";
                return ArchivoDAO.generarReporteAccesos(p.isEmpty() ? "7" : p.get(0));

            case "REPORTE":
                if (p.isEmpty() || (p.size() == 1 && "*".equals(p.get(0).trim()))) {
                    return ArchivoDAO.generarReporteGeneral();
                }
                if ("FINANCIERO".equalsIgnoreCase(p.get(0).trim())) {
                    return ArchivoDAO.generarReporteFinanciero(
                            p.size() >= 2 ? p.get(1) : "*",
                            p.size() >= 3 ? p.get(2) : "*");
                }
                if ("ACCESOS".equalsIgnoreCase(p.get(0).trim())) {
                    return ArchivoDAO.generarReporteAccesos(p.size() >= 2 ? p.get(1) : "7");
                }
                if (p.size() == 1) {
                    return ArchivoDAO.generarReporteFiltrado(p.get(0), "*", "*");
                }
                if (p.size() == 2) {
                    return ArchivoDAO.generarReporteFiltrado(p.get(0), p.get(1), "*");
                }
                if (p.size() == 3) {
                    return ArchivoDAO.generarReporteFiltrado(p.get(0), p.get(1), p.get(2));
                }
                return "Error: REPORTE acepta 0 a 3 parametros: REPORTE[\"Gestion\",\"Carrera\",\"Estado\"]";

            default:
                return "Error: Comando no implementado.";
        }
    }

    private static boolean validarListaOpcional(List<String> p) {
        if (p.isEmpty()) return true;
        return p.size() == 1 && "*".equals(p.get(0).trim());
    }

    private static List<String> extraerParametrosCorchetes(String raw) {
        List<String> params = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return params;
        }
        Matcher m = QUOTED_PATTERN.matcher(raw);
        while (m.find()) {
            params.add(desescaparComillas(m.group(1)));
        }
        if (params.isEmpty()) {
            for (String parte : raw.split(",")) {
                String t = parte.trim();
                if (!t.isEmpty()) params.add(t);
            }
        }
        return params;
    }

    private static List<String> extraerParametrosLibres(String resto) {
        List<String> params = new ArrayList<>();
        if (resto == null || resto.isBlank()) {
            return params;
        }
        Matcher m = QUOTED_PATTERN.matcher(resto);
        while (m.find()) {
            params.add(desescaparComillas(m.group(1)));
        }
        if (!params.isEmpty()) {
            return params;
        }
        if (resto.contains(",")) {
            for (String parte : resto.split(",")) {
                params.add(parte.trim());
            }
        } else {
            for (String parte : resto.split("\\s+")) {
                if (!parte.isBlank()) params.add(parte.trim());
            }
        }
        return params;
    }

    private static String desescaparComillas(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\");
    }

    public static String generarAyuda() {
        return """
                === SISTEMA DE ADMISION Y REGISTRO VIA MAIL (FICH - UAGRM) ===
                Grupo 03-CC (grupo03cc@tecnoweb.org.bo) | Basado en inf513-proyecto2
                Puede enviar comandos en el ASUNTO (Subject) en Formato A o Formato B:
                  Formato A: COMANDO["param1","param2"]
                  Formato B: comando_snake_case "param1","param2"

                [A. CATALOGO ACADEMICO Y CONCEPTOS DE PAGO]
                - LISCAR["*"]                                        | list_carreras
                - INSCAR["Cod","Plan","Nombre","SEMESTRAL|ANUAL","Desc"] | add_carrera
                - MODCAR["Cod-Plan","Nombre","SEMESTRAL|ANUAL","true|false"] | update_carrera
                - DELCAR["Cod-Plan"]                                 | del_carrera
                - LISGES["*"]                                        | list_gestiones
                - INSGES["Nombre","SEMESTRAL|ANUAL","Ini","Fin","true"] | add_gestion
                - MODGES["Nombre","true|false","Ini","Fin"]          | update_gestion
                - DELGES["NombreGestion"]                            | del_gestion
                - LISTRA["*"]                                        | list_tipos_tramite
                - LISREQ["*" o "187-4"]                              | list_requisitos
                - INSREQ["Nombre","Descripcion","true|false"]        | add_requisito
                - MODREQ["NomOId","NuevoNom","Desc","true","true"]   | update_requisito
                - DELREQ["NombreOId"]                                | del_requisito
                - ASIGREQ["187-4","Req","AGREGAR|QUITAR","1","true"] | asignar_requisito
                - LISCON["*"]                                        | list_conceptos
                - INSCON["Nombre","Monto"]                           | add_concepto
                - MODCON["NombreOId","Monto","true|false"]           | update_concepto
                - DELCON["NombreOId"]                                | del_concepto

                [B. POSTULANTES, EXPEDIENTES, FORMULARIOS Y DOCUMENTOS]
                - LISPOST["*" o "CI/Nombre"]                         | list_postulantes
                - VERPOST["CI o Nombre"]                             | get_postulante
                - INSPOST["CI","Nom","Ape","Email","Tel","Colegio"]  | add_postulante
                - MODPOST["CI","Email","Tel","Colegio"]              | update_postulante
                - DELPOST["CI"]                                      | del_postulante
                - LISEXP["*" o "Estado/CI"]                          | list_expedientes
                - CONEXP["CI o CodigoExp/Pre"]                       | get_expediente
                - INSEXP["CI","187-4","I/2027","WEB|VENTANILLA"]     | add_expediente
                - FOREXP["PRE-2027-0001","true|false"]               | formalizar_expediente
                - MODEXP["CodigoExp","APROBADO"]                     | update_expediente
                - MODFORM["CodigoExp","Tel","Dir","Colegio","Ingr"]  | update_formulario
                - VALFORM["CodigoExp","APROBADO|OBSERVADO","Obs"]    | val_formulario
                - LISDOC["CodigoExp o CI"]                           | list_documentos
                - INSDOC["CodigoExp","NombreDoc","true|false"]       | add_documento
                - RECDOC["ID_Doc","true|false"]                      | recibir_documento
                - VALDOC["ID_Doc","VALIDADO|OBSERVADO","Obs"]        | val_documento
                - SUBSANAR["CI","CodigoExp","ID_Doc|FORMULARIO","Nota"] | subsanar_publico

                [C. PAGOS Y RECIBOS (CONTROL SECUENCIAL ORDEN 1 -> ORDEN 2)]
                - LISORD["*" o "CodigoExp/CI/Orden"]                 | list_ordenes
                - INSORD["CodigoExp","1|2|Concepto","MontoMedOpc"]   | add_orden
                - ANUORD["NumeroOrden","Motivo"]                     | anular_orden
                - LISREC["*" o "filtro"]                             | list_recibos
                - INSREC["ORD-2026-001","REC-100","300","VALIDADO"]  | add_recibo
                - OBSREC["REC-100 o ORD-...","Motivo"]               | observar_recibo
                - VALREC["REC-100 o ORD-..."]                        | validar_recibo
                - CORREC["REC-100","NuevoRecibo","NuevoMonto"]       | corregir_recibo
                - SIMPAG["CI","CodigoExp","ORD-2026-001"]            | simular_pago

                [D. ARCHIVO FISICO, ALERTAS, SEMAFORO, BUSQUEDA Y CIERRE]
                - CONARC["*" o "CodigoExp/CI"]                       | get_archivo
                - SUGARC["CodigoExp_o_CI"]                           | sugerir_archivo
                - INSARC["CodigoExp","187-4","M","C-01"]             | add_archivo
                - MODARC["CodigoExp","Gabinete","Cajon","Pos"]       | update_archivo
                - LISPRE["*" o "PRESTADO"]                           | list_prestamos
                - INSPRE["CodigoExp","Solicitante","Motivo"]         | add_prestamo
                - DEVPRE["ID_Prestamo"]                              | devolver_prestamo
                - LISALE["*" o "CodigoExp"]                          | list_alertas
                - RESALE["ID_Alerta"]                                | resolver_alerta
                - SEGEXP["CodigoExp_o_CI"]                           | semaforo_expediente
                - CEREXP["CodigoExp_o_CI"]                           | cerrar_expediente
                - REAEXP["CodigoExp_o_CI","Motivo"]                  | reabrir_expediente
                - BUSCAR["CI, Nombre, CodigoExp u Orden"]            | search

                [E. SEGURIDAD (RBAC), AUDITORIA, VISITAS Y REPORTES]
                - LISROL["*"]                                        | list_roles
                - LISPERM["*" o "NombreRol"]                         | list_permisos
                - INSROL["NombreRol","Desc","permiso1,permiso2"]     | add_rol
                - MODROL["NombreRol","NombrePermiso","AGREGAR|QUITAR"] | asignar_permiso
                - LISUSU["*" o "CI/Rol"]                             | list_usuarios
                - INSUSU["CI","Nom","Ape","Email","Tel","Rol","Pwd"] | add_usuario
                - REGISTRARME["CI","Nom","Ape","Rol","Pwd"]          | registro
                - MODUSU["CI","Rol","true|false","Tel"]              | update_usuario
                - ESTUSU["CI","true|false"]                          | estado_usuario
                - MODPWD["CI","NuevoPassword"]                       | update_password
                - LISAUD["*" o "Accion/CI/EXITO|FALLO"]              | list_auditoria
                - LISVIS["*" o "pagina"]                             | list_visitas
                - REPFIN["*" o "Gestion","Carrera"]                  | reporte_financiero
                - REPACC["7"]                                        | reporte_accesos
                - REPORTE["*"] o REPORTE["I/2027","187-4","APROBADO"]| reporte_admision
                """;
    }
}
