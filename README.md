# Beadle-GUI

Beadle creates ProTech changes for production releases at BBH, with their change tasks and their CyberTrack secure
coding ticket, from the change template of each product. Beadle-GUI is the Angular interface and the Spring Boot
service behind it: the system of record of business services, products, change templates and the changes Beadle
created, and the audit trail of what every user did. It packs into one jar and one container image.

ProTech is BBH's ServiceNow instance. The code, the configuration and these documents say ProTech; the interface says
"Service Now" on the buttons that send a change there ("Create change in Service Now", "Publish update to Service
Now").

## How it fits with the other two services

```
Browser ──> Beadle-GUI (8081) ──REST──> Beadle-Internal (8082) ──> Jira, CyberTrack, Confluence, qTest
                 │   ^      └───REST──> Beadle-ProTech (8083)  ──> ProTech (BBH's ServiceNow)
                 │   └── callbacks from both: a ticket or a change moved
                 └──> H2 (laptop) or Oracle (rd, qc, cte, prod)
```

Users sign in with BBH's sign-on through the `auth2-wrapper` library. Beadle-GUI calls the two services with the
shared `BEADLE_SERVICE_TOKEN`, the signed-in user in `X-Beadle-User` and the user action in `X-Correlation-Id`; they
sign in to the external systems with Beadle's generic service accounts and call Beadle-GUI back when something moved.
The endpoints, bodies, headers, callbacks and the audit trail are specified in [docs/CONTRACTS.md](docs/CONTRACTS.md),
which is the same file in all three repositories, and [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) runs and deploys the
three together.

## Repository layout

```
beadle-backend/      the Spring Boot service, port 8081, with the Liquibase changelog
beadle-gui/          the Angular interface and its Groovy browser tests
infrastructure/openshift/  BBH's build and deployment: Dockerfile, Jenkinsfiles, Kustomize base and r, q, c, p
deploy/docker/       Docker Compose test environment of the three services; its Dockerfile is in the root
docs/                CONTRACTS.md and DEPLOYMENT.md, shared by the three repositories
```

The service is hexagonal, and `ArchitectureSpec` (ArchUnit) enforces the layers:

```
com.bbh.itss.beadle
├── domain/<area>            records and rules, no framework: audit, callback, catalog, change, shared
├── application/<area>       use cases behind port/in, ports to the outside in port/out; user holds the roles
├── adapter                  what the adapters share: AuditInterceptor, RecordMapper, Secrets, ServiceHeaders
├── adapter/in/web           controllers, callbacks, security filters, error handling
├── adapter/in/startup       the demo data of the laptop
├── adapter/out/persistence  JPA entities and repositories
├── adapter/out/internal     the client of Beadle-Internal (Jira, CyberTrack)
├── adapter/out/protech      the client of Beadle-ProTech (changes, lookups)
├── adapter/out/http, user   the headers of every service call, the signed-in user
└── config                   Spring wiring only
```

The interface (`beadle-gui/src/app`) has the same cut: `shell` (header, menu, user, footer), `core` (the API clients
the features share, models, sign-in), `ui` (form fields, grid, dialogs, toasts), `shared` (field definitions,
lookups), `business-services`, `products`, `admin`, `changes` (Changes and New Change) and `action-history`; each
feature keeps the client of its own endpoints (`changes/change-api.ts`, `action-history/action-history-api.ts`).

## Look

Beadle keeps its own navy theme on Bootstrap 5.3, with the BBH V6 styles (`@v6/v6-themes`, `@v6/v6-table`,
`@v6/v6-icons`) loaded underneath it in `angular.json`; Beadle's theme is the top of `beadle-gui/src/styles.scss`.
Tables are AG Grid 33 with the balham theme and the BBH table theme `v6-table-theme--bbh`; a grid wider than its card
scrolls sideways inside the card, never the page. The pages use sober business wording, one type scale and no icons
but the magnifier of a lookup field.

## Run on a BBH laptop

Needs Java 21 and Node.js 20.19 or 22.12 or later. Start Beadle-Internal and Beadle-ProTech first, each in its own
clone with `./gradlew bootRun` and the same token, then:

```bash
export BEADLE_SERVICE_TOKEN=local-$(whoami)     # the same value in all three terminals
./gradlew :beadle-backend:bootRun               # http://localhost:8081, profile local, with the GUI
```

The `local` profile keeps an H2 file database in Oracle mode in `~/beadle/beadle.mv.db` (`BEADLE_DATA_DIR` moves it)
with demo products, and signs everybody in as the mock user of `application.yml` (`John Mikalis`, role `BEADLE_ADMIN`)
without BBH's sign-on. Beadle-GUI also starts while the two services are down; its pages then say which one cannot be
reached. For work on the interface, `npm start` serves it on http://localhost:4201 and proxies the API to port 8081.
`npm ci` removes the V6 packages, so after `npm ci` run `./gradlew installDesignSystem` before `npm start`.

## Build and tests

The build uses the BBH Nexus and the BBH npm registry only (`gradle.properties` holds the registry, the proxy and the
CA file), so it runs inside the BBH network or on the VPN. `installDesignSystem` installs the V6 packages, which
exist only there.

| Task | What | Typical time |
|---|---|---|
| `./gradlew build` | the jar with the GUI inside, every suite and both coverage gates | about 3.5 min |
| `./gradlew beadleJar` | `beadle-backend/build/libs/beadle-gui-<version>.jar`, the GUI inside | 30 s |
| `./gradlew :beadle-backend:test` | unit specs (Spock), JaCoCo gate of 60% of lines | 30 s |
| `./gradlew :beadle-backend:smokeTest` | the jar on a fresh database: health, the API, the callbacks, the GUI | 10 s |
| `./gradlew :beadle-backend:regressionTest` | the key journeys over HTTP on H2 with stand-ins for the two services | 20 s |
| `./gradlew :beadle-backend:performanceTest` | the key calls within their limits at the 95th percentile | 20 s |
| `./gradlew :beadle-gui:testAngular` | Vitest unit tests with a 60% gate | 30 s |
| `./gradlew :beadle-gui:smokeTest` | every page in Chromium against a stub API | 20 s |
| `./gradlew :beadle-gui:regressionTest` | the user journeys in Chromium, with the requests they send | 50 s |

`jacocoSuitesReport` gates the line coverage of the backend suites together at 30%. `-Dsmoke.baseUrl=https://...`
runs the smoke suites against a deployed Beadle-GUI, and `-Dperformance.factor=2` relaxes the limits on a slow
machine. `./gradlew publish` sends the jar to the BBH Nexus as `com.bbh.itss.beadle:beadle-gui`, signed in with
`NEXUS_USERNAME` and `NEXUS_PASSWORD`.

## Configuration

| Property | Variable | Default | Meaning |
|---|---|---|---|
| `spring.profiles.active` | `SPRING_PROFILES_ACTIVE` | `local` | `local` on H2; `rd`, `qc`, `cte`, `prod` on Oracle with BBH's sign-on |
| `server.port` | `PORT` | `8081` | HTTP port |
| in `spring.datasource.url` | `BEADLE_DATA_DIR` | `~/beadle` | folder of the H2 database (`local`) |
| `beadle.demo-data` | `BEADLE_DEMO_DATA` | `true` with `local` | seed the demo products and change templates |
| `auth2.properties.userProfile.*` | none | `John Mikalis`, `BEADLE_ADMIN` | the mock user everybody is signed in as with `local`: change the name or the roles in `application.yml` |
| `spring.datasource.url`, `.username`, `.password`, `.hikari.maximum-pool-size` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_POOL_SIZE` | H2 with `local` | the Oracle database of `rd`, `qc`, `cte`, `prod` (pool 5 on `rd`, 10 on `qc`, 20 on `cte` and `prod`) |
| `spring.jpa.properties.hibernate.default_schema` | `DB_SCHEMA` | none | the Oracle schema of Beadle's tables, also set as the current schema of every connection; required on Oracle |
| `auth2.authService.url` | `AUTH_SERVICE_URL` | a local address | BBH's AuthServices, which `auth2-wrapper` asks who the user is; set per environment |
| `beadle.services.internal.url`, `.protech.url` | `BEADLE_INTERNAL_URL`, `BEADLE_PROTECH_URL` | `http://localhost:8082`, `:8083` with `local` | where the two services answer |
| `beadle.services.token` | `BEADLE_SERVICE_TOKEN` | blank: every call and callback refused | the token shared by the three services |
| `logging.file.path` | `LOG_PATH` | `./logs` | folder of the rolling log file `beadle.log` |

On `rd`, `qc`, `cte` and `prod` the service does not start without the database and the two service URLs. `rd` logs
Beadle at DEBUG.

On the laptop Liquibase updates the H2 schema at every start. On Oracle Liquibase is switched off
(`spring.liquibase.enabled: false` in the profile group `oracle`): the changesets of
`beadle-backend/src/main/resources/db/changelog/oracle` are run on the schema before the version that needs them is
deployed, and Hibernate only validates the schema, so a pod does not start on a schema that misses a column. A
changeset on `main` is never edited; a schema change is a new changeset with a rollback. The newest one,
`011-ai-generated-code-action-details.sql`, adds `AI_GENERATED_CODE` and `ACTION_DETAILS` to `BEADLE_CHANGE_PROFILE`
and `BEADLE_PRODUCTION_CHANGE`.

## Sign-in, roles and audit trail

Users sign in with BBH's sign-on. The BBH library `com.bbh.ta.platform:auth2-wrapper` (`@EnableAuth2Security`) checks
the session of every request with AuthServices (`AUTH_SERVICE_URL`) and gives Beadle the user with the permissions of
the product `BDLE`; the name of that user is what Beadle records. An API call without a session answers `401`. The
permissions are Beadle's roles (`application/user`), checked on the use cases and used by the interface to show only
what a user may open:

| Role | May |
|---|---|
| `BEADLE_ADMIN` | everything: Changes, New Change, Admin (business services, product templates) and Action History |
| `BEADLE_USER` | Changes and New Change: read, create and edit changes, their tasks, ticket and reminders |
| `BEADLE_AUDIT` | read the changes and the Action History, change nothing |

An administrator and an auditor see every business service; a user sees the products and changes of the business
service of their department only. A request a role does not allow answers `403`.

Every action that changes something, in Beadle or in another system, writes one row to `BEADLE_ACTION_HISTORY`: who,
what, on which object, when, how long, the request as JSON with secrets masked, and the outcome with the error; reads
are not recorded. Sign-in and sign-out are recorded too, and a refused request of a signed-in user is a `FAILURE` row.
The Action History page lists the rows newest first, filtered by user, action, object, outcome and day.

## What a change is made of

A product template (Admin, Product templates) holds the values a new change of the product starts with; the New
Change wizard copies them, the user adjusts them, and the change keeps its own copy.

- **AI generated code** is chosen from the list ProTech gives (the lookup `ai-generated-code`), in the request details
  of the template and in step 1 of the wizard. **Action details** is free text that says what the privileged accounts
  will do; it is asked for, kept and shown only while the change needs 1 to 7 privileged accounts. Both are stored
  with the template and with the change, shown on the review step, the change page and the edit page, and sent to
  ProTech when the change is created or updated.
- The **short description** of a new change is generated as `[<business service>] <Jira project name>, Fix Version:
  <FixVersion>`, for example `[Fund Accounting] FATM, Fix Version: August Release`: the business service of the
  request, and the name Jira gives the project of the product (its key when Jira names none).
- The **description** is generated as the chosen epics, a blank line, and their chosen stories, each as its key and
  summary, in the order of the epics; nothing else. Both texts are cut to what ProTech takes (160 and 4000 bytes).
- In step 2 of the wizard the user may type over either text; "Regenerate short description" and "Regenerate
  description" then appear and bring the generated text back. The review step shows both as plain text.

## Deployment

BBH builds and deploys Beadle-GUI with the Jenkins pipelines of `infrastructure/openshift`:

| File | What |
|---|---|
| `Jenkinsfile-d_build` | builds the jar, runs the backend suites, the Angular unit tests and the browser suites, and publishes the jar to Nexus |
| `Jenkinsfile-d_deploy` | builds the image of a published jar from `Dockerfile` with the BuildConfig of `bc.yaml`, publishes it and deploys it to RD |
| `Jenkinsfile-q`, `Jenkinsfile-p` | tag an image in Nexus and deploy it to the next environment, up to production |
| `Jenkinsfile-cm` | updates the ConfigMap of an environment from its overlay |
| `helper.groovy` | the steps the pipelines share |
| `base/` | Kustomize base: Deployment, Service and Route `beadle-gui`, ConfigMap `beadle-gui` from `env.properties` |
| `r/`, `q/`, `c/`, `p/` | the overlays of RD, QC, CTE and production: profile, database, service addresses, AuthServices, image and route host |

The image (UBI 10 OpenJDK 21 from the BBH registry, with the BBH certificates) runs as user 1001 on port 8081 and
writes logs to `/application/logs`. The three services run in one OpenShift project, one pod each. The pod takes its
settings from the ConfigMap `beadle-gui` and its secrets from the Secret `beadle-common` (`DB_PASSWORD`,
`BEADLE_SERVICE_TOKEN`); the file `beadle-common-secret.yaml` of each overlay is the empty form of that Secret, and
the values are set in OpenShift, never in the repository. Before a version that changes the schema is deployed, run
its changesets on the Oracle schema of the environment (see Configuration).

For a test of the three services together on one machine, the `Dockerfile` in the root and `deploy/docker` still
build and run them with Docker Compose:

```bash
./gradlew beadleJar && docker build -t beadle-gui:0.1.0-SNAPSHOT .
```

## Known gaps

- The department of a user is not read from Active Directory yet: `ActiveDirectoryAdapter` answers `Fund Accounting`
  for everybody (BEAD-83), so every `BEADLE_USER` sees that business service.
- The interface still sends the browser to `/oauth2/authorization/ping` when an API call answers `401`, as it did with
  Ping; what BBH's sign-on needs there is to be confirmed at BBH.
- The ProTech fields behind "AI generated code" and "Action details" (`u_ai_generated_code`, `u_action_details` in
  Beadle-ProTech) are guesses until BBH confirms the names in its ServiceNow.
- "Your business service" is remembered in the browser, not per user.
- The category, type and risk answer lists are fixed in Beadle until ProTech's value lists can be read.
- `infrastructure/openshift` names the ProTech service `beadle-snow`; the Beadle-ProTech repository deploys as
  `beadle-protech`. One of the two names has to be chosen for an environment.
