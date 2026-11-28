# RESCATTO — Arquitectura

## 1. Visión general

Monolito modular: una sola aplicación Spring Boot, organizada **por dominio** (no por capa técnica). Cada módulo tiene `controller / service / repository / entity / dto`. Los controladores no tienen lógica; las entidades nunca salen por la API (DTOs como `record`).

```
com.rescatto
├── auth           login, registro, JWT, refresh rotativo
├── user           perfil, estado de cuenta, inasistencias
├── business       establecimiento y verificación
├── listing        publicaciones y máquina de estados
├── category       categorías y factor kg/unidad
├── reservation    reservas, código de recogida, expiración programada
├── notification   centro de notificaciones (+ interfaz NotificationChannel)
├── impact         agregados públicos y panel del negocio
├── admin          verificación, moderación, suspensión
├── location       Haversine y caja geográfica
├── storage        interfaz de imágenes (local hoy; S3/Cloudinary mañana)
└── common         errores (ProblemDetail), seguridad, configuración
```

**Por qué monolito modular:** un solo despliegue gratuito, transacciones locales (esenciales para el inventario) y módulos con fronteras claras que se podrían separar más adelante.

## 2. ERD

```mermaid
erDiagram
    APP_USER ||--o| BUSINESS : "es dueño de"
    APP_USER ||--o{ REFRESH_TOKEN : "tiene"
    APP_USER ||--o{ RESERVATION : "realiza (cliente)"
    APP_USER ||--o{ NOTIFICATION : "recibe"
    APP_USER ||--o{ RESTRICTION_LIFT_LOG : "es levantado en"
    BUSINESS ||--o{ FOOD_LISTING : "publica"
    FOOD_CATEGORY ||--o{ FOOD_LISTING : "clasifica"
    FOOD_LISTING ||--o{ RESERVATION : "recibe"

    APP_USER {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar phone
        varchar role "CLIENT|BUSINESS|ADMIN"
        varchar client_type "PERSON|ORGANIZATION"
        varchar organization_name
        varchar status "ACTIVE|SUSPENDED"
        int no_show_count
        timestamptz restricted_until "restricción temporal (R8)"
        timestamptz terms_accepted_at
        timestamptz created_at
    }
    REFRESH_TOKEN {
        uuid id PK
        uuid user_id FK
        uuid family_id
        varchar token_hash UK "SHA-256, nunca el token"
        timestamptz expires_at
        timestamptz revoked_at
    }
    RESTRICTION_LIFT_LOG {
        uuid id PK
        uuid user_id FK "cliente"
        uuid lifted_by FK "admin"
        timestamptz lifted_at
        timestamptz restricted_until_before
    }
    BUSINESS {
        uuid id PK
        uuid owner_id FK,UK
        varchar name
        text description
        varchar business_type
        varchar address
        varchar neighborhood
        varchar city
        numeric latitude "pin elegido por el negocio"
        numeric longitude
        varchar phone
        varchar opening_hours
        varchar image_url
        varchar verification_status "PENDING|VERIFIED|REJECTED|SUSPENDED"
        varchar status_reason "motivo de rechazo o suspensión"
        timestamptz verified_at
        uuid verified_by FK "admin que verificó"
    }
    FOOD_CATEGORY {
        smallint id PK
        varchar code UK
        varchar name
        numeric kg_per_unit "SUPUESTO documentado, no medición"
    }
    FOOD_LISTING {
        uuid id PK
        uuid business_id FK
        smallint category_id FK
        varchar name
        text description
        numeric original_price
        numeric rescue_price
        boolean is_free
        int total_quantity
        int available_quantity "CHECK >= 0 y <= total"
        timestamptz pickup_start
        timestamptz pickup_deadline
        text pickup_conditions
        text allergens
        varchar image_url
        varchar status "DRAFT|ACTIVE|SOLD_OUT|COMPLETED|EXPIRED|CANCELLED"
        varchar cancel_reason
        timestamptz created_at
    }
    RESERVATION {
        uuid id PK
        uuid listing_id FK
        uuid client_id FK
        int quantity
        numeric unit_price "copia del precio al reservar"
        numeric total_price
        char pickup_code UK
        smallint code_attempts
        varchar status "PENDING|CONFIRMED|PICKED_UP|CANCELLED|EXPIRED"
        timestamptz created_at
        timestamptz picked_up_at
        timestamptz cancelled_at
    }
    NOTIFICATION {
        uuid id PK
        uuid user_id FK
        varchar type
        varchar title
        text message
        uuid reservation_id
        timestamptz read_at
        timestamptz created_at
    }
```

### Decisiones del modelo

- **UUID** como llave primaria: no se pueden adivinar ids ajenos (refuerza el 404 por recurso ajeno).
- **`unit_price` y `total_price` en la reserva:** son una copia del precio al reservar; si el negocio edita la publicación después, la reserva histórica no cambia. El backend los calcula, el cliente nunca los envía.
- **Sin tabla de impacto:** los indicadores se calculan con consultas sobre `reservation` + `food_listing` + `food_category`; así no hay datos redundantes que se desincronicen.
- **Una imagen por publicación** (`image_url`) en el MVP; una tabla de imágenes queda para el roadmap.
- **CHECK en BD** (`available_quantity BETWEEN 0 AND total_quantity`, `is_free → rescue_price = 0`, `pickup_deadline > pickup_start`) como red de seguridad ante errores de la aplicación.
- **Índices:** `(status, pickup_deadline)` para explorar y expirar; `(latitude, longitude)` para la caja geográfica; `reservation(client_id, status)` para el límite de reservas activas; `reservation(listing_id)`.

## 3. Flujo de reserva (concurrencia)

```mermaid
sequenceDiagram
    participant C as Cliente (React)
    participant API as ReservationController
    participant S as ReservationService (@Transactional)
    participant DB as PostgreSQL

    C->>API: POST /api/reservations {listingId, quantity}
    API->>S: reserve(actorId del token, ...)
    S->>S: valida rol, cuenta activa, límite de reservas, org => gratis
    S->>DB: UPDATE food_listing SET available_quantity = available_quantity - :q<br/>WHERE id=:id AND status='ACTIVE' AND available_quantity >= :q AND pickup_deadline > now()
    alt 0 filas afectadas
        S-->>API: 409 Conflict (sin stock / expirada)
    else 1 fila afectada
        S->>DB: SET status='SOLD_OUT' si available_quantity = 0
        S->>DB: INSERT reservation (CONFIRMED, pickup_code, precios calculados)
        S->>DB: INSERT notification (cliente y negocio)
        S-->>API: ReservationResponse
    end
    API-->>C: 201 {pickupCode, ...}
```

**Por qué funciona:** el `UPDATE` condicional es atómico y PostgreSQL bloquea la fila mientras dura la transacción. Dos peticiones simultáneas se serializan: la segunda reevalúa la condición con el valor ya descontado. Es más simple que un bloqueo pesimista explícito y no necesita lecturas previas.

## 4. Seguridad

- Access token JWT de 15 min, **solo en memoria** del frontend.
- Refresh token rotativo en cookie `HttpOnly; SameSite=Strict`; en BD solo se guarda su **hash**; la reutilización de un token ya rotado revoca toda la familia.
- Límite de intentos de login por correo/IP.
- `@PreAuthorize` por rol en el **backend**; el frontend solo oculta botones.
- BCrypt para contraseñas. Errores en formato `ProblemDetail` (RFC 7807).
- Frontend y API comparten origen en producción (imagen única): sin CORS y la cookie `Strict` funciona.

## 5. Despliegue

Una sola imagen Docker en 3 etapas (`node` → `maven` → `jre`): Spring Boot sirve el frontend compilado desde `classpath:/static` con fallback a `index.html`. Render (plan Free) + Neon (PostgreSQL). Detalle en `docs/DESPLIEGUE.md` (se escribe al final).

## 6. Frontend: sistema de diseño y decisiones

- **Stack:** React 18 + Vite + Tailwind 4 (tokens en `@theme` de `frontend/src/index.css`), React Router 6 con carga diferida, Axios, react-leaflet 4.2.1 (la 5.x exige React 19), lucide-react. JavaScript, sin TypeScript.
- **Paleta:** verde profundo (`bosque`), verde suave (`hoja`), blanco cálido (`crema`), beige (`arena`) y naranja (`naranja`) como acento. Los pares texto/fondo se eligieron para superar 4.5:1 (WCAG AA); el naranja de los botones es `#c4551a` con texto blanco (4.9:1).
- **Tipografía:** Fraunces (títulos, cálida y con carácter) + Nunito Sans (cuerpo, legible a 16 px).
- **Mobile-first:** barra inferior para clientes (Explorar, Mapa, Mis reservas, Perfil) y encabezado en escritorio; objetivos táctiles de 44 px o más; sin scroll horizontal (verificado en 390 px).
- **Accesibilidad:** foco visible, etiquetas siempre visibles, errores con `role="alert"`, modal con `aria-modal`, Esc y foco devuelto, respeto de `prefers-reduced-motion`.
- **Sesión:** el access token vive solo en memoria; el refresh es una cookie `HttpOnly` (verificado: `document.cookie` queda vacío). La renovación es de vuelo único: aunque React StrictMode ejecuta el efecto dos veces, se hace UNA sola petición `/auth/refresh`.
- **Mapa:** OpenStreetMap con atribución obligatoria. Los mosaicos públicos de OSM son aptos para desarrollo y demos de bajo tráfico; con mucho tráfico se debería usar un proveedor de mosaicos propio o de pago, y no se hace ninguna geocodificación (las coordenadas las da el negocio con un pin).
- **Ubicación:** API del navegador, nunca solicitada por sorpresa (solo con el botón "Usar mi ubicación", o en silencio si el permiso ya estaba concedido). Si se niega: centro de Bucaramanga.
