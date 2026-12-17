# ListaJuegos

App web para llevar la cuenta de mis videojuegos: los que tengo, los que estoy jugando, los que quiero comprar y a qué precio están. La empecé para practicar Spring Boot y React y se ha ido haciendo más grande de lo previsto.

Está desplegada en https://paginajuegos.netlify.app (cualquiera puede registrarse; cada usuario solo ve sus datos).

## Qué hace

- Registro e inicio de sesión. La sesión va en una cookie HttpOnly, así que se mantiene al recargar.
- Añadir juegos buscándolos en RAWG: escribes el nombre y la portada, géneros, plataformas, fecha, etc. se rellenan solos.
- Biblioteca con estado (jugando, jugado, pendiente, abandonado...), nota de 1 a 5, horas, fechas y reseña. Se puede filtrar y ordenar.
- Lista de deseos con comparador de precios (solo PC). Marca si el precio está en su mínimo, cerca o por encima, y avisa cuando baja de un precio objetivo que tú pones.
- Historial de precios con gráfico por tienda.
- Rankings propios (top 10 de lo que quieras).
- Tema oscuro y claro, y se ve bien en el móvil.

Los precios salen de Steam (sin clave), IsThereAnyDeal y GG.deals (estas dos necesitan clave gratuita). No he metido tiendas como Eneba, G2A o Instant Gaming porque no tienen una API pública que se pueda usar sin ser afiliado, y no quería hacer scraping.

## Tecnologías

- Backend: Java 17, Spring Boot 3, Spring Security con JWT, JPA/Hibernate, Flyway.
- Base de datos: PostgreSQL (H2 en memoria para las pruebas y el perfil `dev`).
- Frontend: React 18 con Vite, React Router, Axios y Recharts para los gráficos.
- Docker Compose con nginx delante para ejecutarlo en local.

```
navegador -> nginx -> /api -> Spring Boot -> PostgreSQL
                                  |-> RAWG (datos de juegos)
                                  |-> Steam / IsThereAnyDeal / GG.deals (precios)
```

Hay un catálogo común de juegos (`catalog_games`) y luego cada usuario tiene su biblioteca, su wishlist y sus rankings, que siempre se filtran por el usuario que ha iniciado sesión. Los precios se guardan en `price_offers` (los actuales) y `price_history` (el histórico).

## Ejecutarlo en local

Hace falta Docker Desktop.

```bash
cp .env.example .env
```

En el `.env` hay que rellenar al menos:

- `DB_PASSWORD`: cualquier contraseña (por ejemplo, la salida de `openssl rand -base64 32`).
- `JWT_SECRET`: una cadena larga y aleatoria (`openssl rand -base64 48`).
- `AUTH_COOKIE_SECURE=false`, porque en local no hay HTTPS y si no, no se puede iniciar sesión.
- `RAWG_API_KEY` si quieres el buscador (se saca gratis en https://rawg.io/apidocs).

Y luego:

```bash
docker compose up -d --build
```

La app queda en http://localhost. La base de datos y la API no se exponen fuera, solo nginx.

Ojo con dos cosas:
- No uses `docker compose down -v`, que borra el volumen con los datos.
- PostgreSQL solo usa `DB_PASSWORD` la primera vez que crea el volumen. Si la cambias después en el `.env` ya no conecta.

Para desarrollar sin Docker:

```bash
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=dev   # API en :8080 con H2
cd frontend && npm install && npm run dev                           # web en :5173
```

## Claves de APIs

Ninguna es obligatoria, la app funciona sin ellas y dice lo que falta.

| Variable | Para qué | Dónde se consigue |
|---|---|---|
| `RAWG_API_KEY` | Buscador y datos de los juegos | https://rawg.io/apidocs (gratis, uso no comercial) |
| `ITAD_API_KEY` | Precios de tiendas oficiales (GOG, Humble, Fanatical...) e historial | https://isthereanydeal.com/apps/my/ |
| `GGDEALS_API_KEY` | Mejor precio en tiendas de claves | https://gg.deals/api/ |

Steam no necesita clave.

## Despliegue (gratis)

Como es un proyecto para aprender, lo tengo montado con planes gratuitos:

- Netlify: la web (carpeta `frontend`).
- Render: el backend, con su Dockerfile (carpeta `backend`).
- Neon: la base de datos PostgreSQL.

Netlify solo sirve archivos estáticos, así que en `frontend/netlify.toml` hay una regla que reenvía todo lo que empieza por `/api` al backend de Render. Así para el navegador todo está en el mismo dominio y la cookie de sesión funciona sin líos de CORS.

Lo malo del plan gratis de Render es que el backend se duerme a los 15 minutos sin visitas y tarda alrededor de un minuto en despertar. La web lo detecta y enseña un mensaje de "Arrancando el servidor..." mientras reintenta. Y como dormido no puede actualizar precios, hay un workflow de GitHub Actions (`.github/workflows/refresh-prices.yml`) que lo despierta cada 6 horas y le pide que los actualice.

Pasos que seguí:

1. Neon: crear un proyecto en Frankfurt y apuntar los datos de conexión.
2. Render: New > Web Service, con el repo, Language Docker, Root Directory `backend`, plan Free y Health Check Path `/actuator/health`. Variables de entorno:

   | Variable | Valor |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://HOST_DE_NEON/neondb?sslmode=require` |
   | `DB_USERNAME`, `DB_PASSWORD` | los de Neon |
   | `DB_POOL_SIZE` | `5` |
   | `JWT_SECRET` | `openssl rand -base64 48` |
   | `NETLIFY_PROXY_SECRET` | `openssl rand -hex 32` |
   | `PRICES_CRON_TOKEN` | `openssl rand -hex 32` |
   | `AUTH_COOKIE_SECURE` | `true` |
   | `CORS_ALLOWED_ORIGINS` | `https://paginajuegos.netlify.app` |
   | `TRUST_REAL_IP_HEADER` | `false` |
   | `RAWG_API_KEY` | la clave de RAWG |
   | `JAVA_OPTS` | `-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -Xss512k -Duser.timezone=UTC` |

   El `JAVA_OPTS` es para que Java quepa en los 512 MB del plan gratis.
3. En `frontend/netlify.toml`, poner la URL de Render en la regla de `/api`.
4. Netlify: Base directory `frontend` y la variable `NETLIFY_PROXY_SECRET` con el mismo valor que en Render (ámbito Builds y Runtime). Netlify firma cada petición con ese secreto y el backend lo usa para saber la IP real del visitante, que hace falta para los límites de intentos de login.
5. GitHub: en Settings > Secrets and variables > Actions, crear el secreto `PRICES_CRON_TOKEN` con el mismo valor que en Render.

Cada push a `main` vuelve a desplegar Render y Netlify. Los datos no se pierden porque están en Neon; las migraciones de Flyway solo añaden cambios.

### En un servidor propio

Si algún día lo paso a un VPS, está preparado `docker-compose.prod.yml`, que añade Caddy para tener HTTPS automático. Hay que poner en el `.env` `DOMAIN`, `ACME_EMAIL` y `AUTH_COOKIE_SECURE=true`, y arrancar con:

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

Para las copias de seguridad están `scripts/backup-db.sh` y `scripts/restore-db.sh`.

## Variables de entorno

Las más importantes están arriba. La lista completa, con comentarios, está en `.env.example`. Algunas que no he mencionado:

- `JWT_EXPIRATION`: duración de la sesión en ms (24 h por defecto).
- `PRICES_COUNTRY`, `PRICES_CURRENCY`, `GGDEALS_REGION`: región de los precios (`ES`, `EUR`, `es`).
- `PRICES_REFRESH_CRON`: cada cuánto se actualizan los precios si el servidor está encendido.
- `SWAGGER_ENABLED`: activa la documentación de la API en `/swagger-ui.html`.
- `HTTP_PORT`: puerto de nginx en local.

## Pruebas

```bash
cd backend && mvn test          # o con Docker si no tienes Java:
docker run --rm -v "$PWD/backend:/app" -v "$HOME/.m2:/root/.m2" -w /app maven:3.9-eclipse-temurin-17 mvn -B test

cd frontend && npm test
```

En el backend hay pruebas de autenticación, de que un usuario no puede ver los datos de otro, de la biblioteca, la wishlist, los precios y de cómo se leen las respuestas de Steam, IsThereAnyDeal y GG.deals. En el frontend, de los formatos, la validación del registro y algunos componentes.

## Cosas pendientes / limitaciones

- No hay recuperación de contraseña por email.
- Las notificaciones son solo dentro de la app.
- IsThereAnyDeal y GG.deals están hechos siguiendo su documentación, pero solo los he probado con respuestas simuladas porque no tengo sus claves. Steam y RAWG sí están probados de verdad.
- GG.deals solo da el mejor precio de las tiendas de claves, no el de cada tienda por separado.
- El comparador solo vale para juegos de PC.
- No hay tests end-to-end en navegador.
