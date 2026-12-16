# Project Execution Directives and Specifications (AGENTS.md)

This document serves as the **Execution Harness (Agent Harness)** and architectural reference for any AI agent (and software engineer) contributing to the `observability-multi-agent-mesh` repository.
Any code modification, creation, or infrastructure addition **must strictly comply** with the rules and constraints set forth below.

---

## 1. 🎯 Vision & Business Objectives

### Automated DevOps / SRE Incident Response Mesh
The goal of the project is to build an autonomous multi-agent system capable of:
1. **Detecting** production degradations or outages from simulated logs and metrics.
2. **Diagnosing** the root cause (Root Cause Analysis - RCA) by correlating stack traces and metrics via an LLM (LangChain4j with Google Gemini).
3. **Generating and testing** a source code patch on a local Git repository within an isolated execution container.
4. **Validating** the intervention with human approval (**Human-in-the-Loop - HITL**) prior to deployment.

### A2A (Agent-to-Agent Protocol) Lifecycle
The project demonstrates multi-agent orchestration via the A2A protocol and its formal state transitions:
```
[SUBMITTED] ──▶ [WORKING] ──▶ [INPUT_REQUIRED] ──▶ [COMPLETED]
     │              │                  │
     ▼              ▼                  ▼
  [FAILED]       [FAILED]          [REJECTED]
```
- **`SUBMITTED`**: Incident detected by the Sentinel agent, A2A task created and enqueued.
- **`WORKING`**: Diagnosis in progress, followed by patch generation and unit testing.
- **`INPUT_REQUIRED`**: Task suspended awaiting human validation (reviewing Git diff and test execution reports).
- **`COMPLETED`**: Patch approved by human operator, committed, and pushed/merged.
- **`REJECTED` / `FAILED`**: Human rejection or execution failure / regression detected during testing.

---

## 2. 🤖 Agent Roles and Responsibilities

The system is organized around 3 autonomous application modules and an infrastructure runtime environment:

| Agent / Module | Role & Responsibilities | Key Technologies |
| :--- | :--- | :--- |
| **`agent-sentinel`** | Ingestion & monitoring of simulated log/metric streams. Anomaly detection, initial creation and dispatch of A2A tasks (`SUBMITTED`). | Quarkus, REST Reactive, Scheduler / Event-driven |
| **`agent-diagnostic`** | Observability analysis. Querying Prometheus/Loki, semantic analysis of Java stack traces via LLM to identify the root cause (`WORKING`). | Quarkus, LangChain4j (Google Gemini), REST |
| **`agent-remediation`** | Inspection of local Git repository, patch generation, test execution inside an ephemeral sandbox container. Exposing the HITL gate (`INPUT_REQUIRED` -> `COMPLETED`). | Quarkus, LangChain4j (Google Gemini), JGit / Git CLI, Docker/Testcontainers |

---

## 3. 📁 Repository Structure & Module Organization

The repository strictly enforces a multi-module Maven layout:

```
observability-multi-agent-mesh/
├── AGENTS.md                          # Instruction harness for AI agents & developers
├── pom.xml                            # Root POM (dependency & module management)
├── infrastructure/                    # Observability stack & local environment
│   ├── docker-compose.yml             # Grafana, Loki, Prometheus, lightweight Git server
│   ├── grafana/                       # Provisioned dashboards and datasources
│   ├── prometheus/                    # Scraping configuration
│   └── mock-target-app/               # Target testbed application (experiencing outages)
├── agent-sentinel/                    # Java Quarkus module - Detection & alerting
│   ├── pom.xml
│   └── src/
├── agent-diagnostic/                  # Java Quarkus module - RCA analysis & LangChain4j (Gemini)
│   ├── pom.xml
│   └── src/
└── agent-remediation/                 # Java Quarkus module - Git patching, sandbox & HITL (Gemini)
    ├── pom.xml
    └── src/
```

---

## 4. 🏗 Hexagonal Architecture & Onion Rules (Mandatory)

Each Java module (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`) **strictly** adheres to Hexagonal Architecture (Ports & Adapters / Onion Architecture), based on the reference model [feature-flag-workshop](https://github.com/alexandre-touret/feature-flag-workshop).

### 4.1. Layering and Package Layout
For each agent under the root package `info.touret.observabilityagent.<agent>` (e.g., `info.touret.observabilityagent.sentinel`, `info.touret.observabilityagent.diagnostic`, `info.touret.observabilityagent.remediation`):

```
info.touret.observabilityagent.<agent>/
├── domain/                            # PURE BUSINESS CORE (Zero framework dependencies)
│   ├── model/                         # Entities, Value Objects, Records, Enums, Sealed interfaces
│   ├── service/                       # Domain services (business rules, invariants)
│   ├── port/
│   │   ├── inbound/                   # Inbound ports (Use Cases)
│   │   └── outbound/                  # Outbound ports (SPI: gateways, external clients, repos)
│   └── exception/                     # Pure domain exceptions and errors
├── application/                       # APPLICATION ORCHESTRATION
│   └── usecase/                       # Inbound port implementations
└── infrastructure/                    # ADAPTERS & FRAMEWORKS (Quarkus)
    ├── adapter/
    │   ├── inbound/
    │   │   ├── rest/                  # REST Endpoints (Quarkus REST / RESTEasy Reactive)
    │   │   │   ├── dto/               # HTTP DTOs (Records)
    │   │   │   └── mapper/            # MapStruct DTO <-> Domain
    │   │   └── a2a/                   # A2A event reception and task consumption
    │   └── outbound/
    │       ├── a2a/                   # Outbound HTTP / A2A client
    │       ├── llm/                   # LangChain4j adapter (Google Gemini)
    │       ├── metrics/               # Prometheus / Loki adapter
    │       ├── git/                   # Git operations adapter
    │       └── persistence/           # Panache repositories / Database if applicable
    └── configuration/                 # CDI Beans, producers, Quarkus configuration
```

### 4.2. Absolute Isolation Rules
1. **Pure Domain (`domain`)**:
   - **STRICTLY FORBIDDEN** to import: `jakarta.*`, `io.quarkus.*`, `org.hibernate.*`, `com.fasterxml.jackson.*`.
   - Permitted dependencies: Java Standard Library (`java.*`) and abstract logging (`org.slf4j.*`).
   - Zero inward or outward dependencies toward `application` or `infrastructure`.
2. **Application Layer (`application`)**:
   - Depends exclusively on `domain`.
   - **FORBIDDEN** to depend on `infrastructure`.
3. **Infrastructure Layer (`infrastructure`)**:
   - Implements outbound ports (`domain.port.outbound`) and invokes inbound ports (`domain.port.inbound`).
   - Isolates all framework mechanics (Quarkus, Panache, LangChain4j, JAX-RS, MapStruct).
4. **Domain Modeling**:
   - Use Java `record` for Value Objects and DTOs.
   - Domain entities must never be anemic: they encapsulate their validation invariants and business behaviors.
   - Model business statuses and outcomes using sealed types (`sealed interface / permits`).

---

## 5. 🛡 Automated Validation via ArchUnit

Each module **must** contain an ArchUnit architecture test verifying strict compliance with Onion/Hexagonal rules.

### ArchUnit Reference Model (`ArchitectureTest.java`)
```java
package info.touret.observabilityagent.<agent>;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;

@AnalyzeClasses(packages = {
        ArchitectureTest.APPLICATION_ROOT_PACKAGE,
        ArchitectureTest.DOMAIN_ROOT_PACKAGE,
        ArchitectureTest.INFRASTRUCTURE_ROOT_PACKAGE
}, importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureTest {

    public static final String DOMAIN_ROOT_PACKAGE = "info.touret.observabilityagent.<agent>.domain";
    public static final String APPLICATION_ROOT_PACKAGE = "info.touret.observabilityagent.<agent>.application";
    public static final String INFRASTRUCTURE_ROOT_PACKAGE = "info.touret.observabilityagent.<agent>.infrastructure";

    @ArchTest
    public static final ArchRule should_respect_onion_architecture =
            onionArchitecture()
                    .domainModels("..domain.model..")
                    .domainServices("..domain.(service|port|exception)..")
                    .applicationServices("..application..")
                    .adapter("rest", "..infrastructure.adapter.inbound.rest..")
                    .adapter("a2a", "..infrastructure.adapter.(inbound|outbound).a2a..")
                    .adapter("llm", "..infrastructure.adapter.outbound.llm..")
                    .adapter("metrics", "..infrastructure.adapter.outbound.metrics..")
                    .adapter("git", "..infrastructure.adapter.outbound.git..")
                    .adapter("persistence", "..infrastructure.adapter.outbound.persistence..")
                    .ensureAllClassesAreContainedInArchitecture();

    @ArchTest
    public static final ArchRule domain_should_not_depend_on_jakarta =
            noClasses().that().resideInAPackage(DOMAIN_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage("jakarta..");

    @ArchTest
    public static final ArchRule domain_should_have_no_external_dependency =
            classes().that().resideInAPackage(DOMAIN_ROOT_PACKAGE + "..")
                    .should().onlyAccessClassesThat()
                    .resideInAnyPackage(DOMAIN_ROOT_PACKAGE + "..", "java..", "org.slf4j..");

    @ArchTest
    public static final ArchRule application_layer_should_not_depend_on_infrastructure =
            noClasses().that().resideInAPackage(APPLICATION_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + "..");

    @ArchTest
    public static final ArchRule infrastructure_layer_should_not_depend_on_application_internals =
            noClasses().that().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage(APPLICATION_ROOT_PACKAGE + ".usecase..");
}
```

---

## 6. 🧼 Fundamental Clean Code Principles (Robert C. Martin)

Code produced by agents and software engineers must adhere to the standards of expressiveness, clarity, and maintainability defined by Robert C. Martin (Uncle Bob).

### 6.1. Meaningful Names & Ubiquitous Language
1. **Intention-Revealing Names**: The name of any variable, function, or class must immediately answer three questions: why it exists, what it does, and how it is used.
   - ❌ *Prohibited*: `t`, `res`, `diag`, `proc`, `taskData`, `incidentInfo`, `Manager`, `Helper`.
   - ✅ *Required*: `IncidentTask`, `TelemetrySnapshot`, `DiagnosticReport`, `SandboxTestResult`.
2. **Ubiquitous Language (DDD)**: Use the precise vocabulary of the business domain and the A2A protocol. Never introduce vague technical jargon in the domain (`TaskDTO` in the domain is a design flaw; use `IncidentTask`).
3. **Action-Oriented Verbs for Methods**:
   - Commands and actions: `diagnose()`, `executeSandbox()`, `dispatchToRemediation()`, `approve()`, `reject()`.
   - Boolean predicates phrased as clear assertions: `isApproved()`, `hasFailed()`, `canTransitionTo(targetStatus)`, `requiresHumanApproval()`.
4. **Searchable and Pronounceable**: Never invent cryptic abbreviations (`cId`, `errLt`). All names must be easily searchable across the IDE.

### 6.2. Small Functions & Single Responsibility Principle (SRP)
1. **Brevity**: Methods must be concise (ideally fewer than 15 to 20 lines). Any method exceeding this limit is likely orchestrating too many distinct concepts.
2. **Do ONE Thing**: A method must perform exactly one logical task and do it completely.
3. **Single Level of Abstraction Principle (SLAP)**:
   - All statements within a given method must operate at the same conceptual level of abstraction.
   - Never mix high-level use-case orchestration with low-level string regex parsing, JSON manipulation, or array indexing.
   ```java
   // ❌ Bad: Mixing high-level orchestration with low-level string parsing
   public IncidentTask diagnose(IncidentTask task) {
       saveTask(task);
       String error = task.payload().rawLogs();
       int line = Integer.parseInt(error.substring(error.indexOf(":") + 1, error.indexOf("]"))); // low-level abstraction leakage
       DiagnosticReport report = diagnosticLlmPort.analyzeRootCause(task.payload());
       ...
   }

   // ✅ Recommended: SLAP respected, each step delegates at the right level of abstraction
   public IncidentTask diagnose(IncidentTask incomingTask) {
       saveTask(incomingTask);
       DiagnosticReport report = analyzeTelemetry(incomingTask.payload());
       IncidentTask diagnosedTask = incomingTask.withDiagnosis(report);
       saveTask(diagnosedTask);
       dispatchTask(diagnosedTask);
       return diagnosedTask;
   }
   ```

### 6.3. Zero Flag Arguments & Command Query Separation (CQS)
1. **Eliminate Flag Arguments**:
   - Passing a boolean parameter to a method explicitly indicates that the method does two different things depending on the flag's value.
   - ❌ *Prohibited*: `taskService.completeTask(taskId, true /* isApproved */);`
   - ✅ *Required*: `taskService.approveTask(taskId);` and `taskService.rejectTask(taskId, reason);`.
2. **Reduced Arity (Parameter Count)**:
   - Ideal: 0 arguments (niladic) or 1 argument (monadic).
   - Acceptable: 2 arguments (dyadic).
   - Maximum allowed: 3 arguments (triadic).
   - Beyond 3 arguments: encapsulate parameters into a typed context `record` or Parameter Object.
3. **Command Query Separation (CQS)**:
   - A method must be either a **Command** (mutating state or executing an action, returning `void` or a new immutable instance) or a **Query** (returning data, idempotent, with no observable side effects).
   - Never design a method that alters state while implicitly returning a hidden payload.

### 6.4. Guard Clauses & Eliminating Nesting (Fail-Fast & Return Early)
1. **Guard Clauses**:
   - Validate preconditions, invariants, and edge cases immediately at the beginning of the method.
   - Throw an exception or return early when validation fails.
2. **Left-Aligned Nominal Path (Happy Path Left-Aligned)**:
   - Eliminate the "Pyramid of Doom" anti-pattern (deeply nested `if / else / if / else`).
   - The nominal execution path must remain left-aligned and unencumbered by nested `else` branches.
   ```java
   // ❌ Bad: Nested pyramid of doom with redundant else blocks
   public void validateTransition(TaskStatus current, TaskStatus target) {
       if (current != null) {
           if (target != null) {
               if (current.canTransitionTo(target)) {
                   // Buried business logic
               } else {
                   throw new IllegalStateException("Invalid transition");
               }
           } else {
               throw new IllegalArgumentException("Target cannot be null");
           }
       }
   }

   // ✅ Recommended: Fail-fast guard clauses, clear nominal path
   public void validateTransition(TaskStatus current, TaskStatus target) {
       Objects.requireNonNull(current, "current status must not be null");
       Objects.requireNonNull(target, "target status must not be null");

       if (!current.canTransitionTo(target)) {
           throw new InvalidTaskStateException(current, target);
       }
   }
   ```

### 6.5. Law of Demeter & "Tell, Don't Ask"
1. **Law of Demeter (Principle of Least Knowledge)**:
   - An object must only communicate with its immediate collaborators: "Do not talk to strangers".
   - ❌ *Prohibited*: `task.getPayload().getMetricsSnapshot().getP99LatencyMs();`
   - ✅ *Required*: `task.isLatencyDegraded();` or encapsulate metric extraction within the `TelemetrySnapshot` Value Object.
2. **Tell, Don't Ask**:
   - Instead of extracting an object's internal state through chains of getters to make decisions on its behalf, tell the object to perform the action or evaluate its invariant directly.

### 6.6. Clean Error Handling and Exceptions
1. **Never Return or Pass `null` ("Don't return Null, Don't pass Null")**:
   - The use of `null` is the leading cause of production crashes.
   - Never return `null`: return `Optional<T>` for an optional singular entity, or an empty collection (`List.of()`, `Set.of()`).
   - Never pass `null` as a parameter: design overloaded methods or explicit constructors.
2. **Contextualized Unchecked Domain Exceptions**:
   - Use domain-specific exceptions (`DiagnosisException`, `RemediationException`, `InvalidTaskStateException`) extending `RuntimeException`.
   - Provide informative messages including relevant entity identifiers (`taskId`, `incidentId`).
   - Systematically preserve the root cause (`super(message, cause)`).
3. **Isolate Error Handling**:
   - `try / catch` blocks obscure the readability of the nominal business flow. Extract `try / catch` blocks into dedicated error-handling helper methods (`handleFailure(...)`) or infrastructure adapters.

### 6.7. Boy Scout Rule & Self-Documenting Code
1. **Code is the Primary Documentation**:
   - If a comment is needed to explain "what the code does", the code is not clear enough. Refactor names and extract explicit methods first.
   - Comments are permitted only to explain the **Why** (non-obvious constraints, references to RFCs or external protocols, rationale behind an optimization).
2. **Zero Dead Code**: Delete commented-out code, unused imports, and obsolete methods immediately. Git preserves history.
3. **The Boy Scout Rule**: "Always leave the code cleaner than you found it." Every commit is an opportunity to simplify, strongly type, and reduce technical debt.

### 6.8. Clean Code Javadoc & Comments: Zero Noise, Maximum Value
1. **Code First**:
   - Clean, intention-revealing code organized into small methods is self-documenting.
   - Never use Javadoc to compensate for obscure code or poor naming: rewrite the code first.
2. **Eliminate Noise & Paraphrased Javadoc**:
   - ❌ *Prohibited*: Javadoc comments that merely repeat method or parameter names. They clutter the screen and quickly become outdated.
   ```java
   // ❌ Bad: Noisy, redundant Javadoc with zero added value
   /**
    * Sets the status.
    * @param status the status
    */
   void setStatus(TaskStatus status);
   ```
3. **High-Value Scenarios for Javadoc**:
   - **Explaining Intent ("Why")**: Documenting algorithmic choices, heuristics, or non-obvious business rules.
   - **Warning Callers of Side Effects & Costs**: Informing callers about expensive synchronous remote calls (e.g., LLM latency), concurrency locks, or irreversible state transitions.
   - **Invariants Beyond Type Systems**: Documenting format constraints, ordering requirements, or numeric range invariants.
4. **No Ceremony on Private or Trivial Members**:
   - Strictly prohibit ceremonial Javadoc on private methods, record accessors, or trivial getters. If a private method requires a lengthy paragraph to understand, refactor the method.

---

## 7. 📘 Effective Java Best Practices (Joshua Bloch)

Recommendations from **Effective Java (3rd Edition)** strictly apply across all project modules, adapted to the modern features of **Java 25**.

### 7.1. Creating and Destroying Objects (Items 1, 2, 5, 9)
1. **Static Factory Methods Instead of Multiple Constructors (Item 1)**:
   - Prefer named static factory methods to make instantiation intent unambiguous.
   - Examples: `TaskId.from(UUID)`, `TaskId.fromString(String)`, `IncidentTask.submitted(TaskId, TelemetrySnapshot)`, `SandboxTestResult.passed(long durationMs)`.
2. **Compact Constructors & Records for Complex Data (Item 2)**:
   - Leverage compact constructors in `record` to validate invariants upon creation.
   - For complex configuration objects, use the Builder pattern or functional copy methods (`withDiagnosis(...)`, `withStatus(...)`).
3. **Constructor Dependency Injection (Item 5)**:
   - Never instantiate business or infrastructure dependencies directly using `new`.
   - Use constructor injection via Quarkus ArC. Injected fields must be `private final`.
4. **Systematic Try-with-Resources (Item 9)**:
   - Always use `try-with-resources` for any resource implementing `AutoCloseable` (I/O streams, JGit contexts, Testcontainers, Docker clients).
   - ❌ *Prohibited*: Archaic `try-finally` blocks that risk suppressing secondary exceptions.

### 7.2. Methods Common to All Objects (Items 10, 11, 12)
1. **Strict Adherence to `equals` and `hashCode` Contracts (Items 10 & 11)**:
   - **Value Objects**: Model them as Java `record`, which natively guarantees value-based `equals` and `hashCode` across all components.
   - **Domain Entities**: Equality is evaluated **strictly** on the unique business identifier (`TaskId`), never on mutable fields or timestamps.
2. **Expressive and Safe `toString` Implementations (Item 12)**:
   - Provide a clear, human-readable string representation for structured logging and debugging.
   - **Security Mandate**: **Never** expose secrets, API keys, ADC credentials, or sensitive data in `toString()`.

### 7.3. Classes and Interfaces Design (Items 15, 17, 18, 19, 20, 23)
1. **Minimize Accessibility of Members and Classes (Item 15)**:
   - Restrict visibility to the minimum required. Default to *package-private* (`default`) visibility for internal package helpers, MapStruct mappers, and internal adapters.
   - Only inbound/outbound ports and exposed DTOs should be declared `public`.
2. **Minimize Mutability: Immutability by Default (Item 17)**:
   - All domain objects must be strictly immutable (`record` and `final` fields).
   - Any state change returns a fresh instance (`IncidentTask.withStatus(...)`).
   - Wrap collections in unmodifiable copies (`List.copyOf()`, `Set.of()`, `Collections.unmodifiableMap()`).
3. **Favor Composition over Inheritance (Item 18)**:
   - Avoid deep concrete class inheritance hierarchies.
   - Compose behaviors by injecting ports and interfaces.
4. **Design and Document for Inheritance or Prohibit It (Item 19)**:
   - All concrete service and adapter classes must be declared `final` to prohibit unintended subclassing.
5. **Prefer Interfaces to Abstract Classes (Item 20)**:
   - All inbound (`domain.port.inbound`) and outbound (`domain.port.outbound`) ports must be pure interfaces.
6. **Prefer Sealed Hierarchies to Tagged Classes (Item 23)**:
   - Prohibit classes with discriminant enum fields accompanied by `if / else` branching.
   - Model states, events, and variants using `sealed interface` and `record` permits (`TaskStatus`, `ApprovalDecision`).

### 7.4. Strong Typing vs. Primitive Obsession (Items 60, 62)
1. **Avoid Primitive Obsession (Item 62)**:
   - Never use raw `String`, `UUID`, or `long` primitives to represent domain concepts.
   - Encapsulate every core concept into a dedicated Value Object:
     ```java
     public record TaskId(UUID value) {
         public TaskId {
             Objects.requireNonNull(value, "value must not be null");
         }
         public static TaskId generate() {
             return new TaskId(UUID.randomUUID());
         }
         public static TaskId fromString(String raw) {
             return new TaskId(UUID.fromString(raw));
         }
     }
     ```
   - Eliminates argument inversion bugs at compile time: `execute(TaskId taskId, IncidentId incidentId)` vs `execute(String taskId, String incidentId)`.
2. **Avoid `float` and `double` When Exact Values Are Required (Item 60)**:
   - For financial amounts, strict durations, or precise metrics requiring zero binary rounding error, use `BigDecimal` or discrete integer units (e.g., `long durationMs`).

### 7.5. Robust Methods, Collections & Optionals (Items 49, 50, 51, 54, 55)
1. **Check Parameters for Validity Immediately (Item 49)**:
   - Validate all arguments at the entry point of methods or in compact record constructors using `Objects.requireNonNull(arg, "message")`.
   - Validate numeric invariants (e.g., error rate between `0.0` and `1.0`, network port > 0).
2. **Make Defensive Copies (Item 50)**:
   - When receiving mutable collections, make an unmodifiable copy (`List.copyOf(items)`).
   - When returning an internal collection, return an unmodifiable view or copy to preserve domain immutability.
3. **Design Method Signatures Carefully (Item 51)**:
   - Prefer interface types over implementation types in parameters (`List<T>`, `Set<T>`, `Map<K, V>` rather than `ArrayList` or `HashMap` - Item 64).
   - Avoid long parameter lists (use a command record or parameter object).
4. **Return Empty Collections Instead of `null` (Item 54)**:
   - **Never** return `null` to denote an empty list, set, or map.
   - Systematically return `List.of()`, `Set.of()`, or `Map.of()`.
5. **Use `Optional` Judiciously (Item 55)**:
   - `Optional<T>` is strictly reserved as a return type to indicate that a result may legitimately be absent (`findTaskById(TaskId id)`).
   - ❌ **FORBIDDEN**: Never return `Optional<List<T>>` (return an empty list).
   - ❌ **FORBIDDEN**: Never pass an `Optional` as a method parameter (use method overloading).
   - ❌ **FORBIDDEN**: Never store collections of Optionals (`List<Optional<T>>`).

### 7.6. Lambdas, Streams & Modern Concurrency (Items 42, 43, 45, 69, 78)
1. **Prefer Method References to Lambdas (Item 43)**:
   - Prefer `IncidentTask::taskId` over `t -> t.taskId()`.
   - Prefer `Objects::nonNull` over `x -> x != null`.
2. **Use Streams Judiciously (Item 45)**:
   - Use Streams when they make data transformation clearer and more declarative.
   - Do not force 30-line inscrutable stream pipelines: if an explicit `for` loop is clearer to read and debug, prefer the loop (KISS).
   - Keep stream pipelines side-effect free: do not mutate external state within `.forEach()` or `.map()`.
3. **Use Exceptions Only for Exceptional Conditions (Item 69)**:
   - Never use exceptions for normal control flow (e.g., breaking out of a loop).
4. **Thread-Safe Concurrency & Virtual Threads (Loom - Item 78)**:
   - Secure in-memory shared state with proven thread-safe data structures (`ConcurrentHashMap`, `AtomicReference`, `CopyOnWriteArrayList`).
   - **Virtual Threads (Java 25 Loom)**: Avoid long `synchronized` blocks that trigger *thread pinning*. Prefer `ReentrantLock` or non-blocking primitives.

### 7.7. Golden Rule of Javadoc (Effective Java Item 56)
Joshua Bloch states in Item 56: **"Write doc comments for all exposed API elements"**. This rule applies to all publicly visible components within the domain and hexagonal architecture.

1. **Mandatory Scope**:
   - Systematically document every port interface (`domain.port.inbound.*` and `domain.port.outbound.*`), public use case, domain entity/record, REST resource, and A2A contract schema.
2. **Client-Provider Contract Structure**:
   - The Javadoc of a method must describe its **contract**: what it requires (preconditions), what it guarantees (postconditions), and its observable side effects.
   - **Concise Summary Fragment**: The first sentence must clearly summarize the element's purpose (active verb in the present tense for a method, noun phrase for a class or interface).
3. **Comprehensive Tag Specifications (`@param`, `@return`, `@throws`)**:
   - `@param`: Document every parameter, explaining its semantic role and constraints (e.g., expected format, non-nullability).
   - `@param <T>`: Document generic type parameters.
   - `@return`: Clearly explain the returned value, including states where `Optional.empty()` or an empty collection is returned.
   - `@throws`: Document **ALL exceptions**, including unchecked domain exceptions (`RuntimeException`, `DiagnosisException`, `InvalidTaskStateException`), specifying the exact trigger condition.
4. **Documenting Records & Compact Constructors (Java 25)**:
   - Document `record` components directly in the record header using `@param <component>` tags.
5. **Thread Safety Declaration**:
   - Explicitly declare the thread-safety level of each class: *Immutable* (default for records), *Unconditionally thread-safe* (stateless services with `ConcurrentHashMap`), or *Not thread-safe*.
6. **Modern Tags (`{@code}`, `{@link}`, `{@snippet}`)**:
   - Use `{@code ...}` to format literals, nulls, and types (e.g., `{@code null}`, `{@code TaskStatus.Working}`).
   - Use `{@link ...}` to cross-reference related domain types.
   - Prefer `{@snippet ...}` for multi-line code examples.

```java
/**
 * Orchestrates root cause analysis (RCA) for a telemetry incident.
 * <p>
 * This implementation invokes the LLM model to correlate stack traces and metrics,
 * updates the task status, and automatically dispatches it to the remediation agent.
 * </p>
 * <p>This service is unconditionally thread-safe.</p>
 *
 * @param incomingTask the A2A task in {@link TaskStatus.Submitted} status containing telemetry
 * @return the incident task enriched with the diagnostic report and transitioned to {@link TaskStatus.Working}
 * @throws NullPointerException if {@code incomingTask} is {@code null}
 * @throws InvalidTaskStateException if the status of {@code incomingTask} is not {@link TaskStatus.Submitted}
 * @throws DiagnosisException if analysis by the AI model fails unrecoverably
 */
IncidentTask diagnose(IncidentTask incomingTask);
```

---

## 8. ☕ Technical Standards: Java 25 & Frameworks

### 8.1. Java 25 & Modern Primitives
1. **Records & Immutability**: Use `record` by default for all Value Objects, REST DTOs, A2A messages, and execution contexts.
2. **Exhaustive Pattern Matching**: Systematically apply pattern matching (`switch` expression on `sealed interface` with no redundant `default`, and `instanceof` pattern binding).
3. **Sealed Types**: Model A2A statuses (`TaskStatus`), approval decisions, and operational results (`Result<T, E>`).
4. **Virtual Threads (Loom)**: For any blocking I/O operation in REST adapters or A2A clients, leverage `@RunOnVirtualThread`.
5. **Unnamed Variables**: Use `_` for intentionally ignored loop variables or caught exceptions.

### 8.2. Quarkus & Frameworks
1. **Dependency Injection (ArC)**:
   - Injection is **strictly constructor-based** (never use `@Inject` on private fields).
   - `@ApplicationScoped` for stateless domain services and adapters.
2. **Object Mapping (MapStruct)**:
   - Configuration `componentModel = "jakarta-cdi"`.
   - Never mix models from different architectural layers:
     - `REST DTO` <── MapStruct ──> `Domain Model`
     - `Domain Model` <── MapStruct ──> `Persistence Entity / HTTP Client DTO`
3. **HTTP Error Handling**:
   - Use `quarkus-resteasy-problem` to return standard RFC-7807 (Problem Details) responses.
   - Map domain exceptions to appropriate HTTP status codes in the REST adapter (e.g., 404 for task not found, 409 for status conflict, 422 for domain invalidity).
4. **API-First & OpenAPI Generator (Contract-Driven REST)**:
   - **Contract Specification**: All exposed REST endpoints must be defined first in a standalone OpenAPI 3.0 specification (`src/main/resources/openapi/<module>-api.yaml`).
   - **Build-Time Generation**: Inbound JAX-RS interfaces and DTOs are generated at build time using `openapi-generator-maven-plugin` (`jaxrs-spec` generator with `quarkus` library).
   - **Clean Inbound Adapters**: Resource classes implement the generated API interfaces. Direct JAX-RS annotations (`@Path`, `@GET`, `@POST`, `@Consumes`, `@Produces`, etc.) **must not** appear on implementation classes or methods; all routing and HTTP declarations reside strictly on the generated interface.
   - **REST Client Generation (`@RestClient`)**: Outbound HTTP communication between agents must use generated REST client interfaces injected with `@RestClient` into outbound adapters (e.g. `A2aRemediationClientAdapter`), replacing raw `HttpClient` and manual JSON serialization. Reference: [api-first-workshop](https://github.com/alexandre-touret/api-first-workshop).

### 8.3. LLM Integration: LangChain4j & Google Gemini
1. **Quarkus Extension & Google Cloud Authentication**:
   - Official dependency: `io.quarkiverse.langchain4j:quarkus-langchain4j-vertex-ai-gemini` (managed via Quarkiverse LangChain4j BOM).
   - **Authentication Prior to Startup**: Authentication via Google Cloud Application Default Credentials (ADC) must be performed prior to agent startup using `gcloud auth application-default login` (or `gcloud auth application login`), eliminating static API keys.
2. **Strict Hexagonal Encapsulation**:
   - **`@RegisterAiService` Declaration**: AI service interfaces (e.g., `GeminiDiagnosticAiService`, `GeminiRemediationAiService`) are declared **exclusively** within `infrastructure.adapter.outbound.llm`.
   - **Outbound Adapter**: A CDI class (e.g., `GeminiDiagnosticAdapter`, `GeminiRemediationAdapter`) injects the AI service and implements the domain outbound port (`domain.port.outbound.DiagnosticLlmPort`, `domain.port.outbound.RemediationLlmPort`).
   - **Model Separation**: The LLM adapter converts between LangChain4j responses / structured JSON DTOs and immutable domain `record` instances (`domain.model`).
   - **Zero Domain Leakage**: No LangChain4j annotation (`@RegisterAiService`, `@SystemMessage`, `@UserMessage`, `@Description`) may cross into the domain layer.
3. **Standard Configuration (`application.properties`)**:
   ```properties
   # Google Gemini Vertex AI configuration via Quarkus LangChain4j (authenticated via gcloud auth ADC)
   quarkus.langchain4j.vertexai.gemini.project-id=${GCP_PROJECT_ID:dummy-project}
   quarkus.langchain4j.vertexai.gemini.location=${GCP_LOCATION:us-central1}
   quarkus.langchain4j.vertexai.gemini.chat-model.model-id=gemini-2.5-flash
   quarkus.langchain4j.vertexai.gemini.chat-model.temperature=0.0
   quarkus.langchain4j.vertexai.gemini.chat-model.max-output-tokens=4096
   quarkus.langchain4j.log-requests=false
   quarkus.langchain4j.log-responses=false
   ```
4. **Determinism & Structured Outputs**:
   - Temperature fixed at `0.0` to maximize reproducibility and precision for Root Cause Analysis (RCA) and patch generation.
   - Use dedicated infrastructure DTOs / Records for structured JSON outputs before mapping into domain models.
5. **Resilience & Quota Management**:
   - Wrap outbound adapter invocations with MicroProfile Fault Tolerance (`@Retry`, `@Timeout`, `@CircuitBreaker`) to handle rate limits (HTTP 429) or transient Gemini API latency.

---

## 9. 🧪 Testing Strategy & F.I.R.S.T Principles

Automated tests guarantee system autonomy, prevent regressions, and ensure code durability.

### 9.1. F.I.R.S.T Principles (Clean Testing)
Every test suite must adhere to the F.I.R.S.T principles:
- **Fast**: Domain unit tests must execute in under **10 milliseconds**. No Quarkus context may be started for testing pure domain logic.
- **Independent**: Each test is completely autonomous. No shared state, no forced execution order. A failing test must not cascade into others.
- **Repeatable**: Tests run identically on local developer machines, inside Docker containers, or on CI runners without depending on external network access.
- **Self-Validating**: The test outcome is strictly binary (Pass or Fail). No manual log inspection is required.
- **Timely (TDD)**: Domain tests are written before or in immediate lockstep with production code.

### 9.2. AAA Structure (Arrange - Act - Assert) & Expressive BDD Naming
1. **Visible AAA Separation**: Every test method must clearly delineate its three phases:
   ```java
   @Test
   void should_transition_to_failed_when_llm_analysis_throws_exception() {
       // Arrange (Given)
       PerformDiagnosisUseCaseImpl useCase = new PerformDiagnosisUseCaseImpl(
               telemetry -> { throw new DiagnosisException("Quota exceeded"); },
               ignored -> {}
       );
       IncidentTask incomingTask = createSampleTask();

       // Act (When)
       IncidentTask resultTask = useCase.diagnose(incomingTask);

       // Assert (Then)
       assertThat(resultTask.status()).isInstanceOf(TaskStatus.Failed.class);
       assertThat(((TaskStatus.Failed) resultTask.status()).errorLog()).contains("Quota exceeded");
       assertThat(resultTask.diagnosis()).isEmpty();
   }
   ```
2. **Expressive BDD Naming**:
   - Required naming pattern: `should_<expected_behavior>_when_<context_or_trigger>()` (or `shouldDiagnoseIncidentAndTransitionToWorking()`).
   - The test name must document the business rule without requiring the reader to inspect its body.
3. **Single Concept per Test**:
   - Test a single business rule or scenario per test method to pinpoint regression causes immediately.

### 9.3. Test Levels in Hexagonal Architecture
1. **Domain Unit Tests (`*Test.java`)**:
   - JUnit 5 and AssertJ.
   - Pure in-memory instantiation (standard Java), zero Quarkus framework overhead.
   - Lightweight mocking of outbound ports using lambdas or simple stubs.
2. **Architecture Tests (`ArchitectureTest.java`)**:
   - Executed with ArchUnit JUnit 5 on every build (`mvn test -Dtest=ArchitectureTest`).
   - 0 violations tolerated.
3. **Adapter Integration Tests (`*IT.java` or `@QuarkusTest`)**:
   - REST API testing via `RestAssured`.
   - Utilization of Quarkus Dev Services (WireMock, test containers).
   - Targeted mocking of outbound ports via `@InjectMock` only if the externality cannot be provisioned locally.

---

## 10. 🚦 A2A Protocol (Agent-to-Agent Exchange Specification)

### A2A Task Contract
All inter-agent interactions comply with the following JSON schema:

```json
{
  "taskId": "task-uuid-v4",
  "sourceAgent": "agent-sentinel",
  "targetAgent": "agent-diagnostic",
  "status": "SUBMITTED",
  "createdAt": "2026-11-26T10:00:00Z",
  "updatedAt": "2026-11-26T10:00:00Z",
  "payload": {
    "incidentId": "INC-8492",
    "service": "billing-service",
    "symptoms": ["HTTP 500 spike", "NullPointerException in PaymentProcessor.java:42"],
    "metricsSnapshot": {
      "errorRate": 0.42,
      "p99LatencyMs": 1850
    }
  },
  "diagnosis": null,
  "remediation": null,
  "humanApproval": null
}
```

### Transition to `INPUT_REQUIRED` and HITL Validation
When a patch is generated and passes unit testing within the sandbox container, `agent-remediation` transitions the task to `INPUT_REQUIRED`:

```json
{
  "taskId": "task-uuid-v4",
  "status": "INPUT_REQUIRED",
  "remediation": {
    "gitBranch": "fix/INC-8492-null-check-payment",
    "diff": "--- a/PaymentProcessor.java\n+++ b/PaymentProcessor.java\n@@ -42,1 +42,3 @@\n- return account.getBalance();\n+ if (account == null) throw new InvalidAccountException();\n+ return account.getBalance();",
    "testResults": {
      "testsRun": 14,
      "failures": 0,
      "errors": 0,
      "executionTimeMs": 320
    }
  },
  "humanApproval": {
    "required": true,
    "actionsAllowed": ["APPROVE", "REJECT"],
    "promptMessage": "Review the patch for INC-8492. Do you approve deployment?"
  }
}
```

---

## 11. 📋 Execution Directives for AI Agents (Agent Harness Directives)

When an AI agent receives a development instruction on this repository, it must follow this execution lifecycle:

### Step-by-Step Workflow Protocol
1. **Preliminary Analysis & Design**:
   - Inspect the existing structure and confirm the target module adheres to hexagonal package layout.
   - Identify Ubiquitous Language terms and relevant Value Objects (avoid primitive obsession).
2. **TDD (Test-Driven Development) & F.I.R.S.T**:
   - First, write the domain unit test following the AAA structure.
   - Implement pure domain logic in `domain` (immutable records, sealed types, compact validation).
   - Implement the use case in `application`.
   - Create or update the adapter in `infrastructure`.
3. **Architecture Verification & Compilation**:
   - Run the test suite and specifically ArchUnit:
     ```bash
     mvn clean test
     ```
   - Immediately fix any package violation or unauthorized dependency before proceeding.
4. **Clean Code & Effective Java Quality Review**:
   - Verify zero framework leakage in `domain` (no Jakarta, Quarkus, or Jackson imports).
   - Verify strict immutability and exhaustive pattern matching on sealed types.
   - Verify no `null` is returned or accepted without guard clauses.
   - Verify absence of flag arguments, respect of SLAP, and proper Javadoc contracts.

### 🚫 Strictly Forbidden Anti-Patterns
- ❌ **Noise Javadoc & Paraphrasing**: Writing redundant Javadoc that simply repeats method or field names without added value, or cluttering private methods with trivial comments.
- ❌ **Undocumented Public Contract**: Exposing domain ports or public API methods without Javadoc specifying the contract, preconditions, and thrown exceptions (`@throws`).
- ❌ **Null Passing & Returning**: Returning `null` or accepting `null` as a valid argument. Return `Optional<T>` or empty collections.
- ❌ **Primitive Obsession**: Using raw `String` or `long` for core domain concepts (`taskId`, `branch`, `incidentId`). Always encapsulate within Value Objects (`record`).
- ❌ **Flag Arguments**: Passing boolean parameters that alter internal method execution logic.
- ❌ **Swallowing Exceptions**: Empty `catch` blocks or simply logging `printStackTrace()`. Always rethrow a domain exception or formally record the failure state in the task.
- ❌ **Optional Abuse**: Returning `Optional<List<T>>` or declaring method parameters of type `Optional`.
- ❌ **Domain Leakage**: Using Jackson (`@JsonProperty`), JPA (`@Entity`), or Jakarta (`@Inject`) annotations in the `domain` layer.
- ❌ **LLM / LangChain4j Leakage**: Using LangChain4j annotations/types (`@RegisterAiService`, `@SystemMessage`, `@UserMessage`, `@Description`) or Gemini SDK classes in `domain` or `application`. LLM access is an infrastructure detail encapsulated behind outbound ports (`domain.port.outbound`).
- ❌ **Package Root Inconsistency**: Declaring classes outside the root package `info.touret.observabilityagent.<agent>`.
- ❌ **Smart Controllers**: Placing calculation, complex validation, or business decision logic inside REST controllers. All workflows must pass through a Use Case.
- ❌ **Manual REST Annotations on Adapters**: Adding direct `@Path`, `@GET`, `@POST`, `@Consumes`, or `@Produces` annotations to resource implementation classes instead of implementing the OpenAPI-generated JAX-RS interface.
- ❌ **Raw HttpClient / String Concat for Inter-Agent REST**: Using `java.net.http.HttpClient` with manual JSON string concatenation instead of a type-safe `@RestClient` interface generated from the target OpenAPI contract.
- ❌ **Anemic Domain**: Creating entities that are mere bags of mutable getters/setters without invariants or behavior.
- ❌ **Bypassing ArchUnit**: Disabling (`@Disabled`), deleting, or relaxing an ArchUnit rule without explicit user instruction.
- ❌ **Field Injection**: Using `@Inject` on private fields. Constructor injection is mandatory.
- ❌ **Bypassing `INPUT_REQUIRED`**: Deploying or merging a patch without going through the formal human approval gate.
- ❌ **Over-Engineering & Hidden Side Effects**: Convoluted Stream pipelines that mutate external state inside `forEach`.

---

## 12. ✅ Definition of Done (DoD)

Any task performed by an AI agent is considered complete only if:
- [ ] The code compiles cleanly with **Java 25** with no blocking warnings (`mvn clean test-compile`).
- [ ] The root package strictly follows `info.touret.observabilityagent.<agent>`.
- [ ] **ArchUnit** rules pass with **0 violations**.
- [ ] Tests adhere to **F.I.R.S.T** principles and the **AAA** pattern with expressive BDD naming (`should_..._when_...`).
- [ ] Domain unit tests execute in under **10ms** (without starting Quarkus).
- [ ] **Clean Code** principles are applied (concise functions, single responsibility, no flag arguments, guard clauses, SLAP, Law of Demeter, zero noisy Javadoc).
- [ ] **Effective Java** rules are respected (immutability by default, sealed types, no primitive obsession, zero `null` returned/passed, proper `Optional` usage, compact constructors with `requireNonNull`, static factory methods).
- [ ] Public API elements and domain ports include **Effective Java (Item 56) compliant Javadoc** describing contract, preconditions, `@throws`, and thread safety.
- [ ] LLM integrations (LangChain4j & Google Gemini) are isolated in `infrastructure.adapter.outbound.llm` behind outbound ports.
- [ ] Exposed REST endpoints are declared in OpenAPI specifications, with resources implementing generated JAX-RS interfaces without manual REST annotations.
- [ ] Outbound REST communications between agents utilize `@RestClient` interfaces.
- [ ] **MapStruct** mappers are generated and tested.
- [ ] DTOs and A2A state models are documented and strongly typed with `record` / `sealed types`.
- [ ] No prohibited external dependencies exist in `domain`.
