# ATOK – proof of concept

ATOK is a disaster field-operations system: a **mobile app for field personnel** (Android, iOS), a
**web command console** for the disaster management centre (AYM) and a **backend** that connects
them to the institution's master system **AYDES**.

AYDES is not reachable during the PoC, so this repository also contains:

- **the data contracts** ATOK sends to AYDES (JSON Schema + samples) – prepared and validated, but
  *not sent* by default (`DRY_RUN`), and
- **an AYDES simulator** that serves the data ATOK receives from AYDES. It can run as one process or
  as several processes, each exposing a subset of the AYDES services.

| Part | Path | Stack |
|---|---|---|
| AYDES contracts | `backend/atok-contracts` | JSON Schema 2020-12, GeoJSON (RFC 7946), Java records |
| AYDES simulator | `backend/aydes-simulator` | Java 25, Spring Boot 4 |
| ATOK server (modular monolith) | `backend/atok-server` | Java 25, Spring Boot 4, Resilience4j, JTS, H2 / PostgreSQL |
| Load test | `backend/load-test` | Gatling (10,000 users) |
| Web console (AYM) | `web` | React 19, TypeScript, MapLibre GL, Terra Draw, Turf, proj4, i18next |
| Mobile apps | `mobile` | Kotlin Multiplatform + Compose Multiplatform; Android (Kotlin + Java), iOS (Swift shell) |

UI languages: **English and Turkish** everywhere (switchable at runtime).

## Quick start

Requirements: JDK 25, Maven 3.9, Node 22. (Docker alternative: `docker compose up --build`, then open http://localhost:8081.)

```bash
# 1. AYDES simulator (port 8090) and ATOK server (port 8080)
cd backend && mvn -q -DskipTests package
java -jar aydes-simulator/target/aydes-simulator-*-exec.jar &
java -jar atok-server/target/atok-server-*.jar &

# 2. some live field users on the map (optional)
node ../scripts/demo-seed.mjs 300

# 3. web console on http://localhost:5173
cd ../web && npm ci && npm run dev
```

Sign in with `aym.admin` / `Atok.2026!`. The one-time code is shown on screen (`atok.auth.expose-dev-otp`,
development only). Field accounts: `user00001` … `user10000`, `field.afad`, `field.ngo`, `field.intl` (same password).

Mobile: open `mobile/` in Android Studio, or `./gradlew :androidApp:installDebug`. The Android emulator
reaches the host server at `http://10.0.2.2:8080` (editable on the sign-in screen). iOS: see
[docs/mobile-distribution.md](docs/mobile-distribution.md).

## Tests

| Command | What |
|---|---|
| `cd backend && mvn verify` | contract tests, simulator contract tests, server integration tests |
| `cd web && npm test` | coordinates, units, i18n parity, map features, sign-in flow |
| `cd mobile && ./gradlew :shared:testAndroidHostTest` | coordinates (cross-checked with proj4/mgrs), units, i18n, offline outbox, sign-in + sync |
| `cd backend && mvn -pl load-test gatling:test -Dusers=10000` | load test (server and simulator must be running) |

## CI (GitHub Actions)

| Workflow | Does |
|---|---|
| `backend` | build + all backend tests |
| `web` | lint, typecheck, tests, production build |
| `android` | shared tests, release APK (signed if the keystore secret exists) |
| `ios` | shared tests on the iOS simulator, Xcode build; signed Ad Hoc / Enterprise IPA when signing secrets exist, otherwise an unsigned IPA |
| `load-test` | starts simulator + server and runs **10,000 simulated users**; summary in the job page, HTML report as artifact |
| `distribute` | publishes an install page on GitHub Pages: APK link, iOS over-the-air link, hosted web console |
| `commitlint` | enforces [Conventional Commits](https://www.conventionalcommits.org) |

## Documentation

- [Architecture and decisions](docs/architecture.md)
- [AYDES integration: contracts and simulator](docs/aydes-integration.md)
- [Installing the mobile apps without a store](docs/mobile-distribution.md)
- [Load test](docs/load-test.md)

Not real data: everything in the simulator is generated. Do not load real personnel data into the PoC.
