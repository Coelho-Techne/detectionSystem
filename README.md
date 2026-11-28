# Detection System — Documentação do Código

> Revisão completa do código-fonte em **2026-11-28** (branch `master`, commit `a25efbb` + alterações não commitadas).
> Substitui a versão de 2026-09-25. O código é sempre a fonte de verdade — atualize este arquivo conforme o projeto evoluir.
> Caminhos de pacote são relativos a `src/main/java/com/coelhotechne/detection_system/`.

> ⚠️ **Estado atual: o projeto não compila.** `serverCoupling/exceptions/SystemNodeNotFound` chama `super(String)`, mas `ErrorResponseException` não tem esse construtor. Além disso, há dois problemas que impedem a aplicação de subir mesmo depois de corrigir a compilação. Veja os itens 1 a 3 da [seção 10](#10-pontos-de-atenção).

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

- **Ingere eventos de sensores IoT** via **MQTT**: detecção, status, telemetria e resultado de autoteste. Opcionalmente, valida uma assinatura HMAC no payload.
- **Registra detecções** de sensores (MQTT) e de câmeras (REST), com regras por nicho/tipo, deduplicação por evento e por *track*.
- **Gera alertas** a partir de detecções, mudanças de status, bateria e limiares de telemetria. Os alertas são deduplicados, podem escalar de severidade e são entregues por **STOMP/WebSocket** aos dispositivos inscritos.
- **Grava telemetria** como série temporal por métrica, com limiares configuráveis com histerese e retenção automática.
- **Homologa sensores** (autoteste via MQTT) e **câmeras** (handshake RTSP `DESCRIBE` com Basic/Digest).
- Faz o **cadastro de câmeras fixas e PTZ**, zonas, locais, usuários e dispositivos de notificação.
- Faz o **cadastro de drones** (`sentinelRegistry`) e recebe lotes de status e eventos de voo enviados por um nó controlador. *Em construção: o nó ainda não consegue se autenticar (ver §10).*
- Oferece **agentes autônomos** (IA/automação) que agem em nome de um usuário, com matriz de permissões, nível de autonomia e trilha de auditoria.
- Pode rodar em **cluster**: heartbeat de nós, *leases* para jobs agendados, *shared subscriptions* MQTT e um barramento de eventos entre instâncias.

## 2. Stack e build

| Item | Valor |
|---|---|
| Linguagem | Java 17 |
| Framework | Spring Boot **4.1.0** (parent), Jackson 3 (`tools.jackson`) |
| Build | Maven (wrapper `mvnw` / `mvnw.cmd`) |
| Banco | MySQL (`mysql-connector-j`), JPA/Hibernate. Algumas colunas usam SQL específico de MySQL/MariaDB (ex.: coluna gerada `open_dedup_key` em `alert`) |
| Segurança | Spring Security + JWT (`jjwt` **0.11.5**) + BCrypt; chaves de dispositivo com SHA-256 |
| Mensageria | Eclipse Paho MQTT v3 1.2.5 (ingestão, comandos, barramento do cluster); STOMP sobre WebSocket (broker simples em memória) para alertas |
| Documentação da API | springdoc-openapi 2.8.13 (Swagger público só se `springdoc.api-docs.enabled=true`) |
| Observabilidade | Actuator (`health`, `info`, `metrics`), Micrometer (métricas de ingestão MQTT, detecção, alertas, telemetria), health indicators `mqtt` e `cluster` |
| Outros | Lombok, Bean Validation; Spring Integration e Thymeleaf estão declarados no `pom.xml`, mas não são usados |

```powershell
.\mvnw.cmd -o compile          # hoje falha (ver aviso no topo)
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
| `sensor.mqtt.*` | Broker, client id, threads/fila de ingestão, silêncio máximo para o health; bloco comentado para prod (`ssl://`, usuário, `MQTT_PASSWORD`) |

### `application-dev.properties`

Datasource MySQL local (`root` sem senha, `createDatabaseIfNotExist=true`), `ddl-auto=update`, `show-sql`, segredo JWT de desenvolvimento, expiração de 8h, admin de bootstrap, MQTT habilitado, `alert.websocket.enabled=true` e retenção de telemetria de 90 dias.

> O arquivo `application-dev.properties` não está versionado (aparece como `??` no `git status`).

### Propriedades lidas pelo código (com padrões)

| Chave | Onde | Padrão |
|---|---|---|
| `app.jwt.secret` / `app.jwt.expiration` | `JwtProperties` | obrigatório (≥ 32 caracteres) / 1h |
| `app.bootstrap.admin-email` / `admin-password` | `AdminBootstrap` | vazio (não cria) |
| `app.cors.allowed-origins` | `CorsConfig`, `AlertWebSocketConfig` | `http://localhost:5173` |
| `springdoc.api-docs.enabled` | `SecurityConfig` | `false` |
| `security.rate-limit.enabled` / `per-ip-per-minute` / `login-max-failures` / `login-lockout` | `AuthRateLimiter` | `true` / 30 / 5 / 15m |
| `sensor.mqtt.enabled` / `require-signature` / `unique-client-id-suffix` / `reconnect-delay` / `connection-timeout` / `keep-alive` | `SensorMqttProperties`, `SensorEventHandler` | `true` / `false` / `false` / 5s / 10s / 60s |
| `sensor.homologation.self-test-timeout` / `scan-interval-ms` | `SensorSelfTestTimeoutScanner` | 60s / 15000 |
| `detection.camera.track-dedup-window` | `DetectionRecorder` | 30s |
| `alert.dedup.window` | `AlertWriter` | 5m (silêncio após fechar um alerta de severidade < HIGH) |
| `alert.websocket.enabled` | `AlertWebSocketConfig` | desligado (precisa ser `true` para expor `/ws`) |
| `telemetry.threshold.limits.<METRICA>.min/max/hysteresis` | `TelemetryThresholdProperties` | nenhum limite |
| `telemetry.diagnostics.sample-interval` | `TelemetryRecorder` | 60s |
| `telemetry.retention.period` / `batch-size` / `cron` | `TelemetryRetentionJob` | 90d / 5000 / `0 30 3 * * *` |
| `cam.probe.allowed-networks` / `allow-loopback` | `CamProbeProperties` | qualquer rede (exceto link-local/multicast) / `false` |
| `cam.credentials.<ref>.username/password/hosts/allow-basic` | `PropertiesCamCredentialResolver` | nenhuma credencial |
| `cluster.enabled` / `node-id` / `heartbeat-interval` / `node-timeout` / `bus-topic` / `mqtt-share-group` | `ClusterProperties` | `false` / `<host>-<uuid8>` / 10s / 30s / `detection-system/cluster/events` / `detection-system` |
| `drone.link.max-clock-skew` / `max-backfill` / `report-retention` / `event-retention` / `retention-cron` | `DroneLinkProperties`, `DroneLinkRetentionJob` | 5m / 7d / 30d / 365d / `0 15 4 * * *` |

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

- **Entidades** estendem `BaseEntity`: UUID, `@Version` e auditoria (`createdBy`, `lastModifiedBy`, `createdAt`, `updatedAt`) via `JpaAuditingConfig` (`AuditorAware` = usuário autenticado ou `system`). Exceções: tabelas de cluster e de drone, que usam ids próprios.
- **Herança JPA `JOINED`**: `Device` → `AutonomousDevice` e `Drone`; `BaseCam` → `CamFixed` e `CamPtz`; `Detection` → `SensorDetection` e `CamDetection`.
- **Erros** seguem RFC 7807 (`ProblemDetail`). O `GlobalExceptionHandler` também traduz `DomainInvariantViolationException` (422), `ObjectOptimisticLockingFailureException` (409) e `DataIntegrityViolationException` (409).
- **Concorrência otimista** com `@Version`. No sensor também há `ETag`/`If-Match`. O pipeline MQTT tenta de novo em caso de conflito.
- **Eventos de domínio**: os módulos se comunicam por eventos Spring, por exemplo `SensorDetectionEvent` → `DetectionRecorder` → `DetectionRecordedEvent` → `AlertRuleEngine`. Os listeners pesados usam `@TransactionalEventListener(AFTER_COMMIT)` com `REQUIRES_NEW`.
- **Tempo**: tudo usa o bean `Clock` (UTC, `TimeConfig`). Timestamps vindos de dispositivos passam por `DeviceClock.resolve` (aceita até 5 min no futuro e 24h no passado; fora disso, usa a hora de recebimento).
- **Chaves de acesso** (câmera, sensor, device, agente, drone): geradas por `AccessKeyGenerator` (256 bits, Base64 URL-safe), guardadas só como hash SHA-256 (`AccessKeyHasher`), comparadas em tempo constante e devolvidas em texto puro **uma única vez** (`IssuedAccessKeyResponse` / `*CreatedResponse`).
- **Jobs agendados** (`@EnableScheduling` em `SchedulingConfig`) rodam dentro de `ClusterLockService.runExclusively`, para que só um nó execute cada job.

## 5. Autenticação e autorização

O `SecurityConfig` monta uma única cadeia **stateless** (CSRF desligado, CORS habilitado, 401 via `HttpStatusEntryPoint`) com estes filtros, nesta ordem, antes de `UsernamePasswordAuthenticationFilter`:

| Filtro | Credencial | Resultado |
|---|---|---|
| `AuthRateLimitFilter` | — | Limita por IP os POSTs públicos de autenticação → 429 + `Retry-After` |
| `JwtAuthenticationFilter` | `Authorization: Bearer <jwt>` | Usuário humano, authority `ROLE_<ROLE>`. Recusa o token se o usuário estiver desabilitado ou se o token for anterior à última troca de credencial (`TokenRevocationPolicy`) |
| `CamAccessKeyAuthenticationFilter` | `X-Device-Id` + `X-Access-Key` em `/api/v1/cam/**` | Principal `CAM:<id>`, authority `DEVICE_CAM` |
| `SensorAccessKeyAuthenticationFilter` | idem, em `/api/v1/sensor/**` | Principal `SENSOR:<id>`, authority `DEVICE_SENSOR` |

**Roles** (`security/domain/enums/Role`): `ADMIN`, `TECHNICIAN`, `HOME_USER`, `AI_USER`, `DEVELOPER`, `DEVICE_USER`.

**Rotas liberadas sem autenticação**: `POST /api/v1/auth/login`, `POST /api/v1/cam/*/auth`, `POST /api/v1/sensor/*/auth`, `POST /api/v1/device/*/authenticate`, `POST /api/v1/agent/*/heartbeat`, `/ws/**`, `GET /actuator/health/**` e o Swagger (se habilitado). As rotas `/api/v1/{cam,sensor}/*/homologation/**` exigem `TECHNICIAN` ou `ADMIN` já na cadeia de filtros. Todo o resto exige autenticação, e os controllers refinam com `@PreAuthorize`.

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
| PUT | `/api/v1/device/{id}` | A T *+agente* | Atualiza |
| DELETE | `/api/v1/device/{id}` | A | Remove |
| POST | `/api/v1/device/{id}/authenticate` | público | Dispositivo valida sua chave |
| POST | `/api/v1/device/{id}/rotate-key` | A | Gera nova chave (fecha as sessões STOMP do dispositivo) |
| GET | `/api/v1/device/{deviceId}/subscriptions` | A T H AI | Inscrições de alerta do dispositivo |
| PUT | `/api/v1/device/{deviceId}/subscriptions` | A T H | Cria/atualiza inscrição (zona + severidade mínima) |
| DELETE | `/api/v1/device/{deviceId}/subscriptions/{subscriptionId}` | A T H | Remove inscrição |
| POST | `/api/v1/agent` | A | Registra agente (devolve a chave uma única vez) |
| GET | `/api/v1/agent/{id}` | A T H AI | Detalhe |
| PUT | `/api/v1/agent/{id}/status` | A | `ACTIVE` / `SUSPENDED` / `DISABLED` |
| POST | `/api/v1/agent/{id}/decisions` | usuário (não dispositivo) + `X-Agent-Key` | Pergunta se o agente pode executar uma capacidade (*dry-run* auditado) |
| POST | `/api/v1/agent/{id}/heartbeat` | público + `X-Agent-Key` | Heartbeat do agente |
| GET | `/api/v1/agent/{id}/actions` | A T | Trilha de auditoria |
| GET | `/api/v1/drone[/{id}]` | A T H AI *+agente* | Drones cadastrados |
| POST / PUT | `/api/v1/drone[/{id}]` | A T *+agente* | Cadastra (devolve a chave uma única vez) / atualiza |
| DELETE | `/api/v1/drone/{id}` | A | Remove |
| GET | `/api/v1/drone/{id}/live` / `reports` / `events` | A T H AI *+agente* | Estado ao vivo / histórico de status / eventos de voo (janela padrão 24h, máx. 31d) |
| DELETE | `/api/v1/drone/{id}/coupling` | A T *+agente* | Desacopla o drone do controlador à força |
| GET | `/api/v1/node-link/drones[/{id}]` | nó `NODE_ROLE_DRONE_CONTROLLER` | Drones do controlador |
| POST | `/api/v1/node-link/drones/{id}/coupling` | idem | Acopla o drone (exige a chave do drone) |
| POST | `/api/v1/node-link/drones/{id}/events` | idem | Lote de status / eventos — **mapeamento duplicado, ver §10** |

### Operação

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| GET | `/actuator/health` | público (detalhes só para usuários autorizados) | Inclui os indicadores `mqtt` e `cluster` |
| GET | `/actuator/info`, `/actuator/metrics` | autenticado | Actuator |
| GET | `/swagger-ui/**`, `/v3/api-docs/**` | público se `springdoc.api-docs.enabled=true` | OpenAPI |
| WS | `/ws` (STOMP) | ver §5 | `/topic/alerts` (todos os alertas) e `/topic/devices/{id}/alerts` (entrega direcionada) |

### Tópicos MQTT

| Tópico | Direção | Conteúdo |
|---|---|---|
| `home/<zona>/<sensor>/detection` | sensor → servidor | `SensorDetectionPayload` |
| `home/<zona>/<sensor>/status` | sensor → servidor | `SensorStatusPayload` (`status_code`) |
| `home/<zona>/<sensor>/telemetry` | sensor → servidor | `SensorTelemetryPayload` (chaves com erro de digitação do firmware, ex.: `memoru_used`, `power_percentege`) |
| `home/<zona>/<sensor>/selftest` | sensor → servidor | `SensorSelfTestPayload` (resposta ao autoteste) |
| `home/<zona>/<sensor>/command` | servidor → sensor | Comandos (`READ_NOW`, `RESTART`, `CALIBRATE`, `SELF_TEST`, `MUTE`) e o pedido de autoteste |
| `detection-system/cluster/events` | nó ↔ nó | `ClusterMessage` (somente com cluster habilitado) |

Com `cluster.enabled=true`, os tópicos de entrada são assinados como `$share/<mqtt-share-group>/...`, para que cada mensagem seja processada por um único nó. Com `sensor.mqtt.require-signature=true`, o payload precisa vir no formato `<hmac-sha256 hex>.<json>`. A chave HMAC é o hash armazenado da chave do sensor, e a mensagem assinada é `tópico + "\n" + corpo` (`SensorPayloadSignature`).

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
| `mapper/GenericMapper` | Contrato Request→Entidade→Response |

### 7.2 `security` — usuários, JWT, rate limit

- `User` (`app_user`): e-mail único, hash BCrypt, role, `enabled`, `credentialsChangedAt`. `UserService` cuida de CRUD, troca e reset de senha (limite de 72 bytes do BCrypt) e publica `SessionRevocationEvent`.
- `AdminBootstrap` cria o primeiro ADMIN (ver §3).
- `JwtTokenProvider` gera e valida o token (subject = e-mail, claim `role`). `TokenRevocationPolicy` invalida tokens emitidos antes da última troca de credencial.
- `AuthRateLimiter`: janela por IP (30/min) e bloqueio do login após 5 falhas por 15 min.
- Providers de dispositivo (`CamDeviceAuthenticationProvider`, `SensorDeviceAuthenticationProvider`) e os tokens correspondentes ficam em `config/device`.

### 7.3 `sensor` — sensores IoT via MQTT

O sensor pertence a uma zona e é endereçado por `home/<zona>/<sensor>/<tipo>`. O nome tem no máximo 15 caracteres e segue `^[A-Za-z0-9_-]{1,15}$`.

- **Domínio**: `Sensor` (status, diagnóstico, `PowerSupply`, `Installation`, `SensorHomologationRecord`, hash da chave), `SensorStatus`, `SensorNiche` (≈20 nichos), `SensorCommand`, payloads MQTT.
- **Pipeline** (`mqtt/` + `application/event/`): `MqttSensorClient` (Paho; reconexão; pool limitado com *backpressure*; `ApplicationReadyEvent`; também publica comandos e mensagens do cluster), `SensorEventHandler` (tópico → sensor, verificação opcional de assinatura), `SensorEventFactory`, `SensorEventProcessor` (até 3 tentativas em conflito otimista), `SensorEventApplier` (aplica telemetria, status, detecção e autoteste e publica os eventos Spring), `SensorInactivityScanner` (marca `DISCONNECTED`), `MqttIngestionMetrics`, `MqttHealthIndicator`.
- **Eventos**: `SensorTelemetryEvent`, `SensorStatusReportedEvent`, `SensorDetectionEvent`, `SensorSelfTestResultEvent` (entrada); `SensorStatusEvent` e `SensorPowerSupplyEvent` (saída, consumidos por alertas).
- **Homologação** (`application/homologation`): `PENDING_TEST` → `AWAITING_RESPONSE` → `TEST_FAILED` / `PENDING_APPROVAL` → `APPROVED` / `REJECTED`. O pedido de autoteste é publicado em `.../command` com um `requestId`. A resposta chega em `.../selftest`. `SensorSelfTestTimeoutScanner` expira os testes sem resposta (`TIMEOUT`). Só detecções de fontes homologadas mantêm a severidade cheia no alerta.
- **API**: `SensorController` e `SensorHomologationController` (§6), com `ETag`/`If-Match`.

### 7.4 `cam` — câmeras

Hierarquia `BaseCam` → `CamFixed` / `CamPtz`.

- `CamConnectionProfile` (embutido): protocolo (`NATIVE`, `RTSP`, `ONVIF`, `PROPRIETARY_SDK`), `streamUri`, host/porta, `credentialRef` (só uma referência, nunca a senha), capacidades e `NetworkLink`. É configurado por `POST /cam/{id}/connection`.
- `CamHomologationRecord`: máquina de estados da homologação, agora com `reopen`.
- `SocketRtspHandshakeClient`: `DESCRIBE` com Basic/Digest e extração do codec do SDP (`SdpMetadataExtractor`). O destino é validado por `CamProbeProperties` (CIDRs permitidos; bloqueia loopback, link-local e multicast).
- `PropertiesCamCredentialResolver` resolve `credentialRef` a partir de `cam.credentials.*`, com lista de hosts permitidos. Substituiu o antigo `DevCamCredentialResolver`.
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
- `AlertRules` (função pura) decide o que fazer em cada caso: segurança da vida (fogo, fumaça, gás, CO, queda) → `CRITICAL`; água → `HIGH`; intrusão → `LOW`/`MEDIUM`/`HIGH`, conforme a zona esteja armada e seja sensível (`PERIMETER`, `RESTRICTED`, `ENTRANCE`); `TAMPERING` → `HIGH`. Fonte não homologada rebaixa a severidade. Também trata status do sensor, bateria e limiares, e define quais prefixos de alerta fechar automaticamente.
- `AlertRuleEngine` escuta `DetectionRecordedEvent`, `SensorStatusEvent`, `SensorPowerSupplyEvent` e `TelemetryThresholdEvent`. `AlertWriter` faz o upsert do alerta aberto: cria, repete ou escala, e suprime repetições de severidade < `HIGH` dentro de `alert.dedup.window` após o fechamento. Publica `AlertChangedEvent`.
- `ZoneArmingPolicy`: hoje só existe `AlwaysArmedZonePolicy`, que considera toda zona sempre armada.
- **Notificação** (`AlertNotifier`, assíncrono no pool `alert-notify-*`): `broadcast` para todos os canais e, quando o alerta é criado ou escala, `deliver` aos dispositivos inscritos na zona com severidade mínima atendida (`DeviceAlertSubscription`). Canais disponíveis: `StompAlertChannel`, `LoggingAlertChannel`, `ClusterAlertChannel`.
- `AlertWebSocketConfig` (`/ws`, broker `/topic`, ativado por `alert.websocket.enabled`), `StompAuthChannelInterceptor`, `StompSessionRegistry`, `SessionRevocationListener`.

### 7.7 `telemetry` — séries temporais

- `Telemetry`: sensor, zona, `TelemetryMetric` (≈34 métricas com unidade e nichos permitidos; métricas de diagnóstico como `MEMORY_USED`, `BATTERY_PERCENT` e `RSSI` valem para todos), `BigDecimal value`, `measuredAt`/`receivedAt`, `TelemetrySource` (`MQTT`, `MANUAL`, `REST_DEVICE`). Unicidade por `(sensor, source_message_id, metric)`.
- `TelemetryRecorder`: converte `SensorTelemetryEvent` em leituras, ignora reentregas, amostra as métricas de diagnóstico (`telemetry.diagnostics.sample-interval`) e chama `TelemetryThresholdEvaluator`.
- `TelemetryThresholdEvaluator` + `TelemetryThresholdBandStore` (`telemetry_threshold_state`): classifica cada leitura em faixa `BELOW` / `NORMAL` / `ABOVE`, com histerese, e publica `TelemetryThresholdEvent` quando a faixa muda.
- `TelemetryRetentionJob`: apaga em lotes as leituras mais antigas que `telemetry.retention.period`. **Ver bug no §10.**
- `TelemetryService` / `TelemetrySpecifications`: busca, `latest` e `series`.

### 7.8 `device` — dispositivos de notificação

- `Device` (`JOINED`, base de `AutonomousDevice` e `Drone`): nome, tipo, IP, `status`, `lastCommunication` e hash da chave.
- `DeviceAuthService`: valida a chave com hash, faz rotação de chave (publica `SessionRevocationEvent`) e calcula o *fingerprint* da chave ativa (usado pelo STOMP).
- `DeviceAlertSubscription` + `DeviceSubscriptionService`: inscrição do dispositivo por zona (ou todas as zonas), com severidade mínima.
- `DeviceSession` / `DeviceMessage`: registro de sessão, ainda sem uso efetivo.

### 7.9 `autonomousDevice` — agentes autônomos

- `AutonomousDevice` (estende `Device`): tipo, modelo, capacidades (`AutonomousCapability`, cada uma marcada como leitura ou mutação), `AutonomyLevel` (`OBSERVER`, `ASSISTED`, `SUPERVISED`, `AUTONOMOUS`), limites de execução, flags de manutenção e recuperação automáticas, status e heartbeat.
- `AutonomousDevice.decide(role, capability)`: nega se faltar role, se o agente não estiver operacional, se estiver em `TESTING` e a ação for de mutação, se o agente não tiver a capacidade ou se a role não permitir (`AgentPermissionPolicy`). Ações de leitura são permitidas. Para mutações, a decisão depende do nível de autonomia: `OBSERVER` nega, `ASSISTED`/`SUPERVISED` exigem aprovação e `AUTONOMOUS` permite conforme as regras do agente.
- `AgentPermissionPolicy`: `AI_USER` só lê; `HOME_USER` lê e reconhece/resolve alertas; `TECHNICIAN` também pode atualizar, reiniciar, calibrar e diagnosticar; `ADMIN` pode tudo; `DEVELOPER` e `DEVICE_USER` não podem nada.
- `AgentGuard` (`@agentGuard`) e `AutonomousAgentService` (registro, status, heartbeat, `authorize` com auditoria em `AgentActionRecord`).

### 7.10 `sentinelRegistry` — drones *(em construção)*

- `Drone` (estende `Device`): fabricante, modelo, serial único normalizado, tipo, finalidade, tipo de controle, limites físicos, `PowerSupply`, controlador acoplado (`controllerNodeId`, `coupledAt`).
- `DroneStatusReport` (telemetria de voo, idempotente por `reportId`), `DroneFlightEvent` (eventos tipados com severidade padrão, idempotentes por `eventId`), `DroneLiveState` (último estado conhecido, ignora relatórios fora de ordem).
- `DroneRegistryService` (CRUD e emissão de chave), `DroneLinkService` (acoplamento e ingestão em lote, com limites de relógio e de *backfill*), `DroneTelemetryQueryService` (consultas e desacoplamento forçado), `DroneControllerRemovalListener` (desacopla os drones quando um nó é removido) e `DroneLinkRetentionJob`.

### 7.11 `serverCoupling` — nós do sistema *(esqueleto)*

`SystemNode` (identidade de máquina: hostname, `machineId`, SO, hardware, firmware), `SystemNodeRole` (authority `NODE_ROLE_<ROLE>`), `SystemNodePrincipal`, `SystemNodeRemovedEvent` e exceções. Ainda faltam repositório, serviço, controller e um mecanismo de autenticação do nó.

### 7.12 `cluster` — múltiplas instâncias

- `ClusterCoordinator`: heartbeat em `cluster_node` e marcação como `DOWN` dos nós sem heartbeat. Expõe os nós ativos ao `ClusterHealthIndicator`.
- `ClusterLockService.runExclusively`: *lease* em `cluster_lease`, com `lockAtMostFor`/`lockAtLeastFor`. Com o cluster desligado, executa a tarefa direto.
- `MqttClusterEventBus` + `ClusterBusDispatcher`: replica entre nós o broadcast e a entrega de alertas e a revogação de sessões STOMP. Cada nó ignora as próprias mensagens.

### 7.13 Módulos de apoio

| Módulo | Conteúdo |
|---|---|
| `zone` | `Zone` (área circular, `ZoneType`: `PERIMETER`, `ENTRANCE`, `INTERNAL`, `RESTRICTED`, `EXTERNAL`). O nome da zona entra no tópico MQTT. CRUD só para ADMIN. |
| `location` | `Location` (ponto com latitude/longitude ligado a uma zona). |
| `installation` | `Installation` (embutido: local, data, responsável, status, notas), DTOs e `InstallationResolver`. |
| `batterysupply` | `PowerSupply` (embutido em sensor, câmera e drone), status, tipo e limiares (`sensor.power.*`). |
| `connection` | Abstração de conexão e catálogo de protocolos. Os resolvers são *stubs*; `ProtocolDiscovery` e `RtspStreamManager` estão vazios. |
| `event` | Só domínio (`Event`, `EventType`, `EventStatus`, `EventCategory`), sem uso. Na prática, foi substituído pelo módulo `alert`. |

---

## 8. Fluxos principais

### 8.1 Do sensor ao alerta

```
Sensor publica em home/<zona>/<sensor>/detection
  → MqttSensorClient → pool "sensor-ingest"
  → SensorEventHandler (assinatura opcional; tópico → Sensor)
  → SensorEventFactory → SensorEventProcessor (retry otimista) → SensorEventApplier (@Transactional)
        publica SensorDetectionEvent
  → DetectionRecorder (mesma transação): idempotência, regras de tipo → SensorDetection
        publica DetectionRecordedEvent
  ── commit ──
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

---

## 9. Testes

São 30 classes de teste com cerca de 130 métodos `@Test`.

| Tipo | Classes |
|---|---|
| Unitários de domínio e regras | `AlertRulesTest`, `AlertTest`, `AlertWriterTest`, `AutonomousDeviceTest`, `PowerSupplyTest`, `CamDomainTest`, `BoundingBoxTest`, `DetectionGasTypeTest`, `DetectionTypeRulesTest`, `DetectionRecorderTest`, `AccessKeyTest`, `DeviceClockTest`, `SensorEventApplierTest`, `SensorEventFactoryTest`, `SensorHomologationRecordTest`, `SensorSelfTestPayloadTest`, `SensorTelemetryPayloadTest`, `TelemetryThresholdEvaluatorTest`, `TelemetryMetricTest`, `StompAuthChannelInterceptorTest`, `ClusterUnitTest` |
| `@SpringBootTest` (perfil `test`) | `DetectionSystemApplicationTests`, `SecurityRuleTest`, `ApiFlowTest`, `AgentFlowTest`, `FlowRegressionTest`, `ClusterIntegrationTest` |
| Integração com banco real | `MariaDbPipelineIT`: roda só se a variável `IT_DB_URL` estiver definida (usa também `IT_DB_USER`/`IT_DB_PASSWORD`) |
| Esqueletos vazios | `DeviceTestService`, `SensorTestService` |

> Os testes `@SpringBootTest` ativam o perfil `test`, mas **não existe `src/test/resources/application-test.properties`** nem banco em memória no `pom.xml`. Sem esse arquivo (datasource, `app.jwt.secret`, MQTT desligado…), o contexto não sobe. `MariaDbPipelineIT` também liga `spring.flyway.enabled`, mas o Flyway não está nas dependências.

---

## 10. Pontos de atenção

### Impedem compilar ou subir a aplicação

1. **Compilação** — `serverCoupling/exceptions/SystemNodeNotFound` chama `super(message)` com uma `String`. `ErrorResponseException` só aceita `HttpStatusCode`, então o `mvnw compile` falha.
2. **Mapeamento duplicado** — `DroneLinkController` declara `reports` e `events` com o mesmo `@PostMapping("/{id}/events")`. O Spring recusa o mapeamento ambíguo na inicialização. Provavelmente `reports` deveria ser `/{id}/reports`.
3. **JPQL inválida** — `ServerNodeRepository.markStale` usa `update ServerNode n`, mas a entidade se chama `ServerClusterNode`. O Hibernate valida a query no boot e falha.

### Bugs funcionais

4. `TelemetryRetentionJob.purge()` passa `this::purge` (ele mesmo) para `runExclusively`, em vez de `this::purgeNow`. Com o cluster desligado, isso vira recursão infinita (`StackOverflowError`) a cada execução do cron, e a retenção nunca roda.
5. `ClusterCoordinator.start()` nunca é chamado (não há `@EventListener`, `@PostConstruct` nem `SmartLifecycle`). Com `cluster.enabled=true`, o nó não envia heartbeat e o health `cluster` fica `DOWN`.
6. `DroneLinkService.couple` valida tudo, mas **nunca chama `drone.coupleTo(...)`**, e o método não é `@Transactional`. O acoplamento não é gravado, e a ingestão (`requireCoupled`) recusa todos os lotes.
7. Não existe autenticação de `SystemNode`: nenhum filtro ou provider concede `NODE_ROLE_DRONE_CONTROLLER`. Por isso, todo o `/api/v1/node-link/**` está inacessível. Também faltam repositório, serviço e controller de `SystemNode`.
8. `SensorInactivityScanner` usa `lockAtMostFor = Duration.ofMillis(5)`. Provavelmente deveria ser `ofMinutes(5)`: com 5 ms, o *lease* expira durante a varredura e outro nó pode rodar ao mesmo tempo.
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

### Corrigidos desde a versão de 2026-09-25

As rotas públicas de câmera, sensor e device e as rotas de homologação agora usam `*/auth` e `*/homologation/**`. O prefixo do filtro de sensor (`/api/v1/sensor/`) bate com o controller. A role de location foi corrigida (`LocationAccess`). O device migrou para `/api/v1/device`, com chave em hash e comparação em tempo constante. A telemetria ganhou `@PreAuthorize`. `PowerSupply.applyReading` devolve o status resolvido. Foram adicionados `@EnableScheduling` e `@EnableJpaAuditing` com `AuditorAware`. `DevCamCredentialResolver` foi substituído por `PropertiesCamCredentialResolver`. Também foram resolvidos: a rota `/telemetry/all` duplicada, o `@NotBlank` no PATCH de sensor, a propriedade `datasouce`/`ddl-auto` duplicada, a chave enviada no `DeviceRequest`, as exceções de device sem `ProblemDetail` e a falta de endpoint de usuário (agora existe `/api/v1/user`). A API PTZ, as detecções e os alertas foram implementados.

### Código ainda sem uso

`connection` (resolvers *stub*, `ProtocolDiscovery`, `RtspStreamManager`), o módulo `event`, `DeviceSession`, `DeviceTimeOutConnection`, `DeviceErrorResponse`, `ClusterMessage.Type.MESSAGE_FIELD` / `MESSAGE_LOST`, `RtspException` e subclasses, e `DetectionOutcome.NETWORK_INTRUDER` / `SYS_INTRUDER` / `DATA_INTRUDER`.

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
