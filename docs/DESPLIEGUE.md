# Despliegue gratuito: Render + Neon

Una sola imagen Docker (`Dockerfile`, 3 etapas: node → maven → jre) sirve la API y el frontend desde el mismo origen. Base de datos en **Neon**; **no** se usa la base de datos de Render (expira a los 30 días en su plan gratuito).

## Planes vigentes (verificados al escribir esto)

| Servicio | Plan gratuito | Implicación |
|---|---|---|
| **Render** (web service) | 750 horas de instancia al mes; se **duerme tras 15 min sin tráfico** y tarda ~1 min en despertar en la primera visita. Recursos mínimos (la documentación pública menciona 512 MB de RAM y 0,1 CPU: confírmalo en su documentación vigente). | Por eso el seeder corre en un hilo aparte, con retraso y pocos días. |
| **Neon** (PostgreSQL) | 1 GB por proyecto, 100 CU-horas al mes por proyecto; el cómputo **escala a cero tras 5 min** sin uso. Sin cobro por excedentes: si se agotan, se suspende. | La primera consulta tras un rato puede tardar un poco más. |

Fuentes: documentación y artículos de Render (render.com/docs, render.com/articles) y de Neon (neon.com/docs/introduction/plans, neon.com/faqs/free-plan-limits-and-quotas). Los planes cambian: revísalos antes de desplegar.

## Qué necesitas preparar (tú, en las plataformas)

1. **Neon:** crea un proyecto y copia **host, nombre de base de datos, usuario y contraseña** desde el panel (botón *Connect*). Arma la URL JDBC así:
   `jdbc:postgresql://<host>/<base_de_datos>?sslmode=require`
2. **Render:** crea un *Blueprint* desde este repositorio (`render.yaml`) o un *Web Service* con runtime Docker y plan Free.
3. En el panel de Render pega **directamente** (no por chat ni en el repositorio):
   - `RESCATTO_DB_URL` = la URL JDBC de Neon
   - `RESCATTO_DB_USER` y `RESCATTO_DB_PASSWORD` = los de Neon
   - `RESCATTO_JWT_SECRET` se genera solo (`generateValue: true`).
4. Variables ya definidas en `render.yaml`: `RESCATTO_COOKIE_SECURE=true`, `RESCATTO_DB_POOL=4`, `RESCATTO_DEMO_ENABLED=true`, `RESCATTO_DEMO_START_DELAY=90`, `RESCATTO_DEMO_DAYS=7`.

## Qué sucede al arrancar

1. Flyway aplica las migraciones sobre Neon.
2. La app queda lista (`/actuator/health`).
3. A los 90 s, un hilo de baja prioridad carga los datos de demostración (si no estaban completos). Si una carga anterior quedó a medias, se detecta (`app_metadata.demo_seed_status`), se borran **solo** las filas demo (correos `@demo.rescatto.app`) y se rehace.

## Verificación recomendada tras desplegar

- `GET /actuator/health` → `UP`.
- Abrir la URL, entrar con los chips «Cliente», «Negocio» y «Admin».
- Reservar un producto y validarlo desde la cuenta del negocio.
- Confirmar que la cookie del refresh tiene `Secure` y `HttpOnly`.

## Probado y no probado

- **Probado en local:** la imagen Docker se construye y arranca contra PostgreSQL; la app sirve el frontend y la API desde el mismo origen. (Ver resultado en el README.)
- **No probado:** el despliegue real en Render + Neon (requiere tus cuentas), el tiempo de arranque con 0,1 CPU y el comportamiento tras el apagado por inactividad.
