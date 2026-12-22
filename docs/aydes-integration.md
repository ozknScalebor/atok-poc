# AYDES integration

## Outbound: what ATOK prepares for AYDES (EK-1 C.4)

Every product is wrapped in one envelope (`backend/atok-contracts/src/main/resources/schemas/aydes/v1/outbound/product-envelope.schema.json`):

| Field | Meaning |
|---|---|
| `schemaVersion` | contract version (`1.0`) |
| `productType` | one of the 9 types below |
| `productId`, `version` | stable id + increasing version per change |
| `commonIncidentId` | shared incident id, `TR-YYYY-XX-NNNNNN` or `NONE` (EK-1 C.5) |
| `lifecycleStatus` | `CREATED`, `UPDATED`, `DELETED`, `ARCHIVED` |
| `accessClass` | `PUBLIC`, `INTERNAL`, `RESTRICTED`, `CONFIDENTIAL` |
| `deliveryMode` | `PUSH` (sent to AYDES) or `SERVE` (AYDES pulls from ATOK; no copy, EK-1 C.2) |
| `sourceSystem`, `producedAt`, `crs` | `ATOK`, timestamp, `OGC:CRS84` (lon, lat) |
| `payload` | GeoJSON Feature / FeatureCollection or JSON, per type |

| Product | Delivery | Payload |
|---|---|---|
| CURRENT_LOCATION | SERVE (`GET /ogc/products/current-location`) | FeatureCollection of latest positions |
| LOCATION_HISTORY | SERVE (`GET /ogc/products/location-history/{personnelId}`) | LineString + timestamps |
| SYMBOL | PUSH | Point with corporate symbol code and set version |
| TACTICAL_DRAWING | PUSH | geometry + style + source parameters (circle centre/radius, arrow head) |
| TASK | PUSH (only for task types ATOK is master of) | task |
| GEOFENCE_ALERT | PUSH | enter/exit event |
| MEDIA | PUSH (metadata only; file stays in ATOK) | geotag, time, hash, download link |
| ANALYSIS_RESULT | PUSH | e.g. nearest-personnel result |
| OPERATION_SUMMARY | PUSH (hourly or on demand) | counts per incident |

Samples: `backend/atok-contracts/src/main/resources/samples/aydes/v1/outbound/`. Contract tests validate every
sample and several invalid cases.

**Sending is off by default.** `atok.aydes.outbound-mode=DRY_RUN` prepares, validates and stores each product
as `HELD_DRY_RUN` (see *AYDES integration* page in the console, or `GET /api/interop/outbox`). An AYM admin
can switch to `SEND`; held products can be released at the same time. Products that fail validation are kept as
`INVALID` with the errors and never sent.

## Inbound: what ATOK reads from AYDES (EK-1 C.3)

| AYDES service (simulated) | Path | Used for |
|---|---|---|
| identity | `/identity/v1/authenticate`, `/users/{username}`, `/personnel/{id}` | sign-in, roles, category |
| organization | `/organization/v1/institutions`, `/ngo-verifications/{id}` | institutions, teams, groups, NGO verification |
| incident | `/incident/v1/incidents` | common incident ids |
| gis | `/gis/v1/collections`, `/collections/{id}/items`, `/geocode` | assembly areas, shelters, depots, active faults, risk zones, addresses |
| symbology | `/symbology/v1/symbol-sets/default` | corporate symbol set |
| task | `/task/v1/tasks` | tasks mastered by AYDES |
| routing | `/routing/v1/route` | routes |
| sms | `/sms/v1/messages` | one-time codes |
| inbox | `/inbox/v1/products` | receives ATOK products in `SEND` mode and validates them against the schema |

Every cached record keeps `sourceSystem`, `sourceId`, `sourceVersion` and the sync time (EK-1 C.2).

## Running one or several AYDES services

```bash
# everything in one process
java -jar aydes-simulator-*-exec.jar
# split, e.g. GIS on its own host
java -jar aydes-simulator-*-exec.jar --sim.enabled-services=identity,organization,incident,symbology,task,sms,inbox
java -jar aydes-simulator-*-exec.jar --server.port=8091 --sim.enabled-services=gis,routing
# point ATOK at the split services
AYDES_GIS_URL=http://localhost:8091/gis/v1 AYDES_ROUTING_URL=http://localhost:8091/routing/v1 java -jar atok-server-*.jar
```

`docker-compose.yml` runs the split setup. Data is generated from a fixed seed, so all instances agree.

## Fault injection

`PUT /sim/v1/chaos/{service}` with `{"outage":true,"latencyMs":0,"errorRate":0}` (also on the console's integration page).
Useful checks: identity outage → new sign-ins fail with `AYDES_UNAVAILABLE`, signed-in users keep working; GIS outage →
layers come from cache with `X-Atok-Stale: true`; inbox outage in `SEND` mode → products wait and are retried.
