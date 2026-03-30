# Simulation-First Platform Phase 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a locally runnable simulation-first charging analysis platform that compiles, starts, demonstrates analysis and prediction flows, and includes demo authentication, RBAC, profile, and audit capabilities without depending on the unfinished Ubuntu big-data environment.

**Architecture:** Keep the existing Spring Boot + static ECharts dashboard structure, but make simulation mode the default runnable path and isolate big-data integrations behind non-blocking service boundaries. Add a lightweight demo auth/RBAC stack using custom request interception plus in-memory stores so the platform can enforce permissions now and later swap storage without reworking the API layer.

**Tech Stack:** Java 8, Spring Boot 2.7, Spring MVC, JUnit 5, MockMvc, Lombok, Maven, static HTML/CSS/JavaScript, ECharts

---

## Scope Split

This plan intentionally covers only **Phase 1** from the approved design:

- compile/test/package/startup in local simulation mode
- simulation data generation/import and analysis/prediction pages
- demo login, RBAC, profile, and audit log flows
- front-end/back-end API alignment
- local simulation documentation

This plan does **not** cover the full Kafka/Flink/HDFS/Hudi/Hive/Spark cluster implementation. That should be written as a separate Phase 2 plan after Phase 1 is stable.

## File Structure

### Existing files to keep and modify

- `src/main/resources/application.yml`
  - Base configuration. Set default profile behavior and keep shared config.
- `src/main/resources/application-local.yml`
  - Local simulation profile. Make this the stable default.
- `src/main/resources/static/index.html`
  - Main dashboard shell. Reduce inline auth/data wiring and align API usage.
- `src/main/java/com/charging/analysis/config/WebConfig.java`
  - Static route forwarding and interceptor registration.
- `src/main/java/com/charging/analysis/config/SparkConfig.java`
  - Add the missing `yarnMaxAppAttempts` binding.
- `src/main/java/com/charging/analysis/controller/AnalysisController.java`
  - Keep analysis routes stable and compatible with simulation mode.
- `src/main/java/com/charging/analysis/controller/DataController.java`
  - Make simulation and import actions write into the local store immediately.
- `src/main/java/com/charging/analysis/controller/PredictionController.java`
  - Align metrics route naming and keep simulation-friendly responses.
- `src/main/java/com/charging/analysis/controller/SystemController.java`
  - Move to consistent `/api/system/*` routes and expose runtime/component status.
- `src/main/java/com/charging/analysis/service/DataAnalysisService.java`
  - Keep analytics logic, but read from a dedicated local event store.
- `src/main/java/com/charging/analysis/service/DataSimulationService.java`
  - Generate deterministic local events and return them to callers.
- `src/main/java/com/charging/analysis/service/InitializationService.java`
  - Seed the local store at startup in simulation mode.
- `src/main/java/com/charging/analysis/service/KafkaProducerService.java`
  - Remain non-fatal when Kafka is unavailable.
- `src/main/java/com/charging/analysis/service/bigdata/FlinkStreamService.java`
  - Compile safely and remain isolated from local-mode execution.
- `src/main/java/com/charging/analysis/service/bigdata/HudiStorageService.java`
  - Compile safely and only run in big-data mode.
- `src/test/java/com/charging/analysis/service/DataAnalysisServiceTest.java`
  - Preserve and adapt existing local analytics tests.

### New back-end files to create

- `src/main/java/com/charging/analysis/model/AuditLogEntry.java`
- `src/main/java/com/charging/analysis/model/AuthSession.java`
- `src/main/java/com/charging/analysis/model/LoginRequest.java`
- `src/main/java/com/charging/analysis/model/LoginResponse.java`
- `src/main/java/com/charging/analysis/model/ProfileUpdateRequest.java`
- `src/main/java/com/charging/analysis/model/PasswordChangeRequest.java`
- `src/main/java/com/charging/analysis/model/SystemStatusResponse.java`
- `src/main/java/com/charging/analysis/service/LocalEventStoreService.java`
- `src/main/java/com/charging/analysis/service/DemoUserStoreService.java`
- `src/main/java/com/charging/analysis/service/AuthService.java`
- `src/main/java/com/charging/analysis/service/AuditLogService.java`
- `src/main/java/com/charging/analysis/security/RequireRole.java`
- `src/main/java/com/charging/analysis/security/AuthContext.java`
- `src/main/java/com/charging/analysis/security/AuthInterceptor.java`
- `src/main/java/com/charging/analysis/controller/AuthController.java`
- `src/main/java/com/charging/analysis/controller/ProfileController.java`
- `src/main/java/com/charging/analysis/controller/AuditController.java`
- `src/main/java/com/charging/analysis/service/bigdata/HudiSinkFunction.java`

### New front-end files to create

- `src/main/resources/static/login.html`
- `src/main/resources/static/js/app.js`
- `src/main/resources/static/js/login.js`
- `src/main/resources/static/css/app.css`

### New test files to create

- `src/test/java/com/charging/analysis/LocalModeSmokeTest.java`
- `src/test/java/com/charging/analysis/controller/DataControllerSimulationTest.java`
- `src/test/java/com/charging/analysis/controller/AuthControllerTest.java`
- `src/test/java/com/charging/analysis/controller/AuthorizationIntegrationTest.java`
- `src/test/java/com/charging/analysis/controller/ProfileControllerTest.java`
- `src/test/java/com/charging/analysis/controller/AuditControllerTest.java`

### Docs to create or modify

- `PROJECT_README.md`
- `docs/本地模拟运行指南.md`

## Task 1: Stabilize Build and Make Local Simulation the Default

**Files:**
- Create: `src/main/java/com/charging/analysis/service/bigdata/HudiSinkFunction.java`
- Create: `src/test/java/com/charging/analysis/LocalModeSmokeTest.java`
- Modify: `src/main/java/com/charging/analysis/config/SparkConfig.java`
- Modify: `src/main/resources/application.yml`
- Modify: `src/main/resources/application-local.yml`
- Modify: `src/main/java/com/charging/analysis/config/WebConfig.java`
- Test: `src/test/java/com/charging/analysis/LocalModeSmokeTest.java`

- [ ] **Step 1: Write the failing smoke test**

```java
@SpringBootTest(properties = "spring.profiles.active=local")
@AutoConfigureMockMvc
class LocalModeSmokeTest {
    @Autowired private MockMvc mockMvc;

    @Test
    void servesDashboardAndLoginPagesInLocalMode() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/login.html")).andExpect(status().isOk());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -Dtest=LocalModeSmokeTest test`
Expected: FAIL during compile with missing `SparkConfig.getYarnMaxAppAttempts()` and missing `HudiSinkFunction`.

- [ ] **Step 3: Write minimal implementation**

Add to `SparkConfig.java`:

```java
private Integer yarnMaxAppAttempts = 1;
```

Create `HudiSinkFunction.java`:

```java
@Slf4j
public class HudiSinkFunction extends RichSinkFunction<ChargingEvent> {
    @Override
    public void invoke(ChargingEvent value, Context context) {
        log.debug("Skipping direct Hudi sink write in phase-1 local implementation: {}", value.getEventId());
    }
}
```

Update `application.yml`:

```yaml
spring:
  profiles:
    default: local
```

Update `application-local.yml`:

```yaml
cluster:
  mode: simulation
  enabled: false
simulation:
  enabled: true
  data-count: 1000
```

Update `WebConfig.java`:

```java
registry.addViewController("/login").setViewName("forward:/login.html");
```

- [ ] **Step 4: Run test to verify it passes**

Run: `mvn -Dtest=LocalModeSmokeTest test`
Expected: PASS with `Tests run: 1, Failures: 0, Errors: 0`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/charging/analysis/config/SparkConfig.java src/main/java/com/charging/analysis/service/bigdata/HudiSinkFunction.java src/main/resources/application.yml src/main/resources/application-local.yml src/main/java/com/charging/analysis/config/WebConfig.java src/test/java/com/charging/analysis/LocalModeSmokeTest.java
git commit -m "fix: restore local simulation build baseline"
```

## Task 2: Make Simulation Generation and Import Flow Visible Immediately

**Files:**
- Create: `src/main/java/com/charging/analysis/service/LocalEventStoreService.java`
- Create: `src/test/java/com/charging/analysis/controller/DataControllerSimulationTest.java`
- Modify: `src/main/java/com/charging/analysis/service/DataAnalysisService.java`
- Modify: `src/main/java/com/charging/analysis/service/DataSimulationService.java`
- Modify: `src/main/java/com/charging/analysis/service/InitializationService.java`
- Modify: `src/main/java/com/charging/analysis/controller/DataController.java`
- Modify: `src/main/java/com/charging/analysis/controller/SystemController.java`
- Modify: `src/main/java/com/charging/analysis/controller/PredictionController.java`
- Test: `src/test/java/com/charging/analysis/controller/DataControllerSimulationTest.java`

- [ ] **Step 1: Write the failing integration test**

```java
@SpringBootTest(properties = "spring.profiles.active=local")
@AutoConfigureMockMvc
class DataControllerSimulationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void simulateEndpointAddsEventsVisibleToOverview() throws Exception {
        String beforeJson = mockMvc.perform(get("/api/analysis/overview")).andReturn().getResponse().getContentAsString();
        long beforeCount = objectMapper.readTree(beforeJson).path("data").path("totalEvents").asLong();

        mockMvc.perform(post("/api/data/simulate").param("count", "5").contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isOk());

        String afterJson = mockMvc.perform(get("/api/analysis/overview")).andReturn().getResponse().getContentAsString();
        long afterCount = objectMapper.readTree(afterJson).path("data").path("totalEvents").asLong();

        assertThat(afterCount).isEqualTo(beforeCount + 5);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -Dtest=DataControllerSimulationTest test`
Expected: FAIL because `POST /api/data/simulate` does not currently write generated events into the locally visible analysis cache.

- [ ] **Step 3: Write minimal implementation**

Create `LocalEventStoreService.java`:

```java
@Service
public class LocalEventStoreService {
    private final List<ChargingEvent> events = Collections.synchronizedList(new ArrayList<>());

    public void addEvent(ChargingEvent event) { events.add(event); }
    public void addEvents(List<ChargingEvent> newEvents) { events.addAll(newEvents); }
    public List<ChargingEvent> snapshot() { return new ArrayList<>(events); }
}
```

Update `DataAnalysisService.java`:

```java
private final LocalEventStoreService localEventStoreService;

public DataAnalysisService(LocalEventStoreService localEventStoreService) {
    this.localEventStoreService = localEventStoreService;
}

public void addEvent(ChargingEvent event) { localEventStoreService.addEvent(event); }
public void addEvents(List<ChargingEvent> events) { localEventStoreService.addEvents(events); }
public List<ChargingEvent> getEvents() { return localEventStoreService.snapshot(); }
```

Update `DataSimulationService.java`:

```java
public List<ChargingEvent> generateBatchData(int count) {
    List<ChargingEvent> generated = new ArrayList<>();
    for (int i = 0; i < count; i++) {
        ChargingEvent event = generateRandomEvent();
        kafkaProducerService.sendChargingEvent(event);
        generated.add(event);
    }
    return generated;
}
```

Update `DataController.java`:

```java
@PostMapping("/simulate")
public ApiResponse<String> simulateData(@RequestParam(defaultValue = "100") int count) {
    List<ChargingEvent> events = dataSimulationService.generateBatchData(count);
    dataAnalysisService.addEvents(events);
    return ApiResponse.success("Simulation completed", count + " events generated");
}
```

Update `SystemController.java` and `PredictionController.java` for stable routes:

```java
@RequestMapping("/api/system")
```

```java
@GetMapping({"/metrics", "/model-metrics"})
```

- [ ] **Step 4: Run test to verify it passes**

Run: `mvn -Dtest=DataControllerSimulationTest test`
Expected: PASS with `totalEvents` increasing by exactly `5`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/charging/analysis/service/LocalEventStoreService.java src/main/java/com/charging/analysis/service/DataAnalysisService.java src/main/java/com/charging/analysis/service/DataSimulationService.java src/main/java/com/charging/analysis/service/InitializationService.java src/main/java/com/charging/analysis/controller/DataController.java src/main/java/com/charging/analysis/controller/SystemController.java src/main/java/com/charging/analysis/controller/PredictionController.java src/test/java/com/charging/analysis/controller/DataControllerSimulationTest.java
git commit -m "feat: make simulation data visible in local dashboard"
```

## Task 3: Add Demo Authentication and Endpoint-Level RBAC

**Files:**
- Create: `src/main/java/com/charging/analysis/model/AuthSession.java`
- Create: `src/main/java/com/charging/analysis/model/LoginRequest.java`
- Create: `src/main/java/com/charging/analysis/model/LoginResponse.java`
- Create: `src/main/java/com/charging/analysis/service/DemoUserStoreService.java`
- Create: `src/main/java/com/charging/analysis/service/AuthService.java`
- Create: `src/main/java/com/charging/analysis/security/RequireRole.java`
- Create: `src/main/java/com/charging/analysis/security/AuthContext.java`
- Create: `src/main/java/com/charging/analysis/security/AuthInterceptor.java`
- Create: `src/main/java/com/charging/analysis/controller/AuthController.java`
- Create: `src/test/java/com/charging/analysis/controller/AuthControllerTest.java`
- Create: `src/test/java/com/charging/analysis/controller/AuthorizationIntegrationTest.java`
- Modify: `src/main/java/com/charging/analysis/config/WebConfig.java`
- Modify: `src/main/java/com/charging/analysis/model/User.java`
- Test: `src/test/java/com/charging/analysis/controller/AuthControllerTest.java`
- Test: `src/test/java/com/charging/analysis/controller/AuthorizationIntegrationTest.java`

- [ ] **Step 1: Write the failing auth tests**

```java
@SpringBootTest(properties = "spring.profiles.active=local")
@AutoConfigureMockMvc
class AuthControllerTest {
    @Autowired private MockMvc mockMvc;

    @Test
    void loginReturnsTokenForDemoUser() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").exists())
                .andExpect(jsonPath("$.data.role").value("admin"));
    }
}
```

```java
@SpringBootTest(properties = "spring.profiles.active=local")
@AutoConfigureMockMvc
class AuthorizationIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void unauthenticatedAuditAccessIsRejected() throws Exception {
        mockMvc.perform(get("/api/audit/logs")).andExpect(status().isUnauthorized());
    }

    @Test
    void gridOperatorCannotAccessAdminAuditEndpoint() throws Exception {
        String loginJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"grid\",\"password\":\"grid123\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginJson).path("data").path("token").asText();

        mockMvc.perform(get("/api/audit/logs").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `mvn -Dtest=AuthControllerTest,AuthorizationIntegrationTest test`
Expected: FAIL because `/api/auth/login` and RBAC-protected audit endpoints do not exist yet.

- [ ] **Step 3: Write minimal implementation**

Extend `User.java`:

```java
private String displayName;
```

Create `AuthSession.java`:

```java
@Data
@Builder
public class AuthSession {
    private String token;
    private String username;
    private String role;
    private LocalDateTime expireAt;
}
```

Create `LoginRequest.java` and `LoginResponse.java`:

```java
@Data
public class LoginRequest {
    private String username;
    private String password;
}
```

```java
@Data
@Builder
public class LoginResponse {
    private String token;
    private String username;
    private String role;
    private String displayName;
}
```

Create `DemoUserStoreService.java`:

```java
@Service
public class DemoUserStoreService {
    private final Map<String, User> users = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        users.put("admin", User.builder().id(1L).username("admin").password("admin123").displayName("系统管理员").role("admin").status(1).build());
        users.put("grid", User.builder().id(2L).username("grid").password("grid123").displayName("电网人员").role("grid_operator").status(1).build());
        users.put("pile", User.builder().id(3L).username("pile").password("pile123").displayName("桩企运维").role("pile_operator").status(1).build());
    }

    public User findByUsername(String username) { return users.get(username); }
    public void save(User user) { users.put(user.getUsername(), user); }
}
```

Create `AuthService.java`:

```java
@Service
public class AuthService {
    private final DemoUserStoreService demoUserStoreService;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public LoginResponse login(String username, String password) {
        User user = demoUserStoreService.findByUsername(username);
        if (user == null || !user.getPassword().equals(password)) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        String token = UUID.randomUUID().toString();
        sessions.put(token, AuthSession.builder().token(token).username(user.getUsername()).role(user.getRole()).expireAt(LocalDateTime.now().plusHours(8)).build());
        return LoginResponse.builder().token(token).username(user.getUsername()).role(user.getRole()).displayName(user.getDisplayName()).build();
    }

    public AuthSession findSession(String token) { return sessions.get(token); }
    public void logout(String token) { sessions.remove(token); }
}
```

Create `RequireRole.java`, `AuthContext.java`, and `AuthInterceptor.java`:

```java
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    String[] value();
}
```

```java
public class AuthContext {
    private static final ThreadLocal<User> CURRENT = new ThreadLocal<>();
    public static void set(User user) { CURRENT.set(user); }
    public static User get() { return CURRENT.get(); }
    public static void clear() { CURRENT.remove(); }
}
```

```java
@Component
public class AuthInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod)) return true;
        HandlerMethod method = (HandlerMethod) handler;
        RequireRole requireRole = method.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) requireRole = method.getBeanType().getAnnotation(RequireRole.class);
        if (requireRole == null) return true;
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Missing token");
            return false;
        }
        AuthSession session = authService.findSession(authHeader.substring(7));
        if (session == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token");
            return false;
        }
        User user = demoUserStoreService.findByUsername(session.getUsername());
        if (!Arrays.asList(requireRole.value()).contains(user.getRole())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Forbidden");
            return false;
        }
        AuthContext.set(user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }
}
```

Register the interceptor in `WebConfig.java`:

```java
@Override
public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(authInterceptor).addPathPatterns("/api/**");
}
```

Create `AuthController.java`:

```java
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request.getUsername(), request.getPassword()));
    }

    @PostMapping("/logout")
    public ApiResponse<String> logout(@RequestHeader("Authorization") String authorization) {
        authService.logout(authorization.substring(7));
        return ApiResponse.success("logout success");
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `mvn -Dtest=AuthControllerTest,AuthorizationIntegrationTest test`
Expected: PASS with login returning a token, audit access returning `401` without a token, and grid role returning `403` on admin-only audit routes.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/charging/analysis/model/User.java src/main/java/com/charging/analysis/model/AuthSession.java src/main/java/com/charging/analysis/model/LoginRequest.java src/main/java/com/charging/analysis/model/LoginResponse.java src/main/java/com/charging/analysis/service/DemoUserStoreService.java src/main/java/com/charging/analysis/service/AuthService.java src/main/java/com/charging/analysis/security/RequireRole.java src/main/java/com/charging/analysis/security/AuthContext.java src/main/java/com/charging/analysis/security/AuthInterceptor.java src/main/java/com/charging/analysis/controller/AuthController.java src/main/java/com/charging/analysis/config/WebConfig.java src/test/java/com/charging/analysis/controller/AuthControllerTest.java src/test/java/com/charging/analysis/controller/AuthorizationIntegrationTest.java
git commit -m "feat: add demo auth and rbac enforcement"
```

## Task 4: Add Profile Management, Audit Logging, and Runtime Status APIs

**Files:**
- Create: `src/main/java/com/charging/analysis/model/AuditLogEntry.java`
- Create: `src/main/java/com/charging/analysis/model/ProfileUpdateRequest.java`
- Create: `src/main/java/com/charging/analysis/model/PasswordChangeRequest.java`
- Create: `src/main/java/com/charging/analysis/model/SystemStatusResponse.java`
- Create: `src/main/java/com/charging/analysis/service/AuditLogService.java`
- Create: `src/main/java/com/charging/analysis/controller/ProfileController.java`
- Create: `src/main/java/com/charging/analysis/controller/AuditController.java`
- Create: `src/test/java/com/charging/analysis/controller/ProfileControllerTest.java`
- Create: `src/test/java/com/charging/analysis/controller/AuditControllerTest.java`
- Modify: `src/main/java/com/charging/analysis/controller/SystemController.java`
- Modify: `src/main/java/com/charging/analysis/service/AuthService.java`
- Modify: `src/main/java/com/charging/analysis/service/DemoUserStoreService.java`
- Test: `src/test/java/com/charging/analysis/controller/ProfileControllerTest.java`
- Test: `src/test/java/com/charging/analysis/controller/AuditControllerTest.java`

- [ ] **Step 1: Write the failing profile and audit tests**

```java
@SpringBootTest(properties = "spring.profiles.active=local")
@AutoConfigureMockMvc
class ProfileControllerTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void currentUserCanUpdateOwnProfile() throws Exception {
        String loginJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"pile\",\"password\":\"pile123\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginJson).path("data").path("token").asText();

        mockMvc.perform(put("/api/profile/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"运维一号\",\"email\":\"ops@example.com\",\"phone\":\"13900000000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("运维一号"));
    }
}
```

```java
@SpringBootTest(properties = "spring.profiles.active=local")
@AutoConfigureMockMvc
class AuditControllerTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void adminCanViewAuditLogsAfterLoginAndSimulation() throws Exception {
        String loginJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginJson).path("data").path("token").asText();

        mockMvc.perform(post("/api/data/simulate").header("Authorization", "Bearer " + token).param("count", "1"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/audit/logs").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `mvn -Dtest=ProfileControllerTest,AuditControllerTest test`
Expected: FAIL because `/api/profile/me` and `/api/audit/logs` are not fully implemented yet.

- [ ] **Step 3: Write minimal implementation**

Create `AuditLogEntry.java`:

```java
@Data
@Builder
public class AuditLogEntry {
    private LocalDateTime timestamp;
    private String username;
    private String role;
    private String action;
    private String detail;
    private String result;
}
```

Create `AuditLogService.java`:

```java
@Service
public class AuditLogService {
    private final List<AuditLogEntry> entries = Collections.synchronizedList(new ArrayList<>());

    public void record(String username, String role, String action, String detail, String result) {
        entries.add(AuditLogEntry.builder().timestamp(LocalDateTime.now()).username(username).role(role).action(action).detail(detail).result(result).build());
    }

    public List<AuditLogEntry> list() { return new ArrayList<>(entries); }
}
```

Create DTOs:

```java
@Data
public class ProfileUpdateRequest {
    private String displayName;
    private String email;
    private String phone;
}
```

```java
@Data
public class PasswordChangeRequest {
    private String oldPassword;
    private String newPassword;
}
```

```java
@Data
@Builder
public class SystemStatusResponse {
    private String applicationStatus;
    private String runtimeMode;
    private Map<String, String> components;
}
```

Create `ProfileController.java`:

```java
@RestController
@RequestMapping("/api/profile")
@RequireRole({"admin", "grid_operator", "pile_operator"})
public class ProfileController {
    @GetMapping("/me")
    public ApiResponse<User> me() { return ApiResponse.success(AuthContext.get()); }

    @PutMapping("/me")
    public ApiResponse<User> update(@RequestBody ProfileUpdateRequest request) {
        User current = AuthContext.get();
        current.setDisplayName(request.getDisplayName());
        current.setEmail(request.getEmail());
        current.setPhone(request.getPhone());
        demoUserStoreService.save(current);
        return ApiResponse.success(current);
    }
}
```

Create `AuditController.java`:

```java
@RestController
@RequestMapping("/api/audit")
@RequireRole({"admin"})
public class AuditController {
    @GetMapping("/logs")
    public ApiResponse<List<AuditLogEntry>> logs() {
        return ApiResponse.success(auditLogService.list());
    }
}
```

Update `SystemController.java`:

```java
@GetMapping("/status")
public ApiResponse<SystemStatusResponse> status() {
    return ApiResponse.success(SystemStatusResponse.builder()
            .applicationStatus("UP")
            .runtimeMode(clusterConfig.isBigDataMode() ? "bigdata" : "simulation")
            .components(new LinkedHashMap<String, String>() {{
                put("kafka", "unavailable");
                put("flink", "disabled");
                put("hudi", "disabled");
                put("hive", "disabled");
            }})
            .build());
}
```

Record audit events in login/logout/password/simulate/import paths:

```java
auditLogService.record(user.getUsername(), user.getRole(), "LOGIN", "User login", "SUCCESS");
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `mvn -Dtest=ProfileControllerTest,AuditControllerTest test`
Expected: PASS with profile updates returning changed values and admin audit queries returning recorded entries.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/charging/analysis/model/AuditLogEntry.java src/main/java/com/charging/analysis/model/ProfileUpdateRequest.java src/main/java/com/charging/analysis/model/PasswordChangeRequest.java src/main/java/com/charging/analysis/model/SystemStatusResponse.java src/main/java/com/charging/analysis/service/AuditLogService.java src/main/java/com/charging/analysis/controller/ProfileController.java src/main/java/com/charging/analysis/controller/AuditController.java src/main/java/com/charging/analysis/controller/SystemController.java src/main/java/com/charging/analysis/service/AuthService.java src/main/java/com/charging/analysis/service/DemoUserStoreService.java src/test/java/com/charging/analysis/controller/ProfileControllerTest.java src/test/java/com/charging/analysis/controller/AuditControllerTest.java
git commit -m "feat: add profile management and audit logging"
```

## Task 5: Rebuild the Front-End Around Login, RBAC, and Correct API Usage

**Files:**
- Create: `src/main/resources/static/login.html`
- Create: `src/main/resources/static/js/app.js`
- Create: `src/main/resources/static/js/login.js`
- Create: `src/main/resources/static/css/app.css`
- Modify: `src/main/resources/static/index.html`
- Modify: `src/main/java/com/charging/analysis/config/WebConfig.java`
- Test: `src/test/java/com/charging/analysis/LocalModeSmokeTest.java`

- [ ] **Step 1: Extend the smoke test to require auth assets**

```java
@Test
void servesStaticAssetsForDashboardAndLogin() throws Exception {
    mockMvc.perform(get("/login.html")).andExpect(status().isOk());
    mockMvc.perform(get("/js/login.js")).andExpect(status().isOk());
    mockMvc.perform(get("/js/app.js")).andExpect(status().isOk());
    mockMvc.perform(get("/css/app.css")).andExpect(status().isOk());
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -Dtest=LocalModeSmokeTest test`
Expected: FAIL with `404` responses for `/js/login.js`, `/js/app.js`, and `/css/app.css`.

- [ ] **Step 3: Write minimal implementation**

Create `login.html`:

```html
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>系统登录</title>
  <link rel="stylesheet" href="/css/app.css">
</head>
<body class="auth-page">
  <div class="auth-card">
    <h1>充电行为分析平台</h1>
    <p>使用演示账号登录系统</p>
    <form id="loginForm">
      <input id="username" placeholder="用户名" value="admin">
      <input id="password" type="password" placeholder="密码" value="admin123">
      <button type="submit">登录</button>
    </form>
    <div class="demo-accounts">
      <p>admin / admin123</p>
      <p>grid / grid123</p>
      <p>pile / pile123</p>
    </div>
    <div id="loginError"></div>
  </div>
  <script src="/js/login.js"></script>
</body>
</html>
```

Create `login.js`:

```javascript
const form = document.getElementById('loginForm');
const errorBox = document.getElementById('loginError');

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const response = await fetch('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      username: document.getElementById('username').value,
      password: document.getElementById('password').value
    })
  });
  const payload = await response.json();
  if (payload.code !== 200) {
    errorBox.textContent = payload.message;
    return;
  }
  localStorage.setItem('authToken', payload.data.token);
  localStorage.setItem('currentRole', payload.data.role);
  localStorage.setItem('displayName', payload.data.displayName);
  window.location.href = '/';
});
```

Create `app.js`:

```javascript
const token = localStorage.getItem('authToken');
const role = localStorage.getItem('currentRole');
if (!token) {
  window.location.href = '/login.html';
}

const API = {
  async request(url, options = {}) {
    const response = await fetch(url, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${token}`,
        ...(options.headers || {})
      }
    });
    if (response.status === 401) {
      localStorage.clear();
      window.location.href = '/login.html';
      return null;
    }
    return response.json();
  }
};

async function generateData(count) {
  await API.request(`/api/data/simulate?count=${count}`, { method: 'POST' });
  await refreshData();
}

async function loadSystemStatus() {
  const payload = await API.request('/api/system/status');
  document.getElementById('runtimeMode').textContent = payload.data.runtimeMode;
}
```

Create `app.css`:

```css
body.auth-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
}

.auth-card {
  width: min(420px, 92vw);
  background: rgba(255,255,255,0.96);
  border-radius: 20px;
  padding: 32px;
  box-shadow: 0 16px 48px rgba(0,0,0,0.18);
}
```

Update `index.html` to:

```html
<link rel="stylesheet" href="/css/app.css">
<script src="https://cdn.jsdelivr.net/npm/echarts@5.4.3/dist/echarts.min.js"></script>
```

and include:

```html
<div class="status-line">当前运行模式：<span id="runtimeMode">loading</span></div>
<script src="/js/app.js"></script>
```

The dashboard buttons must call `POST /api/data/simulate`, and admin-only audit navigation must be hidden unless `role === 'admin'`.

- [ ] **Step 4: Run test to verify it passes**

Run: `mvn -Dtest=LocalModeSmokeTest test`
Expected: PASS with all static asset routes returning `200`.

- [ ] **Step 5: Commit**

```bash
git add src/main/resources/static/login.html src/main/resources/static/js/login.js src/main/resources/static/js/app.js src/main/resources/static/css/app.css src/main/resources/static/index.html src/main/java/com/charging/analysis/config/WebConfig.java src/test/java/com/charging/analysis/LocalModeSmokeTest.java
git commit -m "feat: add auth-aware simulation dashboard ui"
```

## Task 6: Update Documentation and Run Full Phase-1 Verification

**Files:**
- Create: `docs/本地模拟运行指南.md`
- Modify: `PROJECT_README.md`
- Modify: `docs/superpowers/specs/2026-03-26-charging-analysis-platform-design.md`
- Test: `src/test/java/com/charging/analysis/LocalModeSmokeTest.java`
- Test: `src/test/java/com/charging/analysis/controller/DataControllerSimulationTest.java`
- Test: `src/test/java/com/charging/analysis/controller/AuthControllerTest.java`
- Test: `src/test/java/com/charging/analysis/controller/AuthorizationIntegrationTest.java`
- Test: `src/test/java/com/charging/analysis/controller/ProfileControllerTest.java`
- Test: `src/test/java/com/charging/analysis/controller/AuditControllerTest.java`

- [ ] **Step 1: Write the documentation expectation**

Update `PROJECT_README.md` so the local quick-start includes:

```markdown
### 本地模拟运行（默认方式）

1. 执行 `mvn test`
2. 执行 `mvn package`
3. 运行 `java -jar target/charging-behavior-analysis-1.0.0.jar`
4. 打开 `http://localhost:8080/login.html`

演示账号：

- `admin / admin123`
- `grid / grid123`
- `pile / pile123`
```

and the API section includes:

```markdown
- GET `/api/system/health`
- GET `/api/system/info`
- GET `/api/system/status`
- GET `/api/prediction/metrics`
- POST `/api/auth/login`
- POST `/api/auth/logout`
- GET `/api/profile/me`
- PUT `/api/profile/me`
- POST `/api/profile/password`
- GET `/api/audit/logs`
```

- [ ] **Step 2: Run full local verification before declaring completion**

Run: `mvn test`
Expected: FAIL if any preceding tasks were skipped or only partially applied.

- [ ] **Step 3: Write minimal documentation updates**

Create `docs/本地模拟运行指南.md`:

```markdown
# 本地模拟运行指南

## 适用范围

本文档用于本地模拟模式，不依赖 Kafka、Flink、Hudi、Hive、Spark 集群。

## 启动步骤

1. `mvn test`
2. `mvn package`
3. `java -jar target/charging-behavior-analysis-1.0.0.jar`
4. 访问 `http://localhost:8080/login.html`

## 演示账号

- `admin / admin123`
- `grid / grid123`
- `pile / pile123`

## 本地模式能力

- 模拟数据自动初始化
- 生成测试数据
- 上传 CSV/JSON
- 分析与预测图表展示
- 登录、个人中心、RBAC、审计日志

## 本地模式限制

- Kafka、Flink、Hudi、Hive、Spark 状态仅作占位展示
- 深度挖掘与真实预测模型仍为演示结果
```

Append to the design spec:

```markdown
## Planning Note

The first implementation plan derived from this design covers only the simulation-first Phase 1 scope. Cluster integration, Hudi/Hive layered modeling execution, and three-node deployment verification remain planned Phase 2 work.
```

- [ ] **Step 4: Run complete fresh verification**

Run: `mvn test`
Expected: PASS with all local unit and integration tests green.

Run: `mvn -DskipTests package`
Expected: PASS with a build artifact under `target/`.

Run: `java -jar target/charging-behavior-analysis-1.0.0.jar --spring.profiles.active=local`
Expected: application starts on `http://localhost:8080`, login page loads, dashboard is reachable after login, and `/api/system/status` reports `runtimeMode=simulation`.

- [ ] **Step 5: Commit**

```bash
git add PROJECT_README.md docs/本地模拟运行指南.md docs/superpowers/specs/2026-03-26-charging-analysis-platform-design.md
git commit -m "docs: align local simulation documentation and verification"
```

## Self-Review

### Spec coverage

- local compile/test/package/startup: Task 1 and Task 6
- simulation data visibility and API alignment: Task 2
- login, RBAC, profile, and audit shell: Task 3 and Task 4
- front-end role-aware demo flow: Task 5
- local docs split from later cluster work: Task 6

### Placeholder scan

- No banned placeholder phrases are present in task steps.
- The only deferred work is explicitly called out as Phase 2 scope and removed from this plan.

### Type consistency

- `AuthSession`, `LoginRequest`, `LoginResponse`, `ProfileUpdateRequest`, `PasswordChangeRequest`, and `SystemStatusResponse` are introduced before later tasks depend on them.
- The interceptor-based RBAC flow and `Authorization: Bearer <token>` contract are used consistently across tests, controllers, and front-end code.

