# Charging Behavior Analysis Platform Design

## Background

This project is a graduation-design system for new-energy vehicle charging behavior analysis. The target scope includes both:

- a locally runnable simulation-first platform for demos, development, and feature verification
- a big-data integration path based on Kafka, Flink, HDFS, Hudi, Hive, and Spark for real or quasi-real-time processing

The current practical constraint is that the Ubuntu-based big-data environment is not fully ready yet. The system therefore needs a stable local execution path that can demonstrate end-to-end business flow now, while preserving clear integration boundaries for later cluster connection.

## Goals

- Make the application compile, test, package, and run locally without requiring big-data components.
- Deliver a complete simulation-first demo path covering login, RBAC, personal profile, audit logs, data generation/import, analysis, prediction, and system status.
- Preserve big-data integration boundaries so that Kafka/Flink/Hudi/Hive/Spark can be connected later without redesigning the application layer.
- Align documentation with the actual state of the system by separating local simulation usage from cluster deployment guidance.

## Non-Goals

- Do not complete the full three-node production-grade cluster integration in this phase.
- Do not implement a fully persistent user registration and identity management system in this phase.
- Do not replace the existing front-end stack or redesign the product into a different UI architecture.

## Delivery Strategy

The project is split into three delivery lines and two implementation phases.

### Delivery Lines

1. Application platform layer
   - authentication and authorization
   - simulation data management
   - analysis and prediction presentation
   - profile, audit log, and system status

2. Big-data processing layer
   - Kafka/Flink ingestion
   - HDFS/Hudi/Hive storage and metadata
   - ODS/DWD/DWS modeling
   - cleaning, aggregation, mining, and forecasting

3. Deployment and verification layer
   - cluster deployment
   - functional, performance, and data-integrity testing
   - operational verification documents

### Implementation Phases

#### Phase 1: Simulation-First Platform Completion

Deliver a complete locally runnable platform:

- local compile/test/package/startup passes
- default runtime is simulation mode
- front-end and back-end flows are internally consistent
- authentication, RBAC, profile, and audit flows are demonstrable
- analysis/prediction/system-status pages work with simulated data
- big-data code paths do not block local execution

#### Phase 2: Big-Data Integration Completion

Connect the platform to the real cluster path:

- Kafka/Flink ingestion
- HDFS/Hudi/Hive/Spark processing
- incremental and layered query path
- performance and data-integrity validation on the cluster

## Runtime Modes

The system supports two runtime modes with the same top-level application interface.

### Simulation Mode

Simulation mode is the default runnable path for this phase.

Characteristics:

- no Kafka/Hudi/Hive/Flink dependency for startup
- sample data is generated automatically at application startup
- batch generation and file import write directly into the local analysis store
- prediction endpoints return local demo results
- system status explicitly reports that external big-data components are unavailable or disabled

### Big-Data Mode

Big-data mode is the later integration path.

Characteristics:

- events are ingested through Kafka/Flink
- data is stored in HDFS/Hudi and queried through Hive/Spark paths
- analysis and prediction can switch to derived results from DWD/DWS layers
- system status reports component connectivity and processing state

## Architecture

The system uses layered application architecture with mode-aware data access.

### Controller Layer

Controllers expose HTTP endpoints for:

- authentication and session/token operations
- profile management
- audit-log queries
- data import and simulation control
- analysis queries
- prediction queries
- system and cluster status

Controllers remain mode-agnostic where possible. They delegate to services that select simulation or big-data execution paths.

### Service Layer

The service layer owns business logic:

- user authentication and RBAC checks
- profile update and password change logic
- audit event recording
- simulation event generation
- data cleaning and local aggregation
- prediction result generation in simulation mode
- orchestration of external integrations in big-data mode

### Integration/Gateway Layer

This layer encapsulates interaction with external systems:

- Kafka producer and later consumer entry points
- Flink job control and status
- Hudi upsert and incremental query access
- Hive/Spark query integration

Integration classes must degrade safely in simulation mode. Missing external dependencies may reduce capability, but must not break local startup or local demo flows.

### Store/Repository Layer

This layer encapsulates persistence and in-memory stores:

- local charging-event store for simulation mode
- in-memory or configuration-backed demo user store
- in-memory or local-file-backed audit store
- later Hudi/Hive-backed query access

The key design rule is that simulation mode has its own stable local store and does not depend on Kafka or downstream streaming jobs to make data visible in the UI.

### Security Layer

Security is implemented as a dedicated application concern:

- login/logout
- session or token validation
- role resolution
- endpoint authorization
- current-user context propagation

RBAC decisions must be enforced in both:

- front-end navigation and action visibility
- back-end endpoint authorization

## Core Functional Modules

### 1. Data Collection and Ingestion Module

Responsibilities:

- receive charging events from simulated generation or later Kafka/Flink sources
- support CSV/JSON import for historical supplement data
- normalize incoming event shape before storage

Phase 1 behavior:

- local simulation generation is primary
- CSV/JSON import is fully available
- Kafka/Flink entry points remain present but non-blocking

### 2. Data Storage and Incremental Management Module

Responsibilities:

- define storage boundaries for local and big-data paths
- support upsert/delete/incremental semantics in the big-data path
- define layered data models for ODS/DWD/DWS

Big-data storage design:

- HDFS as distributed storage base
- Hudi as lake storage layer
- Hive Metastore for metadata and query registration
- partition strategy centered on time and geography

Recommended table strategy:

- ODS: Hudi MOR for write-friendly raw ingestion
- DWD: Hudi COW or MOR depending on update frequency; default recommendation is COW for cleaner read performance if updates are controlled
- DWS: aggregated read-optimized tables, typically COW or Hive-managed outputs

The exact final choice can still be adjusted per workload, but the design should explicitly document the selected table type per layer.

### 3. Time-Series Processing and Cleaning Module

Responsibilities:

- deduplicate charging events
- filter noise and malformed records
- align timestamps
- detect and process abnormal values such as zero-power charging
- compute derived fields used by analysis and prediction

Phase 1 behavior:

- cleaning rules exist in local processing path so imported and generated data remain coherent

Phase 2 behavior:

- same rules are reproduced in Flink/Spark/Hive processing path

### 4. Multi-Dimensional Charging Behavior Analysis Module

Responsibilities:

- time-based analysis
  - peak/valley/flat
  - holiday vs workday
  - seasonal views
- location-based analysis
  - province, city, station, community
- user and vehicle segmentation analysis
  - personal vs enterprise
  - passenger vs commercial
- exportable reports

Phase 1 behavior:

- backed by local simulation store and local aggregation services
- reports can be exported from local derived results

Phase 2 behavior:

- backed by DWD/DWS results from Hive/Hudi/Spark

### 5. Deep Pattern Mining Module

Responsibilities:

- charging-demand association analysis
- user charging-habit clustering

Phase 1 behavior:

- provide application-facing interfaces and UI sections
- return demonstrable placeholder or simulation-derived results
- keep result shape stable for later replacement

Phase 2 behavior:

- implement Spark MLlib or PySpark pipelines
- expose actual association and clustering results

### 6. Future Charging Volume Prediction Module

Responsibilities:

- region-level and station-level forecasting
- short-, medium-, and longer-horizon prediction views
- visualization of forecast outputs

Phase 1 behavior:

- local demo prediction results with stable response contracts

Phase 2 behavior:

- connect to ARIMA/LSTM or equivalent forecasting outputs
- surface model metadata and evaluation metrics

### 7. Data Visualization Module

Responsibilities:

- interactive dashboard rendering
- time-range and region filters
- chart-based exploration and reporting

Implementation direction:

- continue using the existing static-page + ECharts path for now
- correct all endpoint paths, request methods, and response parsing
- add authentication-aware navigation and role-based visibility

Superset may remain an optional future extension rather than a required dependency in the simulation-first phase.

### 8. User and Permission Management Module

Responsibilities:

- login/logout
- controlled demo registration entry
- password security management
- RBAC-based data and function authorization
- personal profile maintenance
- audit logging

Role model:

- `admin`
- `grid_operator`
- `pile_operator`

This phase uses a demonstrable authentication shell:

- built-in demo accounts
- no full persistent user-management backend yet
- real endpoint-level authorization is still enforced

## Authentication and Authorization Design

### Identity Model

This phase uses a local demo identity store rather than an external identity provider.

Supported capabilities:

- built-in users for the three roles
- login and logout
- current-user retrieval
- password change
- profile update

Registration is implemented as a controlled demo capability instead of a production-ready persistent sign-up system.

### RBAC Model

The RBAC system maps:

- users -> roles
- roles -> permissions
- permissions -> pages/actions/endpoints

Minimum enforcement rules:

- `admin`
  - user/role demo management
  - audit-log viewing
  - system-status viewing
  - full access to simulation controls
- `grid_operator`
  - analysis and prediction viewing
  - status viewing
  - limited operational functions
- `pile_operator`
  - analysis/prediction subsets relevant to operations
  - simulation data generation/import actions
  - no admin-only management views

### Security Enforcement

Authorization is enforced in two places:

- front-end: role-aware menu and button visibility
- back-end: request interception or method-level security

The back-end is the source of truth. Front-end visibility is a usability feature, not the final security boundary.

## Profile and Audit Design

### Personal Profile

Users can maintain their own:

- display name
- phone number
- email
- password

In this phase the data can be stored in-memory or in a lightweight local store, as long as the feature remains demonstrable and the API contract is stable.

### Audit Log

Audit logging records at least:

- login success/failure
- logout
- password change
- profile update
- simulation data generation
- file import
- access denied events
- high-value system operations

Audit data should be queryable by:

- operator
- time range
- operation type

The audit store may be in-memory or local-file-backed in this phase.

## Data Flow Design

### Simulation Path

1. application starts
2. simulation initializer generates sample charging events
3. events are written into local event store
4. analysis endpoints read local store directly
5. prediction endpoints compute local demo results
6. front-end renders dashboard
7. user actions such as generate/import append new events into the same local store
8. audit events are recorded for user actions

### Big-Data Path

1. charging events enter through Kafka or import bridge
2. Flink performs streaming parsing/cleaning/enrichment
3. cleaned events land in Hudi ODS on HDFS
4. downstream jobs build DWD/DWS datasets
5. Hive/Spark query paths serve analytical and predictive reads
6. application APIs expose the processed results

## UI and Interaction Design

The front-end remains a dashboard-oriented web interface with added access control and account features.

Required pages/areas:

- login page
- dashboard/overview
- multi-dimensional analysis
- deep mining view
- prediction view
- data management
- personal center
- audit log view
- system status view

Behavior requirements:

- first load must show data in simulation mode without manual big-data setup
- generate/import actions must visibly change analysis results
- status view must distinguish:
  - application health
  - current runtime mode
  - external component status

## Documentation Design

Documentation must be split by execution path.

### Local Simulation Documentation

Must cover:

- build and startup commands
- default credentials
- simulation-mode behavior
- known limitations versus full big-data mode

### Big-Data Deployment Documentation

Must cover:

- three-node cluster prerequisites
- component startup order
- Kafka/Flink/Hudi/Hive/Spark integration steps
- validation commands
- troubleshooting guidance

## Testing and Verification Design

Testing is also split by phase.

### Phase 1 Verification

- unit tests for local services and security logic
- integration tests for key REST endpoints
- role-based access tests
- front-end smoke verification for major flows
- local package/startup verification

### Phase 2 Verification

- functional coverage for all big-data modules
- component integration tests across Kafka/Flink/Hudi/Hive/Spark
- performance testing
  - response time
  - concurrency
  - ingestion throughput
- data integrity testing
  - completeness
  - consistency
  - incremental correctness

## Risks and Mitigations

### Risk: Simulation and Big-Data Paths Diverge

Mitigation:

- keep shared API contracts
- keep controller contracts mode-agnostic
- isolate data-source selection in services/gateways

### Risk: Authentication Shell Becomes a Dead End

Mitigation:

- keep user, role, permission, and audit models explicit
- keep storage behind replaceable store/repository interfaces

### Risk: External Integrations Keep Breaking Local Builds

Mitigation:

- ensure missing external integrations do not block compilation
- isolate incomplete integration classes
- keep local verification as a mandatory baseline

## Immediate Implementation Direction

The next implementation plan should prioritize:

1. fix compilation blockers
2. make simulation mode the stable default runnable path
3. correct front-end/back-end API mismatches
4. add authentication, RBAC, profile, and audit shell
5. update docs for local simulation usage
6. preserve and isolate big-data integration boundaries for later completion

## Planning Note

The first implementation plan derived from this design covers only the simulation-first Phase 1 scope.
Cluster integration, Hudi/Hive layered modeling execution, and three-node deployment verification remain planned Phase 2 work.

