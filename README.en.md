# Detection System Home API — Code Documentation

[Português](README.md) | **English**

> Full source code review on **2026-12-21** (branch `master`, commit `ec67982` + uncommitted changes).
> Replaces the 2026-12-11 version. The code is always the source of truth: when you change this file, update `README.md` too.
> Package paths are relative to `src/main/java/com/coelhotechne/detection_system_home_api/`.

> 🚧 **This project is continuously being updated.** The code and this documentation evolve together; any startup failures will be fixed as development progresses.

## Table of contents

1. [Overview](#1-overview)
2. [Stack and build](#2-stack-and-build)
3. [Configuration and running](#3-configuration-and-running)
4. [Architecture and conventions](#4-architecture-and-conventions)
5. [Authentication and authorization](#5-authentication-and-authorization)
6. [REST and WebSocket endpoint map](#6-rest-and-websocket-endpoint-map)
7. [Modules](#7-modules)
8. [Main flows](#8-main-flows)
9. [Tests](#9-tests)
10. [Project status](#10-project-status)
11. [Additional documents](#11-additional-documents)

---

## 1. Overview

Java/Spring Boot REST API for Coelho Techne's *smart home* detection system. The system:

- **Ingests IoT sensor events** over **MQTT**: detection, status, telemetry and self-test results. By default, the payload must be **signed with HMAC**. Signature v2 includes a timestamp and is protected against replay.
- **Records detections** from sensors (MQTT) and cameras (REST), with rules per niche/type and deduplication by event and by track.
- **Raises alerts** from detections, status changes, battery, telemetry thresholds, drone flight events and system node outages. Alerts are deduplicated, can escalate in severity and are delivered over **STOMP/WebSocket** to subscribed devices.
- **Stores telemetry** as a time series per metric, with configurable thresholds with hysteresis and automatic retention.
- **Homologates (approves for use) sensors** (self-test over MQTT) and **cameras** (RTSP `DESCRIBE` handshake with Basic/Digest).
- Manages **fixed and PTZ cameras**, zones, locations, users and notification devices.
- Manages **system nodes** (`serverCoupling`): external machines (gateways, drone controllers, recorders…) that authenticate with a key, send heartbeats with platform data and raise an alert when they go offline.
- Manages **drones** (`sentinelRegistry`) and receives batches of status reports and flight events sent by a controller node. The controller couples a drone using the drone's own key.
- Provides **autonomous agents** (AI/automation) that act on behalf of a user, with a permission matrix, autonomy level and audit trail.
- Manages **smart watches** (`watchActuator`) and defines the API used by the watch: heartbeat with vital signs, events (SOS, fall, geofence…), an alert inbox with user responses, and audio exchange with the operator. *In development.*
- Can run as a **cluster**: node heartbeat, leases for scheduled jobs, MQTT shared subscriptions, an event bus between instances and cloud environment detection (provider, runtime, region, zone).

## 2. Stack and build

| Item | Value |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot **4.1.0** (parent), Jackson 3 (`tools.jackson`) |
| Build | Maven (`mvnw` / `mvnw.cmd` wrapper) |
| Database | MySQL (`mysql-connector-j`), JPA/Hibernate. Some columns use MySQL/MariaDB-specific SQL (e.g. the generated column `open_dedup_key` in `alert`) |
| Security | Spring Security + JWT (`jjwt` **0.11.5**) + BCrypt; device and node keys hashed with SHA-256 |
| Messaging | Eclipse Paho MQTT v3 1.2.5 (ingestion with manual ack, commands, cluster bus); STOMP over WebSocket (simple in-memory broker) for alerts and watch audio |
| API documentation | springdoc-openapi 2.8.13 (Swagger is public only if `springdoc.api-docs.enabled=true`) |
| Observability | Actuator (`health`, `info`, `metrics`), Micrometer (MQTT ingestion, detection, alert and telemetry metrics), `mqtt` and `cluster` health indicators |
| Other | Lombok, Bean Validation; Spring Integration and Thymeleaf are declared in `pom.xml` but not used |

```powershell
.\mvnw.cmd -o compile          # compiles (verified on 2026-12-21)
.\mvnw.cmd test                # see §9 about the "test" profile
```

## 3. Configuration and running

### Prerequisites

- MySQL at `localhost:3306` (the `dev` profile creates the `detectionSystem` schema).
- An MQTT broker at `tcp://localhost:1883` (e.g. Mosquitto). Required for sensor ingestion, commands and the cluster bus.

### Starting the application (`dev` profile)

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

The base `application.properties` **defines neither a datasource nor `app.jwt.secret`**, and uses `ddl-auto=validate`. Outside the `dev` profile you must therefore provide a database, a JWT secret and an existing schema.

### First access

If the user table is empty and `app.bootstrap.admin-email`/`admin-password` are set, `AdminBootstrap` creates an `ADMIN` user. In the `dev` profile this user is `admin@local.dev`, with the password set in `app.bootstrap.admin-password`. Change the password afterwards via `POST /api/v1/auth/password`.

### `application.properties` (base)

| Property | Purpose |
|---|---|
| `spring.jackson.property-naming-strategy=SNAKE_CASE` | JSON in `snake_case` |
| `spring.jpa.hibernate.ddl-auto=validate` | The schema must already exist |
| `spring.jpa.open-in-view=false` | Lazy loading outside a transaction fails |
| `management.endpoints.web.exposure.include` | `health,info,metrics`; health details only for authorized users |
| `sensor.diagnostics.*` | Out-of-spec data transfer threshold (95) and write heartbeat (60s) |
| `sensor.power.*` | Low (30%) / critical (15%) battery, heartbeat (15m) |
| `sensor.inactivity.*` | Inactivity window (5m) and scan interval (30s) |
| `sensor.mqtt.*` | Broker, client id, ingestion threads/queue, maximum silence for health, `clean-session=true`, `persistence-dir`; commented-out block for prod (`ssl://`, username, `MQTT_PASSWORD`) |

### `application-dev.properties`

Local MySQL datasource (`root` with no password, `createDatabaseIfNotExist=true`), `ddl-auto=update`, `show-sql`, development JWT secret, 8h expiration, bootstrap admin, MQTT enabled, `alert.websocket.enabled=true` and 90-day telemetry retention.

> `application-dev.properties` is not versioned (it shows as `??` in `git status`). It does **not** set `sensor.mqtt.require-signature`. Since the default is `true`, sensors must sign the payload in development too.

### Properties read by the code (with defaults)

| Key | Where | Default |
|---|---|---|
| `app.jwt.secret` / `app.jwt.expiration` | `JwtProperties` | required (≥ 32 characters) / 1h |
| `app.bootstrap.admin-email` / `admin-password` | `AdminBootstrap` | empty (creates nothing) |
| `app.cors.allowed-origins` | `CorsConfig`, `AlertWebSocketConfig` | `http://localhost:5173` |
| `springdoc.api-docs.enabled` | `SecurityConfig` | `false` |
| `security.rate-limit.enabled` / `per-ip-per-minute` / `login-max-failures` / `login-lockout` | `AuthRateLimiter` | `true` / 30 / 5 / 15m |
| `security.rate-limit.key-max-failures` / `key-lockout` | `AuthRateLimiter` (per-IP lockout after key failures; in development) | 20 / 15m |
| `sensor.mqtt.enabled` / `unique-client-id-suffix` / `reconnect-delay` / `connection-timeout` / `keep-alive` | `SensorMqttProperties` | `true` / `false` / 5s / 10s / 60s |
| `sensor.mqtt.require-signature` | `SensorEventHandler` | **`true`** (with `false` it logs a warning: any MQTT client can impersonate any sensor) |
| `sensor.mqtt.require-fresh-signature` | `SensorEventHandler` | `false` (with `true`, only signature v2 is accepted) |
| `sensor.mqtt.signature-max-age` | `SensorReplayGuard` | 2m (clock window for signature v2) |
| `sensor.mqtt.transient-retry-window` / `dead-letter-dir` | `MqttSensorClient`, `MqttDeadLetterStore` | 10m / `./data/mqtt-dead-letter` |
| `sensor.mqtt.persistence-dir` | `SensorMqttProperties` | `./data/mqtt-persistence` (`memory` = in memory); `application.properties` uses `./target/mqtt-persistence` |
| `sensor.homologation.self-test-timeout` / `scan-interval-ms` | `SensorSelfTestTimeoutScanner` | 60s / 15000 |
| `detection.camera.track-dedup-window` | `DetectionRecorder` | 30s |
| `alert.dedup.window` | `AlertWriter` | 5m (silence after closing an alert with severity < HIGH) |
| `alert.websocket.enabled` | `AlertWebSocketConfig` | off (must be `true` to expose `/ws`) |
| `telemetry.threshold.limits.<METRIC>.min/max/hysteresis` | `TelemetryThresholdProperties` | no limits |
| `telemetry.diagnostics.sample-interval` | `TelemetryRecorder` | 60s |
| `telemetry.retention.period` / `batch-size` / `cron` | `TelemetryRetentionJob` | 90d / 5000 / `0 30 3 * * *` |
| `cam.probe.allowed-networks` / `allow-loopback` | `CamProbeProperties` | any network / `false` (blocks loopback, link-local and multicast) |
| `cam.credentials.<ref>.username/password/hosts/allow-basic` | `PropertiesCamCredentialResolver` | no credentials |
| `cluster.enabled` / `node-id` / `heartbeat-interval` / `node-timeout` / `bus-topic` / `mqtt-share-group` | `ClusterProperties` | `false` / `<host>-<uuid8>` / 10s / 30s / `detection-system/cluster/events` / `detection-system` |
| `cluster.node-retention` | `ClusterProperties`, `ClusterCoordinator` | 7d (must be longer than `node-timeout`; older `LEFT`/`DOWN` nodes are deleted) |
| `cluster.cloud.provider` / `region` / `zone` / `instance-id` / `auto-detect` | `CloudEnvironment` | detected from environment variables / `true` |
| `system-node.heartbeat-interval` / `offline-after` / `max-clock-skew` | `SystemNodeProperties` | 30s / 90s (≥ 2× the heartbeat) / 2m |
| `system-node-interval-ms` / `system-node-scan-interval-ms` | `SystemNodeConnectivityScanner` (fixed delay / initial delay) | 30000 / 30000 |
| `drone.link.max-clock-skew` / `max-backfill` / `report-retention` / `event-retention` / `retention-cron` | `DroneLinkProperties`, `DroneLinkRetentionJob` | 5m / 7d / 30d / 365d / `0 15 4 * * *` |
| `watch.link.max-clock-skew` / `max-backfill` / `event-retention` | `WatchLinkProperties` | 5m / 2d / 365d |
| `watch.link.heart-rate-min` / `heart-rate-max` / `spo2-min` / `geofence-margin` | `WatchLinkProperties` | 40 / 150 / 90 / 25.0 |
| `watch.link.audio-max-size` / `audio-max-duration` / `audio-retention` / `audio-storage-dir` / `inbox-limit` | `WatchLinkProperties` | 1MB (between 1KB and 20MB) / 60s / 30d / `./data/watch-audio` (`memory` = in memory) / 50 |
| `watch.link.retention-cron` | `WatchRetentionJob` | `0 45 3 * * *` |

## 4. Architecture and conventions

**Package-by-feature**. Each module uses the layers below (not every module has all of them):

```
<module>/
├── api/             REST controllers, *Access (@PreAuthorize expressions), DTOs (records), mappers
├── application/     services / use cases, scheduled jobs, event listeners
├── domain/          JPA entities, enums, value objects, business rules
├── event/           application events (records) published through ApplicationEventPublisher
├── exceptions/      HTTP exceptions (ErrorResponseException + ProblemDetail)
├── infrastructure/  Spring Data repositories and external adapters
└── config/ | mqtt/ | security/ | notification/ ...  module-specific
```

Recurring conventions:

- **Entities** extend `BaseEntity`: UUID, `@Version` and auditing (`createdBy`, `lastModifiedBy`, `createdAt`, `updatedAt`) via `JpaAuditingConfig` (`AuditorAware` = authenticated user or `system`). `SystemNode` also extends `BaseEntity`. Exceptions: cluster tables, drone telemetry tables and watch event/audio tables, which use their own ids.
- **JPA `JOINED` inheritance**: `Device` → `AutonomousDevice`, `Drone` and `SmartWatchActuator`; `BaseCam` → `CamFixed` and `CamPtz`; `Detection` → `SensorDetection` and `CamDetection`. The generic API `/api/v1/device` rejects agents and drones with 409 (`DeviceIsAgentException`, `DeviceIsDroneException`).
- **Errors** follow RFC 7807 (`ProblemDetail`). `GlobalExceptionHandler` also translates `DomainInvariantViolationException` (422), `ObjectOptimisticLockingFailureException` (409) and `DataIntegrityViolationException` (409).
- **Optimistic concurrency** with `@Version`. Sensors also support `ETag`/`If-Match`. The MQTT pipeline retries on conflict.
- **Domain events**: modules communicate through Spring events, e.g. `SensorDetectionEvent` → `DetectionRecorder` → `DetectionRecordedEvent` → `AlertRuleEngine`. Heavy listeners use `@TransactionalEventListener(AFTER_COMMIT)` with `REQUIRES_NEW`.
- **Time**: everything uses the `Clock` bean (UTC, `TimeConfig`). Device timestamps go through `DeviceClock.resolve` (accepts up to 5 min in the future and 24h in the past; otherwise the reception time is used).
- **Access keys** (camera, sensor, device, agent, drone, watch, system node): generated by `AccessKeyGenerator` (256 bits, URL-safe Base64), stored only as a SHA-256 hash (`AccessKeyHasher`), compared in constant time and returned in plain text **only once** (`IssuedAccessKeyResponse` / `*CreatedResponse`, with `Cache-Control: no-store` for nodes and watches).
- **Scheduled jobs** (`@EnableScheduling` in `SchedulingConfig`) run inside `ClusterLockService.runExclusively`, so that only one node runs each job.
- **Host**: `globalClass/host/RuntimeHost` describes the current machine (OS, `OsFamily`, `CpuArchitecture`, cores, memory, Java version). It is used by the cluster and by system nodes.

## 5. Authentication and authorization

`SecurityConfig` builds a single **stateless** chain (CSRF disabled, CORS enabled, 401 via `HttpStatusEntryPoint`) with these filters, in this order, before `UsernamePasswordAuthenticationFilter`:

| Filter | Credential | Result |
|---|---|---|
| `AuthRateLimitFilter` | — | Limits public authentication POSTs per IP → 429 + `Retry-After` |
| `JwtAuthenticationFilter` | `Authorization: Bearer <jwt>` | Human user, authority `ROLE_<ROLE>`. Rejects the token if the user is disabled or the token predates the last credential change (`TokenRevocationPolicy`) |
| `CamAccessKeyAuthenticationFilter` | `X-Device-Id` + `X-Access-Key` on `/api/v1/cam/**` | Principal `CAM:<id>`, authority `DEVICE_CAM` |
| `SensorAccessKeyAuthenticationFilter` | same, on `/api/v1/sensor/**` | Principal `SENSOR:<id>`, authority `DEVICE_SENSOR` |
| `SystemNodeAuthenticationFilter` | `X-Node-Id` + `X-Node-Key` on `/api/v1/node-link/**` | `SystemNodePrincipal`, authorities `SYSTEM_NODE` and `NODE_ROLE_<role>` (e.g. `NODE_ROLE_DRONE_CONTROLLER`). Disabled node or wrong key → not authenticated |

There is also `WatchAccessKeyAuthenticationFilter` (`X-Device-Id` + `X-Access-Key` on `/api/v1/watch-link/**` → principal `WATCH:<id>`, authority `DEVICE_SMART_WATCH`), whose integration into the chain is in development.

**Roles** (`security/domain/enums/Role`): `ADMIN`, `TECHNICIAN`, `HOME_USER`, `AI_USER`, `DEVELOPER`, `DEVICE_USER`, `SYSTEM_NODE`.

**Routes open without authentication**: `POST /api/v1/auth/login`, `POST /api/v1/cam/*/auth`, `POST /api/v1/sensor/*/auth`, `POST /api/v1/device/*/authenticate`, `POST /api/v1/agent/*/heartbeat`, `/ws/**`, `GET /actuator/health/**` and Swagger (if enabled). The `/api/v1/{cam,sensor}/*/homologation/**` routes require `TECHNICIAN` or `ADMIN` in the filter chain itself. Everything else requires authentication, and controllers refine access with `@PreAuthorize`. The "authenticated user" expressions for users and agents exclude `DEVICE_CAM`, `DEVICE_SENSOR` and `SYSTEM_NODE`.

**Autonomous agents** (`@agentGuard.check('<CAPABILITY>')`): some access expressions (`READ_AGENT`, `EDIT_AGENT`, `ACKNOWLEDGE`…) include the guard. If the request carries `X-Agent-Id` + `X-Agent-Key`, the agent is authenticated and the action is decided by combining the user's role, the agent's capabilities and its autonomy level. Every decision is stored in `autonomous_agent_action`. Without these headers, the guard lets the request through.

**WebSocket/STOMP** (`StompAuthChannelInterceptor`): `CONNECT` requires `Authorization: Bearer` (user) or `X-Device-Id` + `X-Access-Key` (device, authority `DEVICE_ALERT_RECEIVER`). A device (watches included) can only subscribe to `/topic/devices/<its-id>/alerts`. `SEND` is forbidden (the channel is read-only). On every `SUBSCRIBE`, the interceptor checks again that the credential is still valid. When a password or key changes, `SessionRevocationEvent` closes the open sessions (including those on other nodes, through the cluster bus).

## 6. REST and WebSocket endpoint map

Access legend: **A** = ADMIN, **T** = TECHNICIAN, **H** = HOME_USER, **AI** = AI_USER; *+agent* = accepts an agent via `@agentGuard`.

### Authentication and users

| Method | Route | Access | What it does |
|---|---|---|---|
| POST | `/api/v1/auth/login` | public (rate limited) | E-mail/password → JWT |
| GET | `/api/v1/auth/me` | authenticated user | Data of the logged-in user |
| POST | `/api/v1/auth/password` | authenticated user | Changes own password (revokes earlier tokens) |
| GET | `/api/v1/user`, `/api/v1/user/all`, `/api/v1/user/{id}` | A | Paged list / all / by id |
| POST | `/api/v1/user` | A | Creates a user |
| POST | `/api/v1/user/{id}` | A | Updates a user (POST, not PUT) |
| POST | `/api/v1/user/{id}/password` | A | Resets the password |

### Sensors

| Method | Route | Access | What it does |
|---|---|---|---|
| GET | `/api/v1/sensor`, `/api/v1/sensor/{id}` | A T H AI *+agent* | Paged list / by id (with `ETag`) |
| POST | `/api/v1/sensor` | A T H | Creates a sensor |
| PUT | `/api/v1/sensor/{id}` | A T H | Replaces; **requires `If-Match`** (428/412) |
| PATCH | `/api/v1/sensor/{id}` | A T H | Partial update; `If-Match` optional |
| POST / DELETE | `/api/v1/sensor/{id}/maintenance` | A T H | Enters / leaves maintenance |
| DELETE | `/api/v1/sensor/{id}` | A | Removes (409 if operational) |
| POST | `/api/v1/sensor/{id}/access-key` | A T | Issues an access key (returned only once) |
| POST | `/api/v1/sensor/{id}/commands/{command}` | A T H | Publishes an MQTT command → 202 |
| GET | `/api/v1/sensor/{id}/homologation` | A T | Homologation state |
| POST | `/api/v1/sensor/{id}/homologation/test` | A T | Sends a self-test over MQTT |
| POST | `/api/v1/sensor/{id}/homologation/cancel` | A T | Cancels the pending test |
| POST | `/api/v1/sensor/{id}/homologation/approve` / `reject` / `reopen` | A | Decision |
| GET | `/api/v1/sensor/{id}/telemetry/latest` | A T H AI *+agent* | Latest readings |
| GET | `/api/v1/sensor/{id}/telemetry/series` | A T H AI *+agent* | Time series (aggregated) |

### Cameras

| Method | Route | Access | What it does |
|---|---|---|---|
| GET | `/api/v1/cam-fixed`, `/all`, `/{id}` | A T H AI *+agent* | Fixed cameras |
| POST / PUT | `/api/v1/cam-fixed[/{id}]` | A T | Creates / updates |
| DELETE | `/api/v1/cam-fixed/{id}` | A | Removes |
| GET | `/api/v1/cam-ptz`, `/{id}` | A T H AI *+agent* | PTZ cameras |
| POST / PUT | `/api/v1/cam-ptz[/{id}]` | A T | Creates / updates |
| DELETE | `/api/v1/cam-ptz/{id}` | A | Removes |
| POST | `/api/v1/cam-ptz/{id}/command` | A T H | PTZ command (currently only logged: `LoggingPtzCommandSender`) |
| POST | `/api/v1/cam/{camId}/auth` | public | Camera validates its `access_key` |
| POST | `/api/v1/cam/{camId}/access-key` | A T | Issues a key |
| POST | `/api/v1/cam/{camId}/connection` | A T | Configures the connection profile (protocol, URI, `credentialRef`…) |
| GET | `/api/v1/cam/{camId}/homologation` | A T | Homologation state |
| POST | `/api/v1/cam/{camId}/homologation/test` | A T | Real RTSP test |
| POST | `/api/v1/cam/{camId}/homologation/approve` / `reject` / `reopen` | A | Decision |
| POST | `/api/v1/cam/{camId}/detections` | `DEVICE_CAM` (the camera itself) or A | Camera detection ingestion: 201 stored, 200 duplicate, 202 discarded (with `outcome`/`reason`) |
| GET | `/api/v1/cam/{camId}/detections` | A T H AI | Detections of the camera |

### Detections, alerts and telemetry

| Method | Route | Access | What it does |
|---|---|---|---|
| GET | `/api/v1/detection` | A T H AI | Paged search with filters |
| GET | `/api/v1/detection/{id}` | A T H AI | Details (sensor or camera) |
| GET | `/api/v1/alert` | A T H AI *+agent* | Search with filters (status, severity, zone…) |
| GET | `/api/v1/alert/summary` | A T H AI *+agent* | Count of open alerts by severity |
| GET | `/api/v1/alert/{id}` | A T H AI *+agent* | Details |
| POST | `/api/v1/alert/{id}/acknowledge` | A T H *+agent* | `TRIGGERED` → `ACKNOWLEDGED` (accepts an expected version) |
| POST | `/api/v1/alert/{id}/resolve` | A T H *+agent* | Resolves; a `CRITICAL` alert requires a note |
| GET | `/api/v1/telemetry`, `/api/v1/telemetry/{id}` | A T H AI *+agent* | Search with filters / by id |
| POST | `/api/v1/telemetry` | A T | Manual reading (`source=MANUAL`) |
| DELETE | `/api/v1/telemetry/{id}` | A | Removes |

### Environment, devices, agents and drones

| Method | Route | Access | What it does |
|---|---|---|---|
| GET | `/api/v1/zone[/{id}]` | A T H AI | Zones |
| POST / PUT / DELETE | `/api/v1/zone[/{id}]` | A | CRUD (delete returns 409 if the zone is in use) |
| GET | `/api/v1/location[/{id}]` | A T H AI | Locations |
| POST / PUT | `/api/v1/location[/{id}]` | A T | Creates / updates |
| DELETE | `/api/v1/location/{id}` | A | Removes |
| GET | `/api/v1/device[/{id}]` | A T H AI *+agent* | Notification devices |
| POST | `/api/v1/device` | A T | Creates (returns the key only once) |
| PUT | `/api/v1/device/{id}` | A T *+agent* | Updates (409 if it is an agent or drone) |
| DELETE | `/api/v1/device/{id}` | A | Removes |
| POST | `/api/v1/device/{id}/authenticate` | public | Device validates its key |
| POST | `/api/v1/device/{id}/rotate-key` | A | Generates a new key (closes the device's STOMP sessions) |
| GET | `/api/v1/device/{deviceId}/subscriptions` | A T H AI | Alert subscriptions of the device |
| PUT | `/api/v1/device/{deviceId}/subscriptions` | A T H | Creates/updates a subscription (zone + minimum severity) |
| DELETE | `/api/v1/device/{deviceId}/subscriptions/{subscriptionId}` | A T H | Removes a subscription |
| POST | `/api/v1/agent` | A | Registers an agent (returns the key only once) |
| GET | `/api/v1/agent/{id}` | A T H AI | Details |
| PUT | `/api/v1/agent/{id}/status` | A | `ACTIVE` / `SUSPENDED` / `DISABLED` |
| POST | `/api/v1/agent/{id}/decisions` | user (not a device or node) + `X-Agent-Key` | Asks whether the agent may perform a capability (audited dry run) |
| POST | `/api/v1/agent/{id}/heartbeat` | public + `X-Agent-Key` | Agent heartbeat |
| GET | `/api/v1/agent/{id}/actions` | A T | Audit trail |
| GET | `/api/v1/drone[/{id}]` | A T H AI *+agent* | Registered drones |
| POST / PUT | `/api/v1/drone[/{id}]` | A T *+agent* | Registers (returns the key only once) / updates |
| DELETE | `/api/v1/drone/{id}` | A | Removes |
| GET | `/api/v1/drone/{id}/live` / `reports` / `events` | A T H AI *+agent* | Live state / status history / flight events (default window 24h, max. 31d) |
| DELETE | `/api/v1/drone/{id}/coupling` | A T *+agent* | Forcibly decouples the drone from its controller |

### Smart watches

| Method | Route | Access | What it does |
|---|---|---|---|
| GET | `/api/v1/smartwatch[/{id}]` | A T H AI *+agent* | Paged list / by id |
| POST | `/api/v1/smartwatch` | A T | Registers (returns the key only once, `Cache-Control: no-store`; 409 if the serial already exists) |
| PUT | `/api/v1/smartwatch/{id}` | A T | Updates (the serial cannot change; deactivating closes STOMP sessions) |
| DELETE | `/api/v1/smartwatch/{id}` | A | Removes the watch with its subscriptions, deliveries, events and audio |
| GET | `/api/v1/smartwatch/{id}/live` | A T H AI *+agent* | Last known state |
| GET | `/api/v1/smartwatch/{id}/events` | A T H AI *+agent* | Events, paged |
| GET | `/api/v1/smartwatch/{id}/audio` | A T H AI *+agent* | Audio clip list |
| POST | `/api/v1/smartwatch/{id}/audio` | A T H | Sends audio to the watch: file in the body, audio `Content-Type`, optional `alert_id`, `label` and `duration_ms` in the query. The watch must have `SPEAKER` |
| GET | `/api/v1/smartwatch/{id}/audio/{clipId}/content` | A T H | Downloads the audio |

The routes below are used by the watch itself and require `DEVICE_SMART_WATCH`. *In development.*

| Method | Route | What it does |
|---|---|---|
| GET | `/api/v1/watch-link/me` | The watch's own record |
| POST | `/api/v1/watch-link/heartbeat` | Vital signs, battery and position; returns the sampling interval and the number of pending alerts and audio clips |
| POST | `/api/v1/watch-link/events` | Batch of 1 to 200 events, idempotent by `event_id` |
| GET | `/api/v1/watch-link/alerts?pending=true` | Alert inbox; reading it marks the items as `DELIVERED` |
| POST | `/api/v1/watch-link/alerts/{alertId}/receipt` | Confirms `DELIVERED` or `SEEN` |
| POST | `/api/v1/watch-link/alerts/{alertId}/response` | User response (`response_action`, `note`, `audio_clip_id`) |
| GET / POST | `/api/v1/watch-link/audio` | Audio not yet played / uploads audio (requires `MICROPHONE`) |
| GET | `/api/v1/watch-link/audio/{clipId}/content` | Downloads the audio |
| POST | `/api/v1/watch-link/audio/{clipId}/played` | Marks as played |

### System nodes and cluster

| Method | Route | Access | What it does |
|---|---|---|---|
| GET | `/api/v1/system-node`, `/page`, `/{id}` | A T | Lists all / paged (sorted by `node_identifier`) / by id |
| POST | `/api/v1/system-node` | A | Registers a node (returns the key only once, `Cache-Control: no-store`; 409 if the identifier already exists) |
| PUT | `/api/v1/system-node/{id}` | A | Updates description, role and `enabled` |
| DELETE | `/api/v1/system-node/{id}` | A | Removes (publishes `SystemNodeRemovedEvent`, which decouples the node's drones) |
| POST | `/api/v1/system-node/{id}/rotate-key` | A | Generates a new key |
| POST | `/api/v1/system-node/{id}/reset-binding` | A | Forgets the stored `machine_id`/`boot_id` (to replace the node's machine) |
| POST | `/api/v1/node-link/heartbeat` | node (`SYSTEM_NODE`) | Heartbeat with platform data; marks `ONLINE`, detects reboots and clock skew; 409 if the `machine_id` does not match |
| GET | `/api/v1/node-link/me` | node | The node's own record |
| GET | `/api/v1/node-link/drones[/{id}]` | node `NODE_ROLE_DRONE_CONTROLLER` | The controller's drones |
| POST | `/api/v1/node-link/drones/{id}/coupling` | same | Couples the drone (requires the drone's key; 409 if coupled to another controller) |
| DELETE | `/api/v1/node-link/drones/{id}/coupling` | same | The controller decouples its own drone → 204 |
| POST | `/api/v1/node-link/drones/{id}/reports` | same | Batch of status reports |
| POST | `/api/v1/node-link/drones/{id}/events` | same | Batch of flight events |
| GET | `/api/v1/cluster/nodes` | A T | API instances registered in the cluster (empty list if the cluster is off) |
| GET | `/api/v1/cluster/self` | A T | Data about this instance (cloud, host, version) or `single-instance` mode |

### Operations

| Method | Route | Access | What it does |
|---|---|---|---|
| GET | `/actuator/health` | public (details only for authorized users) | Includes the `mqtt` and `cluster` indicators (the latter with cloud provider, runtime, region, zone and active nodes per zone) |
| GET | `/actuator/info`, `/actuator/metrics` | authenticated | Actuator |
| GET | `/swagger-ui/**`, `/v3/api-docs/**` | public if `springdoc.api-docs.enabled=true` | OpenAPI |
| WS | `/ws` (STOMP) | see §5 | `/topic/alerts` (all alerts), `/topic/devices/{id}/alerts` (targeted delivery), `/topic/devices/{id}/audio` (audio notice for a watch), `/topic/watches/audio` and `/topic/watches/responses` (audio and responses coming from watches, for operators) |

### MQTT topics

| Topic | Direction | Content |
|---|---|---|
| `home/<zone>/<sensor>/detection` | sensor → server | `SensorDetectionPayload` |
| `home/<zone>/<sensor>/status` | sensor → server | `SensorStatusPayload` (`status_code`) |
| `home/<zone>/<sensor>/telemetry` | sensor → server | `SensorTelemetryPayload` (keys keep the firmware's misspellings, e.g. `memoru_used`, `power_percentege`) |
| `home/<zone>/<sensor>/selftest` | sensor → server | `SensorSelfTestPayload` (self-test response) |
| `home/<zone>/<sensor>/command` | server → sensor | Commands (`READ_NOW`, `RESTART`, `CALIBRATE`, `SELF_TEST`, `MUTE`) and the self-test request |
| `detection-system/cluster/events` | node ↔ node | `ClusterMessage` (only with the cluster enabled) |

With `cluster.enabled=true`, inbound topics are subscribed as `$share/<mqtt-share-group>/...`, so that each message is processed by a single node.

**Payload signature** (`SensorPayloadSignature`). The HMAC-SHA256 key is the stored hash of the sensor's key.

| Version | Payload format | Signed message |
|---|---|---|
| v1 | `<hmac hex>.<json>` | `topic + "\n" + body` |
| v2 | `v2.<epoch-seconds>.<hmac hex>.<json>` | `"v2\n" + topic + "\n" + epoch + "\n" + body` |

For v2, `SensorReplayGuard` rejects timestamps outside `sensor.mqtt.signature-max-age` and repeated signatures (local memory of up to 200 thousand entries). With `require-fresh-signature=true`, v1 is rejected. A payload that starts with `v2.` but is malformed is treated as unsigned. An unsigned payload is only accepted with `require-signature=false`.

---

## 7. Modules

### 7.1 `globalClass` — shared infrastructure

| Class | What it does |
|---|---|
| `config/CorsConfig` | CORS on `/api/**` for `app.cors.allowed-origins` |
| `config/JpaAuditingConfig` | `@EnableJpaAuditing` with `AuditorAware` (user or `system`) and dates from the `Clock` |
| `config/SchedulingConfig` | `@EnableScheduling` |
| `entities/BaseEntity` | Superclass: `uuid`, `version`, auditing; `equals/hashCode` by `uuid` |
| `exceptions/GlobalExceptionHandler` | `ResponseEntityExceptionHandler` + 422/409 translations (see §4) |
| `exceptions/DomainInvariantViolationException` | Domain invariant violation → 422 |
| `security/AccessKeyGenerator`, `AccessKeyHasher`, `IssuedAccessKeyResponse` | Key generation, hashing and one-time issuing |
| `time/DeviceClock` | Sanitizes device timestamps |
| `host/RuntimeHost`, `OsFamily`, `CpuArchitecture` | Description of the machine and OS the code runs on |
| `mapper/GenericMapper` | Request→Entity→Response contract |

### 7.2 `security` — users, JWT, rate limit

- `User` (`app_user`): unique e-mail, BCrypt hash, role, `enabled`, `credentialsChangedAt`. `UserService` handles CRUD, password change and reset (BCrypt's 72-byte limit) and publishes `SessionRevocationEvent`.
- `AdminBootstrap` creates the first ADMIN (see §3).
- `JwtTokenProvider` generates and validates the token (subject = e-mail, claim `role`). `TokenRevocationPolicy` invalidates tokens issued before the last credential change.
- `AuthRateLimiter`: per-IP window (30/min) and login lockout for 15 min after 5 failures. It also has a per-IP lockout for key failures (`isKeyLocked`/`recordKeyFailure`), in development.
- Device providers (`CamDeviceAuthenticationProvider`, `SensorDeviceAuthenticationProvider`, `WatchDeviceAuthenticationProvider`) and their tokens live in `config/device`. The node filter lives in `serverCoupling/security`.

### 7.3 `sensor` — IoT sensors over MQTT

A sensor belongs to a zone and is addressed by `home/<zone>/<sensor>/<type>`. The name has at most 15 characters and follows `^[A-Za-z0-9_-]{1,15}$`.

- **Domain**: `Sensor` (status, diagnostics, `PowerSupply`, `Installation`, `SensorHomologationRecord`, key hash), `SensorStatus`, `SensorNiche` (≈20 niches), `SensorCommand`, MQTT payloads.
- **Pipeline** (`mqtt/` + `application/event/`):
  - `MqttSensorClient` (Paho): reconnection, bounded pool with backpressure, starts on `ApplicationReadyEvent`. Also publishes commands and cluster messages. Uses **manual ack**: a message is only acknowledged to the broker after being processed. Transient database failures are retried with exponential backoff (500 ms to 30 s) up to `transient-retry-window`. Permanent failures, or transient ones that exceed the window, go to `MqttDeadLetterStore` (one `.log` file per day in `dead-letter-dir`, with time, topic, reason and Base64 payload). Payloads rejected by authentication are only logged. On shutdown, pending messages stay unacknowledged so the broker redelivers them.
  - `SensorEventHandler`: topic → sensor, v1/v2 signature verification and replay check (`SensorReplayGuard`).
  - `SensorEventFactory`, `SensorEventProcessor` (up to 3 attempts on optimistic conflict), `SensorEventApplier` (applies telemetry, status, detection and self-test, and publishes the Spring events).
  - `SensorInactivityScanner` (marks `DISCONNECTED`; 5 min lease), `MqttIngestionMetrics`, `MqttHealthIndicator`.
- **Events**: `SensorTelemetryEvent`, `SensorStatusReportedEvent`, `SensorDetectionEvent`, `SensorSelfTestResultEvent` (inbound); `SensorStatusEvent` and `SensorPowerSupplyEvent` (outbound, consumed by alerts).
- **Homologation** (`application/homologation`): `PENDING_TEST` → `AWAITING_RESPONSE` → `TEST_FAILED` / `PENDING_APPROVAL` → `APPROVED` / `REJECTED`. The self-test request is published to `.../command` with a `requestId`. The response arrives on `.../selftest`. `SensorSelfTestTimeoutScanner` expires unanswered tests (`TIMEOUT`). Only detections from homologated sources keep full severity in the alert.
- **API**: `SensorController` and `SensorHomologationController` (§6), with `ETag`/`If-Match`.

### 7.4 `cam` — cameras

Hierarchy `BaseCam` → `CamFixed` / `CamPtz`.

- `CamConnectionProfile` (embedded): protocol (`NATIVE`, `RTSP`, `ONVIF`, `PROPRIETARY_SDK`), `streamUri`, host/port, `credentialRef` (only a reference, never the password), capabilities and `NetworkLink`. Configured via `POST /cam/{id}/connection`.
- `CamHomologationRecord`: homologation state machine, with `reopen`.
- `SocketRtspHandshakeClient`: `DESCRIBE` with Basic/Digest and codec extraction from the SDP (`SdpMetadataExtractor`). The target is validated by `CamProbeProperties` (allowed CIDRs; without `allow-loopback`, it blocks loopback, wildcard, link-local and multicast addresses).
- `PropertiesCamCredentialResolver` resolves `credentialRef` from `cam.credentials.*`, with an allowed host list. `toString` masks the password.
- PTZ: `CamPtzService` + `CamPtzController`. Commands are sent through the `PtzCommandSender` port, which currently only has the logging implementation.
- Camera authentication: `CamAuthService` / `CamAuthController`.

### 7.5 `detection` — detections

- `Detection` (abstract, `JOINED`): unique `sourceEventId` (idempotency), `deviceType`, `type` (`DetectionType`, 24 types + `UNKNOWN` with `unmappedType`), zone, `detectedAt`/`receivedAt`, `confidence`, `sourceHomologated`, `gasType`.
- `SensorDetection` (measured value and unit, `DetectionGasType` consistent with the niche) and `CamDetection` (`trackId`, `moving`, `taxon`, `BoundingBox`, `snapshotRef`, `modelVersion`).
- `DetectionTypeRules`: which types each sensor niche and each camera may emit. Some niches only measure and do not emit detections.
- `DetectionRecorder`: stores detections coming from MQTT (listener of `SensorDetectionEvent`) and from cameras (`recordFromCamera`). It deduplicates by event and by track (`detection.camera.track-dedup-window`), applies the confidence threshold and type rules, and returns a `DetectionOutcome` (`STORED`, `DUPLICATE`, `TRACK_DEDUPLICATED`, `BELOW_THRESHOLD`, `TYPE_NOT_ALLOWED`, `INVALID`…). It publishes `DetectionRecordedEvent` and records metrics with `DetectionMetrics`.
- `DetectionQueryService` + `DetectionSpecifications`: filtered search.

### 7.6 `alert` — alerts

- `Alert`: category, type, severity, status (`TRIGGERED` → `ACKNOWLEDGED` → `RESOLVED` / `CLEARED`), source, detection, zone, occurrence counter, first and last occurrence, who acknowledged and who resolved. **Deduplication** uses the generated column `open_dedup_key` with a unique constraint: there can be only one open alert per key.
- `AlertRules` (pure function) decides what to do in each case:
  - **Detections**: life safety (fire, smoke, gas, CO, fall) → `CRITICAL`; water → `HIGH`; intrusion → `LOW`/`MEDIUM`/`HIGH`, depending on whether the zone is armed and sensitive (`PERIMETER`, `RESTRICTED`, `ENTRANCE`); `TAMPERING` → `HIGH`. A non-homologated source lowers the severity.
  - **Sensor**: status, battery and telemetry thresholds, with automatic closing by prefix.
  - **Drones** (`forDroneEvent`): `LINK_LOST` → `HIGH`, `GPS_LOST` → `MEDIUM`, low/critical battery → `MEDIUM`/`HIGH`, `GEOFENCE_BREACH` → `HIGH`, `EMERGENCY_LANDING`/`MOTOR_FAILURE` → `CRITICAL`, `SENSOR_FAILURE`/`MAINTENANCE_REQUIRED` → `MEDIUM`; other events with `CRITICAL` severity → `HIGH`. `LINK_RESTORED`, `GPS_RESTORED` and `LANDED` close the corresponding alerts.
  - **System nodes** (`forSystemNode`): offline node → `HIGH` for `DRONE_CONTROLLER`, `EDGE_GATEWAY` or `VIDEO_RECORDER`, otherwise `MEDIUM`. The alert closes when the node comes back.
- `AlertRuleEngine` listens to `DetectionRecordedEvent`, `SensorStatusEvent`, `SensorPowerSupplyEvent`, `TelemetryThresholdEvent`, `DroneFlightEventRecorded` and `SystemNodeConnectivityEvent`. `AlertWriter` upserts the open alert: creates, repeats or escalates it, and suppresses repetitions with severity < `HIGH` within `alert.dedup.window` after closing. It publishes `AlertChangedEvent`.
- `ZoneArmingPolicy`: the only current implementation is `AlwaysArmedZonePolicy`, which treats every zone as always armed.
- **Notification** (`AlertNotifier`, asynchronous on the `alert-notify-*` pool): `broadcast` to every channel and, when the alert is created or escalates, `deliver` to devices subscribed to the zone whose minimum severity is met (`DeviceAlertSubscription`). Available channels: `StompAlertChannel`, `LoggingAlertChannel`, `ClusterAlertChannel` and `WatchAlertInbox` (stores the alert in the watches' inbox, before the other channels).
- `AlertWebSocketConfig` (`/ws`, broker `/topic`, enabled by `alert.websocket.enabled`), `StompAuthChannelInterceptor`, `StompSessionRegistry` (a `@Component`; ignores sessions without id/principal and repeated registrations), `SessionRevocationListener`.

### 7.7 `telemetry` — time series

- `Telemetry`: sensor, zone, `TelemetryMetric` (≈34 metrics with unit and allowed niches; diagnostic metrics such as `MEMORY_USED`, `BATTERY_PERCENT` and `RSSI` apply to all), `BigDecimal value`, `measuredAt`/`receivedAt`, `TelemetrySource` (`MQTT`, `MANUAL`, `REST_DEVICE`). Unique by `(sensor, source_message_id, metric)`.
- `TelemetryRecorder`: turns `SensorTelemetryEvent` into readings, ignores redeliveries, samples diagnostic metrics (`telemetry.diagnostics.sample-interval`) and calls `TelemetryThresholdEvaluator`.
- `TelemetryThresholdEvaluator` + `TelemetryThresholdBandStore` (`telemetry_threshold_state`, JPA repository): classifies each reading into a `BELOW` / `NORMAL` / `ABOVE` band, with hysteresis, and publishes `TelemetryThresholdEvent` when the band changes.
- `TelemetryRetentionJob`: deletes readings older than `telemetry.retention.period` in batches.
- `TelemetryService` / `TelemetrySpecifications`: search, `latest` and `series`.

### 7.8 `device` — notification devices

- `Device` (`JOINED`, base of `AutonomousDevice`, `Drone` and `SmartWatchActuator`): name, type, IP, `status`, `lastCommunication` and key hash. The `DeviceType` enum lists `DRONE`, `SYSTEM_NODE`, `SYSTEM_NODE_CLOUD`, `SMART_WATCH_ACTUATOR` and `SMART_WATCH_REGISTRY`.
- `DeviceAuthService`: validates the key against its hash, rotates keys (publishes `SessionRevocationEvent`) and computes the active key's fingerprint (used by STOMP).
- `DeviceAlertSubscription` + `DeviceSubscriptionService`: device subscription per zone (or all zones), with a minimum severity.
- `DeviceSession` / `DeviceMessage`: session record (in development).

### 7.9 `autonomousDevice` — autonomous agents

- `AutonomousDevice` (extends `Device`): type, model, capabilities (`AutonomousCapability`, each marked as read or mutation), `AutonomyLevel` (`OBSERVER`, `ASSISTED`, `SUPERVISED`, `AUTONOMOUS`), execution limits, automatic maintenance and recovery flags, status and heartbeat.
- `AutonomousDevice.decide(role, capability)`: denies if there is no role, if the agent is not operational, if it is in `TESTING` and the action is a mutation, if the agent lacks the capability or if the role does not allow it (`AgentPermissionPolicy`). Read actions are allowed. For mutations, the decision depends on the autonomy level: `OBSERVER` denies, `ASSISTED`/`SUPERVISED` require approval and `AUTONOMOUS` allows according to the agent's rules.
- `AgentPermissionPolicy`: `AI_USER` can only read; `HOME_USER` can read and acknowledge/resolve alerts; `TECHNICIAN` can also update, restart, calibrate and diagnose; `ADMIN` can do everything; `DEVELOPER` and `DEVICE_USER` can do nothing.
- `AgentGuard` (`@agentGuard`) and `AutonomousAgentService` (registration, status, heartbeat, `authorize` audited in `AgentActionRecord`).

### 7.10 `sentinelRegistry` — drones

- `Drone` (extends `Device`): required name and serial (unique, normalized serial), manufacturer, model, type (`DroneType`, which no longer includes armed/offensive types), purpose, control type, physical limits, `PowerSupply` (with `battery_voltage`), coupled controller (`controllerNodeId`, `coupledAt`).
- `DroneStatusReport` (flight telemetry, idempotent by `reportId`), `DroneFlightEvent` (typed events with a default severity, idempotent by `eventId`), `DroneLiveState` (last known state, ignores out-of-order reports).
- `DroneRegistryService` (CRUD and key issuing), `DroneLinkService` (coupling and batch ingestion, with clock and backfill limits), `DroneTelemetryQueryService` (queries and forced decoupling), `DroneControllerRemovalListener` (decouples drones when a node is removed) and `DroneLinkRetentionJob`.
- Stored flight events become `DroneFlightEventRecorded` and feed the `AlertRuleEngine` (§7.6).
- Coupling is persisted by `couple`/`decouple`, and ingestion only accepts batches from the coupled controller (`requireCoupled`).

### 7.11 `serverCoupling` — system nodes

External machines that talk to the API: edge gateways, drone controllers, video recorders, workstations, servers, phones.

- `SystemNode` (`system_node`, extends `BaseEntity`): unique, immutable `node_identifier` (`[a-z0-9._-]{1,100}`, normalized to lowercase), description, `SystemNodeRole` (`EDGE_GATEWAY`, `DRONE_CONTROLLER`, `VIDEO_RECORDER`, `WORKSTATION`, `SERVER`, `MOBILE`, `OTHER`), `enabled`, key hash and `NodeConnectionState` (`NEVER_SEEN`, `ONLINE`, `OFFLINE`).
  - **Reported by the machine** in the heartbeat (`NodePlatformReport`): hostname, `machine_id`, `boot_id`, OS, kernel, architecture, cores, memory, hardware manufacturer/model, firmware, agent version and time zone. Empty fields do not erase stored values.
  - **Observed by the server**: source IP, clock skew, reboot count (`boot_id` changes), first and last time seen.
  - The first `machine_id` received is bound to the node. A heartbeat with another `machine_id` is rejected with 409 until an ADMIN calls `reset-binding`.
- `SystemNodeService` (registration, update, removal, key rotation, binding reset), `NodeLinkService` (heartbeat and `me`; warns when the clock exceeds `system-node.max-clock-skew`), `SystemNodeAuthenticator` + `SystemNodeAuthenticationFilter` (§5).
- `SystemNodeConnectivityScanner`: every 30 s, under a cluster lease, marks as `OFFLINE` the `ONLINE` nodes with no heartbeat for longer than `system-node.offline-after`. Publishes `SystemNodeConnectivityEvent` when a node goes offline and when it returns, which raises or closes alerts (§7.6).

### 7.12 `cluster` — multiple instances

- `ClusterCoordinator`: starts on `ApplicationReadyEvent`. Sends heartbeats to `cluster_node`, marks nodes without a heartbeat as `DOWN` and deletes `LEFT`/`DOWN` nodes older than `cluster.node-retention`. Each record stores the cloud environment and the host (OS, architecture, cores, memory, Java, application version). Exposes active nodes to `ClusterHealthIndicator` and `ClusterController`.
- `CloudEnvironment`: detects `CloudProvider` (`AWS`, `AZURE`, `GCP`, `OCI`, `ON_PREMISES`, `OTHER`…) and `ClusterRuntime` (`KUBERNETES`, `AWS_ECS`, `GCP_CLOUD_RUN`, `AZURE_APP_SERVICE`, `AZURE_CONTAINER_APPS`, `DOCKER`, `HOST`…) from environment variables and `/.dockerenv`, plus region, zone, instance id and Kubernetes namespace. `cluster.cloud.*` values take precedence.
- `ClusterLockService.runExclusively`: lease in `cluster_lease`, with `lockAtMostFor`/`lockAtLeastFor`. With the cluster off, it runs the task directly.
- `MqttClusterEventBus` + `ClusterBusDispatcher`: replicates alert broadcast and delivery and STOMP session revocation between nodes. Each node ignores its own messages and messages without a type.

### 7.13 `watchActuator` — smart watches *(in development)*

- `SmartWatchActuator` (extends `Device`, table `smart_watch_actuator`): unique, immutable serial, class (`BASIC`, `INTERMEDIATE`, `PREMIUM`, `PROFESSIONAL`), capabilities (`WatchCapability`), connectivity, zone, wearer (`wearer_user_id`) and the permissions `can_acknowledge_alerts` (default `true`) and `can_resolve_alerts` (default `false`).
- `SmartWatchRegistryService` + `SmartWatchActuatorController`: CRUD, key issuing, live state, events and audio for operators.
- `WatchLinkServiceImpl` + `WatchLinkController`: the API used by the watch.
  - **Heartbeat**: updates `WatchLiveState`. When a value crosses a limit, it stores `HEART_RATE_ABNORMAL`/`HEART_RATE_NORMAL` or `SPO2_LOW`/`SPO2_NORMAL` (ignored if the watch is off the wrist). It compares the position with the zone radius, adding `geofence-margin` and the GPS accuracy, and stores `GEOFENCE_ENTER`/`GEOFENCE_EXIT`.
  - **Events**: `WatchEvent`, in batches and idempotent. Timestamps outside `max-clock-skew`/`max-backfill` are rejected.
  - **Alert response** (`WatchAlertResponseAction`): `ACKNOWLEDGE` and `ON_MY_WAY` acknowledge the alert; `RESOLVE` and `FALSE_ALARM` resolve it; `NEED_HELP` and `UNKNOWN` record `HELP_REQUESTED`; `CHECKING` and `WAIT` are only recorded.
- `WatchAlertInbox` (an `AlertChannel`) creates the `WatchAlertDelivery` for each active, subscribed watch: `QUEUED` → `DELIVERED` → `SEEN` → `RESPONDED` → `CLOSED`. It also closes deliveries when the alert is resolved or cleared. `WatchAlertProfile` defines sound and vibration according to severity.
- `WatchAudioServiceImpl`: accepts OGG/Opus, MP3, AAC, M4A, WAV and AMR. It checks the `Content-Type` against the actual file content, as well as size and duration, and stores the SHA-256. Storage is the `WatchAudioStorage` port (`FileSystemWatchAudioStorage` or `InMemoryWatchAudioStorage`), chosen by `watch.link.audio-storage-dir`.
- `WatchPushNotifier`: after commit, publishes audio notices and alert responses over STOMP (topics in §6).
- `WatchRetentionJob`: daily purge of events and audio, under a cluster lease.
- **Next steps**: integrate watch authentication, raise alerts from watch events and open the audio topic to the watch.

### 7.14 Supporting modules

| Module | Content |
|---|---|
| `zone` | `Zone` (circular area, `ZoneType`: `PERIMETER`, `ENTRANCE`, `INTERNAL`, `RESTRICTED`, `EXTERNAL`). The zone name is part of the MQTT topic. Only ADMIN can create, change or delete. |
| `location` | `Location` (latitude/longitude point linked to a zone). |
| `installation` | `Installation` (embedded: location, date, person in charge, status, notes), DTOs and `InstallationResolver`. |
| `batterysupply` | `PowerSupply` (embedded in sensor, camera, drone and watch; with `battery_voltage`), status, type and thresholds (`sensor.power.*`). |
| `connection` | Connection abstraction and protocol catalog (in development). |
| `event` | Domain only (`Event`, `EventType`, `EventStatus`, `EventCategory`), in development. Events are currently handled by the `alert` module. |

---

## 8. Main flows

### 8.1 From sensor to alert

```
Sensor publishes to home/<zone>/<sensor>/detection   (v2.<epoch>.<hmac>.<json>)
  → MqttSensorClient (manual ack) → "sensor-ingest" pool
  → SensorEventHandler (v1/v2 signature + SensorReplayGuard; topic → Sensor)
  → SensorEventFactory → SensorEventProcessor (optimistic retry) → SensorEventApplier (@Transactional)
        publishes SensorDetectionEvent
  → DetectionRecorder (same transaction): idempotency, type rules → SensorDetection
        publishes DetectionRecordedEvent
  ── commit ──  → ack to the broker   (transient failure: backoff and retry; permanent: dead letter + ack)
  → AlertRuleEngine (REQUIRES_NEW) → AlertRules → AlertWriter.upsertOpen
        publishes AlertChangedEvent
  ── commit ──
  → AlertNotifier (@Async): /topic/alerts + /topic/devices/{id}/alerts (+ cluster bus)
```

Telemetry follows the same path up to `SensorEventApplier`, which updates the sensor's diagnostics and battery. Then `TelemetryRecorder` stores the series and `TelemetryThresholdEvaluator` fires `TelemetryThresholdEvent`, which raises or closes alerts.

### 8.2 Camera detection (REST)

```
POST /api/v1/cam/{camId}/detections   (X-Device-Id = camId, X-Access-Key)
  → CamAccessKeyAuthenticationFilter → DEVICE_CAM (camId must match the one in the token)
  → CamDetectionIngestService → DetectionRecorder.recordFromCamera
  ← 201 STORED | 200 DUPLICATE | 202 {outcome, reason}
```

### 8.3 Sensor homologation

```
POST /sensor/{id}/homologation/test  → AWAITING_RESPONSE, publishes home/<z>/<s>/command {requestId}
sensor answers on home/<z>/<s>/selftest {requestId, ...}
  → PENDING_APPROVAL (ok) | TEST_FAILED (failure)   |  no answer within 60s → TEST_FAILED(TIMEOUT)
POST .../approve | reject (ADMIN)   ·   .../reopen (ADMIN)   ·   .../cancel (A/T)
```

### 8.4 Camera homologation

```
POST /cam/{id}/connection  {protocol: RTSP, stream_uri, credential_ref, ...}
POST /cam/{id}/homologation/test → SocketRtspHandshakeClient (network allowed? → DESCRIBE → 401 → Digest/Basic → SDP)
  → PENDING_APPROVAL | TEST_FAILED  →  approve / reject / reopen (ADMIN)
```

### 8.5 Editing a sensor with optimistic concurrency

```
GET  /api/v1/sensor/{id}           ← ETag: "7"
PUT  /api/v1/sensor/{id}  If-Match: "7"
     no If-Match → 428 · version ≠ 7 → 412 · database race → 409 · ok ← 200, ETag: "8"
```

### 8.6 Agent acting on behalf of a user

```
GET /api/v1/alert   Authorization: Bearer <jwt HOME_USER>   X-Agent-Id / X-Agent-Key
  → @PreAuthorize(READ + @agentGuard.check('ALERT_READ'))
  → AutonomousAgentService.authorize → AutonomousDevice.decide → AgentActionRecord (audit)
  ← 200 if ALLOWED; 403 (AgentForbiddenException) if DENIED/REQUIRES_APPROVAL; 401 if the key is invalid
```

### 8.7 System node

```
POST /api/v1/system-node  {node_identifier, node_role, description}   (ADMIN)
  ← 201 {node, access_key}   (key shown only once)

POST /api/v1/node-link/heartbeat   X-Node-Id / X-Node-Key   {machine_id, boot_id, os_name, ..., node_time}
  → SystemNodeAuthenticationFilter → SYSTEM_NODE + NODE_ROLE_<role>
  → SystemNode.heartbeat: does machine_id match? (otherwise 409) · reboot? · clock skew → ONLINE
  ← 200 (with a warning if the clock exceeds max-clock-skew)

no heartbeat for offline-after (90s) → SystemNodeConnectivityScanner → OFFLINE
  → SystemNodeConnectivityEvent → AlertRuleEngine → CONNECTION_LOST alert (closes when the node returns)
```

### 8.8 Smart watch *(in development)*

```
POST /api/v1/smartwatch  {device_name, serial_number, power_supply, capabilities, ...}   (A/T)
  ← 201 {uuid, serial_number, ..., access_key}   (key shown only once)
PUT  /api/v1/device/{id}/subscriptions   → subscribes the watch to a zone's alerts

Alert created or escalated → AlertNotifier → WatchAlertInbox → WatchAlertDelivery (QUEUED)
Watch (X-Device-Id / X-Access-Key):
  POST /watch-link/heartbeat                 ← pending alerts and audio
  GET  /watch-link/alerts                    → DELIVERED
  POST /watch-link/alerts/{id}/receipt       {receipt: SEEN}
  POST /watch-link/alerts/{id}/response      {response_action: ON_MY_WAY}
     → AlertService.acknowledge/resolve → WatchAlertResponded → /topic/watches/responses
```

---

## 9. Tests

There are 32 test files with 133 `@Test` methods.

| Type | Classes |
|---|---|
| Domain and rule unit tests | `AlertRulesTest`, `AlertTest`, `AlertWriterTest`, `AutonomousDeviceTest`, `PowerSupplyTest`, `CamDomainTest`, `BoundingBoxTest`, `DetectionGasTypeTest`, `DetectionTypeRulesTest`, `DetectionRecorderTest`, `AccessKeyTest`, `DeviceClockTest`, `SensorEventApplierTest`, `SensorEventFactoryTest`, `SensorHomologationRecordTest`, `SensorSelfTestPayloadTest`, `SensorTelemetryPayloadTest`, `TelemetryThresholdEvaluatorTest`, `TelemetryMetricTest`, `StompAuthChannelInterceptorTest`, `ClusterUnitTest` |
| `@SpringBootTest` (`test` profile) | `DetectionSystemHomeApiApplicationTests`, `SecurityRuleTest`, `ApiFlowTest`, `AgentFlowTest`, `FlowRegressionTest`, `ClusterIntegrationTest`, `ClusterCloudIntegrationTest` |
| Integration with a real database | `MariaDbPipelineIT`: runs only if the `IT_DB_URL` variable is set (also uses `IT_DB_USER`/`IT_DB_PASSWORD`) |
| In development | `DeviceTestService`, `SensorTestService`, `SecurityRegressionTest` |

> The `@SpringBootTest` tests activate the `test` profile and need a datasource and `app.jwt.secret`, provided by `application-test.properties` or environment variables. With in-memory H2, use `MODE=MySQL;NON_KEYWORDS=VALUE` in the URL.

---

## 10. Project status

The project is under active development and is continuously updated. Any startup failures will be fixed as the project evolves.

**In development:** smart watches (`watchActuator`), real PTZ command delivery, zone arming/disarming policies, and the `connection` and `event` modules.

**Updates since the 2026-12-11 version:**

- **Watches**: registration, watch API, heartbeat, events, inbox and alert responses.
- **Drones**: persisted coupling and a route for the controller to decouple a drone.
- **MQTT**: the dead letter also records the reason.
- **Zones**: watches count as zone usage.
- **Security**: groundwork for per-IP lockout after key failures.

---

## 11. Additional documents

Analysis files in the repository root (not versioned, in Portuguese):

| File | Subject |
|---|---|
| `DOCUMENTACAO.md` | Copy of the 2026-09-25 version of this README (outdated) |
| `HOMOLOGACAO-SENSORES.md` | Sensor homologation design |
| `ANALISE-CONFORMIDADE-2026-10-04.md` | Compliance analysis |
| `RECOMENDACOES-DETECTION-2026-10-09.md`, `RECOMENDACOES-EVENT-2026-10-09.md`, `RECOMENDACOES-TELEMETRIA-2026-10-09.md` | Recommendations that led to the `detection`, `alert` and `telemetry` modules |
| `ANALISE-DE-CLASSES-UTEIS-2026-10-31.md` | Survey of useful classes |
| `correcoes-criticas-2026-09-22.txt` | Old list of critical fixes |
| `HELP.md` | Generated by Spring Initializr |


##  License

License not defined yet.

##  Contact

Developed by **[Coelho Techne](https://github.com/Coelho-Techne)**
✉️ coelhotechne@outlook.com.br
