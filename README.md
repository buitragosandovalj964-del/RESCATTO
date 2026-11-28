# RESCATTO

> **Rescatamos alimentos. Generamos oportunidades.**

Marketplace que conecta negocios con **excedentes de alimentos aptos para el consumo** con personas y organizaciones que quieren aprovecharlos. Piloto: Bucaramanga y su área metropolitana. Proyecto de portafolio full stack: backend robusto, frontend móvil-primero, concurrencia real, pruebas y despliegue gratuito.

> **Demostración:** los negocios, productos y personas son **ficticios**. Las fotos son de Unsplash (ver [`frontend/public/demo/CREDITOS.md`](frontend/public/demo/CREDITOS.md)).

| Explorar (móvil) | Mapa (móvil) | Reserva con código | Panel del negocio |
|---|---|---|---|
| ![Explorar](docs/capturas/explorar-movil.png) | ![Mapa](docs/capturas/mapa-movil.png) | ![Código](docs/capturas/reserva-codigo-movil.png) | ![Panel](docs/capturas/panel-negocio-escritorio.png) |

Más capturas en [`docs/capturas/`](docs/capturas): landing, impacto, mis reservas, validación del código, escritorio.

## El problema y la solución

Muchos negocios terminan el día con productos que no vendieron pero siguen en buen estado. Al mismo tiempo hay personas que buscan opciones más económicas y organizaciones que podrían aprovechar donaciones; hoy la coordinación es manual.

RESCATTO permite **publicar, descubrir, reservar y recoger** esos excedentes. El negocio publica con precio rebajado o gratis; el cliente lo encuentra cerca (lista y mapa), reserva y recoge mostrando un **código de 6 caracteres**. El pago se hace en el punto de recogida.

> No se citan cifras de desperdicio como logro de la plataforma. Como contexto, el estudio oficial del DNP (2016, balances FAO 2013) estima 9,76 millones de t/año perdidas en Colombia (34 % de la oferta); se muestra aparte y con su año en la página de impacto. Ver [Impacto](#impacto-y-honestidad-de-las-cifras).

## Roles

| Rol | Qué hace |
|---|---|
| **Cliente** (persona u organización) | Explora, reserva, cancela a tiempo, recoge con código. Las organizaciones solo reservan publicaciones **gratuitas**. |
| **Negocio** | Se registra, el admin lo verifica, publica excedentes, valida códigos y ve su panel de métricas reales. |
| **Admin** | Verifica o suspende negocios, modera publicaciones, levanta restricciones. |

Cuentas de la demo (en la pantalla de ingreso hay chips «Entrar como…»): `cliente@demo.rescatto.app`, `negocio@demo.rescatto.app`, `admin@demo.rescatto.app` · contraseña `Demo1234`.

## Stack y por qué

| Capa | Tecnología | Por qué |
|---|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security, JPA, Flyway | Monolito modular por dominio; transacciones locales (esenciales para el inventario) y un solo despliegue gratuito. |
| Base de datos | PostgreSQL 16 | `UPDATE` atómico condicionado, `CHECK`, índices parciales, `FILTER` en agregados. |
| Frontend | React 18, Vite, Tailwind 4, React Router, Axios, Recharts, react-leaflet | Mobile-first, carga diferida, mapa con OpenStreetMap sin APIs de pago. JavaScript, sin TypeScript. |
| Pruebas | JUnit 5, Testcontainers (PostgreSQL real), MockMvc, Vitest | Concurrencia probada contra una BD real, no con mocks. |
| Entrega | Docker (3 etapas), Render Free + Neon | Una sola imagen sirve API y frontend: mismo origen, sin CORS. |

Arquitectura, ERD, flujo de reserva y decisiones: [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md). Reglas de negocio y criterios de aceptación: [`docs/PRD.md`](docs/PRD.md).

## Lo que más se puede explicar en una entrevista

- **Reservas sin sobreventa.** El inventario se descuenta con **un solo `UPDATE` condicionado** (`status='ACTIVE' AND available_quantity >= :q AND pickup_deadline > :now AND negocio VERIFIED`); si afecta 0 filas, 409. Un `CHECK` en la BD es la red de seguridad. Probado con hilos reales: 10 hilos sobre la última unidad → exactamente 1 gana.
- **Orden global de bloqueos** usuario → publicación → reserva en todas las operaciones, para evitar interbloqueos; hay una prueba que mezcla reservar, cancelar, recoger y cancelar la publicación a la vez.
- **Expiración idempotente** con `@Scheduled` (el backend es la fuente de verdad), por elemento y en su propia transacción; inasistencias → restricción temporal levantable por el admin.
- **Sesión segura:** JWT de 15 min solo en memoria; refresh rotativo en cookie `HttpOnly; SameSite=Strict` (solo su hash en BD) con **detección de reutilización**; renovación de vuelo único en el cliente.
- **Aislamiento:** el actor sale siempre del token; un recurso ajeno responde 404. Probado por módulo.
- **Indicadores honestos:** cohortes definidas, aprovechamiento solo sobre publicaciones finalizadas y una invariante contable (`publicadas = recogidas + no recogidas + sin vender`) verificada con SQL directo.

## Ejecutar en local

Requisitos: Java 21, Node 22+, Docker Desktop.

```bash
# 1) Base de datos (PostgreSQL en el puerto 5433)
docker compose up -d --wait

# 2) Backend (puerto 8080). Datos de demostración opcionales:
cd backend
RESCATTO_DEMO_ENABLED=true ./mvnw spring-boot:run

# 3) Frontend (puerto 5173, con proxy a /api)
cd ../frontend && npm install && npm run dev
```

O todo en un contenedor: `docker compose --profile app up --build` → http://localhost:8080 (Swagger en `/swagger-ui.html`).

Variables de entorno principales: `RESCATTO_DB_URL`, `RESCATTO_DB_USER`, `RESCATTO_DB_PASSWORD`, `RESCATTO_JWT_SECRET` (≥ 32 caracteres), `RESCATTO_COOKIE_SECURE`, `RESCATTO_DEMO_ENABLED`, `RESCATTO_DEMO_START_DELAY`, `RESCATTO_DEMO_DAYS`.

## Pruebas

```bash
cd backend && ./mvnw test      # 212 pruebas, requiere Docker abierto (Testcontainers)
cd frontend && npm test        # 15 pruebas (Vitest)
```

Incluyen: roles y aislamiento, máquina de estados, **7 pruebas de concurrencia real**, expiración, cancelación en cascada, indicadores contra SQL directo, impacto sin datos personales y el seeder. Varias se validaron con **mutaciones** (romper el código a propósito y comprobar que la prueba falla).

## Seguridad

BCrypt, JWT, refresh rotativo con detección de reutilización, límite de intentos de login, `@PreAuthorize` por rol en el backend (el frontend solo oculta botones), validación de entradas, SQL parametrizado con orden por lista blanca, URLs de imagen solo `https`/rutas propias, respuestas de error en formato ProblemDetail sin filtrar detalles internos, y cuerpo público sin datos personales.

## Impacto y honestidad de las cifras

La página [`/impacto`](http://localhost:5173/impacto) muestra solo agregados reales de reservas **recogidas**. Los kilos son **estimados**: unidades × factor por categoría (tabla `food_category`, editable y publicada en la metodología). No se afirman equivalencias ambientales. Los factores son **supuestos de este proyecto**, no mediciones.

## Limitaciones conocidas (sin disimular)

- **Imágenes:** se aceptan por URL (`https` o rutas propias); no hay subida de archivos.
- **Sin pagos en línea, correo ni WhatsApp.** Las notificaciones son internas (campana); `NotificationChannel` es el punto de extensión para correo o n8n.
- **Render Free se duerme** tras 15 min sin tráfico: la primera visita tarda ~1 minuto.
- **Bloqueo de login en memoria:** válido para una instancia; detrás de un proxy la IP puede ser la del proxy.
- **Un access token robado** vale hasta 15 min aunque se suspenda al usuario (el refresh sí se bloquea).
- **Mosaicos de OpenStreetMap:** adecuados para demo; con tráfico real hace falta un proveedor propio.
- **Navegador:** verificado en Chromium (Playwright). No probado en Safari/Firefox ni en dispositivos físicos. La trampa de foco del modal no se verificó con teclado real.
- **Panel de admin parcial:** la interfaz cubre la cola de verificación y moderación de **negocios**. Levantar restricciones de clientes y cancelar publicaciones por moderación existen en la API (con pruebas) pero **no tienen pantalla**; tampoco hay listado de usuarios.
- **No implementado:** recuperación de contraseña, verificación de correo, reseñas, QR, multi-ciudad.

## Roadmap

Reseñas y reputación (solo tras una reserva completada) · correo transaccional y flujos de n8n (nueva publicación, recordatorio, resumen semanal) · WhatsApp Cloud API · asistente de IA para redactar publicaciones (sin decidir inocuidad) · QR de recogida · pagos en línea · auditoría detallada · multi-ciudad y PostGIS.

## Despliegue

[`docs/DESPLIEGUE.md`](docs/DESPLIEGUE.md): Render (plan gratuito) + Neon (PostgreSQL), con `render.yaml`.
