# PanalSuiteApp

**DSY1105 — Desarrollo de Aplicaciones Móviles | Evaluación Parcial 3**

PanalSuite es una aplicación Android para gestionar solicitudes de soporte, su asignación y seguimiento, con distintos perfiles de acceso. Integra una interfaz Compose, persistencia local en Room, dos microservicios propios con MySQL y una API externa de feriados.

## Integrantes

- Christian Morales — [chrisssUC](https://github.com/chrisssUC)
- César García — [CesarTSU](https://github.com/CesarTSU)

Rama de desarrollo: [`feature/evaluacion-3`](https://github.com/CesarTSU/PanalSuiteApp/tree/feature/evaluacion-3).

## Funcionalidades

- Inicio de sesión con usuarios del microservicio y cinco roles: solicitante, resolutor, supervisor, gerencia y administrador.
- Creación, consulta, actualización de estado y eliminación de solicitudes según las reglas de la aplicación. El solicitante puede eliminar su propia solicitud abierta sin responsable.
- Filtros por estado, prioridad y búsqueda, indicadores y carga de trabajo según rol.
- Administración de usuarios: creación de usuarios de prueba, cambio de rol y activación/desactivación.
- Caché local de tickets con Room; las operaciones remotas actualizan el almacenamiento local.
- Próximos tres feriados nacionales de Chile en Inicio, obtenidos de Nager.Date.
- Comentarios, evidencias e historial de cambios simulados en memoria; los parámetros administrativos son locales.

## Arquitectura

```mermaid
flowchart TD
    U[Usuario] --> UI[Android: Compose y Material 3]
    UI <--> VM[ViewModels y estados de UI]
    VM <--> UC[Casos de uso y repositorios]
    UC <--> ROOM[(Room: caché de tickets)]
    UC <--> RT[Retrofit]
    RT <-->|HTTP local 8081| T[Tickets service: Controller, Service, JPA Repository]
    RT <-->|HTTP local 8082| A[Users service: Controller, Service, JPA Repository]
    T <--> DB1[(MySQL panal_tickets)]
    A <--> DB2[(MySQL panal_users)]
    RT <-->|HTTPS| H[Nager.Date: feriados de Chile]
```

Los microservicios son aplicaciones Spring Boot independientes. Android consume sus endpoints REST por separado; no existe un API Gateway en esta implementación. Las dos bases utilizan el mismo servidor MySQL local, con esquemas separados.

## Diagrama de flujo: crear una solicitud

```mermaid
flowchart TD
    S[Inicio de sesión] --> L[Retrofit: GET /api/users/me]
    L --> V{Credenciales válidas}
    V -->|No| E[Mostrar error]
    V -->|Sí| I[Inicio según rol]
    I --> F[Solicitante completa formulario]
    F --> C{Campos y permisos válidos}
    C -->|No| R[Mostrar validación]
    R --> F
    C -->|Sí| P[Repositorio: POST /api/tickets]
    P --> B[Controller y Service validan datos]
    B --> D{Operación exitosa}
    D -->|No| X[Error en interfaz]
    D -->|Sí| M[(MySQL: insertar ticket)]
    M --> J[Respuesta JSON con ticket creado]
    J --> K[Room: actualizar caché]
    K --> O[Flow y ViewModel actualizan UI]
```

## Tecnologías y función

| Tecnología | Función |
|---|---|
| Kotlin | Lenguaje de la aplicación Android. |
| Jetpack Compose / Material 3 | Interfaz declarativa y componentes visuales. |
| Navigation Compose | Navegación entre pantallas. |
| MVVM / ViewModel / StateFlow | Separación de UI y lógica, gestión reactiva del estado. |
| Corrutinas | Peticiones y operaciones asíncronas. |
| Room | Persistencia y observación local de tickets. |
| Retrofit / kotlinx.serialization | Peticiones HTTP y conversión de JSON. |
| Java 21 / Spring Boot | Implementación de los microservicios REST. |
| Spring Data JPA / Hibernate | Persistencia de entidades en MySQL. |
| Spring Security / BCrypt | Autenticación y contraseñas cifradas mediante hash en users-service. |
| MySQL | Persistencia de tickets y usuarios. |
| Nager.Date | Fuente externa de feriados. |
| JUnit / kotlinx-coroutines-test / JaCoCo | Pruebas unitarias y medición de cobertura. |
| Gradle / Maven Wrapper | Compilación Android y backend. |
| Git / GitHub | Control de versiones y colaboración. |

## Endpoints propios

### Tickets — puerto 8081

| Método | Ruta | Función |
|---|---|---|
| GET | `/api/tickets` | Listar tickets. |
| GET | `/api/tickets/{id}` | Consultar ticket. |
| POST | `/api/tickets` | Crear ticket (201). |
| PUT | `/api/tickets/{id}` | Actualizar ticket. |
| DELETE | `/api/tickets/{id}` | Eliminar ticket (204). |

### Usuarios — puerto 8082

| Método | Ruta | Función |
|---|---|---|
| GET | `/api/users/me` | Obtener usuario autenticado con HTTP Basic. |
| GET | `/api/users` | Listar usuarios (administrador). |
| GET | `/api/users/{id}` | Consultar usuario (administrador). |
| POST | `/api/users` | Crear usuario (administrador, 201). |
| PATCH | `/api/users/{id}/role` | Cambiar rol (administrador). |
| PATCH | `/api/users/{id}/active` | Activar/desactivar (administrador). |

### API externa

`GET https://nagerholidays.com/api/v4/Holidays/CL/{year}`

La aplicación filtra los feriados públicos nacionales desde la fecha actual y muestra los tres próximos; consulta el año siguiente si es necesario. No modifica las bases de datos de los microservicios.

## Ejecución local (Windows)

Requisitos: Android Studio con SDK y emulador, JDK 21 para Spring Boot, MySQL (por ejemplo, Laragon) y conexión a Internet para Nager.Date. Ejecutar los comandos desde la raíz del repositorio salvo indicación contraria.

```powershell
git clone https://github.com/CesarTSU/PanalSuiteApp.git
cd PanalSuiteApp
git switch feature/evaluacion-3
```

Iniciar MySQL en el puerto 3306 y crear los esquemas desde HeidiSQL o un cliente SQL:

```sql
CREATE DATABASE IF NOT EXISTS panal_tickets;
CREATE DATABASE IF NOT EXISTS panal_users;
```

Los servicios usan `PANAL_DB_USER` (por defecto `root`) y `PANAL_DB_PASSWORD` (por defecto vacío). Configurar estas variables en cada terminal si la instalación utiliza otras credenciales. Hibernate crea o actualiza las tablas al iniciar.

Terminal 1:

```powershell
cd backend/tickets-service
.\mvnw.cmd spring-boot:run
```

Terminal 2 (desde la raíz):

```powershell
cd backend/users-service
$env:PANAL_DEMO_PASSWORD = "demo123"
.\mvnw.cmd spring-boot:run
```

La variable de demostración permite inicializar los usuarios si aún no existen. Cuentas académicas: `solicitante`, `resolutor`, `supervisor`, `gerencia`, `administrador`, `solicitante2` y `resolutor2`. La contraseña inicial en una base nueva es `demo123` con la variable anterior. No usar estas credenciales fuera de la demostración.

Terminal 3, desde la raíz:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

Abrir el proyecto en Android Studio, sincronizar Gradle, seleccionar el emulador e iniciar con Run. Mantener ambos servicios y MySQL activos. Retrofit apunta a `10.0.2.2:8081` y `10.0.2.2:8082`, alias del host desde el emulador estándar de Android. Un teléfono físico necesita otra configuración de red; el APK no incluye los servidores.

## Pruebas unitarias

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat :app:createDebugUnitTestCoverageReport
Invoke-Item ".\app\build\reports\coverage\test\debug\index.html"
```

Resultado medido: **98% de instrucciones y 91% de ramas en `data.repository`**. Cobertura global: 24% de instrucciones y 42% de ramas; la métrica de evaluación se presenta explícitamente sobre Repository, no sobre toda la aplicación. Las pruebas usan implementaciones simuladas y no sustituyen las pruebas de integración con servidores reales.

![Informe de cobertura](docs/evidencias/cobertura.png)

## APK firmado

En Android Studio: **Build → Generate Signed App Bundle or APK → APK → Choose existing → release → Create**. Utilizar exclusivamente la llave académica `PanalSuite.jks`, alias `panalsuite`. Las contraseñas no deben reutilizarse para aplicaciones reales.

Resultado local: `app/release/app-release.apk`. Firma verificada con `apksigner`: esquema v2, un firmante, RSA 2048 bits.

```powershell
$apksigner = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools" -Recurse -Filter apksigner.bat | Select-Object -First 1
& $apksigner.FullName verify --verbose --print-certs ".\app\release\app-release.apk"
```


![cobertura](docs/evidencias/cobertura.png)
![APK generado](docs/evidencias/apk.png)
![Archivo JKS](docs/evidencias/jks.png)
![Verificación de firma digital](docs/evidencias/firma.png)

Archivos de entrega:

- APK firmado: `app/release/app-release.apk`.
- Llave académica: `signing/PanalSuite.jks`.
- Alias: `panalsuite`.
- Configuración de firma: `app/build.gradle.kts`.
- Variable de entorno para la contraseña: `PANAL_SIGN_PASSWORD`.


## Alcance de verificación y limitaciones

- CRUD de tickets comprobado desde Android con persistencia en MySQL.
- API externa de feriados integrada y visible en la aplicación.
- Cobertura de instrucciones del 98% y cobertura de ramas del 91% en Repository.
- APK Release firmado y verificado mediante apksigner.
- Autenticación HTTP Basic validada en ambos microservicios.
- Autorización por roles implementada en el servidor de tickets.
- Los comentarios, evidencias, historial y parámetros administrativos continúan siendo simulados.
- La comunicación HTTP está destinada exclusivamente al entorno académico local.
