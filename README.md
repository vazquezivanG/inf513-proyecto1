# Sistema de Admision y Registro via correo

Proyecto INF513 - Tecnologia Web, Grupo 03CC. Es un daemon Java 17 con arquitectura Email-Driven: lee comandos del asunto por POP3, ejecuta operaciones JDBC contra PostgreSQL y responde por SMTP.

El daemon comparte la base `db_grupo03cc` con el proyecto web [inf513-proyecto2](https://github.com/vazquezivanG/inf513-proyecto2). Los registros creados por correo quedan disponibles en la aplicacion web porque ambos usan las mismas tablas.

## Flujo

```text
Cliente -> grupo03cc@tecnoweb.org.bo -> POP3 -> Parser -> DAO/JDBC -> PostgreSQL
       <- respuesta SMTP con datos o error <----------------------------------
```

El procesamiento valida el comando, usa `PreparedStatement`, registra auditoria y escribe `access.log` o `error.log`. `ClienteSMTP` valida las respuestas SMTP antes de informar el envio.

## Estructura

```text
src/sockets/       Config, POP3, SMTP, parser, daemon y pruebas locales
src/dao/           Operaciones de catalogo, postulantes, expedientes, pagos y archivo
lib/               Driver PostgreSQL JDBC
docs/              Informe tecnico, comandos y diagramas
config.properties.example  Plantilla sin credenciales
```

Los archivos `config.properties`, `out/`, `bin/`, logs y credenciales no se versionan.

## Configuracion

Copia la plantilla:

```bash
cp config.properties.example config.properties
```

En TecnoWeb, configura los valores reales en `config.properties` o mediante variables `DB_URL`, `DB_USER`, `DB_PASS`, `MAIL_HOST`, `MAIL_POP3_PORT`, `MAIL_SMTP_PORT`, `MAIL_USER`, `MAIL_PASS` y `MAIL_FROM`.

Configuracion de produccion esperada:

```properties
db.url=jdbc:postgresql://db.tecnoweb.org.bo:5432/db_grupo03cc
db.user=grupo03cc
db.pass=CONTRASENA_REAL
mail.host=mail.tecnoweb.org.bo
mail.pop3.port=110
mail.smtp.port=25
mail.user=grupo03cc
mail.pass=CONTRASENA_REAL
mail.from=grupo03cc@tecnoweb.org.bo
```

No subas contrasenas a GitHub. El servidor SMTP debe permitir la IP publica del servidor de ejecucion.

## Compilar y ejecutar

En Linux:

```bash
mkdir -p out
javac -encoding UTF-8 -d out -p lib/postgresql-42.7.13.jar $(find src -name '*.java')
java -p "out:lib/postgresql-42.7.13.jar" -m INF513_Proyecto1_Grupo03CC/sockets.MainDaemon
```

En Windows PowerShell:

```powershell
.\iniciar.ps1
```

Modos disponibles:

```text
--once  procesa la bandeja una vez y termina
--cli   ejecuta comandos desde la consola local
```

## Comandos de la consigna

```text
LISPER["*"]
INSPER["Registro","Nombres","Apellidos","Tipo","CI","Telefono","Email"]
```

En este sistema `persona` se representa mediante la tabla web `postulantes`, para mantener la integracion con el proyecto de admision. Tambien estan disponibles `LISPOST`, `INSPOST`, `LISEXP`, `CONEXP`, pagos, documentos, archivo, auditoria y reportes. Envia `HELP` para obtener la guia completa; el catalogo detallado esta en `docs/COMANDOS_Y_CONSULTAS_MAIL.txt`.

## Repositorio

https://github.com/vazquezivanG/inf513-proyecto1
