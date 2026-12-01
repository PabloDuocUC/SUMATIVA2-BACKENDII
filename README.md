# CLÍNICA PETSALUD — Pruebas unitarias del backend (JUnit 5 + Mockito + JaCoCo)

Desarrollo Backend II (PBY2202) — Experiencia 2, Semana 6: *Integrando, aplicando y analizando resultados de pruebas unitarias en microservicios con JUnit*.

Backend REST de la clínica veterinaria PetSalud (citas, expedientes médicos, mascotas, usuarios, productos y ventas)
con un entorno de pruebas unitarias que valida la lógica de negocio y las reglas de autenticación y autorización por rol.

## Tecnologías
Java 17 · Spring Boot 3.3.6 · Spring Security 6 (HTTP Basic + BCrypt) · Spring Data JPA · MySQL 8 · Lombok
**Pruebas:** JUnit 5 · Mockito · Spring Security Test (MockMvc) · H2 (solo pruebas) · JaCoCo 0.8.12 · Maven Surefire

## Estructura
```
src/main/java/com/petsalud/backendpetsalud
├── controller/    Controladores REST
├── entity/        Usuario, Mascota, Cita, ExpedienteMedico, Producto, Venta, ...
├── exception/     GlobalExceptionHandler (reglas de negocio -> HTTP 400)
├── repository/    Repositorios Spring Data
├── security/      SecurityConfig (roles por endpoint), UsuarioDetailsService
└── service/       Lógica de negocio
src/test/java/com/petsalud/backendpetsalud
├── service/       CitaServiceImplTest, ExpedienteMedicoServiceImplTest, MascotaServiceImplTest,
│                  VentaServiceImplTest, ProductoServiceImplTest, UsuarioServiceImplTest
├── controller/    SeguridadEndpointsTest (autenticación y roles CLIENTE / VETERINARIO / ADMIN)
├── entity/        RelacionesEntidadesTest (relaciones bidireccionales)
└── BackendpetsaludApplicationTests (carga del contexto con H2)
src/test/resources/application.properties   Base H2 en memoria (las pruebas no requieren MySQL)
```

## Ejecutar las pruebas
```bash
./mvnw clean test        # Windows: mvnw.cmd clean test
./mvnw verify            # además valida que la cobertura de la lógica abordada sea >= 80 %
```
Reportes generados:

| Reporte | Ubicación |
|---|---|
| Resultados JUnit (XML / TXT) | `target/surefire-reports/` |
| Resultados JUnit (HTML) | `target/reports/surefire.html` (`./mvnw surefire-report:report-only`) |
| Cobertura JaCoCo (HTML) | `target/site/jacoco/index.html` |

## Qué verifican las pruebas
| Entidad | Escenarios de éxito | Escenarios de error / rechazo |
|---|---|---|
| **Cita** | Reserva válida queda "Agendada" con mascota, propietario y veterinario; cambio de estado; cancelación conserva el registro | Horario ocupado, mascota/veterinario inexistente, mascota sin propietario, usuario sin rol VETERINARIO, fecha nula o pasada, motivo vacío, estado inválido |
| **ExpedienteMedico** | Registro completo asociado a mascota, veterinario y fecha; historial por mascota | Sin diagnóstico o tratamiento, registro nulo, mascota/veterinario inexistente, registro por un CLIENTE |
| **Mascota** | Asignación a propietario CLIENTE; varias mascotas por propietario; consistencia con citas | Propietario inexistente o no CLIENTE, nombre o especie vacíos |
| **Venta** | Total, fecha, cliente y productos; descuento de stock; varias unidades del mismo producto | Sin stock, stock insuficiente, producto o cliente inexistente, venta vacía, sin descuentos parciales |
| **Usuario** | Registro válido para CLIENTE, VETERINARIO y ADMIN; contraseña cifrada | Email inválido o duplicado, nombre vacío, rol nulo, contraseña corta |
| **Seguridad** | Acceso con usuario y contraseña correctos; permisos por rol | 401 sin credenciales o con credenciales inválidas; 403 por rol no autorizado |

## Ejecutar la aplicación
Requiere MySQL. Variables opcionales: `DB_URL`, `DB_USER`, `DB_PASSWORD` (por defecto `localhost:3306/petsalud_db`, usuario `root`).
```bash
./mvnw spring-boot:run
```

## Historial
1. **Configuración del entorno y pruebas sobre el código original**: se ejecutaron contra el backend entregado y evidenciaron los defectos.
2. **Correcciones guiadas por las pruebas**: control de horarios, cancelación por estado, validaciones, cifrado de contraseñas, reglas de seguridad por rol, manejo de errores y relaciones entre entidades.

## Evidencias incluidas en el repositorio
- `EXP2_S6_PABLO GALLARDO.docx` / `.pdf` — informe técnico de la actividad.
- `docs/capturas/` — capturas de la ejecución en IntelliJ (antes y después de las correcciones).
- `docs/reportes/jacoco/index.html` — reporte de cobertura (99 % líneas, 98 % instrucciones, 96 % ramas).
- `docs/reportes/surefire-report.html` — reporte de resultados (126 pruebas, 100 % de éxito).

| Ejecución | Pruebas | Fallas | Errores | Resultado |
|---|---|---|---|---|
| 1. Código original | 120 | 52 | 7 | BUILD FAILURE |
| 2. Con correcciones | 126 | 0 | 0 | BUILD SUCCESS (incluye `jacoco:check`) |
