# pro-1 · Cafetería

Sistema de la Cafetería: menú, punto de venta, inventario de insumos, pedidos a la Tienda, entregas a oficinas y reportes.

Es uno de tres proyectos independientes que se conectan por API:

```
                 (1) pedido de insumos
  CAFETERÍA ───────────────────────────▶ TIENDA (pro-3)
  (pro-1)  ▲                                 │ (2) solicita entrega
     │     │ (4) webhook "entregado"         ▼
     │     └──────────────────────────── REPARTIDORES (pro-2, PWA)
     │                                        ▲
     └────────────────────────────────────────┘
       (5) la Cafetería también pide entregas de comida a oficinas
```

- **URL:** https://juanma021.duckdns.org/pro-1/
- **API:** https://juanma021.duckdns.org/pro-1-api/ (salud: `/pro-1-api/health`)
- **Stack:** Spring Boot 3.5 (Java 21) + MySQL 8, y React 19 + Vite.

## Qué hace

| Módulo | Quién lo usa | Descripción |
|---|---|---|
| Punto de venta | Cajero, gerente | Venta en mostrador o con **entrega en el campus** (se pide a Repartidores). Cada venta descuenta los insumos según la receta. |
| Ventas y entregas | Cajero (solo sus ventas), gerente | Historial, estado de las entregas en tiempo real y cancelación (regresa los insumos). |
| Menú | Gerente | Productos, precios, categorías y **receta**: qué insumos consume cada producto. |
| Inventario | Gerente | Stock, mínimos, SKU de la Tienda, ajustes y bitácora de movimientos. |
| Pedidos a Tienda | Gerente | Pedido de insumos (con sugerencia automática para lo que está bajo stock). Al llegar, **el stock sube solo**. |
| Reportes | Gerente | Ventas por día, productos más vendidos, totales por tipo, método de pago y cajero. |
| Usuarios | Gerente | Alta, edición y desactivación de cajeros y gerentes. |

### Funciona aunque los otros sistemas estén caídos

- La venta en mostrador no depende de nadie.
- Si la Tienda o Repartidores no responden, el pedido o la entrega se guarda en **Pendiente de envío** y se reintenta solo cada 2 minutos. También hay un botón para reintentar a mano.
- Si la integración falla del todo, el gerente puede usar **Marcar como recibido** y el stock se suma igual.
- Los webhooks son idempotentes: si "entregado" llega varias veces (reintentos o el Background Sync de la PWA), el stock sube **una sola vez**.

## Estructura

```
pro-1/
├── backend/            Spring Boot · Dockerfile · Jenkinsfile
├── frontend/           React + Vite · Dockerfile · Jenkinsfile · nginx.conf
├── nginx/
│   ├── pro-1.conf      rutas /pro-1/ y /pro-1-api/ en el proxy compartido
│   └── deploy-routes.sh  las publica, valida con nginx -t y revierte si fallan
├── infra/              infra COMPARTIDA de los 3 proyectos (nginx, mysql, certbot): se levanta una vez a mano
├── docs/
│   ├── contratos-integracion.md   JSON con Tienda y Repartidores (compartir con esos equipos)
│   └── despliegue-ec2.md          pasos en el servidor
└── docker-compose.yml  pro1-api + pro1-front en la red pro1-net
```

## Correr en local

Requisitos: Java 21 o más reciente, Maven y Node 22 o más reciente. No necesitas MySQL: el perfil `dev` usa H2 en memoria.

```bash
# Terminal 1: API en http://localhost:8080
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Terminal 2: frontend en http://localhost:5173/pro-1/
cd frontend
npm install
npm run dev
```

Usuarios de prueba: `gerente` / `gerente123` y `cajero` / `cajero123`. Se crean solo si la base está vacía.

Para probar un webhook en local:

```bash
curl -X POST http://localhost:8080/integraciones/entregas \
  -H 'X-API-KEY: dev-inbound-key' -H 'Content-Type: application/json' \
  -d '{"entregaId":"1","referenciaExterna":"CAF-PEDIDO-1","estado":"ENTREGADO"}'
```

Pruebas automáticas (también corren dentro del `docker build`):

```bash
cd backend && mvn test
```

## API (rutas internas; en el servidor llevan el prefijo `/pro-1-api`)

| Método y ruta | Rol |
|---|---|
| `GET /health` | público |
| `POST /auth/login`, `GET /auth/me` | público / autenticado |
| `GET /productos`, `GET /categorias` | cajero, gerente |
| `POST /productos`, `PUT /productos/{id}` | gerente |
| `POST /ventas`, `GET /ventas`, `GET /ventas/entregas-activas`, `POST /ventas/{id}/reintentar-entrega` | cajero, gerente |
| `POST /ventas/{id}/cancelar` | gerente |
| `GET/POST /insumos`, `PUT /insumos/{id}`, `POST /insumos/{id}/ajustes`, `GET /insumos/bajo-stock`, `GET /insumos/movimientos` | gerente |
| `GET/POST /pedidos-insumos`, `POST /pedidos-insumos/{id}/reintentar`, `/recibir`, `/cancelar` | gerente |
| `GET /tienda/catalogo`, `GET /integraciones-estado` | gerente |
| `GET /reportes/resumen?desde=&hasta=` | gerente |
| `GET/POST /usuarios`, `PUT /usuarios/{id}` | gerente |
| `POST /integraciones/entregas`, `POST /integraciones/pedidos`, `GET /integraciones/ping` | otros sistemas (`X-API-KEY`) |

El detalle del JSON entre sistemas está en [docs/contratos-integracion.md](docs/contratos-integracion.md).

## Configuración (variables de entorno del backend)

| Variable | Para qué |
|---|---|
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | conexión a `pro1_db` |
| `JWT_SECRET` | firma del login (32 caracteres o más) |
| `INBOUND_API_KEY` | llave que Tienda y Repartidores deben mandar al llamarnos |
| `TIENDA_BASE_URL`, `TIENDA_API_KEY` | para llamar a pro-3 |
| `REPARTIDORES_BASE_URL`, `REPARTIDORES_API_KEY` | para llamar a pro-2 |
| `PUBLIC_BASE_URL` | URL pública de esta API (se manda como `callbackUrl`) |
| `SEED_DEMO_DATA` | `true` carga un menú e inventario de ejemplo si la base está vacía |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | primer gerente |

En el servidor los secretos vienen de Jenkins Credentials. Ver [docs/despliegue-ec2.md](docs/despliegue-ec2.md).

## Ambientes

| Ambiente | Rama | URL | Contenedores | Jenkins |
|---|---|---|---|---|
| Producción | `prod` | https://juanma021.duckdns.org/pro-1/ | `pro1-api-prod`, `pro1-front-prod` | `pro1-backend-prod`, `pro1-frontend-prod` |
| Pruebas | `test` | https://juanma021.duckdns.org/test/pro-1/ | `pro1-api-test`, `pro1-front-test` | `pro1-backend-test`, `pro1-frontend-test` |

Los dos ambientes usan la base `pro1_db` y la red `pro1-net`. Flujo: `develop` → PR → `test` → PR → `prod`.
