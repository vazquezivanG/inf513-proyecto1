# UNIVERSIDAD AUTÓNOMA “GABRIEL RENÉ MORENO”
## FACULTAD INTEGRAL DEL CHACO
### CARRERA: INGENIERÍA EN SISTEMAS

# SISTEMA DE INFORMACIÓN PARA LA GESTIÓN DE ADMISIONES, EXPEDIENTES Y REGISTRO DE POSTULANTES EN LA FACULTAD INTEGRAL DEL CHACO UBICADA EN LA CIUDAD DE CAMIRI
### PROYECTO VÍA MAIL PARA LA MATERIA DE TECNOLOGÍA WEB (INF513)

- **GRUPO:** `03-CC`
- **INTEGRANTES:** Celenia Millares Heredia · Anahi Yosselin Chura Velasco · Ivan Alen Vasquez Gutierrez
- **CORREO DEL SISTEMA:** `grupo03cc@tecnoweb.org.bo`
- **TUTOR:** MSc. Ing. Evans Balcázar Veizaga
- **LUGAR Y AÑO:** Camiri – Bolivia, 2026

---

## Índice de Contenido

- [Introducción](#introducción)
- [PARTE I: ASPECTOS GENERALES — CAPÍTULO 1: FUNDAMENTACIÓN METODOLÓGICA](#parte-i-aspectos-generales)
  - [1.1 Antecedentes](#11-antecedentes)
  - [1.1.1 Carreras y/o programas académicos](#111-carreras-yo-programas-académicos)
  - [1.2 Ubicación](#12-ubicación)
  - [1.3 Justificación](#13-justificación)
  - [1.4 Descripción del dominio de problema](#14-descripción-del-dominio-de-problema)
  - [1.5 Objetivos](#15-objetivos)
  - [1.6 Alcance](#16-alcance)
  - [1.7 Metodología](#17-metodología)
  - [1.8 Cronograma de actividades](#18-cronograma-de-actividades)
- [PARTE II: MARCO TEÓRICO](#parte-ii-marco-teórico)
  - [CAPÍTULO 2: SISTEMA DE CORREO](#capítulo-2-sistema-de-correo)
  - [CAPÍTULO 3: HERRAMIENTAS DE DESARROLLO Y BASES DE DATOS](#capítulo-3-herramientas-de-desarrollo-y-bases-de-datos)
- [PARTE III: DESARROLLO DEL PROYECTO](#parte-iii-desarrollo-del-proyecto)
  - [CAPÍTULO 4: CAPTURA DE REQUISITOS](#capítulo-4-captura-de-requisitos)
  - [CAPÍTULO 5: ANÁLISIS](#capítulo-5-análisis)
  - [CAPÍTULO 6: DISEÑO](#capítulo-6-diseño)
  - [CAPÍTULO 7: IMPLEMENTACIÓN](#capítulo-7-implementación)
- [Bibliografía](#bibliografía)

---

## Introducción

La gestión del proceso de admisión y registro de nuevos postulantes es una actividad estratégica para las instituciones de educación superior, ya que constituye el primer punto de contacto formal entre el estudiante y la universidad. Sin embargo, cuando el registro de postulantes, la verificación de requisitos documentales, la emisión de órdenes de pago y el archivo físico de carpetas se manejan mediante trámites manuales, planillas dispersas y consultas presenciales, se generan cuellos de botella en ventanilla, duplicidad de registros, demoras en la atención y dificultades para auditar el avance de cada expediente.

En la **Facultad Integral del Chaco (FICH)**, dependiente de la Universidad Autónoma “Gabriel René Moreno” (UAGRM) en la ciudad de Camiri, el proceso oficial de **Ingreso Libre Planificado** involucra múltiples carreras (semestralizadas y anualizadas), requisitos documentales específicos (como los diferenciados para la carrera de Medicina), validación de boletas o recibos de pago y la organización física de las carpetas en gabinetes de archivo.

Frente a esta necesidad, se desarrolla un **Sistema de Información vía Correo Electrónico para la Gestión de Admisiones, Expedientes y Registro de Postulantes (FICH – UAGRM)**, integrado directamente sobre el modelo de base de datos relacional en PostgreSQL del sistema web institucional (`admision_fich_local`). El sistema opera mediante un servicio daemon en Java utilizando sockets TCP directos sobre los protocolos **POP3** y **SMTP**, permitiendo consultar catálogos académicos, registrar postulantes y expedientes, validar documentos, emitir órdenes de pago, registrar recibos y controlar préstamos del archivo físico mediante comandos enviados en el asunto (`Subject`) de un correo electrónico.

---

# PARTE I: ASPECTOS GENERALES

## CAPÍTULO 1: FUNDAMENTACIÓN METODOLÓGICA

### 1.1 Antecedentes

Los orígenes de la actual Facultad Integral del Chaco se remontan a mediados de la década de 1960, época en la que Camiri vivía su auge petrolero. En ese contexto comenzó a funcionar la Escuela Industrial dentro del Instituto Politécnico de Camiri, reconocida oficialmente mediante la Resolución Ministerial N.º 2168 del 12 de agosto de 1969, bajo la supervisión del Instituto Comercial Arrieta y con subvención de Yacimientos Petrolíferos Fiscales Bolivianos (YPFB).

A inicios de 1971 se iniciaron los trámites para que el Instituto Politécnico de Camiri pasara a formar parte de la Universidad Autónoma “Gabriel René Moreno” (UAGRM). El Consejo Universitario aprobó esta anexión el 19 de abril de 1971, formalizándola mediante la Resolución Rectoral N.º 59/71 del 25 de abril de 1971 y ratificándola el 2 de junio de 1971. Posteriormente, mediante la Resolución del Ilustre Consejo Universitario N.º 019/83 del 29 de abril de 1983, se incorporó oficialmente al régimen académico, financiero y administrativo de la UAGRM.

Mediante la Resolución N.º 021/89 del 22 de marzo de 1989 pasó a denominarse Facultad Politécnica Camiri y, posteriormente, adoptó el nombre de **Facultad Integral del Chaco (FICH)**. Hoy representa a la UAGRM en todo el Chaco boliviano, consolidándose como el principal referente académico de la región.

#### 1.1.1 Carreras y/o programas académicos

De acuerdo con la oferta académica vigente registrada en el catálogo oficial del sistema (`FichRealDataSeeder`), la Facultad Integral del Chaco cuenta con **13 carreras** de pregrado bajo la modalidad de Ingreso Libre Planificado (8 semestralizadas y 5 anualizadas):

| N.º | Código-Plan | Carrera | Régimen | Cupo Referencial |
|---:|---|---|---|---:|
| 1 | `101-4` | Administración de Empresas | SEMESTRAL | 60 |
| 2 | `105-5` | Contaduría Pública | SEMESTRAL | 45 |
| 3 | `122-3` | Ingeniería Industrial | SEMESTRAL | 40 |
| 4 | `145-N` | Ciencias de la Educación | SEMESTRAL | 60 |
| 5 | `187-4` | Ingeniería de Sistemas | SEMESTRAL | 50 |
| 6 | `187-6` | Ingeniería Informática | SEMESTRAL | 45 |
| 7 | `234-6` | Ing. del Petróleo, Gas y Energía Renovable | SEMESTRAL | 35 |
| 8 | `238-1` | Ingeniería Socio Ambiental | SEMESTRAL | 30 |
| 9 | `129-1` | Medicina | ANUAL | 40 |
| 10 | `131-3` | Enfermería | ANUAL | 30 |
| 11 | `132-0` | Odontología | ANUAL | 25 |
| 12 | `157-1` | Derecho | ANUAL | 100 |
| 13 | `236-3` | Ingeniería en Agropecuaria | ANUAL | 30 |

### 1.2 Ubicación

La Facultad Integral del Chaco, dependiente de la Universidad Autónoma “Gabriel René Moreno” (UAGRM), está ubicada en la ciudad de **Camiri** (Av. Humberto Suárez Roca), Sexta Sección Municipal de la Provincia Cordillera del departamento de Santa Cruz, Bolivia.

### 1.3 Justificación

#### 1.3.1 Justificación administrativa

La atención en ventanilla de admisiones y registros exige consultar constantemente requisitos por carrera, verificar el estado de expedientes, validar documentos recibidos, emitir órdenes de pago y localizar carpetas físicas en gabinetes. Un sistema vía correo electrónico permite ejecutar consultas y operaciones transaccionales directamente contra la base de datos institucional sin requerir sesiones web continuas, agilizando las respuestas al personal administrativo y reduciendo errores de transcripción.

#### 1.3.2 Justificación institucional

La FICH requiere herramientas interoperables alineadas con su sistema web de Admisión y Registro (`inf513-proyecto2`). Al compartir exactamente la misma base de datos PostgreSQL (`postulantes`, `expedientes`, `documentos_recibidos`, `ordenes_pago`, `recibos`, `ubicaciones_archivo`, `auditoria`), cualquier operación realizada vía correo electrónico queda reflejada de forma inmediata, consistente y auditable en toda la institución.

#### 1.3.3 Justificación social

Los postulantes y operadores en localidades alejadas del Chaco boliviano suelen enfrentar limitaciones de conectividad o ancho de banda. El correo electrónico funciona de manera asíncrona y con un consumo mínimo de datos, democratizando el acceso a la consulta de requisitos, seguimiento de expedientes y gestión operativa de admisiones.

### 1.4 Descripción del dominio de problema

En el proceso de Ingreso Libre de la Facultad Integral del Chaco intervienen múltiples entidades interrelacionadas:
- Un **postulante** identificado por su Cédula de Identidad (`ci`) solicita admisión a una **carrera** y **gestión** bajo un **tipo de trámite** (`Ingreso Libre Planificado`), originando un **expediente** (`PRE-AAAA-XXX` o `EXP-AAAA-XXX`).
- Cada expediente genera un listado de **documentos recibidos** asociados a los **requisitos** obligatorios de su carrera, los cuales pasan por estados de verificación (`PENDIENTE`, `RECIBIDO`, `VALIDADO`, `OBSERVADO`), generando **alertas** cuando existen observaciones.
- Asimismo, se emiten **órdenes de pago** (`PENDIENTE`, `PAGADA`, `ANULADA`) con su detalle de **conceptos de pago** (Aporte Facultativo, Matrícula) respaldadas por **recibos**.
- Finalmente, cada carpeta física se resguarda en una **ubicación de archivo** (`gabinete`, `cajon`, `posicion`) sujeta a control de **préstamos** y devoluciones.

#### Formulación del Problema

¿De qué manera un sistema de información basado en correo electrónico (POP3/SMTP) integrado al esquema relacional de Admisión y Registro de la FICH puede optimizar la consulta, trazabilidad y gestión operativa de postulantes, expedientes, pagos y archivo físico?

### 1.5 Objetivos

#### 1.5.1 Objetivo general

Desarrollar un sistema de información mediante correo electrónico en Java (sockets POP3/SMTP y JDBC PostgreSQL) para la gestión integral de admisiones, expedientes, pagos y archivo físico de la Facultad Integral del Chaco (FICH – UAGRM).

#### 1.5.2 Objetivos específicos

1. Analizar el flujo operativo y el modelo relacional del Sistema de Admisión y Registro de la FICH (`inf513-proyecto2`), identificando sus actores, tablas y reglas de negocio.
2. Definir los requerimientos funcionales y comandos de correo electrónico (soportando sintaxis TecnoWeb `COMANDO["..."]` y sintaxis `snake_case`) distribuidos en cuatro módulos.
3. Diseñar la arquitectura del sistema vía mail bajo la metodología PUDS y diagramas UML (casos de uso, paquetes, colaboración, secuencia y modelo de datos).
4. Implementar el servicio daemon en Java 17 con cliente POP3, cliente SMTP UTF-8, intérprete dual de comandos (`Parser`) y capa de acceso a datos (`DAO`) con transacciones PostgreSQL y auditoría.
5. Verificar el funcionamiento de los comandos mediante pruebas reales contra la base de datos `admision_fich_local` y modo consola local.

### 1.6 Alcance

El sistema está estructurado en **cinco bloques funcionales** que cubren por correo electrónico (`Subject`) toda la operación del sistema web `inf513-proyecto2`:

#### 1.6.1 Módulo A: Catálogo Académico y Conceptos (`CatalogoDAO`, `PagoDAO`)
Permite consultar y administrar la configuración académica vigente de la facultad:
- **Carreras** (`LISCAR`, `INSCAR`, `MODCAR`, `DELCAR`): listar, crear, actualizar y desactivar/eliminar carreras.
- **Gestiones** (`LISGES`, `INSGES`, `MODGES`): listar, registrar y actualizar periodos académicos.
- **Tipos de trámite y Requisitos** (`LISTRA`, `LISREQ`, `INSREQ`, `ASIGREQ`): consultar modalidades y administrar requisitos por carrera (`carrera_requisito`).
- **Conceptos de pago** (`LISCON`, `INSCON`, `MODCON`): listar, crear y editar aranceles vigentes (`Aporte Facultativo`, `Matrícula`).

#### 1.6.2 Módulo B: Postulantes, Expedientes, Formularios y Documentos (`PostulanteDAO`, `ExpedienteDAO`)
Gestiona el ciclo completo de admisión desde el pre-registro hasta la revisión documental:
- **Postulantes** (`LISPOST`, `INSPOST`, `MODPOST`): registro, búsqueda por CI/nombre y actualización de datos de contacto.
- **Expedientes y Formalización** (`LISEXP`, `CONEXP`, `INSEXP`, `FOREXP`, `MODEXP`): creación transaccional, formalización `PRE-...` → `EXP-...` con `requisitos_snapshot` y asignación opcional de gabinete, y cambio de estado.
- **Formularios UAGRM y Documentos** (`MODFORM`, `VALFORM`, `LISDOC`, `INSDOC`, `VALDOC`): edición de `formularios.datos_json`, aprobación/observación de ficha, anexión de documentos adicionales y validación documental.

#### 1.6.3 Módulo C: Pagos y Recibos (`PagoDAO`)
Administra el control económico secuencial de los trámites de admisión:
- **Órdenes de pago** (`LISORD`, `INSORD`, `ANUORD`): emisión correlativa (`OP-AAAA-XXXX`) con validación secuencial **Orden 1 → Orden 2** (impide emitir Orden 2 sin Orden 1 pagada y validada) y anulación con motivo.
- **Recibos** (`LISREC`, `INSREC`, `OBSREC`): registro/validación de recibos y observación con generación de alerta.

#### 1.6.4 Módulo D: Archivo Físico, Alertas y Cierre (`ArchivoDAO`, `ExpedienteDAO`)
Controla la custodia física de carpetas, alertas y el semáforo de 6 condiciones:
- **Archivo físico por gabinetes** (`CONARC`, `SUGARC`, `INSARC`, `MODARC`): consulta, cálculo automático de sugerencia de gabinete/letra/posición libre, asignación y reubicación.
- **Préstamos y Alertas** (`LISPRE`, `INSPRE`, `DEVPRE`, `LISALE`, `RESALE`): control de préstamos/devoluciones y resolución de alertas administrativas.
- **Semáforo, Cierre y Reapertura** (`SEGEXP`, `CEREXP`, `REAEXP`): evaluación de las 6 condiciones para cerrar a `LISTO_REGISTRO` y reapertura motivada.

#### 1.6.5 Módulo E: Seguridad (RBAC), Auditoría, Visitas y Reportes (`AdminDAO`, `ArchivoDAO`)
- **Usuarios y Roles RBAC** (`LISROL`, `LISUSU`, `INSUSU`, `MODUSU`): gestión de usuarios administrativos y roles.
- **Auditoría, Visitas y Reportes Filtrados** (`LISAUD`, `LISVIS`, `REPORTE`): consulta de bitácora, visitas del portal web y reportes filtrados por gestión, carrera y estado.

### 1.7 Metodología

Se empleó el **Proceso Unificado de Desarrollo de Software (PUDS)**, marco iterativo e incremental centrado en la arquitectura, dirigido por casos de uso y modelado mediante **UML** (Jacobson, Booch y Rumbaugh, 1999). Cada iteración permitió alinear los comandos vía mail con las reglas reales del sistema web de Admisión y Registro.

### 1.8 Cronograma de actividades

| Fase PUDS | Actividades Principales | Semanas |
|---|---|---|
| **Inicio** | Análisis del dominio FICH, revisión de esquema de `inf513-proyecto2` y definición de comandos. | Semanas 1 – 2 |
| **Elaboración** | Especificación de requerimientos, casos de uso, arquitectura modular y diagramas UML. | Semanas 3 – 4 |
| **Construcción** | Implementación de sockets POP3/SMTP, `Parser` dual, 5 clases `DAO`, `Config` y auditoría. | Semanas 5 – 7 |
| **Transición** | Compilación en Java 17, pruebas locales contra `admision_fich_local`, documentación final. | Semana 8 |

---

# PARTE II: MARCO TEÓRICO

## CAPÍTULO 2: SISTEMA DE CORREO

### 2.1 Correo Electrónico

El correo electrónico es un servicio de red que permite enviar y recibir mensajes entre usuarios a través de Internet mediante casillas electrónicas. En el contexto de sistemas de información institucionales, permite implementar interfaces orientadas a comandos sin requerir navegador web ni formularios gráficos continuos.

#### 2.1.1 Funcionamiento del correo electrónico

El flujo de mensajería involucra tres componentes:
- **MUA (Mail User Agent):** cliente empleado por el usuario (Thunderbird, Gmail, Outlook o un cliente programático).
- **MTA (Mail Transfer Agent):** servidor encargado de enrutar y transferir mensajes entre dominios mediante **SMTP** (`mail.tecnoweb.org.bo`).
- **MDA (Mail Delivery Agent):** almacena los mensajes entrantes en el buzón del destinatario para su posterior recuperación vía **POP3** o **IMAP**.

### 2.2 Protocolo SMTP

**SMTP (Simple Mail Transfer Protocol)** es el estándar de Internet para el envío de correo electrónico sobre TCP (puerto **25**).

#### 2.2.1 Comunicación SMTP

El cliente Java (`ClienteSMTP`) abre un socket TCP al puerto 25 y dialoga con comandos ASCII (`HELO`, `MAIL FROM:<emisor>`, `RCPT TO:<receptor>`, `DATA`, cuerpo del mensaje terminado en `\r\n.\r\n`, y `QUIT`), verificando los códigos de estado del servidor.

### 2.3 MIME

**MIME (Multipurpose Internet Mail Extensions)** extiende el formato básico de correo ASCII de 7 bits para soportar codificaciones internacionales como **UTF-8** (`MIME-Version: 1.0`, `Content-Type: text/plain; charset=UTF-8`) y codificación de cabeceras **RFC 2047** (`=?UTF-8?B?...?=` / `=?UTF-8?Q?...?=`), permitiendo que tildes y caracteres propios del español se envíen y lean correctamente.

### 2.4 POP3

**POP3 (Post Office Protocol v3)** opera sobre TCP (puerto **110**) y permite al daemon (`ClientePOP`) conectarse periódicamente, autenticarse (`USER`, `PASS`), consultar el total de mensajes (`STAT`), descargar cada correo (`RETR n`), procesarlo, eliminarlo (`DELE n`) para evitar reprocesamiento y cerrar la sesión (`QUIT`).

### 2.5 Sendmail y Servidor TecnoWeb

En entornos UNIX/Linux institucionales como el servidor `mail.tecnoweb.org.bo`, el agente de transporte gestiona las colas de entrega y buzones de cada grupo (`grupo03cc@tecnoweb.org.bo`), permitiendo que el daemon Java consulte e interactúe de forma continua mediante sockets estándar.

---

## CAPÍTULO 3: HERRAMIENTAS DE DESARROLLO Y BASES DE DATOS

### 3.1 Herramientas de desarrollo y Bases de Datos

- **Java 17 (OpenJDK 17.0.20.1):** Lenguaje orientado a objetos utilizado para implementar los sockets TCP, el daemon de procesamiento, el intérprete de comandos y la lógica transaccional JDBC.
- **PostgreSQL 16:** Sistema gestor de bases de datos relacional-objeto encargado de almacenar de forma íntegra las tablas con claves primarias UUID (`gen_random_uuid()`), claves foráneas y restricciones `CHECK`.
- **PostgreSQL JDBC Driver (`postgresql-42.7.13.jar`):** Controlador oficial para la comunicación segura entre Java y PostgreSQL mediante `PreparedStatement` y control de transacciones (`setAutoCommit(false)`, `commit()`, `rollback()`).
- **PgAdmin / IDE (Eclipse / IntelliJ):** Herramientas de administración de esquemas SQL y entorno de desarrollo Java.

### 3.2 Metodología de Desarrollo

#### 3.2.1 Proceso Unificado del Desarrollo de Software (PUDS)

Organiza el desarrollo en cuatro fases secuenciales con iteraciones incrementales:
1. **Fase de Inicio:** Definición de visión, alcance y viabilidad técnica sobre el dominio de Admisión y Registro.
2. **Fase de Elaboración:** Especificación de casos de uso, diseño arquitectónico en 4 paquetes y validación de dependencias.
3. **Fase de Construcción:** Codificación modular de las capas de transporte (`sockets`) y persistencia (`dao`).
4. **Fase de Transición:** Pruebas integrales de comandos, manejo de excepciones y entrega documental.

#### 3.2.2 Lenguaje Unificado de Modelado (UML)

Se utilizan diagramas **estructurales** (paquetes, clases de dominio y base de datos) y de **comportamiento** (casos de uso, colaboración y secuencia) para documentar tanto la vista estática como la interacción dinámica entre objetos.

---

# PARTE III: DESARROLLO DEL PROYECTO

## CAPÍTULO 4: CAPTURA DE REQUISITOS

### 4.1 Introducción

En este capítulo se especifican los requerimientos funcionales del sistema vía mail, asegurando cobertura completa sobre los cuatro módulos del proceso de Admisión y Registro de la FICH.

#### 4.1.1 Lista de requerimientos

| Nro. | Nombre | Descripción | Comandos (`Formato A` / `Formato B`) | Estado | Prioridad |
|---|---|---|---|---|---|
| R1 | Consultar Ayuda | Envía al usuario la guía de sintaxis y comandos disponibles. | `HELP` / `help` | Incorporado | Alta |
| R2 | Listar Carreras | Lista las carreras activas de la FICH con código-plan, régimen y cupo. | `LISCAR["*"]` / `list_carreras` | Incorporado | Alta |
| R3 | Listar Gestiones | Muestra las gestiones académicas registradas y cuál está activa. | `LISGES["*"]` / `list_gestiones` | Incorporado | Media |
| R4 | Listar Tipos de Trámite | Muestra las modalidades de trámite habilitadas. | `LISTRA["*"]` / `list_tipos_tramite` | Incorporado | Media |
| R5 | Listar Requisitos | Muestra los requisitos generales o filtrados por código-plan de carrera. | `LISREQ["187-4"]` / `list_requisitos` | Incorporado | Alta |
| R6 | Listar Postulantes | Lista o filtra postulantes por CI, nombres o apellidos. | `LISPOST["*"]` / `list_postulantes` | Incorporado | Alta |
| R7 | Registrar Postulante | Registra un nuevo postulante validando CI único. | `INSPOST[...]` / `add_postulante` | Incorporado | Alta |
| R8 | Modificar Postulante | Actualiza correo, teléfono y colegio de un postulante por CI. | `MODPOST[...]` / `update_postulante` | Incorporado | Media |
| R9 | Listar Expedientes | Lista expedientes filtrando por estado, origen, CI o carrera. | `LISEXP["*"]` / `list_expedientes` | Incorporado | Alta |
| R10 | Consultar Expediente | Muestra detalle integral del expediente, documentos, pagos y archivo. | `CONEXP["CI"]` / `get_expediente` | Incorporado | Alta |
| R11 | Registrar Expediente | Crea expediente correlativo, formulario inicial y documentos requeridos. | `INSEXP[...]` / `add_expediente` | Incorporado | Alta |
| R12 | Actualizar Estado Exp. | Cambia el estado (`PRE_REGISTRADO`, `OBSERVADO`, `APROBADO`, `LISTO_REGISTRO`). | `MODEXP[...]` / `update_expediente` | Incorporado | Alta |
| R13 | Listar Documentos | Lista los documentos y estado de validación de un expediente. | `LISDOC["Cod"]` / `list_documentos` | Incorporado | Alta |
| R14 | Validar/Observar Doc. | Actualiza estado documental y genera alerta si es observado. | `VALDOC[...]` / `val_documento` | Incorporado | Alta |
| R15 | Listar Alertas | Consulta alertas abiertas o por expediente. | `LISALE["*"]` / `list_alertas` | Incorporado | Media |
| R16 | Listar Conceptos Pago | Lista conceptos de pago activos (`Aporte Facultativo`, `Matrícula`). | `LISCON["*"]` / `list_conceptos` | Incorporado | Media |
| R17 | Listar Órdenes de Pago | Consulta órdenes emitidas y su estado (`PENDIENTE`, `PAGADA`, `ANULADA`). | `LISORD["*"]` / `list_ordenes` | Incorporado | Alta |
| R18 | Generar Orden de Pago | Emite orden correlativa `OP-AAAA-XXXX` y su detalle de concepto. | `INSORD[...]` / `add_orden` | Incorporado | Alta |
| R19 | Listar Recibos | Consulta recibos registrados y su vinculación con órdenes. | `LISREC["*"]` / `list_recibos` | Incorporado | Media |
| R20 | Registrar Recibo | Registra recibo validado y marca la orden asociada como `PAGADA`. | `INSREC[...]` / `add_recibo` | Incorporado | Alta |
| R21 | Consultar Archivo | Consulta ubicación física (gabinete, cajón, posición) de expedientes. | `CONARC["*"]` / `get_archivo` | Incorporado | Media |
| R22 | Asignar Ubicación | Registra o actualiza ubicación en gabinete sin colisiones. | `INSARC[...]` / `add_archivo` | Incorporado | Media |
| R23 | Listar Préstamos | Lista préstamos de carpetas físicas (`PRESTADO` / `DEVUELTO`). | `LISPRE["*"]` / `list_prestamos` | Incorporado | Media |
| R24 | Registrar Préstamo | Registra salida de carpeta cambiando su estado en archivo a `PRESTADO`. | `INSPRE[...]` / `add_prestamo` | Incorporado | Media |
| R25 | Registrar Devolución | Registra retorno de carpeta devolviendo estado `EN_ARCHIVO`. | `DEVPRE["ID"]` / `devolver_prestamo` | Incorporado | Media |
| R26 | Generar Reporte Filtrado | Devuelve estadísticas globales o filtradas por gestión, carrera y estado. | `REPORTE[...]` / `reporte_admision` | Incorporado | Media |
| R27 | CRUD Carreras y Gestiones | Crea, modifica y desactiva/elimina carreras y gestiones académicas. | `INSCAR`, `MODCAR`, `DELCAR`, `INSGES`, `MODGES` | Incorporado | Alta |
| R28 | CRUD Requisitos y Conceptos | Crea requisitos, los vincula a carreras y administra conceptos de pago. | `INSREQ`, `ASIGREQ`, `INSCON`, `MODCON` | Incorporado | Media |
| R29 | Formalizar Pre-Registro | Convierte `PRE-...` en `EXP-...`, guarda snapshot y asigna gabinete. | `FOREXP[...]` / `formalizar_expediente` | Incorporado | Alta |
| R30 | Editar y Validar Formulario | Actualiza `formularios.datos_json` y aprueba u observa la ficha UAGRM. | `MODFORM`, `VALFORM` | Incorporado | Alta |
| R31 | Documento Adicional | Anexa un documento adicional fuera de la lista estándar de la carrera. | `INSDOC[...]` / `add_documento` | Incorporado | Media |
| R32 | Control Secuencial Pagos | Bloquea emisión de Orden 2 sin Orden 1 pagada y validada; anula/observa. | `INSORD`, `ANUORD`, `OBSREC` | Incorporado | Alta |
| R33 | Sugerencia y Reubicación | Calcula próxima ubicación libre en gabinete y permite reubicar carpeta. | `SUGARC`, `MODARC` | Incorporado | Media |
| R34 | Resolver Alerta | Marca una alerta administrativa abierta como `RESUELTA`. | `RESALE["ID"]` / `resolver_alerta` | Incorporado | Media |
| R35 | Semáforo y Cierre/Reapertura | Evalúa 6 condiciones de cierre para pasar a `LISTO_REGISTRO` o reabrir. | `SEGEXP`, `CEREXP`, `REAEXP` | Incorporado | Alta |
| R36 | Usuarios y Roles (RBAC) | Lista roles y crea/edita usuarios administrativos del sistema. | `LISROL`, `LISUSU`, `INSUSU`, `MODUSU` | Incorporado | Alta |
| R37 | Auditoría y Visitas | Consulta la bitácora de seguridad y estadísticas de visitas web. | `LISAUD`, `LISVIS` | Incorporado | Media |

---

### 4.2 Modelo de Dominio Inicial

```mermaid
classDiagram
    class Usuario {
        +UUID id_usuario
        +String nombres
        +String ci
        +String email
    }
    class Rol {
        +UUID id_rol
        +String nombre
    }
    class Postulante {
        +UUID id_postulante
        +String ci
        +String nombres
        +String apellidos
    }
    class Carrera {
        +UUID id_carrera
        +String codigo
        +String plan
        +String nombre
    }
    class Gestion {
        +UUID id_gestion
        +String nombre
        +Boolean activa
    }
    class Expediente {
        +UUID id_expediente
        +String codigo_expediente
        +String codigo_preregistro
        +String origen
        +String estado
    }
    class DocumentoRecibido {
        +UUID id_documento
        +Boolean recibido_fisico
        +String estado
    }
    class OrdenPago {
        +UUID id_orden_pago
        +String numero_orden
        +Decimal monto_total
        +String estado
    }
    class Recibo {
        +UUID id_recibo
        +String numero_recibo
        +Decimal monto
        +String estado
    }
    class UbicacionArchivo {
        +UUID id_ubicacion
        +String gabinete
        +String cajon
        +String posicion
        +String estado
    }

    Usuario "n" --> "1" Rol
    Postulante "1" --> "n" Expediente
    Expediente "n" --> "1" Carrera
    Expediente "n" --> "1" Gestion
    Expediente "1" --> "n" DocumentoRecibido
    Expediente "1" --> "n" OrdenPago
    OrdenPago "1" --> "0..1" Recibo
    Expediente "1" --> "0..1" UbicacionArchivo
```

#### 4.2.1 Especificación de Casos de Uso

##### CU-01: Consultar Catálogo Académico
| Campo | Descripción |
|---|---|
| **Nombre del caso de uso** | Consultar Catálogo Académico |
| **Actor** | Usuario / Postulante / Operador |
| **Objetivo del actor** | Consultar carreras activas, gestiones vigentes, tipos de trámite y requisitos por carrera. |
| **Postcondiciones** | El sistema devuelve por correo electrónico la lista actualizada desde PostgreSQL. |
| **Flujo principal** | 1. El usuario envía `HELP` para conocer comandos.<br>2. Envía `LISCAR["*"]` (`list_carreras`), `LISGES["*"]` (`list_gestiones`), `LISTRA["*"]` (`list_tipos_tramite`) o `LISREQ["187-4"]` (`list_requisitos`).<br>3. El `Parser` valida la sintaxis y delega a `CatalogoDAO`.<br>4. Se responde vía SMTP con el listado obtenido. |
| **Excepciones** | Parámetros excesivos, comando desconocido o error de conexión a base de datos. |

##### CU-02: Gestionar Postulantes
| Campo | Descripción |
|---|---|
| **Nombre del caso de uso** | Gestionar Postulantes |
| **Actor** | Usuario / Operador de Ventanilla |
| **Objetivo del actor** | Registrar, consultar y actualizar datos de postulantes en el sistema. |
| **Postcondiciones** | El registro o actualización queda persistido en la tabla `postulantes` y registrado en `auditoria`. |
| **Flujo principal** | **Listar:** envía `LISPOST["*"]` o `list_postulantes`.<br>**Registrar:** envía `INSPOST["CI","Nombres","Apellidos","Email","Telefono","Colegio"]` o `add_postulante`. El sistema valida campos obligatorios y unicidad del CI.<br>**Modificar:** envía `MODPOST["CI","Email","Telefono","Colegio"]` o `update_postulante`. El sistema actualiza los campos no vacíos. |
| **Excepciones** | Cantidad incorrecta de parámetros, CI duplicado (`SQLState 23505`), CI inexistente en modificación. |

##### CU-03: Gestionar Expedientes y Pre-Registros
| Campo | Descripción |
|---|---|
| **Nombre del caso de uso** | Gestionar Expedientes y Pre-Registros |
| **Actor** | Usuario / Operador de Ventanilla |
| **Objetivo del actor** | Crear expedientes vinculados a postulante, carrera y gestión; consultar seguimiento y actualizar estado. |
| **Postcondiciones** | Se insertan registros en `expedientes`, `formularios` y `documentos_recibidos` dentro de una transacción atómica. |
| **Flujo principal** | **Listar:** `LISEXP["*"]` (`list_expedientes`).<br>**Consultar:** `CONEXP["CI o Codigo"]` (`get_expediente`) retorna datos del postulante, carrera, conteo de documentos, órdenes y ubicación.<br>**Registrar:** `INSEXP["CI","187-4","I/2027","VENTANILLA"]` (`add_expediente`) genera código correlativo `EXP-AAAA-XXX` (o `PRE-AAAA-XXX` si `WEB`) y pobla los requisitos.<br>**Modificar estado:** `MODEXP["EXP-2026-001","APROBADO"]` (`update_expediente`). |
| **Excepciones** | Postulante inexistente, carrera ambigua o inactiva, estado fuera de catálogo (`PRE_REGISTRADO`, `OBSERVADO`, `APROBADO`, `LISTO_REGISTRO`). |

##### CU-04: Gestionar Documentos y Alertas
| Campo | Descripción |
|---|---|
| **Nombre del caso de uso** | Gestionar Documentos y Alertas |
| **Actor** | Usuario / Encargado de Revisión |
| **Objetivo del actor** | Consultar los requisitos de un expediente, validar u observar documentos y revisar alertas abiertas. |
| **Postcondiciones** | Se actualiza `documentos_recibidos` y, en caso de observación, se inserta una alerta en `alertas`. |
| **Flujo principal** | 1. El usuario envía `LISDOC["EXP-2027-9002"]` (`list_documentos`) para obtener los UUID de documentos.<br>2. Envía `VALDOC["<uuid>","VALIDADO","OK"]` o `VALDOC["<uuid>","OBSERVADO","Copia ilegible"]` (`val_documento`).<br>3. Puede consultar alertas con `LISALE["*"]` (`list_alertas`). |
| **Excepciones** | UUID inválido, estado documental no permitido, observación vacía cuando el estado es `OBSERVADO`. |

##### CU-05: Gestionar Órdenes de Pago y Recibos
| Campo | Descripción |
|---|---|
| **Nombre del caso de uso** | Gestionar Órdenes de Pago y Recibos |
| **Actor** | Usuario / Apoyo Técnico |
| **Objetivo del actor** | Consultar conceptos arancelarios, emitir órdenes de pago secuenciales y registrar recibos de pago. |
| **Postcondiciones** | Se crea la orden `OP-AAAA-XXXX` en `ordenes_pago` + `detalle_orden_pago`; al registrar recibo válido, la orden pasa a `PAGADA`. |
| **Flujo principal** | 1. Consultar conceptos: `LISCON["*"]` (`list_conceptos`).<br>2. Emitir orden: `INSORD["EXP-2027-9001","Aporte Facultativo"]` (`add_orden`).<br>3. Consultar órdenes: `LISORD["*"]` (`list_ordenes`).<br>4. Registrar recibo: `INSREC["OP-2026-0001","REC-001","300"]` (`add_recibo`).<br>5. Listar recibos: `LISREC["*"]` (`list_recibos`). |
| **Excepciones** | Expediente o concepto inexistente, orden ya pagada o anulada, número de recibo duplicado, monto <= 0. |

##### CU-06: Gestionar Archivo Físico y Reportes
| Campo | Descripción |
|---|---|
| **Nombre del caso de uso** | Gestionar Archivo Físico y Reportes |
| **Actor** | Usuario / Encargado de Archivo |
| **Objetivo del actor** | Asignar ubicación física por gabinete/cajón/posición, registrar préstamos/devoluciones de carpetas y generar reportes globales. |
| **Postcondiciones** | Se actualiza `ubicaciones_archivo` y `prestamos_expediente` manteniendo consistencia entre ambos estados (`EN_ARCHIVO` / `PRESTADO`). |
| **Flujo principal** | 1. Asignar ubicación: `INSARC["EXP-2027-9001","187-4","Letra A","Carp-01"]` (`add_archivo`).<br>2. Consultar archivo: `CONARC["*"]` (`get_archivo`).<br>3. Prestar carpeta: `INSPRE["EXP-2027-9001","Secretaria","Revision"]` (`add_prestamo`).<br>4. Devolver carpeta: `DEVPRE["<uuid_prestamo>"]` (`devolver_prestamo`).<br>5. Reporte: `REPORTE["*"]` (`reporte_admision`). |
| **Excepciones** | Ubicación física ocupada por otro expediente, préstamo de carpeta sin ubicación o ya prestada, UUID de préstamo inválido. |

#### 4.2.2 Diagrama de Casos de Uso

```mermaid
flowchart LR
    U((Usuario / Operador))

    subgraph Sistema_Via_Mail["Sistema Vía Mail - Admisión y Registro FICH"]
        UC0[Consultar Ayuda HELP]
        UC1[Consultar Catálogo Académico]
        UC2[Gestionar Postulantes]
        UC3[Gestionar Expedientes]
        UC4[Validar Documentos y Alertas]
        UC5[Gestionar Órdenes y Recibos]
        UC6[Gestionar Archivo Físico]
        UC7[Generar Reporte General]
    end

    U --- UC0
    U --- UC1
    U --- UC2
    U --- UC3
    U --- UC4
    U --- UC5
    U --- UC6
    U --- UC7
```

---

## CAPÍTULO 5: ANÁLISIS

### 5.1 Análisis de la arquitectura

Durante la fase de análisis se identificaron cuatro subsistemas funcionales equivalentes a los paquetes del dominio de Admisión y Registro, coordinados por el núcleo de comunicación por correo electrónico (`ClientePOP`, `Parser`, `ClienteSMTP`, `ConexionBD`).

#### 5.1.1 Identificación de paquetes o módulos del sistema

```mermaid
flowchart TB
    subgraph Nucleo["Núcleo de Transporte e Intérprete (paquete sockets)"]
        POP[ClientePOP]
        PAR[Parser / CommandProcessor]
        SMTP[ClienteSMTP]
        BD[ConexionBD]
    end

    subgraph M1["Módulo de Catálogo Académico"]
        DAO1[CatalogoDAO]
    end
    subgraph M2["Módulo de Postulantes y Expedientes"]
        DAO2[PostulanteDAO]
        DAO3[ExpedienteDAO]
    end
    subgraph M3["Módulo de Pagos y Recibos"]
        DAO4[PagoDAO]
    end
    subgraph M4["Módulo de Archivo Físico y Reportes"]
        DAO5[ArchivoDAO]
    end

    POP --> PAR
    PAR --> SMTP
    PAR --> M1
    PAR --> M2
    PAR --> M3
    PAR --> M4
    M3 -.-> M2
    M4 -.-> M2
    M1 --> BD
    M2 --> BD
    M3 --> BD
    M4 --> BD
```

### 5.2 Realización de los casos de uso – Análisis

Siguiendo el enfoque **ECB (Entity–Control–Boundary)** de PUDS:
- **Clase de Interfaz (Boundary):** `CorreoElectronico` (cliente de correo del usuario que envía el asunto y recibe la respuesta).
- **Clases de Control:** `ClientePOP`, `Parser`, `CatalogoDAO`, `PostulanteDAO`, `ExpedienteDAO`, `PagoDAO`, `ArchivoDAO`, `ClienteSMTP`.
- **Clases de Entidad:** `Pop` (servidor POP3 puerto 110), `Smtp` (servidor SMTP puerto 25), `ConexionBD` (PostgreSQL).

### 5.3 Análisis de Casos de Uso (Colaboración)

El flujo de colaboración común para cualquier operación (ej. `Gestionar Expedientes`, `Gestionar Postulantes`, `Gestionar Pagos`, `Gestionar Archivo`) sigue la cadena:
1. `Usuario` → `CorreoElectronico`: envía correo con asunto (ej. `INSEXP["99990075","187-4"]` o `add_expediente`).
2. `ClientePOP` ↔ `Pop`: consulta buzón (`STAT`, `RETR`, `DELE`) y extrae `From` y `Subject`.
3. `ClientePOP` → `Parser`: invoca `procesarComando(subject, from)`.
4. `Parser` → `*DAO` ↔ `ConexionBD`: ejecuta consultas/transacciones en PostgreSQL y registra en `auditoria`.
5. `ClientePOP` → `ClienteSMTP` ↔ `Smtp`: envía correo de respuesta `RE: <subject>` en UTF-8 hacia el remitente.

---

## CAPÍTULO 6: DISEÑO

### 6.1 Diseño Procedimental

#### 6.1.1 Diagramas de Secuencia

##### Secuencia: Consultar Catálogo y Postulantes (`LISCAR` / `LISPOST`)
```mermaid
sequenceDiagram
    actor Usuario
    participant Mail as CorreoElectronico
    participant POP as ClientePOP
    participant PopSrv as Servidor POP3
    participant Parser as Parser
    participant DAO as CatalogoDAO / PostulanteDAO
    participant DB as PostgreSQL
    participant SMTP as ClienteSMTP

    Usuario->>Mail: Enviar correo asunto LISCAR["*"]
    POP->>PopSrv: USER / PASS / STAT / RETR
    PopSrv-->>POP: Contenido del correo (From, Subject)
    POP->>Parser: procesarComando(subject, from)
    Parser->>DAO: listarCarreras()
    DAO->>DB: SELECT codigo, plan, nombre, tipo, cupo FROM carreras...
    DB-->>DAO: ResultSet
    DAO-->>Parser: Listado formateado
    Parser->>DB: INSERT INTO auditoria(...)
    Parser-->>POP: Respuesta texto
    POP->>SMTP: enviar(from, "RE: " + subject, respuesta)
    SMTP-->>Mail: Entrega correo de respuesta UTF-8
    POP->>PopSrv: DELE n / QUIT
```

##### Secuencia: Registrar Expediente y Poblar Requisitos (`INSEXP` / `add_expediente`)
```mermaid
sequenceDiagram
    actor Operador
    participant POP as ClientePOP
    participant Parser as Parser
    participant ExpDAO as ExpedienteDAO
    participant DB as PostgreSQL
    participant SMTP as ClienteSMTP

    Operador->>POP: Correo asunto INSEXP["99990071","187-4","I/2027","VENTANILLA"]
    POP->>Parser: procesarComando(subject, from)
    Parser->>ExpDAO: registrarExpediente(...)
    ExpDAO->>DB: BEGIN TRANSACTION
    ExpDAO->>DB: SELECT id_postulante WHERE ci = ?
    ExpDAO->>DB: SELECT id_carrera WHERE codigo-plan = ?
    ExpDAO->>DB: SELECT id_gestion, id_tipo_tramite
    ExpDAO->>DB: INSERT INTO expedientes (PRE/EXP correlativo)
    ExpDAO->>DB: INSERT INTO formularios
    ExpDAO->>DB: INSERT INTO documentos_recibidos (carrera_requisito)
    ExpDAO->>DB: COMMIT
    ExpDAO-->>Parser: "Exito: Expediente EXP-2026-001 creado..."
    Parser-->>POP: Mensaje de confirmación
    POP->>SMTP: enviar(from, "RE: ...", respuesta)
```

##### Secuencia: Emitir Orden de Pago y Registrar Recibo (`INSORD` / `INSREC`)
```mermaid
sequenceDiagram
    actor Operador
    participant Parser as Parser
    participant PagoDAO as PagoDAO
    participant DB as PostgreSQL
    participant SMTP as ClienteSMTP

    Operador->>Parser: INSORD["EXP-2027-9001","Aporte Facultativo"]
    Parser->>PagoDAO: generarOrden(...)
    PagoDAO->>DB: BEGIN / LOCK secuencias_ordenes_pago / INSERT ordenes_pago + detalle_orden_pago / COMMIT
    PagoDAO-->>SMTP: "Exito: Orden OP-2026-0001 (Bs. 300.00)"

    Operador->>Parser: INSREC["OP-2026-0001","REC-105","300"]
    Parser->>PagoDAO: registrarRecibo(...)
    PagoDAO->>DB: BEGIN / SELECT orden FOR UPDATE / INSERT recibos (VALIDADO) / UPDATE ordenes_pago = PAGADA / COMMIT
    PagoDAO-->>SMTP: "Exito: Recibo REC-105 registrado. Orden PAGADA."
```

---

### 6.2 Diseño conceptual de la base de datos

#### 6.2.1 Diagrama de Clases de la Base de Datos

```mermaid
erDiagram
    CARRERAS ||--o{ CARRERA_GESTION : "habilitada en"
    GESTIONES ||--o{ CARRERA_GESTION : "agrupa"
    CARRERAS ||--o{ CARRERA_REQUISITO : "exige"
    REQUISITOS ||--o{ CARRERA_REQUISITO : "pertenece"
    TIPOS_TRAMITE ||--o{ TRAMITE_REQUISITO : "define"
    REQUISITOS ||--o{ TRAMITE_REQUISITO : "asocia"

    POSTULANTES ||--o{ EXPEDIENTES : "presenta"
    CARRERAS ||--o{ EXPEDIENTES : "recibe"
    GESTIONES ||--o{ EXPEDIENTES : "enmarca"
    TIPOS_TRAMITE ||--o{ EXPEDIENTES : "tipifica"

    EXPEDIENTES ||--|| FORMULARIOS : "contiene"
    EXPEDIENTES ||--o{ DOCUMENTOS_RECIBIDOS : "adjunta"
    REQUISITOS ||--o{ DOCUMENTOS_RECIBIDOS : "respalda"
    EXPEDIENTES ||--o{ ALERTAS : "genera"

    EXPEDIENTES ||--o{ ORDENES_PAGO : "origina"
    ORDENES_PAGO ||--o{ DETALLE_ORDEN_PAGO : "desglosa"
    CONCEPTOS_PAGO ||--o{ DETALLE_ORDEN_PAGO : "aplica"
    ORDENES_PAGO ||--o| RECIBOS : "cancela"

    EXPEDIENTES ||--o| UBICACIONES_ARCHIVO : "almacena"
    EXPEDIENTES ||--o{ PRESTAMOS_EXPEDIENTE : "registra"
    ROLES ||--o{ USUARIOS : "asigna"
    USUARIOS ||--o{ AUDITORIA : "audita"
```

#### 6.2.2 Diseño Lógico

- `carreras` (**<u>id_carrera</u>**, nombre, codigo, plan, descripcion, tipo, activo, created_at)
- `gestiones` (**<u>id_gestion</u>**, nombre, tipo, fecha_inicio, fecha_fin, activa, created_at)
- `tipos_tramite` (**<u>id_tipo_tramite</u>**, nombre, descripcion, activo, created_at)
- `requisitos` (**<u>id_requisito</u>**, nombre, descripcion, obligatorio, activo, created_at)
- `carrera_requisito` (**<u>id</u>**, *carrera_id* (FK), *requisito_id* (FK), obligatorio, orden, created_at, updated_at)
- `carrera_gestion` (**<u>id_carrera_gestion</u>**, *id_carrera* (FK), *id_gestion* (FK), activa, cupo_maximo)
- `postulantes` (**<u>id_postulante</u>**, ci, nombres, apellidos, email, telefono, colegio_procedencia, ..., created_at)
- `expedientes` (**<u>id_expediente</u>**, *id_postulante* (FK), *id_carrera* (FK), *id_gestion* (FK), *id_tipo_tramite* (FK), requisitos_snapshot, codigo_expediente, codigo_preregistro, origen, estado, fecha_registro, *id_usuario_cierre* (FK), fecha_cierre)
- `formularios` (**<u>id_formulario</u>**, *id_expediente* (FK), datos_json, estado, observacion, created_at)
- `documentos_recibidos` (**<u>id_documento</u>**, *id_expediente* (FK), *id_requisito* (FK), archivo_digital, recibido_fisico, es_adicional, estado, observacion, *id_usuario_valida* (FK), fecha_validacion, created_at)
- `alertas` (**<u>id_alerta</u>**, *id_expediente* (FK), tipo, mensaje, resuelta, created_at)
- `conceptos_pago` (**<u>id_concepto</u>**, nombre, monto, activo)
- `ordenes_pago` (**<u>id_orden_pago</u>**, *id_expediente* (FK), numero_orden, monto_total, estado, motivo_anulacion, created_at)
- `detalle_orden_pago` (**<u>id_detalle</u>**, *id_orden_pago* (FK), *id_concepto* (FK), monto)
- `recibos` (**<u>id_recibo</u>**, *id_orden_pago* (FK), numero_recibo, fecha_recibo, monto, estado, motivo_observacion, *id_usuario_registra* (FK), *id_usuario_valida* (FK), fecha_validacion)
- `ubicaciones_archivo` (**<u>id_ubicacion</u>**, *id_expediente* (FK), gabinete, cajon, posicion, estado, updated_at)
- `prestamos_expediente` (**<u>id_prestamo</u>**, *id_expediente* (FK), prestado_a, motivo, fecha_prestamo, fecha_devolucion, estado)
- `auditoria` (**<u>id_auditoria</u>**, *id_usuario* (FK), accion, recurso, resultado, ip, user_agent, detalle, created_at)

#### 6.2.3 Diseño Físico (Tablas Principales)

##### Tabla `carreras`
| column_name | key | is_nullable | data_type | character_maximum_length | column_default |
|---|---|---|---|---|---|
| `id_carrera` | PK | NO | uuid | NULL | `gen_random_uuid()` |
| `nombre` | UQ | NO | character varying | 150 | NULL |
| `codigo` | UQ | NO | character varying | 20 | NULL |
| `plan` | UQ | NO | character varying | 20 | `''` |
| `descripcion` | | YES | text | NULL | NULL |
| `tipo` | | NO | character varying | 20 | `'SEMESTRAL'` |
| `activo` | | NO | boolean | NULL | `true` |
| `created_at` | | NO | timestamp | NULL | `CURRENT_TIMESTAMP` |

##### Tabla `postulantes`
| column_name | key | is_nullable | data_type | character_maximum_length | column_default |
|---|---|---|---|---|---|
| `id_postulante` | PK | NO | uuid | NULL | `gen_random_uuid()` |
| `ci` | UQ | NO | character varying | 20 | NULL |
| `nombres` | | NO | character varying | 100 | NULL |
| `apellidos` | | NO | character varying | 100 | NULL |
| `email` | | YES | character varying | 150 | NULL |
| `telefono` | | YES | character varying | 20 | NULL |
| `colegio_procedencia` | | YES | character varying | 150 | NULL |
| `created_at` | | NO | timestamp | NULL | `CURRENT_TIMESTAMP` |

##### Tabla `expedientes`
| column_name | key | is_nullable | data_type | character_maximum_length | column_default |
|---|---|---|---|---|---|
| `id_expediente` | PK | NO | uuid | NULL | `gen_random_uuid()` |
| `id_postulante` | FK | NO | uuid | NULL | NULL |
| `id_carrera` | FK | NO | uuid | NULL | NULL |
| `id_gestion` | FK | NO | uuid | NULL | NULL |
| `id_tipo_tramite` | FK | NO | uuid | NULL | NULL |
| `codigo_expediente` | UQ | NO | character varying | 30 | NULL |
| `codigo_preregistro` | UQ | YES | character varying | 30 | NULL |
| `origen` | | NO | character varying | 15 | NULL |
| `estado` | | NO | character varying | 30 | NULL |
| `fecha_registro` | | NO | timestamp | NULL | `CURRENT_TIMESTAMP` |
| `id_usuario_cierre` | FK | YES | uuid | NULL | NULL |
| `fecha_cierre` | | YES | timestamp | NULL | NULL |

##### Tabla `ordenes_pago` y `recibos`
| tabla | column_name | key | is_nullable | data_type | character_maximum_length | column_default |
|---|---|---|---|---|---|---|
| `ordenes_pago` | `id_orden_pago` | PK | NO | uuid | NULL | `gen_random_uuid()` |
| `ordenes_pago` | `id_expediente` | FK | NO | uuid | NULL | NULL |
| `ordenes_pago` | `numero_orden` | UQ | NO | character varying | 30 | NULL |
| `ordenes_pago` | `monto_total` | | NO | numeric(10,2) | NULL | NULL |
| `ordenes_pago` | `estado` | | NO | character varying | 20 | `'PENDIENTE'` |
| `recibos` | `id_recibo` | PK | NO | uuid | NULL | `gen_random_uuid()` |
| `recibos` | `id_orden_pago` | FK/UQ | NO | uuid | NULL | NULL |
| `recibos` | `numero_recibo` | UQ | NO | character varying | 30 | NULL |
| `recibos` | `fecha_recibo` | | NO | date | NULL | NULL |
| `recibos` | `monto` | | NO | numeric(10,2) | NULL | NULL |
| `recibos` | `estado` | | NO | character varying | 20 | `'PENDIENTE'` |

#### 6.2.4 Creación de las Tablas en la Base de Datos (PostgreSQL)

El sistema utiliza el esquema oficial de `D:\proyecto evans\inf513-proyecto2\database-schema.sql` y sus migraciones en PostgreSQL (extension `pgcrypto` / `gen_random_uuid()`). Las tablas núcleo consumidas directamente por los DAOs Java son:

```sql
CREATE TABLE carreras (
    id_carrera UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre VARCHAR(150) NOT NULL UNIQUE,
    codigo VARCHAR(20) NOT NULL,
    plan VARCHAR(20) NOT NULL DEFAULT '',
    descripcion TEXT,
    tipo VARCHAR(20) NOT NULL DEFAULT 'SEMESTRAL',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (codigo, plan)
);

CREATE TABLE gestiones (
    id_gestion UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre VARCHAR(50) NOT NULL,
    tipo VARCHAR(20) NOT NULL DEFAULT 'SEMESTRAL' CHECK (tipo IN ('SEMESTRAL', 'ANUAL')),
    fecha_inicio DATE,
    fecha_fin DATE,
    activa BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE tipos_tramite (
    id_tipo_tramite UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre VARCHAR(100) NOT NULL UNIQUE,
    descripcion TEXT,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE requisitos (
    id_requisito UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre VARCHAR(150) NOT NULL UNIQUE,
    descripcion TEXT,
    obligatorio BOOLEAN NOT NULL DEFAULT TRUE,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE postulantes (
    id_postulante UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ci VARCHAR(20) NOT NULL UNIQUE,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    email VARCHAR(150),
    telefono VARCHAR(20),
    colegio_procedencia VARCHAR(150),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE expedientes (
    id_expediente UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_postulante UUID NOT NULL REFERENCES postulantes(id_postulante) ON DELETE RESTRICT,
    id_carrera UUID NOT NULL REFERENCES carreras(id_carrera) ON DELETE RESTRICT,
    id_gestion UUID NOT NULL REFERENCES gestiones(id_gestion) ON DELETE RESTRICT,
    id_tipo_tramite UUID NOT NULL REFERENCES tipos_tramite(id_tipo_tramite) ON DELETE RESTRICT,
    codigo_expediente VARCHAR(30) NOT NULL UNIQUE,
    codigo_preregistro VARCHAR(30) UNIQUE,
    origen VARCHAR(15) NOT NULL CHECK (origen IN ('WEB', 'VENTANILLA')),
    estado VARCHAR(30) NOT NULL CHECK (estado IN ('PRE_REGISTRADO', 'OBSERVADO', 'APROBADO', 'LISTO_REGISTRO')),
    fecha_registro TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    id_usuario_cierre UUID,
    fecha_cierre TIMESTAMP
);

CREATE TABLE ordenes_pago (
    id_orden_pago UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_expediente UUID NOT NULL REFERENCES expedientes(id_expediente) ON DELETE RESTRICT,
    numero_orden VARCHAR(30) NOT NULL UNIQUE,
    monto_total NUMERIC(10,2) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE', 'PAGADA', 'ANULADA')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE recibos (
    id_recibo UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_orden_pago UUID NOT NULL UNIQUE REFERENCES ordenes_pago(id_orden_pago) ON DELETE RESTRICT,
    numero_recibo VARCHAR(30) NOT NULL UNIQUE,
    fecha_recibo DATE NOT NULL,
    monto NUMERIC(10,2) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE', 'VALIDADO', 'OBSERVADO')),
    fecha_validacion TIMESTAMP
);

CREATE TABLE ubicaciones_archivo (
    id_ubicacion UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_expediente UUID NOT NULL UNIQUE REFERENCES expedientes(id_expediente) ON DELETE CASCADE,
    gabinete VARCHAR(20) NOT NULL,
    cajon VARCHAR(20) NOT NULL,
    posicion VARCHAR(20) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'EN_ARCHIVO' CHECK (estado IN ('EN_ARCHIVO', 'PRESTADO')),
    updated_at TIMESTAMP,
    UNIQUE (gabinete, cajon, posicion)
);

CREATE TABLE prestamos_expediente (
    id_prestamo UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_expediente UUID NOT NULL REFERENCES expedientes(id_expediente) ON DELETE CASCADE,
    prestado_a VARCHAR(150) NOT NULL,
    motivo TEXT,
    fecha_prestamo TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_devolucion TIMESTAMP,
    estado VARCHAR(20) NOT NULL DEFAULT 'PRESTADO' CHECK (estado IN ('PRESTADO', 'DEVUELTO'))
);
```

---

## CAPÍTULO 7: IMPLEMENTACIÓN

### 7.1 Introducción

La implementación se estructuró en dos paquetes Java bien diferenciados:
- **`sockets`**: `MainDaemon.java`, `ClientePOP.java`, `ClienteSMTP.java`, `Parser.java`, `ConexionBD.java`, `Config.java`, `Logger.java`, `ConsoleRunner.java`.
- **`dao`**: `CatalogoDAO.java`, `PostulanteDAO.java`, `ExpedienteDAO.java`, `PagoDAO.java`, `ArchivoDAO.java`, `AdminDAO.java`.

### 7.2 Herramientas y plataformas de la implementación

- **Sistema Operativo:** Multiplataforma (Windows / Linux / macOS) sobre JVM Java 17.
- **Driver JDBC:** `lib/postgresql-42.7.13.jar`.
- **Base de Datos:** PostgreSQL 16 (`admision_fich_local` en desarrollo / `db_grupo03cc` en servidor TecnoWeb, configurable en `config.properties`).

### 7.3 Resultados

Para operar el sistema vía correo electrónico:
1. Iniciar el servicio daemon (`sockets.MainDaemon`).
2. Enviar un correo electrónico a **`grupo03cc@tecnoweb.org.bo`** con el asunto **`HELP`** o **`help`** para recibir la guía completa de comandos disponibles en los cuatro módulos de Admisión y Registro.
3. Ejemplos de comandos verificados contra la base de datos:
   - `LISCAR["*"]` o `list_carreras` → retorna las 13 carreras activas con código-plan, régimen y cupo.
   - `list_requisitos "187-4"` → retorna los 6 requisitos obligatorios de Ingeniería de Sistemas.
   - `CONEXP["99990072"]` o `get_expediente EXP-2027-9004` → retorna el estado completo del expediente, documentos validados, órdenes y ubicación física.
   - `REPORTE["*"]` → retorna el resumen estadístico consolidado de admisiones, pagos y archivo.

### 7.4 Conclusiones

1. La aplicación de la metodología PUDS y UML permitió trasladar de manera ordenada el dominio real del Sistema Web de Admisión y Registro (`inf513-proyecto2`) a una interfaz operativa vía correo electrónico.
2. El soporte dual de sintaxis en `Parser.java` (`COMANDO["..."]` y `snake_case`) facilita tanto la interoperabilidad con las convenciones de la materia INF513 como la usabilidad humana directa.
3. El uso de transacciones PostgreSQL y consultas parametrizadas (`PreparedStatement`) garantiza la integridad de códigos correlativos, documentos requeridos, órdenes de pago y ubicación física en gabinetes.

### 7.5 Recomendaciones

1. Mantener el archivo `config.properties` fuera del control de versiones si se almacenan credenciales productivas sensibles.
2. Verificar en el servidor destino que la base de datos cuente con el esquema completo (`database-schema.sql` + migración `carrera_requisito`) antes de iniciar el daemon.
3. Revisar periódicamente los archivos `access.log`, `error.log` y la tabla `auditoria` para monitorear comandos recibidos y posibles errores de conectividad POP3/SMTP.

---

## Bibliografía

- Jacobson, I., Booch, G., & Rumbaugh, J. (1999). *El proceso unificado de desarrollo de software*. Addison-Wesley.
- PostgreSQL Global Development Group. (2024). *PostgreSQL Documentation*. https://www.postgresql.org/docs/
- RFC 1939 — *Post Office Protocol - Version 3 (POP3)*.
- RFC 5321 — *Simple Mail Transfer Protocol (SMTP)*.
- RFC 2047 — *MIME (Multipurpose Internet Mail Extensions) Part Three: Message Header Extensions for Non-ASCII Text*.
