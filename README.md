# Detection System — Documentação do Código

> Revisão completa do código-fonte em **2026-12-11** (branch `master`, commit `d819f19` + alterações não commitadas).
> Substitui a versão de 2026-11-28. O código é sempre a fonte de verdade — atualize este arquivo conforme o projeto evoluir.
> Caminhos de pacote são relativos a `src/main/java/com/coelhotechne/detection_system/`.

> ⚠️ **Estado atual: o projeto compila, mas a aplicação não sobe.** `watchActuator/config/WatchAudioStorageConfig.watchAudioStorage(...)` não tem `@Bean`. Sem esse bean, o `WatchAudioServiceImpl` não pode ser criado e o contexto do Spring falha na inicialização. Veja o item 1 da [seção 10](#10-pontos-de-atenção).

## Sumário

1. [Visão geral](#1-visão-geral)
2. [Stack e build](#2-stack-e-build)
3. [Configuração e execução](#3-configuração-e-execução)
4. [Arquitetura e convenções](#4-arquitetura-e-convenções)
5. [Autenticação e autorização](#5-autenticação-e-autorização)
6. [Mapa de endpoints REST e WebSocket](#6-mapa-de-endpoints-rest-e-websocket)
7. [Módulos](#7-módulos)
8. [Fluxos principais](#8-fluxos-principais)
9. [Testes](#9-testes)
10. [Pontos de atenção](#10-pontos-de-atenção)
11. [Documentos complementares](#11-documentos-complementares)

---

## 1. Visão geral

API REST em Java/Spring Boot para o sistema de detecção *smart home* da Coelho Techne. O sistema:

- **Ingere eventos de sensores IoT** via **MQTT**: detecção, status, telemetria e resultado de autoteste. Por padrão, o payload precisa vir **assinado com HMAC**. A assinatura v2 inclui um timestamp e é protegida contra *replay*.
- **Registra detecções** de sensores (MQTT) e de câmeras (REST), com regras por nicho/tipo, deduplicação por evento e por *track*.
- **Gera alertas** a partir de detecções, mudanças de status, bateria, limiares de telemetria, eventos de voo de drones e queda de nós do sistema. Os alertas são deduplicados, podem escalar de severidade e são entregues por **STOMP/WebSocket** aos dispositivos inscritos.
- **Grava telemetria** como série temporal por métrica, com limiares configuráveis com histerese e retenção automática.
- **Homologa sensores** (autoteste via MQTT) e **câmeras** (handshake RTSP `DESCRIBE` com Basic/Digest).
- Faz o **cadastro de câmeras fixas e PTZ**, zonas, locais, usuários e dispositivos de notificação.
- Faz o **cadastro de nós do sistema** (`serverCoupling`): máquinas externas (gateways, controladores de drone, gravadores…) que se autenticam por chave, enviam heartbeat com dados da plataforma e geram alerta quando ficam offline.
- Faz o **cadastro de drones** (`sentinelRegistry`) e recebe lotes de status e eventos de voo enviados por um nó controlador. *O acoplamento drone ↔ controlador ainda não é gravado (ver §10).*
- Oferece **agentes autônomos** (IA/automação) que agem em nome de um usuário, com matriz de permissões, nível de autonomia e trilha de auditoria.
- *Em construção:* **relógios inteligentes** (`watchActuator`), com eventos de SOS/queda, sinais vitais, entrega de alertas e troca de áudio com o operador. Já existem domínio, repositórios e serviço de áudio, mas ainda não há endpoints.
- Pode rodar em **cluster**: heartbeat de nós, *leases* para jobs agendados, *shared subscriptions* MQTT, barramento de eventos entre instâncias e detecção do ambiente de nuvem (provedor, runtime, região, zona).

## 2. Stack e build

| Item | Valor |
|---|---|
| Linguagem | Java 17 |
| Framework | Spring Boot **4.1.0** (parent), Jackson 3 (`tools.jackson`) |
| Build | Maven (wrapper `mvnw` / `mvnw.cmd`) |
| Banco | MySQL (`mysql-connector-j`), JPA/Hibernate. Algumas colunas usam SQL específico de MySQL/MariaDB (ex.: coluna gerada `open_dedup_key` em `alert`) |
| Segurança | Spring Security + JWT (`jjwt` **0.11.5**) + BCrypt; chaves de dispositivo e de nó com SHA-256 |
| Mensageria | Eclipse Paho MQTT v3 1.2.5 (ingestão com *ack* manual, comandos, barramento do cluster); STOMP sobre WebSocket (broker simples em memória) para alertas e áudio de relógio |
| Documentação da API | springdoc-openapi 2.8.13 (Swagger público só se `springdoc.api-docs.enabled=true`) |
| Observabilidade | Actuator (`health`, `info`, `metrics`), Micrometer (métricas de ingestão MQTT, detecção, alertas, telemetria), health indicators `mqtt` e `cluster` |
| Outros | Lombok, Bean Validation; Spring Integration e Thymeleaf estão declarados no `pom.xml`, mas não são usados |

```powershell
.\mvnw.cmd -o compile          # compila (verificado em 2026-12-11)
.\mvnw.cmd test                # ver §9 sobre o perfil "test"
```

## 3. Configuração e execução

### Pré-requisitos

- MySQL em `localhost:3306` (o perfil `dev` cria o schema `detectionSystem`).
- Broker MQTT em `tcp://localhost:1883` (ex.: Mosquitto). Necessário para a ingestão de sensores, para os comandos e para o barramento do cluster.

### Subir a aplicação (perfil `dev`)

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

> Hoje a inicialização falha (ver aviso no topo).

O `application.properties` base **não define datasource nem `app.jwt.secret`**, e usa `ddl-auto=validate`. Por isso, fora do perfil `dev`, você precisa fornecer banco, segredo JWT e um schema já criado.

### Primeiro acesso

Se a tabela de usuários estiver vazia e `app.bootstrap.admin-email`/`admin-password` estiverem definidos, o `AdminBootstrap` cria um usuário `ADMIN`. No perfil `dev`, esse usuário é `admin@local.dev` / `admin12345`. Troque a senha em seguida via `POST /api/v1/auth/password`.

### `application.properties` (base)

| Propriedade | Função |
|---|---|
| `spring.jackson.property-naming-strategy=SNAKE_CASE` | JSON em `snake_case` |
| `spring.jpa.hibernate.ddl-auto=validate` | O schema precisa existir |
| `spring.jpa.open-in-view=false` | Lazy loading fora de transação falha |
| `management.endpoints.web.exposure.include` | `health,info,metrics`; detalhes do health só para usuários autorizados |
| `sensor.diagnostics.*` | Limiar *out of spec* de transferência (95) e heartbeat de escrita (60s) |
| `sensor.power.*` | Bateria baixa (30%) / crítica (15%), heartbeat (15m) |
| `sensor.inactivity.*` | Janela de inatividade (5m) e intervalo de varredura (30s) |
| `sensor.mqtt.*` | Broker, client id, threads/fila de ingestão, silêncio máximo para o health, `clean-session=true` (ver §10), `persistence-dir`; bloco comentado para prod (`ssl://`, usuário, `MQTT_PASSWORD`) |

### `application-dev.properties`

Datasource MySQL local (`root` sem senha, `createDatabaseIfNotExist=true`), `ddl-auto=update`, `show-sql`, segredo JWT de desenvolvimento, expiração de 8h, admin de bootstrap, MQTT habilitado, `alert.websocket.enabled=true` e retenção de telemetria de 90 dias.

> O arquivo `application-dev.properties` não está versionado (aparece como `??` no `git status`). Ele **não** define `sensor.mqtt.require-signature`. Como o padrão agora é `true`, os sensores precisam assinar o payload também em desenvolvimento.

### Propriedades lidas pelo código (com padrões)

| Chave | Onde | Padrão |
|---|---|---|
| `app.jwt.secret` / `app.jwt.expiration` | `JwtProperties` | obrigatório (≥ 32 caracteres) / 1h |
| `app.bootstrap.admin-email` / `admin-password` | `AdminBootstrap` | vazio (não cria) |
| `app.cors.allowed-origins` | `CorsConfig`, `AlertWebSocketConfig` | `http://localhost:5173` |
| `springdoc.api-docs.enabled` | `SecurityConfig` | `false` |
| `security.rate-limit.enabled` / `per-ip-per-minute` / `login-max-failures` / `login-lockout` | `AuthRateLimiter` | `true` / 30 / 5 / 15m |
| `sensor.mqtt.enabled` / `unique-client-id-suffix` / `reconnect-delay` / `connection-timeout` / `keep-alive` | `SensorMqttProperties` | `true` / `false` / 5s / 10s / 60s |
| `sensor.mqtt.require-signature` | `SensorEventHandler` | **`true`** (com `false`, loga um aviso: qualquer cliente MQTT pode se passar por qualquer sensor) |
| `sensor.mqtt.require-fresh-signature` | `SensorEventHandler` | `false` (com `true`, só aceita a assinatura v2) |
| `sensor.mqtt.signature-max-age` | `SensorReplayGuard` | 2m (janela de relógio da assinatura v2) |
| `sensor.mqtt.transient-retry-window` / `dead-letter-dir` | `MqttSensorClient`, `MqttDeadLetterStore` | 10m / `./data/mqtt-dead-letter` |
| `sensor.homologation.self-test-timeout` / `scan-interval-ms` | `SensorSelfTestTimeoutScanner` | 60s / 15000 |
| `detection.camera.track-dedup-window` | `DetectionRecorder` | 30s |
| `alert.dedup.window` | `AlertWriter` | 5m (silêncio após fechar um alerta de severidade < HIGH) |
| `alert.websocket.enabled` | `AlertWebSocketConfig` | desligado (precisa ser `true` para expor `/ws`) |
| `telemetry.threshold.limits.<METRICA>.min/max/hysteresis` | `TelemetryThresholdProperties` | nenhum limite |
| `telemetry.diagnostics.sample-interval` | `TelemetryRecorder` | 60s |
| `telemetry.retention.period` / `batch-size` / `cron` | `TelemetryRetentionJob` | 90d / 5000 / `0 30 3 * * *` |
| `cam.probe.allowed-networks` / `allow-loopback` | `CamProbeProperties` | qualquer rede / `false` (bloqueia loopback, link-local e multicast) |
| `cam.credentials.<ref>.username/password/hosts/allow-basic` | `PropertiesCamCredentialResolver` | nenhuma credencial |
| `cluster.enabled` / `node-id` / `heartbeat-interval` / `node-timeout` / `bus-topic` / `mqtt-share-group` | `ClusterProperties` | `false` / `<host>-<uuid8>` / 10s / 30s / `detection-system/cluster/events` / `detection-system` |
| `cluster.node-retention` | `ClusterProperties`, `ClusterCoordinator` | 7d (precisa ser maior que `node-timeout`; nós `LEFT`/`DOWN` mais antigos são apagados) |
| `cluster.cloud.provider` / `region` / `zone` / `instance-id` / `auto-detect` | `CloudEnvironment` | detectado por variáveis de ambiente / `true` |
| `system-node.heartbeat-interval` / `offline-after` / `max-clock-skew` | `SystemNodeProperties` | 30s / 90s (≥ 2× o heartbeat) / 2m |
| `system-node-interval-ms` / `system-node-scan-interval-ms` | `SystemNodeConnectivityScanner` (atraso fixo / atraso inicial) | 30000 / 30000 — nomes fora do prefixo `system-node.`, ver §10 |
| `drone.link.max-clock-skew` / `max-backfill` / `report-retention` / `event-retention` / `retention-cron` | `DroneLinkProperties`, `DroneLinkRetentionJob` | 5m / 7d / 30d / 365d / `0 15 4 * * *` |
| `watch.link.max-clock-skew` / `max-backfill` / `event-retention` | `WatchLinkProperties` | 5m / 2d / 365d |
| `watch.link.heart-rate-min` / `heart-rate-max` / `spo2-min` / `geofence-margin` | `WatchLinkProperties` | 40 / 150 / 90 / 25.0 |
| `watch.link.audio-max-size` / `audio-max-duration` / `audio-retention` / `audio-storage-dir` / `inbox-limit` | `WatchLinkProperties` | 1MB (entre 1KB e 20MB) / 60s / 30d / `./data/watch-audio` (`memory` = em memória) / 50 |
| `watch.link.retention-cron` | `WatchRetentionJob` | `0 45 3 * * *` |

## 4. Arquitetura e convenções

**Package-by-feature**. Cada módulo usa as camadas abaixo (nem todos têm todas):

```
<modulo>/
├── api/             controllers REST, *Access (expressões @PreAuthorize), DTOs (records), mappers
├── application/     serviços / casos de uso, jobs agendados, listeners de eventos
├── domain/          entidades JPA, enums, value objects, regras de negócio
├── event/           eventos de aplicação (records) publicados via ApplicationEventPublisher
├── exceptions/      exceções HTTP (ErrorResponseException + ProblemDetail)
├── infrastructure/  repositórios Spring Data e adaptadores externos
└── config/ | mqtt/ | security/ | notification/ ...  específicos do módulo
```

Convenções recorrentes:

- **Entidades** estendem `BaseEntity`: UUID, `@Version` e auditoria (`createdBy`, `lastModifiedBy`, `createdAt`, `updatedAt`) via `JpaAuditingConfig` (`AuditorAware` = usuário autenticado ou `system`). `SystemNode` agora também estende `BaseEntity`. Exceções: tabelas de cluster, de telemetria de drone e de eventos/áudio de relógio, que usam ids próprios.
- **Herança JPA `JOINED`**: `Device` → `AutonomousDevice`, `Drone` e `SmartWatchActuator`; `BaseCam` → `CamFixed` e `CamPtz`; `Detection` → `SensorDetection` e `CamDetection`. A API genérica `/api/v1/device` recusa agentes e drones com 409 (`DeviceIsAgentException`, `DeviceIsDroneException`).
- **Erros** seguem RFC 7807 (`ProblemDetail`). O `GlobalExceptionHandler` também traduz `DomainInvariantViolationException` (422), `ObjectOptimisticLockingFailureException` (409) e `DataIntegrityViolationException` (409).
- **Concorrência otimista** com `@Version`. No sensor também há `ETag`/`If-Match`. O pipeline MQTT tenta de novo em caso de conflito.
- **Eventos de domínio**: os módulos se comunicam por eventos Spring, por exemplo `SensorDetectionEvent` → `DetectionRecorder` → `DetectionRecordedEvent` → `AlertRuleEngine`. Os listeners pesados usam `@TransactionalEventListener(AFTER_COMMIT)` com `REQUIRES_NEW`.
- **Tempo**: tudo usa o bean `Clock` (UTC, `TimeConfig`). Timestamps vindos de dispositivos passam por `DeviceClock.resolve` (aceita até 5 min no futuro e 24h no passado; fora disso, usa a hora de recebimento).
- **Chaves de acesso** (câmera, sensor, device, agente, drone, nó do sistema): geradas por `AccessKeyGenerator` (256 bits, Base64 URL-safe), guardadas só como hash SHA-256 (`AccessKeyHasher`), comparadas em tempo constante e devolvidas em texto puro **uma única vez** (`IssuedAccessKeyResponse` / `*CreatedResponse`, com `Cache-Control: no-store` nos nós).
- **Jobs agendados** (`@EnableScheduling` em `SchedulingConfig`) rodam dentro de `ClusterLockService.runExclusively`, para que só um nó execute cada job.
- **Host**: `globalClass/host/RuntimeHost` descreve a máquina atual (SO, `OsFamily`, `CpuArchitecture`, núcleos, memória, versão do Java). É usado pelo cluster e pelos nós do sistema.

## 5. Autenticação e autorização

O `SecurityConfig` monta uma única cadeia **stateless** (CSRF desligado, CORS habilitado, 401 via `HttpStatusEntryPoint`) com estes filtros, nesta ordem, antes de `UsernamePasswordAuthenticationFilter`:

| Filtro | Credencial | Resultado |
|---|---|---|
| `AuthRateLimitFilter` | — | Limita por IP os POSTs públicos de autenticação → 429 + `Retry-After` |
| `JwtAuthenticationFilter` | `Authorization: Bearer <jwt>` | Usuário humano, authority `ROLE_<ROLE>`. Recusa o token se o usuário estiver desabilitado ou se o token for anterior à última troca de credencial (`TokenRevocationPolicy`) |
| `CamAccessKeyAuthenticationFilter` | `X-Device-Id` + `X-Access-Key` em `/api/v1/cam/**` | Principal `CAM:<id>`, authority `DEVICE_CAM` |
| `SensorAccessKeyAuthenticationFilter` | idem, em `/api/v1/sensor/**` | Principal `SENSOR:<id>`, authority `DEVICE_SENSOR` |
| `SystemNodeAuthenticationFilter` | `X-Node-Id` + `X-Node-Key` em `/api/v1/node-link/**` | `SystemNodePrincipal`, authorities `SYSTEM_NODE` e `NODE_ROLE_<papel>` (ex.: `NODE_ROLE_DRONE_CONTROLLER`). Nó desabilitado ou chave errada → não autentica |

**Roles** (`security/domain/enums/Role`): `ADMIN`, `TECHNICIAN`, `HOME_USER`, `AI_USER`, `DEVELOPER`, `DEVICE_USER`, `SYSTEM_NODE`.

**Rotas liberadas sem autenticação**: `POST /api/v1/auth/login`, `POST /api/v1/cam/*/auth`, `POST /api/v1/sensor/*/auth`, `POST /api/v1/device/*/authenticate`, `POST /api/v1/agent/*/heartbeat`, `/ws/**`, `GET /actuator/health/**` e o Swagger (se habilitado). As rotas `/api/v1/{cam,sensor}/*/homologation/**` exigem `TECHNICIAN` ou `ADMIN` já na cadeia de filtros. Todo o resto exige autenticação, e os controllers refinam com `@PreAuthorize`. As expressões de "usuário autenticado" de usuários e agentes excluem `DEVICE_CAM`, `DEVICE_SENSOR` e `SYSTEM_NODE`.

**Agentes autônomos** (`@agentGuard.check('<CAPABILITY>')`): algumas expressões de acesso (`READ_AGENT`, `EDIT_AGENT`, `ACKNOWLEDGE`…) incluem o guard. Se a requisição trouxer `X-Agent-Id` + `X-Agent-Key`, o agente é autenticado e a ação é decidida pela combinação de role do usuário, capacidades do agente e nível de autonomia. Toda decisão é gravada em `autonomous_agent_action`. Sem esses headers, o guard deixa a requisição passar.

**WebSocket/STOMP** (`StompAuthChannelInterceptor`): o `CONNECT` exige `Authorization: Bearer` (usuário) ou `X-Device-Id` + `X-Access-Key` (dispositivo, authority `DEVICE_ALERT_RECEIVER`). Um dispositivo só pode assinar `/topic/devices/<seu-id>/alerts`. `SEND` é proibido (o canal é somente leitura). A cada `SUBSCRIBE`, o interceptor verifica de novo se a credencial continua válida. Ao trocar senha ou chave, `SessionRevocationEvent` fecha as sessões abertas (inclusive em outros nós, via barramento do cluster).

## 6. Mapa de endpoints REST e WebSocket

Legenda de acesso: **A** = ADMIN, **T** = TECHNICIAN, **H** = HOME_USER, **AI** = AI_USER; *+agente* = aceita agente via `@agentGuard`.

### Autenticação e usuários

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| POST | `/api/v1/auth/login` | público (rate limit) | E-mail/senha → JWT |
| GET | `/api/v1/auth/me` | usuário autenticado | Dados do usuário logado |
| POST | `/api/v1/auth/password` | usuário autenticado | Troca a própria senha (revoga tokens anteriores) |
| GET | `/api/v1/user`, `/api/v1/user/all`, `/api/v1/user/{id}` | A | Lista paginada / todos / por id |
| POST | `/api/v1/user` | A | Cria usuário |
| POST | `/api/v1/user/{id}` | A | Atualiza usuário (POST, não PUT) |
| POST | `/api/v1/user/{id}/password` | A | Redefine a senha |

### Sensores

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| GET | `/api/v1/sensor`, `/api/v1/sensor/{id}` | A T H AI *+agente* | Lista paginada / por id (com `ETag`) |
| POST | `/api/v1/sensor` | A T H | Cria sensor |
| PUT | `/api/v1/sensor/{id}` | A T H | Substitui; **exige `If-Match`** (428/412) |
| PATCH | `/api/v1/sensor/{id}` | A T H | Alteração parcial; `If-Match` opcional |
| POST / DELETE | `/api/v1/sensor/{id}/maintenance` | A T H | Entra em / sai de manutenção |
| DELETE | `/api/v1/sensor/{id}` | A | Remove (409 se estiver operacional) |
| POST | `/api/v1/sensor/{id}/access-key` | A T | Emite chave de acesso (devolvida uma única vez) |
| POST | `/api/v1/sensor/{id}/commands/{command}` | A T H | Publica comando MQTT → 202 |
| GET | `/api/v1/sensor/{id}/homologation` | A T | Estado da homologação |
| POST | `/api/v1/sensor/{id}/homologation/test` | A T | Envia autoteste via MQTT |
| POST | `/api/v1/sensor/{id}/homologation/cancel` | A T | Cancela o teste pendente |
| POST | `/api/v1/sensor/{id}/homologation/approve` / `reject` / `reopen` | A | Decisão |
| GET | `/api/v1/sensor/{id}/telemetry/latest` | A T H AI *+agente* | Últimas leituras |
| GET | `/api/v1/sensor/{id}/telemetry/series` | A T H AI *+agente* | Série temporal (agregada) |

### Câmeras

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| GET | `/api/v1/cam-fixed`, `/all`, `/{id}` | A T H AI *+agente* | Câmeras fixas |
| POST / PUT | `/api/v1/cam-fixed[/{id}]` | A T | Cria / atualiza |
| DELETE | `/api/v1/cam-fixed/{id}` | A | Remove |
| GET | `/api/v1/cam-ptz`, `/{id}` | A T H AI *+agente* | Câmeras PTZ |
| POST / PUT | `/api/v1/cam-ptz[/{id}]` | A T | Cria / atualiza |
| DELETE | `/api/v1/cam-ptz/{id}` | A | Remove |
| POST | `/api/v1/cam-ptz/{id}/command` | A T H | Comando PTZ (hoje só registra em log: `LoggingPtzCommandSender`) |
| POST | `/api/v1/cam/{camId}/auth` | público | Câmera valida sua `access_key` |
| POST | `/api/v1/cam/{camId}/access-key` | A T | Emite chave |
| POST | `/api/v1/cam/{camId}/connection` | A T | Configura o perfil de conexão (protocolo, URI, `credentialRef`…) |
| GET | `/api/v1/cam/{camId}/homologation` | A T | Estado da homologação |
| POST | `/api/v1/cam/{camId}/homologation/test` | A T | Teste RTSP real |
| POST | `/api/v1/cam/{camId}/homologation/approve` / `reject` / `reopen` | A | Decisão |
| POST | `/api/v1/cam/{camId}/detections` | `DEVICE_CAM` (da própria câmera) ou A | Ingestão de detecção da câmera: 201 gravada, 200 duplicada, 202 descartada (com `outcome`/`reason`) |
| GET | `/api/v1/cam/{camId}/detections` | A T H AI | Detecções da câmera |

### Detecções, alertas e telemetria

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| GET | `/api/v1/detection` | A T H AI | Busca paginada com filtros |
| GET | `/api/v1/detection/{id}` | A T H AI | Detalhe (sensor ou câmera) |
| GET | `/api/v1/alert` | A T H AI *+agente* | Busca com filtros (status, severidade, zona…) |
| GET | `/api/v1/alert/summary` | A T H AI *+agente* | Contagem de abertos por severidade |
| GET | `/api/v1/alert/{id}` | A T H AI *+agente* | Detalhe |
| POST | `/api/v1/alert/{id}/acknowledge` | A T H *+agente* | `TRIGGERED` → `ACKNOWLEDGED` (aceita versão esperada) |
| POST | `/api/v1/alert/{id}/resolve` | A T H *+agente* | Resolve; alerta `CRITICAL` exige nota |
| GET | `/api/v1/telemetry`, `/api/v1/telemetry/{id}` | A T H AI *+agente* | Busca com filtros / por id |
| POST | `/api/v1/telemetry` | A T | Leitura manual (`source=MANUAL`) |
| DELETE | `/api/v1/telemetry/{id}` | A | Remove |

### Ambiente, dispositivos, agentes e drones

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| GET | `/api/v1/zone[/{id}]` | A T H AI | Zonas |
| POST / PUT / DELETE | `/api/v1/zone[/{id}]` | A | CRUD (delete 409 se a zona estiver em uso) |
| GET | `/api/v1/location[/{id}]` | A T H AI | Locais |
| POST / PUT | `/api/v1/location[/{id}]` | A T | Cria / atualiza |
| DELETE | `/api/v1/location/{id}` | A | Remove |
| GET | `/api/v1/device[/{id}]` | A T H AI *+agente* | Dispositivos de notificação |
| POST | `/api/v1/device` | A T | Cria (devolve a chave uma única vez) |
| PUT | `/api/v1/device/{id}` | A T *+agente* | Atualiza (409 se for agente ou drone) |
| DELETE | `/api/v1/device/{id}` | A | Remove |
| POST | `/api/v1/device/{id}/authenticate` | público | Dispositivo valida sua chave |
| POST | `/api/v1/device/{id}/rotate-key` | A | Gera nova chave (fecha as sessões STOMP do dispositivo) |
| GET | `/api/v1/device/{deviceId}/subscriptions` | A T H AI | Inscrições de alerta do dispositivo |
| PUT | `/api/v1/device/{deviceId}/subscriptions` | A T H | Cria/atualiza inscrição (zona + severidade mínima) |
| DELETE | `/api/v1/device/{deviceId}/subscriptions/{subscriptionId}` | A T H | Remove inscrição |
| POST | `/api/v1/agent` | A | Registra agente (devolve a chave uma única vez) |
| GET | `/api/v1/agent/{id}` | A T H AI | Detalhe |
| PUT | `/api/v1/agent/{id}/status` | A | `ACTIVE` / `SUSPENDED` / `DISABLED` |
| POST | `/api/v1/agent/{id}/decisions` | usuário (não dispositivo nem nó) + `X-Agent-Key` | Pergunta se o agente pode executar uma capacidade (*dry-run* auditado) |
| POST | `/api/v1/agent/{id}/heartbeat` | público + `X-Agent-Key` | Heartbeat do agente |
| GET | `/api/v1/agent/{id}/actions` | A T | Trilha de auditoria |
| GET | `/api/v1/drone[/{id}]` | A T H AI *+agente* | Drones cadastrados |
| POST / PUT | `/api/v1/drone[/{id}]` | A T *+agente* | Cadastra (devolve a chave uma única vez) / atualiza |
| DELETE | `/api/v1/drone/{id}` | A | Remove |
| GET | `/api/v1/drone/{id}/live` / `reports` / `events` | A T H AI *+agente* | Estado ao vivo / histórico de status / eventos de voo (janela padrão 24h, máx. 31d) |
| DELETE | `/api/v1/drone/{id}/coupling` | A T *+agente* | Desacopla o drone do controlador à força |

### Nós do sistema e cluster

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| GET | `/api/v1/system-node`, `/page`, `/{id}` | A T | Lista todos / paginado (ordenado por `node_identifier`) / por id |
| POST | `/api/v1/system-node` | A | Cadastra nó (devolve a chave uma única vez, `Cache-Control: no-store`; 409 se o identificador já existir) |
| PUT | `/api/v1/system-node/{id}` | A | Atualiza descrição, papel e `enabled` |
| DELETE | `/api/v1/system-node/{id}` | A | Remove (publica `SystemNodeRemovedEvent`, que desacopla os drones do nó) |
| POST | `/api/v1/system-node/{id}/rotate-key` | A | Gera nova chave |
| POST | `/api/v1/system-node/{id}/reset-binding` | A | Esquece o `machine_id`/`boot_id` gravados (para trocar a máquina do nó) |
| POST | `/api/v1/node-link/heartbeat` | nó (`SYSTEM_NODE`) | Heartbeat com dados da plataforma; marca `ONLINE`, detecta reboot e diferença de relógio; 409 se o `machine_id` não bater |
| GET | `/api/v1/node-link/me` | nó | Cadastro do próprio nó |
| GET | `/api/v1/node-link/drones[/{id}]` | nó `NODE_ROLE_DRONE_CONTROLLER` | Drones do controlador |
| POST | `/api/v1/node-link/drones/{id}/coupling` | idem | Acopla o drone (exige a chave do drone) — **não grava, ver §10** |
| POST | `/api/v1/node-link/drones/{id}/reports` | idem | Lote de relatórios de status |
| POST | `/api/v1/node-link/drones/{id}/events` | idem | Lote de eventos de voo |
| GET | `/api/v1/cluster/nodes` | A T | Instâncias da API registradas no cluster (lista vazia se o cluster estiver desligado) |
| GET | `/api/v1/cluster/self` | A T | Dados desta instância (nuvem, host, versão) ou o modo `single-instance` |

### Operação

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| GET | `/actuator/health` | público (detalhes só para usuários autorizados) | Inclui os indicadores `mqtt` e `cluster` (este com provedor de nuvem, runtime, região, zona e nós ativos por zona) |
| GET | `/actuator/info`, `/actuator/metrics` | autenticado | Actuator |
| GET | `/swagger-ui/**`, `/v3/api-docs/**` | público se `springdoc.api-docs.enabled=true` | OpenAPI |
| WS | `/ws` (STOMP) | ver §5 | `/topic/alerts` (todos os alertas), `/topic/devices/{id}/alerts` (entrega direcionada), `/topic/devices/{id}/audio` (áudio para um relógio), `/topic/watches/audio` e `/topic/watches/responses` (áudio e respostas vindos dos relógios, para operadores) |

### Tópicos MQTT

| Tópico | Direção | Conteúdo |
|---|---|---|
| `home/<zona>/<sensor>/detection` | sensor → servidor | `SensorDetectionPayload` |
| `home/<zona>/<sensor>/status` | sensor → servidor | `SensorStatusPayload` (`status_code`) |
| `home/<zona>/<sensor>/telemetry` | sensor → servidor | `SensorTelemetryPayload` (chaves com erro de digitação do firmware, ex.: `memoru_used`, `power_percentege`) |
| `home/<zona>/<sensor>/selftest` | sensor → servidor | `SensorSelfTestPayload` (resposta ao autoteste) |
| `home/<zona>/<sensor>/command` | servidor → sensor | Comandos (`READ_NOW`, `RESTART`, `CALIBRATE`, `SELF_TEST`, `MUTE`) e o pedido de autoteste |
| `detection-system/cluster/events` | nó ↔ nó | `ClusterMessage` (somente com cluster habilitado) |

Com `cluster.enabled=true`, os tópicos de entrada são assinados como `$share/<mqtt-share-group>/...`, para que cada mensagem seja processada por um único nó.

**Assinatura do payload** (`SensorPayloadSignature`). A chave HMAC-SHA256 é o hash armazenado da chave do sensor.

| Versão | Formato do payload | Mensagem assinada |
|---|---|---|
| v1 | `<hmac hex>.<json>` | `tópico + "\n" + corpo` |
| v2 | `v2.<epoch-segundos>.<hmac hex>.<json>` | `"v2\n" + tópico + "\n" + epoch + "\n" + corpo` |

Na v2, o `SensorReplayGuard` recusa timestamps fora de `sensor.mqtt.signature-max-age` e assinaturas repetidas (memória local de até 200 mil entradas). Com `require-fresh-signature=true`, a v1 é recusada. Payload sem assinatura só é aceito com `require-signature=false`.

---

## 7. Módulos

### 7.1 `globalClass` — infraestrutura compartilhada

| Classe | O que faz |
|---|---|
| `config/CorsConfig` | CORS em `/api/**` para `app.cors.allowed-origins` |
| `config/JpaAuditingConfig` | `@EnableJpaAuditing` com `AuditorAware` (usuário ou `system`) e data a partir do `Clock` |
| `config/SchedulingConfig` | `@EnableScheduling` |
| `entities/BaseEntity` | Superclasse: `uuid`, `version`, auditoria; `equals/hashCode` pelo `uuid` |
| `exceptions/GlobalExceptionHandler` | `ResponseEntityExceptionHandler` + traduções 422/409 (ver §4) |
| `exceptions/DomainInvariantViolationException` | Violação de invariante de domínio → 422 |
| `security/AccessKeyGenerator`, `AccessKeyHasher`, `IssuedAccessKeyResponse` | Geração, hash e emissão única de chaves |
| `time/DeviceClock` | Saneamento de timestamps de dispositivos |
| `host/RuntimeHost`, `OsFamily`, `CpuArchitecture` | Descrição da máquina e do SO onde o código roda |
| `mapper/GenericMapper` | Contrato Request→Entidade→Response |

### 7.2 `security` — usuários, JWT, rate limit

- `User` (`app_user`): e-mail único, hash BCrypt, role, `enabled`, `credentialsChangedAt`. `UserService` cuida de CRUD, troca e reset de senha (limite de 72 bytes do BCrypt) e publica `SessionRevocationEvent`.
- `AdminBootstrap` cria o primeiro ADMIN (ver §3).
- `JwtTokenProvider` gera e valida o token (subject = e-mail, claim `role`). `TokenRevocationPolicy` invalida tokens emitidos antes da última troca de credencial.
- `AuthRateLimiter`: janela por IP (30/min) e bloqueio do login após 5 falhas por 15 min.
- Providers de dispositivo (`CamDeviceAuthenticationProvider`, `SensorDeviceAuthenticationProvider`) e os tokens correspondentes ficam em `config/device`. O filtro de nós fica em `serverCoupling/security`.

### 7.3 `sensor` — sensores IoT via MQTT

O sensor pertence a uma zona e é endereçado por `home/<zona>/<sensor>/<tipo>`. O nome tem no máximo 15 caracteres e segue `^[A-Za-z0-9_-]{1,15}$`.

- **Domínio**: `Sensor` (status, diagnóstico, `PowerSupply`, `Installation`, `SensorHomologationRecord`, hash da chave), `SensorStatus`, `SensorNiche` (≈20 nichos), `SensorCommand`, payloads MQTT.
- **Pipeline** (`mqtt/` + `application/event/`):
  - `MqttSensorClient` (Paho): reconexão, pool limitado com *backpressure*, início no `ApplicationReadyEvent`. Também publica comandos e mensagens do cluster. Usa **ack manual**: a mensagem só é confirmada ao broker depois de processada. Falhas transitórias de banco são repetidas com *backoff* exponencial (500 ms a 30 s) até `transient-retry-window`. Falhas definitivas, ou transitórias que passam da janela, vão para o `MqttDeadLetterStore` (um arquivo `.log` por dia em `dead-letter-dir`). Payloads recusados por autenticação só geram log. No desligamento, as mensagens pendentes ficam sem ack para o broker reentregar.
  - `SensorEventHandler`: tópico → sensor, verificação de assinatura v1/v2 e checagem de *replay* (`SensorReplayGuard`).
  - `SensorEventFactory`, `SensorEventProcessor` (até 3 tentativas em conflito otimista), `SensorEventApplier` (aplica telemetria, status, detecção e autoteste e publica os eventos Spring).
  - `SensorInactivityScanner` (marca `DISCONNECTED`; *lease* de 5 min), `MqttIngestionMetrics`, `MqttHealthIndicator`.
- **Eventos**: `SensorTelemetryEvent`, `SensorStatusReportedEvent`, `SensorDetectionEvent`, `SensorSelfTestResultEvent` (entrada); `SensorStatusEvent` e `SensorPowerSupplyEvent` (saída, consumidos por alertas).
- **Homologação** (`application/homologation`): `PENDING_TEST` → `AWAITING_RESPONSE` → `TEST_FAILED` / `PENDING_APPROVAL` → `APPROVED` / `REJECTED`. O pedido de autoteste é publicado em `.../command` com um `requestId`. A resposta chega em `.../selftest`. `SensorSelfTestTimeoutScanner` expira os testes sem resposta (`TIMEOUT`). Só detecções de fontes homologadas mantêm a severidade cheia no alerta.
- **API**: `SensorController` e `SensorHomologationController` (§6), com `ETag`/`If-Match`.

### 7.4 `cam` — câmeras

Hierarquia `BaseCam` → `CamFixed` / `CamPtz`.

- `CamConnectionProfile` (embutido): protocolo (`NATIVE`, `RTSP`, `ONVIF`, `PROPRIETARY_SDK`), `streamUri`, host/porta, `credentialRef` (só uma referência, nunca a senha), capacidades e `NetworkLink`. É configurado por `POST /cam/{id}/connection`.
- `CamHomologationRecord`: máquina de estados da homologação, com `reopen`.
- `SocketRtspHandshakeClient`: `DESCRIBE` com Basic/Digest e extração do codec do SDP (`SdpMetadataExtractor`). O destino é validado por `CamProbeProperties` (CIDRs permitidos; sem `allow-loopback`, bloqueia loopback, endereço "qualquer", link-local e multicast).
- `PropertiesCamCredentialResolver` resolve `credentialRef` a partir de `cam.credentials.*`, com lista de hosts permitidos. O `toString` mascara a senha.
- PTZ: `CamPtzService` + `CamPtzController`. O envio de comando usa a porta `PtzCommandSender`, que hoje só tem a implementação de log.
- Autenticação de câmera: `CamAuthService` / `CamAuthController`.

### 7.5 `detection` — detecções

- `Detection` (abstrata, `JOINED`): `sourceEventId` único (idempotência), `deviceType`, `type` (`DetectionType`, 24 tipos + `UNKNOWN` com `unmappedType`), zona, `detectedAt`/`receivedAt`, `confidence`, `sourceHomologated`, `gasType`.
- `SensorDetection` (valor e unidade medidos, `DetectionGasType` coerente com o nicho) e `CamDetection` (`trackId`, `moving`, `taxon`, `BoundingBox`, `snapshotRef`, `modelVersion`).
- `DetectionTypeRules`: quais tipos cada nicho de sensor e cada câmera podem emitir. Alguns nichos só medem e não emitem detecção.
- `DetectionRecorder`: grava as detecções vindas do MQTT (listener de `SensorDetectionEvent`) e da câmera (`recordFromCamera`). Faz deduplicação por evento e por *track* (`detection.camera.track-dedup-window`), aplica limiar de confiança e regras de tipo, e devolve um `DetectionOutcome` (`STORED`, `DUPLICATE`, `TRACK_DEDUPLICATED`, `BELOW_THRESHOLD`, `TYPE_NOT_ALLOWED`, `INVALID`…). Publica `DetectionRecordedEvent` e mede com `DetectionMetrics`.
- `DetectionQueryService` + `DetectionSpecifications`: busca filtrada.

### 7.6 `alert` — alertas

- `Alert`: categoria, tipo, severidade, status (`TRIGGERED` → `ACKNOWLEDGED` → `RESOLVED` / `CLEARED`), fonte, detecção, zona, contador de ocorrências, primeira e última ocorrência, quem reconheceu e quem resolveu. A **deduplicação** usa a coluna gerada `open_dedup_key` com restrição única: só pode existir um alerta aberto por chave.
- `AlertRules` (função pura) decide o que fazer em cada caso:
  - **Detecções**: segurança da vida (fogo, fumaça, gás, CO, queda) → `CRITICAL`; água → `HIGH`; intrusão → `LOW`/`MEDIUM`/`HIGH`, conforme a zona esteja armada e seja sensível (`PERIMETER`, `RESTRICTED`, `ENTRANCE`); `TAMPERING` → `HIGH`. Fonte não homologada rebaixa a severidade.
  - **Sensor**: status, bateria e limiares de telemetria, com fechamento automático por prefixo.
  - **Drones** (`forDroneEvent`): `LINK_LOST` → `HIGH`, `GPS_LOST` → `MEDIUM`, bateria baixa/crítica → `MEDIUM`/`HIGH`, `GEOFENCE_BREACH` → `HIGH`, `EMERGENCY_LANDING`/`MOTOR_FAILURE` → `CRITICAL`, `SENSOR_FAILURE`/`MAINTENANCE_REQUIRED` → `MEDIUM`; outros eventos com severidade `CRITICAL` → `HIGH`. `LINK_RESTORED`, `GPS_RESTORED` e `LANDED` fecham os alertas correspondentes.
  - **Nós do sistema** (`forSystemNode`): nó offline → `HIGH` se for `DRONE_CONTROLLER`, `EDGE_GATEWAY` ou `VIDEO_RECORDER`, senão `MEDIUM`. O alerta fecha quando o nó volta.
- `AlertRuleEngine` escuta `DetectionRecordedEvent`, `SensorStatusEvent`, `SensorPowerSupplyEvent`, `TelemetryThresholdEvent`, `DroneFlightEventRecorded` e `SystemNodeConnectivityEvent`. `AlertWriter` faz o upsert do alerta aberto: cria, repete ou escala, e suprime repetições de severidade < `HIGH` dentro de `alert.dedup.window` após o fechamento. Publica `AlertChangedEvent`.
- `ZoneArmingPolicy`: hoje só existe `AlwaysArmedZonePolicy`, que considera toda zona sempre armada.
- **Notificação** (`AlertNotifier`, assíncrono no pool `alert-notify-*`): `broadcast` para todos os canais e, quando o alerta é criado ou escala, `deliver` aos dispositivos inscritos na zona com severidade mínima atendida (`DeviceAlertSubscription`). Canais disponíveis: `StompAlertChannel`, `LoggingAlertChannel`, `ClusterAlertChannel`.
- `AlertWebSocketConfig` (`/ws`, broker `/topic`, ativado por `alert.websocket.enabled`), `StompAuthChannelInterceptor`, `StompSessionRegistry` (agora um `@Component`, ignora sessões sem id/principal e registros repetidos), `SessionRevocationListener`.

### 7.7 `telemetry` — séries temporais

- `Telemetry`: sensor, zona, `TelemetryMetric` (≈34 métricas com unidade e nichos permitidos; métricas de diagnóstico como `MEMORY_USED`, `BATTERY_PERCENT` e `RSSI` valem para todos), `BigDecimal value`, `measuredAt`/`receivedAt`, `TelemetrySource` (`MQTT`, `MANUAL`, `REST_DEVICE`). Unicidade por `(sensor, source_message_id, metric)`.
- `TelemetryRecorder`: converte `SensorTelemetryEvent` em leituras, ignora reentregas, amostra as métricas de diagnóstico (`telemetry.diagnostics.sample-interval`) e chama `TelemetryThresholdEvaluator`.
- `TelemetryThresholdEvaluator` + `TelemetryThresholdBandStore` (`telemetry_threshold_state`, repositório JPA): classifica cada leitura em faixa `BELOW` / `NORMAL` / `ABOVE`, com histerese, e publica `TelemetryThresholdEvent` quando a faixa muda.
- `TelemetryRetentionJob`: apaga em lotes as leituras mais antigas que `telemetry.retention.period`.
- `TelemetryService` / `TelemetrySpecifications`: busca, `latest` e `series`.

### 7.8 `device` — dispositivos de notificação

- `Device` (`JOINED`, base de `AutonomousDevice`, `Drone` e `SmartWatchActuator`): nome, tipo, IP, `status`, `lastCommunication` e hash da chave. `DeviceType` (novo, ainda não commitado) lista `DRONE`, `SYSTEM_NODE`, `SYSTEM_NODE_CLOUD`, `SMART_WATCH_ACTUATOR` e `SMART_WATCH_REGISTRY`.
- `DeviceAuthService`: valida a chave com hash, faz rotação de chave (publica `SessionRevocationEvent`) e calcula o *fingerprint* da chave ativa (usado pelo STOMP).
- `DeviceAlertSubscription` + `DeviceSubscriptionService`: inscrição do dispositivo por zona (ou todas as zonas), com severidade mínima.
- `DeviceSession` / `DeviceMessage`: registro de sessão, ainda sem uso efetivo.

### 7.9 `autonomousDevice` — agentes autônomos

- `AutonomousDevice` (estende `Device`): tipo, modelo, capacidades (`AutonomousCapability`, cada uma marcada como leitura ou mutação), `AutonomyLevel` (`OBSERVER`, `ASSISTED`, `SUPERVISED`, `AUTONOMOUS`), limites de execução, flags de manutenção e recuperação automáticas, status e heartbeat.
- `AutonomousDevice.decide(role, capability)`: nega se faltar role, se o agente não estiver operacional, se estiver em `TESTING` e a ação for de mutação, se o agente não tiver a capacidade ou se a role não permitir (`AgentPermissionPolicy`). Ações de leitura são permitidas. Para mutações, a decisão depende do nível de autonomia: `OBSERVER` nega, `ASSISTED`/`SUPERVISED` exigem aprovação e `AUTONOMOUS` permite conforme as regras do agente.
- `AgentPermissionPolicy`: `AI_USER` só lê; `HOME_USER` lê e reconhece/resolve alertas; `TECHNICIAN` também pode atualizar, reiniciar, calibrar e diagnosticar; `ADMIN` pode tudo; `DEVELOPER` e `DEVICE_USER` não podem nada.
- `AgentGuard` (`@agentGuard`) e `AutonomousAgentService` (registro, status, heartbeat, `authorize` com auditoria em `AgentActionRecord`).

### 7.10 `sentinelRegistry` — drones

- `Drone` (estende `Device`): nome e serial obrigatórios (serial único e normalizado), fabricante, modelo, tipo (`DroneType`, sem mais os tipos armados/ofensivos), finalidade, tipo de controle, limites físicos, `PowerSupply` (agora com `battery_voltage`), controlador acoplado (`controllerNodeId`, `coupledAt`).
- `DroneStatusReport` (telemetria de voo, idempotente por `reportId`), `DroneFlightEvent` (eventos tipados com severidade padrão, idempotentes por `eventId`), `DroneLiveState` (último estado conhecido, ignora relatórios fora de ordem).
- `DroneRegistryService` (CRUD e emissão de chave), `DroneLinkService` (acoplamento e ingestão em lote, com limites de relógio e de *backfill*), `DroneTelemetryQueryService` (consultas e desacoplamento forçado), `DroneControllerRemovalListener` (desacopla os drones quando um nó é removido) e `DroneLinkRetentionJob`.
- Os eventos de voo gravados viram `DroneFlightEventRecorded` e alimentam o `AlertRuleEngine` (§7.6).
- O controlador agora consegue se autenticar (§5), mas o acoplamento ainda não é persistido (§10).

### 7.11 `serverCoupling` — nós do sistema

Máquinas externas que conversam com a API: gateways de borda, controladores de drone, gravadores de vídeo, estações de trabalho, servidores, celulares.

- `SystemNode` (`system_node`, estende `BaseEntity`): `node_identifier` único e imutável (`[a-z0-9._-]{1,100}`, normalizado para minúsculas), descrição, `SystemNodeRole` (`EDGE_GATEWAY`, `DRONE_CONTROLLER`, `VIDEO_RECORDER`, `WORKSTATION`, `SERVER`, `MOBILE`, `OTHER`), `enabled`, hash da chave e `NodeConnectionState` (`NEVER_SEEN`, `ONLINE`, `OFFLINE`).
  - **Informado pela máquina** no heartbeat (`NodePlatformReport`): hostname, `machine_id`, `boot_id`, SO, kernel, arquitetura, núcleos, memória, fabricante/modelo de hardware, firmware, versão do agente e fuso horário. Campos vazios não apagam valores já gravados.
  - **Observado pelo servidor**: IP de origem, diferença de relógio, contagem de reboots (mudança de `boot_id`), primeira e última vez visto.
  - O primeiro `machine_id` recebido fica vinculado ao nó. Um heartbeat com outro `machine_id` é recusado com 409 até um ADMIN chamar `reset-binding`.
- `SystemNodeService` (cadastro, atualização, remoção, rotação de chave, reset de vínculo), `NodeLinkService` (heartbeat e `me`; avisa quando o relógio passa de `system-node.max-clock-skew`), `SystemNodeAuthenticator` + `SystemNodeAuthenticationFilter` (§5).
- `SystemNodeConnectivityScanner`: a cada 30 s, sob *lease* do cluster, marca como `OFFLINE` os nós `ONLINE` sem heartbeat há mais de `system-node.offline-after`. Publica `SystemNodeConnectivityEvent` ao ficar offline e ao voltar, o que gera ou fecha alertas (§7.6).

### 7.12 `cluster` — múltiplas instâncias

- `ClusterCoordinator`: inicia no `ApplicationReadyEvent`. Faz heartbeat em `cluster_node`, marca como `DOWN` os nós sem heartbeat e apaga os nós `LEFT`/`DOWN` mais antigos que `cluster.node-retention`. Cada registro guarda o ambiente de nuvem e o host (SO, arquitetura, núcleos, memória, Java, versão da aplicação). Expõe os nós ativos ao `ClusterHealthIndicator` e ao `ClusterController`.
- `CloudEnvironment`: detecta `CloudProvider` (`AWS`, `AZURE`, `GCP`, `OCI`, `ON_PREMISES`, `OTHER`…) e `ClusterRuntime` (`KUBERNETES`, `AWS_ECS`, `GCP_CLOUD_RUN`, `AZURE_APP_SERVICE`, `AZURE_CONTAINER_APPS`, `DOCKER`, `HOST`…) por variáveis de ambiente e por `/.dockerenv`, além de região, zona, id da instância e namespace do Kubernetes. Os valores de `cluster.cloud.*` têm prioridade.
- `ClusterLockService.runExclusively`: *lease* em `cluster_lease`, com `lockAtMostFor`/`lockAtLeastFor`. Com o cluster desligado, executa a tarefa direto.
- `MqttClusterEventBus` + `ClusterBusDispatcher`: replica entre nós o broadcast e a entrega de alertas e a revogação de sessões STOMP. Cada nó ignora as próprias mensagens e as mensagens sem tipo.

### 7.13 `watchActuator` — relógios inteligentes *(em construção)*

- `SmartWatchActuator` (estende `Device`, tabela `smart_watch_actuator`): classe (`SmartWatchClass`: `BASIC`, `INTERMEDIATE`, `PREMIUM`…), capacidades (`WatchCapability`: sinais vitais, movimento, GPS, queda, SOS, microfone/alto-falante, vibração, comandos remotos…), conectividade e perfil de alerta (`WatchAlertProfile`).
- `WatchEvent` (`WatchEventType`: SOS, queda, imobilidade, frequência cardíaca anormal, fora do pulso, bateria, *geofence*, pedidos de gravação de áudio e de acionar sentinela, envio de localização…), `WatchLiveState`, `WatchAlertDelivery` (entrega de alertas ao relógio e resposta do usuário, `WatchAlertResponseAction`) e `WatchAudioClip`.
- `WatchAudioServiceImpl`: envio de áudio do operador para o relógio e do relógio para o operador, com limites de tamanho e duração, listagem, conteúdo e expurgo. O armazenamento é a porta `WatchAudioStorage` (`FileSystemWatchAudioStorage` ou `InMemoryWatchAudioStorage`), escolhida por `watch.link.audio-storage-dir`.
- `WatchPushNotifier`: depois do commit, publica no STOMP o áudio e as respostas a alertas (tópicos em §6).
- `WatchRetentionJob`: expurgo diário sob *lease* do cluster.
- **Ainda falta**: `SmartWatchActuatorController` está vazio, `WatchLinkServiceImpl.heartbeat` devolve `null`, não há autenticação do relógio e o bean de armazenamento de áudio não é registrado (§10). DTOs de cadastro e de *link* (heartbeat, lote de eventos, inbox, recibo e resposta de alerta, áudio, estado ao vivo) já existem.

### 7.14 Módulos de apoio

| Módulo | Conteúdo |
|---|---|
| `zone` | `Zone` (área circular, `ZoneType`: `PERIMETER`, `ENTRANCE`, `INTERNAL`, `RESTRICTED`, `EXTERNAL`). O nome da zona entra no tópico MQTT. CRUD só para ADMIN. |
| `location` | `Location` (ponto com latitude/longitude ligado a uma zona). |
| `installation` | `Installation` (embutido: local, data, responsável, status, notas), DTOs e `InstallationResolver`. |
| `batterysupply` | `PowerSupply` (embutido em sensor, câmera e drone; agora com `battery_voltage`), status, tipo e limiares (`sensor.power.*`). |
| `connection` | Abstração de conexão e catálogo de protocolos. Os resolvers são *stubs*; `ProtocolDiscovery` e `RtspStreamManager` estão vazios. |
| `event` | Só domínio (`Event`, `EventType`, `EventStatus`, `EventCategory`), sem uso. Na prática, foi substituído pelo módulo `alert`. |

---

## 8. Fluxos principais

### 8.1 Do sensor ao alerta

```
Sensor publica em home/<zona>/<sensor>/detection   (v2.<epoch>.<hmac>.<json>)
  → MqttSensorClient (ack manual) → pool "sensor-ingest"
  → SensorEventHandler (assinatura v1/v2 + SensorReplayGuard; tópico → Sensor)
  → SensorEventFactory → SensorEventProcessor (retry otimista) → SensorEventApplier (@Transactional)
        publica SensorDetectionEvent
  → DetectionRecorder (mesma transação): idempotência, regras de tipo → SensorDetection
        publica DetectionRecordedEvent
  ── commit ──  → ack ao broker   (falha transitória: backoff e nova tentativa; definitiva: dead letter + ack)
  → AlertRuleEngine (REQUIRES_NEW) → AlertRules → AlertWriter.upsertOpen
        publica AlertChangedEvent
  ── commit ──
  → AlertNotifier (@Async): /topic/alerts + /topic/devices/{id}/alerts (+ barramento do cluster)
```

A telemetria segue o mesmo caminho até `SensorEventApplier`, que atualiza o diagnóstico e a bateria do sensor. Em seguida, `TelemetryRecorder` grava as séries e `TelemetryThresholdEvaluator` dispara `TelemetryThresholdEvent`, que gera ou fecha alertas.

### 8.2 Detecção de câmera (REST)

```
POST /api/v1/cam/{camId}/detections   (X-Device-Id = camId, X-Access-Key)
  → CamAccessKeyAuthenticationFilter → DEVICE_CAM (camId precisa bater com o do token)
  → CamDetectionIngestService → DetectionRecorder.recordFromCamera
  ← 201 STORED | 200 DUPLICATE | 202 {outcome, reason}
```

### 8.3 Homologação de sensor

```
POST /sensor/{id}/homologation/test  → AWAITING_RESPONSE, publica home/<z>/<s>/command {requestId}
sensor responde em home/<z>/<s>/selftest {requestId, ...}
  → PENDING_APPROVAL (ok) | TEST_FAILED (falha)   |  sem resposta em 60s → TEST_FAILED(TIMEOUT)
POST .../approve | reject (ADMIN)   ·   .../reopen (ADMIN)   ·   .../cancel (A/T)
```

### 8.4 Homologação de câmera

```
POST /cam/{id}/connection  {protocol: RTSP, stream_uri, credential_ref, ...}
POST /cam/{id}/homologation/test → SocketRtspHandshakeClient (rede permitida? → DESCRIBE → 401 → Digest/Basic → SDP)
  → PENDING_APPROVAL | TEST_FAILED  →  approve / reject / reopen (ADMIN)
```

### 8.5 Edição de sensor com concorrência otimista

```
GET  /api/v1/sensor/{id}           ← ETag: "7"
PUT  /api/v1/sensor/{id}  If-Match: "7"
     sem If-Match → 428 · versão ≠ 7 → 412 · corrida no banco → 409 · ok ← 200, ETag: "8"
```

### 8.6 Agente agindo em nome de um usuário

```
GET /api/v1/alert   Authorization: Bearer <jwt HOME_USER>   X-Agent-Id / X-Agent-Key
  → @PreAuthorize(READ + @agentGuard.check('ALERT_READ'))
  → AutonomousAgentService.authorize → AutonomousDevice.decide → AgentActionRecord (auditoria)
  ← 200 se ALLOWED; 403 (AgentForbiddenException) se DENIED/REQUIRES_APPROVAL; 401 se a chave for inválida
```

### 8.7 Nó do sistema

```
POST /api/v1/system-node  {node_identifier, node_role, description}   (ADMIN)
  ← 201 {node, access_key}   (chave mostrada uma única vez)

POST /api/v1/node-link/heartbeat   X-Node-Id / X-Node-Key   {machine_id, boot_id, os_name, ..., node_time}
  → SystemNodeAuthenticationFilter → SYSTEM_NODE + NODE_ROLE_<papel>
  → SystemNode.heartbeat: machine_id confere? (senão 409) · reboot? · diferença de relógio → ONLINE
  ← 200 (com aviso se o relógio passar de max-clock-skew)

sem heartbeat por offline-after (90s) → SystemNodeConnectivityScanner → OFFLINE
  → SystemNodeConnectivityEvent → AlertRuleEngine → alerta CONNECTION_LOST (fecha quando o nó volta)
```

---

## 9. Testes

São 32 classes de teste com cerca de 133 métodos `@Test`.

| Tipo | Classes |
|---|---|
| Unitários de domínio e regras | `AlertRulesTest`, `AlertTest`, `AlertWriterTest`, `AutonomousDeviceTest`, `PowerSupplyTest`, `CamDomainTest`, `BoundingBoxTest`, `DetectionGasTypeTest`, `DetectionTypeRulesTest`, `DetectionRecorderTest`, `AccessKeyTest`, `DeviceClockTest`, `SensorEventApplierTest`, `SensorEventFactoryTest`, `SensorHomologationRecordTest`, `SensorSelfTestPayloadTest`, `SensorTelemetryPayloadTest`, `TelemetryThresholdEvaluatorTest`, `TelemetryMetricTest`, `StompAuthChannelInterceptorTest`, `ClusterUnitTest` |
| `@SpringBootTest` (perfil `test`) | `DetectionSystemApplicationTests`, `SecurityRuleTest`, `ApiFlowTest`, `AgentFlowTest`, `FlowRegressionTest`, `ClusterIntegrationTest`, `ClusterCloudIntegrationTest` (novo), `SecurityRegressionTest` (novo, ainda não commitado) |
| Integração com banco real | `MariaDbPipelineIT`: roda só se a variável `IT_DB_URL` estiver definida (usa também `IT_DB_USER`/`IT_DB_PASSWORD`) |
| Esqueletos vazios | `DeviceTestService`, `SensorTestService` |

> Os testes `@SpringBootTest` ativam o perfil `test`, mas **não existe `src/test/resources/application-test.properties`** nem banco em memória no `pom.xml`. Sem esse arquivo (datasource, `app.jwt.secret`, MQTT desligado…), o contexto não sobe. `MariaDbPipelineIT` também liga `spring.flyway.enabled`, mas o Flyway não está nas dependências. Ainda não há testes para `serverCoupling` nem `watchActuator`.

---

## 10. Pontos de atenção

### Impede subir a aplicação

1. **Bean ausente** — `WatchAudioStorageConfig.watchAudioStorage(...)` não tem `@Bean`, e as classes `FileSystemWatchAudioStorage`/`InMemoryWatchAudioStorage` não são componentes. Como o `WatchAudioServiceImpl` (`@Service`) exige um `WatchAudioStorage`, o contexto falha na inicialização. Basta anotar o método com `@Bean`.

### Bugs funcionais

2. `DroneLinkService.couple` valida tudo, mas **nunca chama `drone.coupleTo(...)`**, e o método não é `@Transactional`. O acoplamento não é gravado, e a ingestão (`requireCoupled`) recusa todos os lotes. Agora que o controlador consegue se autenticar, este é o único bloqueio do fluxo de drones.
3. `SystemNodeConnectivityScanner` usa `${system-node-interval-ms}` e `${system-node-scan-interval-ms}` no `@Scheduled`. Os nomes estão fora do prefixo `system-node.` e parecem trocados (o segundo é o atraso inicial). Funciona com o padrão de 30 s, mas confunde quem tentar configurar.
4. `ZoneServiceImp.countByZoneUuid` soma `subscriptionRepository.countByZoneUuid` duas vezes e não conta os relógios. O `SmartWatchActuatorRepository` foi injetado, mas não é usado. Resultado: uma zona com inscrições parece "em uso" em dobro, e uma zona só com relógios pode ser apagada.
5. `sensor.mqtt.clean-session=true` no `application.properties` base anula a redelivery do ack manual: com sessão limpa, o broker descarta as mensagens não confirmadas quando a API cai. O próprio `MqttSensorClient` loga um aviso.
6. `sensor.mqtt.require-signature` passou a ter padrão `true`. Sensores antigos que publicam JSON sem assinatura passam a ser recusados (inclusive no perfil `dev`, que não define a propriedade).
7. `SensorReplayGuard` guarda as assinaturas em memória, por instância. Com cluster, cada mensagem vai para um único nó (*shared subscription*), mas um *replay* que caia em outro nó não é detectado.
8. `WatchLinkServiceImpl.heartbeat` devolve `null` e o `SmartWatchActuatorController` está vazio (módulo em construção).
9. `SecurityConfig` libera `POST /api/v1/sensor/*/auth` e o rate limit também cobre essa rota, mas **não há controller** de autenticação de sensor (resposta 404).
10. `AlwaysArmedZonePolicy` é a única `ZoneArmingPolicy`, então toda zona conta como armada e as intrusões nunca caem para `LOW`.
11. `SensorDetection` redeclara o campo `gasType`, que já existe em `Detection`. Isso gera duas colunas (uma em cada tabela da herança `JOINED`) e risco de leituras divergentes.
12. `AgentGuard.check` usa `AutonomousCapability.valueOf(...)` sem tratar valor inválido. Um erro de digitação numa expressão `@PreAuthorize` vira erro 500.
13. `DeviceSubscriptionController` e `DetectionController` não passam pelo `@agentGuard`, ao contrário dos outros controllers de leitura (é uma inconsistência, não uma brecha).

### Configuração e build

14. `pom.xml` define `jjwt.version=0.12.6`, mas as dependências usam `0.11.5` fixo (e a API `parserBuilder()` da 0.11).
15. `spring-integration-*`, `thymeleaf` e `thymeleaf-extras-springsecurity6` estão declarados, mas não são usados.
16. O `application.properties` base não tem datasource nem segredo JWT. `application-dev.properties` não está versionado e não há `application-prod.properties`.
17. O perfil `test` não tem arquivo de propriedades (ver §9).
18. O payload de telemetria usa chaves com erro de digitação (`memoru_used`, `power_percentege`). Esse é o contrato atual com o firmware, então mudar exige coordenação.
19. Com `ddl-auto=validate`, as novas colunas e tabelas (`system_node` reescrita, colunas de nuvem/host em `cluster_node`, `battery_voltage`, tabelas `smart_watch_*`) precisam ser criadas à mão fora do perfil `dev`. Não há ferramenta de migração.

### Corrigidos desde a versão de 2026-11-28

- **Compilação**: `SystemNodeNotFound` foi substituída por `SystemNodeNotFoundException`, com `ProblemDetail`. O projeto voltou a compilar.
- **Mapeamento duplicado**: o lote de status do drone agora é `POST /node-link/drones/{id}/reports`.
- **JPQL inválida**: `ServerNodeRepository.markStale` usa `ServerClusterNode`.
- **Retenção de telemetria**: `TelemetryRetentionJob` chama `purgeNow` (antes era recursão infinita).
- **Cluster**: `ClusterCoordinator.start()` roda no `ApplicationReadyEvent`.
- **Autenticação de nó**: `SystemNodeAuthenticationFilter` concede `SYSTEM_NODE` e `NODE_ROLE_<papel>`; `/api/v1/node-link/**` ficou acessível. `SystemNode` ganhou repositório, serviço e controllers.
- **Lease da inatividade**: `SensorInactivityScanner` usa `Duration.ofMinutes(5)`.
- **Validação de rede da câmera**: em `CamProbeProperties`, os parênteses mudaram e `allow-loopback` passou a valer para os quatro casos. Antes, link-local e multicast eram sempre bloqueados. Agora, com `allow-loopback=true`, também ficam liberados. Confirme se essa era a intenção.
- `TelemetryThresholdStateRepository` passou a estender `JpaRepository`. `StompSessionRegistry` virou `@Component` e não registra a mesma sessão duas vezes. `ClusterBusDispatcher` ignora mensagens sem tipo e repassa entregas só com ids de dispositivo.

### Código ainda sem uso

`connection` (resolvers *stub*, `ProtocolDiscovery`, `RtspStreamManager`), o módulo `event`, `DeviceSession`, `DeviceTimeOutConnection`, `DeviceErrorResponse`, `ClusterMessage.Type.MESSAGE_FIELD` / `MESSAGE_LOST`, `RtspException` e subclasses, `DetectionOutcome.NETWORK_INTRUDER` / `SYS_INTRUDER` / `DATA_INTRUDER`, o enum `device/domain/enums/DeviceType` e as constantes `READ_AGENT`/`EDIT_AGENT`/`CONTROLLER` copiadas em `SystemNodeAccess` e `ClusterAccess`.

---

## 11. Documentos complementares

Arquivos de análise na raiz do repositório (não versionados):

| Arquivo | Assunto |
|---|---|
| `DOCUMENTACAO.md` | Cópia da versão de 2026-09-25 deste README (desatualizada) |
| `HOMOLOGACAO-SENSORES.md` | Desenho da homologação de sensores |
| `ANALISE-CONFORMIDADE-2026-10-04.md` | Análise de conformidade |
| `RECOMENDACOES-DETECTION-2026-10-09.md`, `RECOMENDACOES-EVENT-2026-10-09.md`, `RECOMENDACOES-TELEMETRIA-2026-10-09.md` | Recomendações que deram origem aos módulos `detection`, `alert` e `telemetry` |
| `ANALISE-DE-CLASSES-UTEIS-2026-10-31.md` | Levantamento de classes úteis e sem uso |
| `correcoes-criticas-2026-09-22.txt` | Lista antiga de correções críticas |
| `HELP.md` | Gerado pelo Spring Initializr |
