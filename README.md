# ListaJuegos

Gestor personal de videojuegos: biblioteca con estados, puntuaciones y reseñas; lista de deseos con **comparador de precios**, **historial de precios** y **alertas de precio objetivo**; rankings personalizados.

## Funcionalidades

- **Cuentas de usuario**: registro, inicio de sesión (con usuario o email), cierre de sesión y sesión persistente al recargar. JWT en cookie `HttpOnly` + `SameSite=Strict`; protección CSRF, límite de intentos de login y aislamiento total de datos entre usuarios.
- **Añadir juegos con RAWG**: buscador con resultados en vivo (debounce, cancelación de peticiones, caché, navegación con teclado) que muestra portada, nombre, año y plataformas. Al elegir un juego se rellenan automáticamente portada, descripción, géneros, desarrolladores, editores, plataformas, fecha, valoración e IDs externos (RAWG y Steam). Detección de duplicados. Si RAWG no está configurado se puede añadir el juego solo con su nombre.
- **Biblioteca**: estados (Jugando, Jugado, Pendiente, Comprado, Abandonado, Deseado), plataforma, puntuación de 1 a 5, horas jugadas, fechas de inicio y fin, reseñas. Búsqueda, filtros combinables (varios estados, género, plataforma, puntuación mínima, con/sin reseña), 7 criterios de orden y paginación.
- **Ficha de juego** (`/games/:id`): datos del catálogo, tus datos personales editables, reseña, comparador e historial de precios.
- **Comparador de precios** (solo juegos de PC): ofertas ordenadas de menor a mayor, separando **tiendas oficiales** y **marketplaces de claves**, con precio actual y original, descuento, moneda, activación (DRM), edición, región, comisiones, cupones, enlace y fecha de comprobación.
- **Historial de precios**: la aplicación registra los precios periódicamente (y, con IsThereAnyDeal, importa el último año). Gráfico interactivo por tienda con periodos 7d/30d/90d/1a/todo, tiendas activables, tooltip, vista de tabla y lista de subidas/bajadas. Muestra precio actual más bajo, mínimo/máximo/media registrados, tienda más barata, diferencia con el mínimo y último registro. Se distingue el **mínimo registrado por la app** del **mínimo histórico global** del proveedor.
- **Wishlist inteligente**: mejor precio, tienda, descuento, mínimo registrado y diferencia, indicadores con color **y texto** (verde: en mínimo; azul: nuevo mínimo; naranja: cerca del mínimo; rojo: por encima), orden por precio/descuento/cercanía al mínimo, precio objetivo con notificaciones en la app, ofertas destacadas en el inicio. No se comparan plataformas incompatibles (consolas).
- **Rankings** personalizados con varias listas y reordenación.
- **Interfaz** renovada: tema oscuro por defecto (y claro), diseño responsive, skeletons, estados vacíos, toasts, diálogos de confirmación, accesibilidad (foco, ARIA, contraste, `prefers-reduced-motion`).

## Tecnologías

| Capa | Tecnología |
|---|---|
| Backend | Java 17, Spring Boot 3.3, Spring Security 6 (JWT, jjwt 0.12), Spring Data JPA/Hibernate 6, Flyway, Caffeine, Actuator, springdoc-openapi |
| Base de datos | PostgreSQL 16 (H2 en memoria para el perfil `dev` y las pruebas) |
| Frontend | React 18, Vite 5, React Router 6, Axios, Recharts, lucide-react, Inter |
| Infraestructura | Docker, Docker Compose, nginx (proxy + estáticos), Caddy (HTTPS opcional) |
| Pruebas | JUnit 5, MockMvc, MockRestServiceServer, Vitest, Testing Library |

## Arquitectura

```
navegador ──► nginx (frontend:80) ──/api──► Spring Boot (backend:8080, red interna) ──► PostgreSQL (db, red interna)
                                                   │
                                                   ├─► RAWG (catálogo)
                                                   └─► Proveedores de precios (Steam · IsThereAnyDeal · GG.deals)
```

- **Catálogo global** (`catalog_games`) compartido, separado de las **bibliotecas personales** (`library_entries`) y la **wishlist** (`wishlist_items`). Reseñas y rankings cuelgan de la entrada de biblioteca. Todas las consultas filtran por el usuario autenticado.
- **Precios**: interfaz `PriceProvider` (una implementación por proveedor). `PriceService` los ejecuta en paralelo con límites de tiempo, aislando fallos; `PricePersistenceService` guarda las ofertas actuales (`price_offers`), el historial (`price_history`, con origen `APP` o `ITAD`) y genera notificaciones. Cada proveedor tiene su propio limitador de ritmo y respeta `Retry-After` en los 429.
- **Tarea programada** (`PriceRefreshScheduler`) que actualiza los precios caducados de los juegos en alguna wishlist, por lotes.
- **Migraciones** con Flyway: `V1` reproduce el esquema antiguo y `V2` lo transforma conservando los datos (con tablas de respaldo `legacy_*_backup`).
- Los importes se guardan como `BigDecimal`/`NUMERIC`.

## Instalación y ejecución local

### Requisitos
- Docker Desktop (o Docker Engine + Compose v2).
- Para desarrollo sin Docker: JDK 17 y Maven 3.9, Node 20.

### Con Docker (recomendado)

```bash
cp .env.example .env
# Edita .env: como mínimo DB_PASSWORD y JWT_SECRET
#   openssl rand -base64 32   -> DB_PASSWORD
#   openssl rand -base64 48   -> JWT_SECRET
# Para usarla por http://localhost pon AUTH_COOKIE_SECURE=false
docker compose up -d --build
```

Abre http://localhost. PostgreSQL y la API **no** se publican en el host; solo nginx (puerto `HTTP_PORT`, 80 por defecto).

Para desarrollo (PostgreSQL en `127.0.0.1:5432`, API en `127.0.0.1:8080` y Swagger activado):

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
```

> El volumen `gestorjuegos_postgres_data` se conserva entre reinicios. **No uses `docker compose down -v`**: borraría los datos.
> PostgreSQL solo aplica `DB_PASSWORD` al crear el volumen. Si ya existe, la contraseña es la antigua; para cambiarla:
> `docker compose exec db psql -U postgres -c "ALTER USER postgres PASSWORD 'nueva'"` y actualiza `.env`.

### Sin Docker

```bash
# Backend con H2 en memoria (sin PostgreSQL), Swagger en http://localhost:8080/swagger-ui.html
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=dev
# Frontend (proxy de /api a :8080)
cd frontend && npm install && npm run dev     # http://localhost:5173
```

Para usar PostgreSQL local sin el perfil `dev`, define `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` y `JWT_SECRET`.

## Configuración de APIs externas

Todas las claves son opcionales: la aplicación funciona sin ellas y muestra qué falta.

| Variable | Para qué | Cómo conseguirla |
|---|---|---|
| `RAWG_API_KEY` | Buscador y datos automáticos de juegos | Crea una cuenta en https://rawg.io y pide la clave en https://rawg.io/apidocs. Plan gratuito: 20 000 peticiones/mes; exige atribución (la app enlaza a RAWG) y su uso gratuito es para proyectos no comerciales. |
| `ITAD_API_KEY` | Precios de tiendas oficiales (Fanatical, Green Man Gaming, Humble Store, GOG, Epic…), mínimo histórico global e historial del último año | Inicia sesión en https://isthereanydeal.com, registra una aplicación en https://isthereanydeal.com/apps/my/ y copia la *API key*. Límite: 1000 peticiones / 5 min. Sus condiciones exigen mencionar a ITAD (la app lo hace) y no alterar precios ni enlaces. |
| `GGDEALS_API_KEY` | Mejor precio actual e histórico en marketplaces de claves (agregado) | Cuenta en https://gg.deals → ajustes → API (https://gg.deals/api/). Límite gratuito: 100 juegos/min, 1000/hora. |
| Steam | Precio oficial de Steam | No requiere clave (API pública de la tienda). Se puede desactivar con `STEAM_PRICES_ENABLED=false`. |

Sin `RAWG_API_KEY` el Steam App ID se intenta resolver con el buscador público de Steam por coincidencia exacta de nombre.

## Variables de entorno

| Variable | Obligatoria | Por defecto | Descripción |
|---|---|---|---|
| `DB_PASSWORD` | Sí | — | Contraseña de PostgreSQL |
| `JWT_SECRET` | Sí | — | Secreto de firma (≥ 32 caracteres) |
| `DB_NAME`, `DB_USERNAME` | No | `lista_juegos`, `postgres` | Base de datos |
| `JWT_EXPIRATION` | No | `86400000` | Duración de la sesión (ms) |
| `AUTH_COOKIE_SECURE` | No | `true` | Cookie solo por HTTPS (`false` para http://localhost) |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:5173` | Orígenes permitidos (separados por comas) |
| `RAWG_API_KEY`, `ITAD_API_KEY`, `GGDEALS_API_KEY` | No | vacío | Ver tabla anterior |
| `PRICES_COUNTRY`, `PRICES_CURRENCY`, `GGDEALS_REGION` | No | `ES`, `EUR`, `es` | Región y moneda de los precios |
| `PRICES_REFRESH_CRON` | No | `0 15 */6 * * *` | Actualización periódica (UTC) |
| `HTTP_PORT` | No | `80` | Puerto publicado por nginx |
| `SWAGGER_ENABLED` | No | `false` | Documentación en `/swagger-ui.html` |
| `APP_LOG_LEVEL` | No | `INFO` | Nivel de log de la aplicación |
| `DOMAIN`, `ACME_EMAIL` | Solo producción | — | Dominio y email para el certificado HTTPS |
| `NETLIFY_PROXY_SECRET` | Solo con Netlify | vacío | Secreto del proxy firmado de Netlify (≥ 32 caracteres, igual en Netlify y en el servidor) |
| `TRUST_REAL_IP_HEADER` | No | `true` | Confiar en `X-Real-IP` de nginx; `false` en Render |
| `PORT` | No | `8080` | Puerto del backend (Render lo define solo) |
| `DB_URL`, `DB_POOL_SIZE` | No | local, `10` | Conexión JDBC (p. ej. Neon) y tamaño del pool |

## Despliegue en producción

1. Servidor con Docker, un dominio cuyo DNS apunte a él y puertos 80/443 abiertos.
2. Copia el proyecto, crea `.env` con secretos nuevos, `AUTH_COOKIE_SECURE=true`, `DOMAIN` y `ACME_EMAIL`.
3. Arranca con HTTPS automático (Caddy + Let's Encrypt):
   ```bash
   docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
   ```
4. Copias de seguridad diarias (`pg_dump`, conserva 14 días):
   ```bash
   chmod +x scripts/*.sh
   ./scripts/backup-db.sh                 # manual
   # cron: 0 3 * * * cd /ruta/al/proyecto && ./scripts/backup-db.sh >> backups/backup.log 2>&1
   ./scripts/restore-db.sh backups/lista_juegos-AAAAMMDD-HHMMSS.dump   # restaurar
   ```

Medidas incluidas: contenedores con `restart: unless-stopped`, health checks, backend sin root y con sistema de ficheros de solo lectura, rotación de logs, límites de peticiones en nginx y en la API, cabeceras de seguridad (CSP, HSTS con Caddy, `X-Frame-Options`), Swagger desactivado, Actuator limitado a `/actuator/health`.

### Despliegue gratuito: Netlify (web) + Render (backend) + Neon (PostgreSQL)

Netlify solo sirve archivos estáticos: no ejecuta Java ni PostgreSQL. Por eso cada parte va a un servicio con plan gratuito:

| Parte | Servicio | Limitaciones del plan gratuito |
|---|---|---|
| Web (React) | Netlify | — |
| Backend (Spring Boot, Docker) | Render, *Free web service* | Se duerme tras 15 min sin visitas; la siguiente tarda ~1 min en arrancar. 512 MB de RAM |
| Base de datos | Neon, *Free plan* | 1 GB; se suspende si no se usa y despierta en menos de un segundo |

Netlify reenvía `/api/*` al backend (`frontend/netlify.toml`), de modo que para el navegador todo queda en
`paginajuegos.netlify.app` y la cookie de sesión funciona. Como el proxy de Netlify espera como máximo 26 s, la
primera visita tras dormir recibe 502/504: la web lo detecta, muestra "Arrancando el servidor…" y reintenta sola.
Mientras el backend duerme, la actualización periódica de precios no se ejecuta (se actualizan al volver a usarlo).

1. **Neon** (neon.com): crea un proyecto (región Frankfurt). En *Connect* copia host, base de datos, usuario y contraseña.
   La URL JDBC queda así: `jdbc:postgresql://HOST/BASE?sslmode=require`.
2. **Render** (render.com): *New → Web Service*, conecta el repositorio de GitHub y elige:
   - Language: **Docker**, Root Directory: **`backend`**, Region: Frankfurt, Instance type: **Free**.
   - Health Check Path: `/actuator/health`.
   - Environment variables:

     | Variable | Valor |
     |---|---|
     | `DB_URL` | la URL JDBC de Neon |
     | `DB_USERNAME`, `DB_PASSWORD` | los de Neon |
     | `DB_POOL_SIZE` | `5` |
     | `JWT_SECRET` | `openssl rand -base64 48` |
     | `NETLIFY_PROXY_SECRET` | `openssl rand -hex 32` (el mismo valor irá en Netlify) |
     | `AUTH_COOKIE_SECURE` | `true` |
     | `CORS_ALLOWED_ORIGINS` | `https://paginajuegos.netlify.app` |
     | `TRUST_REAL_IP_HEADER` | `false` (en Render no hay nginx delante) |
     | `RAWG_API_KEY` | tu clave de RAWG (y opcionalmente `ITAD_API_KEY`, `GGDEALS_API_KEY`) |
     | `JAVA_OPTS` | `-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -Xss512k -Duser.timezone=UTC` (cabe en 512 MB) |

   Al terminar, Render da una URL del tipo `https://NOMBRE.onrender.com`. Comprueba `https://NOMBRE.onrender.com/actuator/health` → `{"status":"UP"}`.
3. **`frontend/netlify.toml`**: sustituye `BACKEND_DOMAIN_AQUI` por `NOMBRE.onrender.com` y haz push.
4. **Netlify** (Site configuration):
   - Build & deploy → Base directory: `frontend` (el resto lo toma de `netlify.toml`).
   - Environment variables → `NETLIFY_PROXY_SECRET` con **el mismo valor** que en Render, ámbito *Builds* y *Runtime*.
   - Vuelve a desplegar (Deploys → Trigger deploy).
5. Comprueba que `https://paginajuegos.netlify.app/api/auth/me` responde 401 en JSON (llega al backend) y regístrate desde la web.

Con el proxy firmado, Netlify añade a cada petición una firma (`X-Nf-Sign`) y la IP real del visitante
(`X-Nf-Client-Connection-Ip`); el backend solo usa esa IP para los límites de registro e inicio de sesión si la firma es válida.
La misma configuración de Netlify sirve si más adelante el backend pasa a un VPS con `docker-compose.prod.yml`
(en ese caso `TRUST_REAL_IP_HEADER=true` y `BACKEND_DOMAIN_AQUI` = el `DOMAIN` del servidor).

## Pruebas

```bash
# Backend (unitarias + integración con H2), sin JDK local:
docker run --rm -v "$PWD/backend:/app" -v "$HOME/.m2:/root/.m2" -w /app maven:3.9-eclipse-temurin-17 mvn -B test
# o, con Maven instalado:
cd backend && mvn test

# Frontend
cd frontend && npm test && npm run build
```

- Backend: 32 pruebas — autenticación (cookies, CSRF, fuerza bruta, validación, tokens inválidos), aislamiento de datos entre usuarios, biblioteca (CRUD, filtros combinados, reseñas, rankings, borrado en cascada), wishlist, comparador, historial, alertas y parseo de las respuestas de Steam, IsThereAnyDeal y GG.deals.
- Frontend: 19 pruebas — formato, errores, validación del registro, construcción de series del gráfico, componentes y formulario de login.

## Limitaciones conocidas

- **Eneba, Kinguin, G2A e Instant Gaming no están integradas**: no ofrecen una API pública de precios autorizada y verificable (Eneba y Kinguin solo tienen APIs para comerciantes/afiliados aprobados). No se usan endpoints inventados ni *scraping*. Sus precios pueden aparecer de forma agregada a través de GG.deals.
- **Fanatical, Green Man Gaming, Humble Store, GOG, Epic** se obtienen a través de IsThereAnyDeal (requiere `ITAD_API_KEY`); no hay integraciones directas con esas tiendas.
- **GG.deals** devuelve solo el mejor precio agregado de los marketplaces de claves, sin desglose por tienda, por eso se muestra como una única oferta «GG.deals (mejor precio en marketplaces)».
- El comparador solo funciona para **juegos de PC** con Steam App ID conocido (o encontrado en ITAD).
- El historial «registrado» empieza cuando un juego se añade a una wishlist; antes de eso solo existe el mínimo global de ITAD/GG.deals, si están configurados.
- Las respuestas de RAWG, IsThereAnyDeal y GG.deals se han implementado según su documentación/especificación oficial y se prueban con respuestas simuladas; **no se han podido probar en vivo** por no disponer de claves. Steam sí se ha probado en vivo.
- No hay pruebas E2E en navegador (Playwright/Cypress) ni recuperación de contraseña por email.
- Las notificaciones son internas de la aplicación (sin email/push).
