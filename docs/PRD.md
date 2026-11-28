# RESCATTO — Mini-PRD (MVP)

> *Rescatamos alimentos. Generamos oportunidades.*

**Problema.** Los negocios de comida pueden terminar el día con productos aptos que no vendieron, y no tienen un canal simple para ofrecerlos a quien los quiera. Las personas buscan opciones más económicas y no saben qué hay cerca.
**Solución.** Una web donde el negocio publica excedentes con precio rebajado (o gratis), el cliente los encuentra cerca, los reserva y los recoge con un código.
**Piloto:** Bucaramanga y su área metropolitana. **Pago:** en el punto de recogida (sin pasarela).

> Cifras de desperdicio: este PRD no cita ninguna. Si se usan en la presentación, irán con fuente oficial y separadas de los supuestos del producto.

## 1. Roles y permisos

| Rol | Descripción |
|---|---|
| `CLIENT` | Persona (`PERSON`) u organización (`ORGANIZATION`). La organización solo puede reservar publicaciones **gratuitas**. |
| `BUSINESS` | Dueño de un establecimiento. Solo publica si su negocio está `VERIFIED`. |
| `ADMIN` | Verifica negocios, suspende cuentas, modera publicaciones. |

| Acción | Anónimo | CLIENT | BUSINESS | ADMIN |
|---|:-:|:-:|:-:|:-:|
| Ver landing e impacto público | ✅ | ✅ | ✅ | ✅ |
| Explorar publicaciones y mapa | ✅ | ✅ | ✅ | ✅ |
| Registrarse / iniciar sesión | ✅ | – | – | – |
| Reservar, cancelar, ver sus reservas | – | ✅ | – | – |
| Registrar negocio / editar el propio | – | – | ✅ | – |
| Crear, editar, cancelar publicaciones propias | – | – | ✅ (si `VERIFIED`) | cancelar (moderar) |
| Ver reservas de sus publicaciones y validar código | – | – | ✅ | – |
| Panel con métricas del negocio | – | – | ✅ (solo el propio) | – |
| Verificar/rechazar negocios, suspender usuarios | – | – | – | ✅ |

Regla transversal: el id del actor sale **siempre del token**; un recurso ajeno responde **404**.

## 2. Historias de usuario (MVP)

**Cliente**
- C1. Crear cuenta (persona u organización) y acceder.
- C2. Explorar publicaciones en lista y mapa, filtrar por categoría, precio, gratis, distancia y búsqueda de texto.
- C3. Ver el detalle (precio, ventana de recogida, alérgenos informados por el negocio, aviso de responsabilidad).
- C4. Reservar una cantidad; recibir un código de recogida de 6 caracteres.
- C5. Cancelar una reserva dentro del plazo permitido (regla R7).
- C6. Ver mis reservas y el aviso en el centro de notificaciones.

**Negocio**
- N1. Registrar mi establecimiento y ver su estado de verificación.
- N2. Publicar, editar, pausar (DRAFT) y cancelar excedentes.
- N3. Ver reservas de mis publicaciones y validar el código al entregar.
- N4. Panel con publicaciones activas, reservadas, recogidas, expiradas, % de aprovechamiento e ingresos.

**Admin**
- A1. Revisar negocios pendientes y aprobarlos o rechazarlos con motivo.
- A2. Suspender/reactivar usuarios y negocios; cancelar publicaciones inapropiadas.

**Público**
- P1. Página de impacto con datos reales y kg estimados, etiquetados como estimación.

## 3. Reglas de negocio

- **R1 Publicación.** Solo un negocio `VERIFIED` y no suspendido publica. `available_quantity` nace igual a `total_quantity`. `rescue_price ≤ original_price` si hay precio original; `is_free ⇒ rescue_price = 0`.
- **R2 Estados de publicación.** `DRAFT → ACTIVE → SOLD_OUT ⇄ ACTIVE`; desde `ACTIVE`/`SOLD_OUT`: `→ COMPLETED`, `→ EXPIRED`, `→ CANCELLED`. El estado se **deriva de la cantidad disponible**, no de reservas individuales: al llegar a 0 pasa a `SOLD_OUT`; si se libera una reserva vuelve a `ACTIVE`.
- **R3 Cierre.** `COMPLETED` cuando vence la ventana y no quedan reservas pendientes de recoger (todas recogidas) con al menos una recogida; `EXPIRED` si vence con unidades sin vender o reservas no recogidas.
- **R4 Reserva inmediata.** Si hay disponibilidad, la reserva nace `CONFIRMED` (sin aprobación del negocio). `PENDING` existe en el enum pero está **reservado para el futuro** (flujo con aprobación del negocio): el MVP no lo usa ni lo asigna.
- **R5 Consistencia.** Descontar inventario es una sola sentencia atómica condicionada (`status='ACTIVE' AND available_quantity >= :q AND pickup_deadline > now()`), dentro de la misma transacción que crea la reserva. Un `CHECK (available_quantity >= 0)` en BD es la red de seguridad.
- **R6 Límites.** Máximo **3 reservas activas** por cliente; máximo 5 unidades por reserva (configurable). La restricción por inasistencias se describe en R8.
- **R7 Cancelación.** El cliente cancela mientras la reserva esté `CONFIRMED` y falten **al menos N minutos para el INICIO de la ventana de recogida** (así el negocio puede reasignar el producto). `N` es configurable: `rescatto.reservation.cancel-minutes-before-start`, por defecto **60**. Al cancelar se devuelven las unidades al inventario. Después de ese límite el cliente ya no puede cancelar. Si el negocio cancela una publicación, sus reservas pasan a `CANCELLED` y el cliente recibe una notificación.
- **R8 Inasistencias y restricción temporal.** Cada reserva `CONFIRMED` que expira sin recogerse suma 1 inasistencia (`no_show_count`) al cliente. Al llegar a **3** (`rescatto.restriction.no-show-limit`) el cliente queda **restringido durante 7 días** (`rescatto.restriction.duration-days`): `restricted_until = ahora + 7 días` y el contador vuelve a 0. Mientras `restricted_until` esté en el futuro no puede reservar (puede seguir explorando y cancelar lo que ya tenga); al vencer, la restricción desaparece sola. Un **ADMIN puede levantarla manualmente** (`POST /api/admin/users/{id}/restriction/lift`); cada levantamiento queda en la tabla `restriction_lift_log` con **quién** (admin), **cuándo** y hasta cuándo estaba restringido el cliente. Levantar a un cliente no restringido responde 409.
- **R9 Expiración (`@Scheduled`, fuente de verdad).** Cada minuto: publicaciones con `pickup_deadline` vencido → `EXPIRED`/`COMPLETED`; reservas `CONFIRMED` vencidas → `EXPIRED` (+1 inasistencia al cliente). Sin devolución de inventario: la publicación ya cerró.
- **R10 Organizaciones.** Solo reservan `is_free = true`.
- **R11 Seguridad alimentaria.** El negocio es responsable de la aptitud del producto y de la información de alérgenos. La plataforma **nunca** afirma que un alimento es seguro. Aviso visible en detalle y términos al registrarse.
- **R12 Impacto.** `kg estimados = Σ(unidades recogidas × kg_per_unit de la categoría)`. Factores en tabla `food_category`, documentados y etiquetados "estimado". Sin equivalencias ambientales.
- **R13 Privacidad.** El registro exige aceptar términos y tratamiento de datos (Ley 1581 de 2012); se guarda la fecha de consentimiento.
- **R14 Recogida.** El cliente muestra el código; el negocio lo valida (`PICKED_UP`). Máximo 5 intentos fallidos por reserva, luego se bloquea la validación por código y debe revisarlo el admin.
- **R15 Verificación de negocios.** Flujo manual, sin integraciones: el negocio se registra (`PENDING`), el admin revisa y lo pasa a `VERIFIED` o `REJECTED` (con motivo obligatorio, visible para el dueño). Un negocio rechazado que corrige sus datos vuelve solo a `PENDING`. El admin puede `SUSPENDED` (con motivo) a uno verificado y reactivarlo después. Cada acción exige su estado de origen (`verify` y `reject` solo desde `PENDING`, `suspend` solo desde `VERIFIED`, `reactivate` solo desde `SUSPENDED`) y queda registrado quién verificó y cuándo. Solo un negocio `VERIFIED` publica. Un suspendido no puede editar. Las coordenadas las fija el negocio con un pin en el mapa (limitadas a Colombia); el servidor no geocodifica.
- **R16 Reglas de la publicación.** Se crea como `DRAFT` (o `ACTIVE` con `publishNow`) y solo desde un negocio `VERIFIED` y no suspendido. Ventana de recogida: la fecha límite debe ser posterior al inicio, estar en el futuro, a máximo 7 días, y la ventana dura máximo 24 h; para publicar deben quedar al menos 15 min. Precios: gratuita ⇒ precio 0; de pago ⇒ precio > 0; el precio original (opcional) no puede ser menor que el de rescate; máximo 2 decimales. Cantidad entre 1 y 500. **Pausar** (`ACTIVE→DRAFT`) solo si no hay unidades reservadas. **Editar** solo en `DRAFT`, `ACTIVE` o `SOLD_OUT`; con unidades reservadas no se puede bajar la cantidad por debajo de lo reservado, cambiar entre gratuita y de pago, mover el inicio ni acortar la fecha límite (sí ampliarla o cambiar el precio: las reservas guardan su propio precio). Al cancelar (negocio o admin) se publica el evento interno `ListingCancelledEvent`, que el módulo de reservas usará en el paso 6 para cancelar las reservas vivas y notificar. Las publicaciones ajenas responden 404. La expiración automática (`EXPIRED`/`COMPLETED`) llega con el scheduler del paso 6.
- **R17 Exploración pública.** `GET /api/public/listings` (sin sesión) devuelve solo publicaciones `ACTIVE` con unidades, fecha límite futura y negocio `VERIFIED`. Filtros: texto (nombre, descripción, negocio), categoría, gratuitas, precio máximo, tipo de negocio, ventana de recogida y distancia. Con ubicación: caja geográfica sobre el índice de lat/lng + Haversine exacto en SQL; radio por defecto 10 km, máximo 50. Orden: distancia, fecha límite, precio o más recientes. Parámetros siempre enlazados (nunca concatenados) y orden por lista blanca. La ubicación del usuario viene de la API del navegador; si la niega, la interfaz usa el centro de Bucaramanga. Cero llamadas a servicios de geocodificación.
- **R18 Consistencia de reservas.** Reservar descuenta el inventario con **un solo `UPDATE` atómico condicionado** (`status='ACTIVE' AND available_quantity >= :q AND pickup_deadline > now AND negocio VERIFIED`); si afecta 0 filas, 409. La publicación pasa a `SOLD_OUT` en la misma sentencia. Un `CHECK` en la BD es la red de seguridad. Orden global de bloqueos **usuario → publicación → reserva** en todas las operaciones (reservar, cancelar, recoger, expirar, cancelar la publicación) para evitar interbloqueos. El cliente se bloquea por fila al reservar, lo que hace exacto el límite de 3 activas. El código de recogida (6 caracteres, 31 símbolos sin ambiguos, `SecureRandom`) lo ve solo el cliente; el negocio no lo recibe en su listado y lo digita para validar, con 5 intentos por reserva.
- **R19 Indicadores del panel del negocio (definiciones).** Todo se calcula con consultas agregadas sobre datos reales (nada se guarda duplicado). **Cohorte:** publicaciones realmente publicadas (`ACTIVE`, `SOLD_OUT`, `COMPLETED`, `EXPIRED`; sin borradores ni canceladas) cuya recogida empieza en la ventana elegida (7, 30 o 90 días, por día de Bogotá). **Recogidas:** unidades de reservas `PICKED_UP`. **Por entregar:** unidades `CONFIRMED`. **No recogidas:** unidades `EXPIRED`. **Sin vender:** unidades disponibles al terminar la publicación (incluye las de reservas canceladas, que vuelven al inventario). **Ingresos:** suma de `total_price` de lo recogido (lo cobrado en el punto de recogida). **Valor rescatado:** unidades recogidas × precio original (o el precio de la reserva si no había original). **Aprovechamiento %:** recogidas ÷ publicadas, **solo en publicaciones ya finalizadas**; si aún no hay ninguna se muestra «—», nunca un 0 engañoso. En las publicaciones finalizadas se cumple siempre `publicadas = recogidas + no recogidas + sin vender` (hay prueba que lo verifica). **Kg estimados:** unidades × factor por categoría (supuesto documentado, siempre etiquetado «estimado»).
- **R20 Impacto público y metodología.** `GET /api/public/impact` (sin sesión) devuelve agregados de reservas `PICKED_UP`: unidades recuperadas, reservas completadas, publicaciones con rescate, negocios y organizaciones participantes, impacto por zona (barrio y ciudad del negocio) y por categoría. Nunca expone datos personales. **Kilos estimados = Σ(unidades recogidas × kg por unidad de su categoría)**; los factores viven en la tabla `food_category` (editables, sin tocar código) y se publican en la respuesta y en la página de metodología; la interfaz siempre los marca «estimado». No se afirman equivalencias ambientales ni se comparan con estadísticas nacionales. Contexto con fuente oficial: DNP, *Pérdida y desperdicio de alimentos en Colombia* (marzo de 2016, con balances de alimentos de la FAO de 2013): 9,76 millones de t/año, 34 % de la oferta nacional; se muestra aparte, con su año, como contexto y no como dato de la plataforma.

## 4. Criterios de aceptación clave

1. 10 hilos reservando la última unidad: **exactamente 1** reserva exitosa, las demás reciben 409; `available_quantity = 0`.
2. Una publicación vencida o `SOLD_OUT` no admite reservas (409).
3. Un negocio no ve ni modifica publicaciones o reservas de otro (404).
4. Un cliente no accede a endpoints de negocio ni admin (403).
5. Una `ORGANIZATION` no puede reservar una publicación de pago (403/422).
6. Las métricas del panel coinciden con una consulta SQL directa sobre los mismos datos.
7. El access token vive solo en memoria; el refresh rota y su reutilización revoca la familia.
8. La página de impacto solo muestra agregados calculados desde la BD.

## 5. Fuera del MVP (roadmap)

Reseñas y reputación · n8n y automatizaciones · correo transaccional · WhatsApp Cloud API · asistente de IA · QR · pagos en línea · auditoría detallada · multi-ciudad · varias imágenes por publicación · PostGIS.

**Punto de extensión:** la interfaz `NotificationChannel` (backend) hoy solo tiene la implementación interna (tabla `notification`); correo o n8n serían nuevas implementaciones sin tocar la lógica de reservas.
