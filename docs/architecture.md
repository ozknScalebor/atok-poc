# Architecture

## Overview

```
 Field app (Android / iOS)          AYM web console (React)
        │  REST + offline outbox          │  REST + SSE
        └──────────────┬─────────────────┘
                       ▼
          ATOK server (one deployable, 6 modules)
   core · tracking · messaging · media · interop · notify
                       │  circuit breaker · cache · outbox
                       ▼
     AYDES (simulated: one or more simulator instances)
```

**Hybrid = modular monolith.** The six logical modules from the design (`core`, `tracking`, `messaging`,
`media`, `interop`, `notify`) live in one Spring Boot application and talk through in-process events.
Each module owns its tables and package, so a module can later move to its own service (e.g. `tracking`
when location volume grows) without changing the others. `core` is split into packages
(`identity`, `task`, `symbol`, `drawing`) in the code.

## Key rules implemented

| Rule (source) | How |
|---|---|
| ATOK keeps working when AYDES is down | per-service circuit breakers; reference data cached with source id/version/sync time and served stale with `X-Atok-Stale`; outbound products wait in a transactional outbox; logged-in users keep working (tokens are ATOK's own) |
| Authorization only from AYDES; no AYDES record → no access (TİD) | login calls AYDES identity; roles and category are taken from AYDES on every login |
| 2FA | one-time code via the AYDES SMS gateway (simulated) |
| External user licenses (1 month, warn 7 d / 1 d, auto deactivate, AYM can end early) | `LicenseService` daily sweep + admin actions |
| Device pairing (default 1, change needs AYM approval) | device registered at login, pending until approved; approving beyond the limit revokes the oldest |
| Configurable location interval | AYM setting, read by the apps at sign-in and while running |
| Geofence alerts | JTS prepared geometries, enter/exit events pushed to AYM |
| Cross-group messaging needs AYM approval | conversation stays `PENDING_APPROVAL` until AYM decides |
| Message states sent / delivered / read; offline queue | receipts + client message id as idempotency key; mobile outbox persists unsent items |
| No duplicate data; high-frequency data not copied (EK-1 C.2) | AYDES data only cached; current location / history are *served* (`SERVE`), not pushed |
| Products carry common incident id, product id, version, lifecycle, access class (EK-1 C.4) | `ProductEnvelope` + JSON Schema validation before anything is stored or sent |
| OGC (EK-1 C.6) | OGC API Features style endpoints under `/ogc` (GeoJSON, CRS84 axis order lon,lat) |
| Portable styles (EK-1 C.7) | drawings export SLD 1.1 / SE (`/api/drawings/{id}/sld`) |
| Coordinates: ITRF96, WGS84, MGRS, UTM | web (proj4, mgrs) and mobile (own Kotlin implementation, tests cross-check both) |
| Units: m, km, mi, nmi, m², km², ha, dönüm | web measurement tools; shared mobile code |

## Decisions and alternatives

| Topic | Chosen for PoC | Why | Alternatives |
|---|---|---|---|
| Backend | Java 25 + Spring Boot 4 | GIS/SLD libraries, ecosystem of the identity and map servers, hiring and operations in the public sector | Go (lighter, weaker GIS libraries), .NET 10 |
| Deployment shape | modular monolith | customer has no Kubernetes experience yet; one artifact is simpler to run and still splits later | full microservices |
| Real-time | Server-Sent Events from the server | no extra component in the PoC; works through proxies | dedicated real-time server (Centrifugo-type) in production |
| Web map | MapLibre GL + Terra Draw + Turf + proj4 | open source, vector tiles, drawing modes for all required shapes | OpenLayers (same as AYDES client) |
| Mobile | Kotlin Multiplatform + Compose Multiplatform | one Kotlin code base for UI and logic, native location services, user asked for Kotlin/Java | Flutter (earlier proposal), fully native apps |
| Mobile maps | MapLibre (Android), MapKit (iOS) | open source on Android; no extra SDK on iOS | MapLibre iOS SDK through Swift interop |
| Database | H2 (PostgreSQL mode) for dev, PostgreSQL profile for compose | zero setup for tests; same SQL dialect | PostGIS functions once spatial queries move into the DB |
| Location store | in memory (latest + short history per user) | PoC; 10k users fit easily | Redis/Valkey + partitioned PostGIS table / time-series store |
| Calls | signalling stub only | media server choice is still open | WebRTC SFU / TURN (product to be selected) |

## Assumptions (varsayılmıştır)

- AYDES APIs are REST/JSON; the simulator's paths and fields are our proposal until AYDES publishes its own.
- Service-to-service authentication with AYDES is an API key in the PoC; production is assumed to use OAuth2 client credentials + mTLS.
- The base map comes from AYDES/corporate tile services in production; the PoC uses OpenStreetMap tiles.
- LoRaWAN is out of scope.
