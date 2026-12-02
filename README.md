# Sistema de Admisión y Registro Vía Mail — FICH UAGRM (INF513 - Grupo 03CC)

Proyecto 1 (Sistema vía Correo Electrónico por Sockets POP3/SMTP — Arquitectura *Email-Driven*) para la materia **INF513 - Tecnología Web**, implementado en **Java 17 + PostgreSQL** sobre el dominio completo del **Sistema Web de Admisión y Registro — FICH UAGRM** (`D:\proyecto evans\inf513-proyecto2`).

---

## Estructura del Proyecto

```text
inf513-proyecto1/
├── config.properties                         # Configuración de BD (local o Tecnoweb) y POP3/SMTP
├── lib/
│   └── postgresql-42.7.13.jar                # Driver JDBC oficial de PostgreSQL
├── docs/
│   ├── INFORME_PROYECTO1_ADMISION_FICH.docx  # Informe técnico Word (Capítulos 1 al 7 + UML)
│   ├── INFORME_PROYECTO1_ADMISION_FICH.md    # Informe técnico en Markdown
│   ├── COMANDOS_Y_CONSULTAS_MAIL.txt         # Catálogo completo de comandos (A–E)
│   └── img/                                  # Diagramas UML embebidos
└── src/
    ├── module-info.java
    ├── sockets/
    │   ├── Config.java                       # Carga config.properties / variables de entorno
    │   ├── ConexionBD.java                   # Conexión JDBC PostgreSQL y auditoría
    │   ├── ClientePOP.java                   # Cliente POP3 (puerto 110) con decodificación RFC 2047
    │   ├── ClienteSMTP.java                  # Cliente SMTP (puerto 25) con validación de códigos y UTF-8
    │   ├── Parser.java                       # Intérprete dual de comandos (TecnoWeb y snake_case) + HELP
    │   ├── Logger.java                       # Registro en access.log y error.log
    │   ├── MainDaemon.java                   # Servicio daemon (--once y --cli soportados)
    │   └── ConsoleRunner.java                # Modo consola local para pruebas sin correo
    └── dao/
        ├── CatalogoDAO.java                  # A: Carreras, gestiones, tipos de trámite y requisitos
        ├── PostulanteDAO.java                # B: Postulantes
        ├── ExpedienteDAO.java                # B/D: Expedientes, formalización, formularios, docs, alertas y cierre
        ├── PagoDAO.java                      # A/C: Conceptos, órdenes secuenciales (1->2), anulación y recibos
        ├── ArchivoDAO.java                   # D/E: Gabinetes, sugerencia automática, préstamos y reportes filtrados
        └── AdminDAO.java                     # E: Usuarios/Roles (RBAC), auditoría y visitas
```

---

## Diagrama de Flujo del Analizador de Correos (Email-Driven)

```mermaid
flowchart TD
    A[Cliente envía correo a grupo03cc@tecnoweb.org.bo] --> B[ClientePOP conecta puerto 110 y lee STAT/RETR]
    B --> C{Asunto válido / No es RE:?}
    C -- No --> D[Ignorar y marcar DELE]
    C -- Sí --> E[Parser decodifica UTF-8, comillas escapadas y extrae COMANDO]
    E --> F{Sintaxis y comando válidos?}
    F -- No --> G[Registrar error.log + tabla auditoria]
    G --> H[ClienteSMTP envía correo de Error]
    F -- Sí --> I[Ejecutar DAO con PreparedStatement en PostgreSQL]
    I --> J{Éxito transaccional?}
    J -- No --> G
    J -- Sí --> K[Registrar access.log + tabla auditoria]
    K --> L[ClienteSMTP valida códigos 250/354 y envía respuesta UTF-8]
    L --> M[DELE correo procesado y QUIT]
```

---

## Configuración (`config.properties`)

- **Base de datos local (`inf513-proyecto2`):**
  ```properties
  db.url=jdbc:postgresql://127.0.0.1:5432/admision_fich_local
  db.user=postgres
  db.pass=CAMBIAR_CONTRASENA_BD_LOCAL
  ```
- **Servidor oficial Tecnoweb (Grupo 03-CC):**
  ```properties
  db.url=jdbc:postgresql://db.tecnoweb.org.bo:5432/db_grupo03cc
  db.user=grupo03cc
  db.pass=CAMBIAR_CONTRASENA_BD
  ```

---

## Compilación y Ejecución

### Compilar
```powershell
$sources = Get-ChildItem -Path src -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName
javac -encoding UTF-8 -d bin -p lib\postgresql-42.7.13.jar $sources
```

### Ejecutar modo Daemon (POP3 + SMTP)
```powershell
java -p "bin;lib\postgresql-42.7.13.jar" -m INF513_Proyecto1_Grupo03CC/sockets.MainDaemon
```

### Ejecutar modo Consola Local (`--cli`) o pasada única (`--once`)
```powershell
java -p "bin;lib\postgresql-42.7.13.jar" -m INF513_Proyecto1_Grupo03CC/sockets.MainDaemon --cli
java -p "bin;lib\postgresql-42.7.13.jar" -m INF513_Proyecto1_Grupo03CC/sockets.MainDaemon --once
```

---

## Módulos Soportados Vía Mail (50+ Comandos en Formato A y Formato B)

Envíe `HELP` o `help` a `grupo03cc@tecnoweb.org.bo` para recibir la guía completa de los 5 bloques:
- **A. Catálogo Académico y Conceptos:** `LISCAR`, `INSCAR`, `MODCAR`, `DELCAR`, `LISGES`, `INSGES`, `MODGES`, `LISTRA`, `LISREQ`, `INSREQ`, `ASIGREQ`, `LISCON`, `INSCON`, `MODCON`.
- **B. Postulantes, Expedientes, Formularios y Documentos:** `LISPOST`, `INSPOST`, `MODPOST`, `LISEXP`, `CONEXP`, `INSEXP`, `FOREXP`, `MODEXP`, `MODFORM`, `VALFORM`, `LISDOC`, `INSDOC`, `VALDOC`.
- **C. Pagos y Recibos (Orden 1 → Orden 2):** `LISORD`, `INSORD`, `ANUORD`, `LISREC`, `INSREC`, `OBSREC`.
- **D. Archivo Físico, Alertas y Cierre:** `CONARC`, `SUGARC`, `INSARC`, `MODARC`, `LISPRE`, `INSPRE`, `DEVPRE`, `LISALE`, `RESALE`, `SEGEXP`, `CEREXP`, `REAEXP`.
- **E. Seguridad (RBAC), Auditoría, Visitas y Reportes:** `LISROL`, `LISUSU`, `INSUSU`, `MODUSU`, `LISAUD`, `LISVIS`, `REPORTE`.
