# SA4C — Complete Technical Architecture & Master Plan

**Version:** `0.1.0-phase1`  
**Philosophy:** Local-First • Modular • Autonomous • Adaptive • Secure • Extensible • Self-Improving  
**Core Loop:** `LEARN → REASON → REMEMBER → PLAN → EXECUTE → VERIFY → IMPROVE`

---

## 1. Complete Technical Architecture

SA4C is structured as a layered, capability-isolated ecosystem governed by the **SA4C Mother Engine** (`CoreEngineManager`), ensuring no module bypasses security or operates outside verifiable logging:

1. **Presentation Layer (`sa4c.ui`, `ui.theme`)**: Adaptive Jetpack Compose Material 3 console supporting Compact (`NavigationBar`) and Medium/Expanded (`NavigationRail`) layouts, bilingual English & Bengali (`EN`/`বাংলা`), and real-time reactive `StateFlow` telemetry.
2. **Mother Engine Core (`sa4c.core`)**:
   - `CoreEngineManager`: Bootstraps persistence, hardware inspection, security policies, and modules.
   - `IntelligenceOrchestrator`: Executes the `REQUEST → PERMISSION_CHECK → MODULE_ROUTE → EXECUTE → BUS_PUBLISH → VERIFY → AUDIT` pipeline.
   - `ModuleRegistry`: Dynamic registration, dependency checks, enable/disable/restart lifecycle, and periodic health checks.
   - `InternalCommunicationBus`: Coroutine `SharedFlow` typed event bus gated by `PermissionController`.
   - `TaskScheduler`: Priority-aware coroutine executor persisting task lifecycles to SQLite.
   - `ConfigurationManager`: Typed, validated, SQLite-persisted runtime configuration.
   - `SystemStateManager`: Real Android hardware telemetry (`ActivityManager`, `StatFs`, `BatteryManager`, `ConnectivityManager`).
   - `ContextManager`: Active session ID, bilingual locale, and offline-first mode context.
   - `ErrorManagementSystem`: Fault classification and risk-tiered recovery proposals.
3. **Security Layer (`sa4c.security`)**:
   - `PermissionController`: Least-privilege RBAC per module, immutable protection for core Mother Engine & security policies, and mandatory audit logging on every denial.
4. **Module Layer (`sa4c.modules`)**:
   - Independent `Sa4cModule` plugins (Phase 1: `DiagnosticsModule`, `ResourceMonitorModule`, `SecurityAuditModule`, `ConfigStorageModule`).
5. **Persistence Layer (`sa4c.database`)**:
   - Local SQLite via Room (`Sa4cDatabase`, versioned schema, `PRAGMA integrity_check`, DAO Flows, and Repository abstractions).

---

## 2. Technology Selection & Justification

| Concern | Selected Technology | Justification |
| :--- | :--- | :--- |
| **Language & Concurrency** | Kotlin + Coroutines/Flow | Native Android performance, structured concurrency, reactive state streams, future Kotlin Multiplatform (KMP) compatibility for desktop/iOS/web sharing. |
| **UI Framework** | Jetpack Compose + Material 3 | Declarative reactive UI, adaptive `BoxWithConstraints` responsiveness, zero XML layout overhead. |
| **Local Persistence** | Room (SQLite) + KSP | Compile-time verified SQL, zero network requirement, transactional integrity, `PRAGMA integrity_check` support, fast KSP code generation. |
| **Local AI Runtime (Phase 2)** | C++/JNI (`llama.cpp` / ONNX Runtime) | Minimal runtime footprint, quantized GGUF/ONNX execution on ARM64 NEON/Vulkan without cloud lock-in. |
| **Testing** | JUnit4 + Coroutines Test + Robolectric | Fast JVM execution of real Room SQLite, Mother Engine lifecycle, and Compose UI tests without emulator dependency. |

---

## 3. Android-Compatible Implementation Strategy & Cross-Platform Path

- **Android-First Isolation**: Android-specific APIs (`ActivityManager`, `StatFs`, `Context`, `RoomDatabase.Builder`) are encapsulated inside `SystemStateManager` and `Sa4cDatabase` factories.
- **Cross-Platform Expansion**: Core interfaces (`Sa4cModule`, `BusMessage`, `Sa4cPermission`, `OrchestrationReport`, `ErrorManagementSystem`) are pure Kotlin/Coroutines constructs ready to be extracted into a shared KMP module (`core-shared`) targeting Windows, Linux, Kali Linux, macOS, iOS, and WebAssembly/JS frontends without rewriting intelligence logic.

---

## 4. Repository Structure

```text
SA4C/
├── app/src/main/java/com/example/
│   ├── MainActivity.kt
│   ├── ui/theme/ (Color.kt, Type.kt, Theme.kt)
│   └── sa4c/
│       ├── Sa4cApplication.kt
│       ├── core/        (CoreEngineManager, IntelligenceOrchestrator, ModuleRegistry,
│       │                 InternalCommunicationBus, TaskScheduler, ConfigurationManager,
│       │                 ContextManager, SystemStateManager, ErrorManagementSystem, Sa4cModule)
│       ├── security/    (PermissionController)
│       ├── database/    (Entities, Daos, Sa4cDatabase, Repositories)
│       ├── modules/     (DiagnosticsModule, ResourceMonitorModule, SecurityAuditModule, ConfigStorageModule)
│       └── ui/          (Sa4cApp, Sa4cViewModel, CoreScreen, ModulesScreen, ConfigScreen, AuditScreen,
│                         StringsBilingual, UiComponents)
├── app/src/test/java/com/example/
│   ├── ExampleRobolectricTest.kt
│   └── Sa4cCoreEngineTest.kt
└── documentation/
    ├── ARCHITECTURE.md
    ├── DATABASE_SCHEMA.md
    ├── API_AND_MODULES.md
    └── TESTING_AND_VERSION_HISTORY.md
```

---

## 5. Core Module Dependency Map

```text
          [MainActivity / Sa4cApp / Sa4cViewModel]
                           │
                           ▼
                  [CoreEngineManager]
         ┌─────────┬───────┴────────┬──────────────┐
         ▼         ▼                ▼              ▼
[Intelligence  [Module         [Configuration  [SystemState
 Orchestrator]  Registry]       Manager]        Manager]
      │            │                │
      ├────────────┼────────────────┘
      ▼            ▼
[TaskScheduler]  [InternalCommunicationBus]
      │            │
      ▼            ▼
[ErrorManagement] [PermissionController]
      │            │
      └─────┬──────┘
            ▼
   [Repositories & Sa4cDatabase (SQLite)]
```

---

## 6. Phase-by-Phase Development Plan

1. **Phase 1 — Foundation (IMPLEMENTED)**: Android project structure, Mother Engine, Module Registry, Internal Bus, Permission Controller, Configuration Manager, Local SQLite Room DB, Hardware Telemetry, Bilingual Console UI, Unit & Robolectric Tests.
2. **Phase 2 — Local Intelligence (PLANNED)**: Native `llama.cpp` / ONNX adapter, hardware-tier quantized model loader, local bilingual English/Bengali chat, conversation context window manager.
3. **Phase 3 — Memory & Knowledge (PLANNED)**: 9-tier memory store, local PDF/TXT/DOCX/MD parser, vector embeddings & semantic search index, provenance & contradiction detection.
4. **Phase 4 — Autonomous Agents (PLANNED)**: 10 specialized agents (Research, Coding, Analysis, Planning, Learning, Testing, Docs, Monitor, Security, PM) with explicit tool gates and approval prompts.
5. **Phase 5 — Self-Learning Engine (PLANNED)**: Feedback ingestion, reliability scoring, approved dataset builder, LoRA/adapter fine-tuning orchestration, benchmark regression gate, version rollback.
6. **Phase 6 — Self-Improvement (PLANNED)**: `OBSERVE → MEASURE → PROPOSE → SANDBOX TEST → EVALUATE → DEPLOY → ROLLBACK` autonomous loop.
7. **Phase 7 — Advanced Ecosystem (PLANNED)**: Optional external provider adapters (Gemini/OpenAI), offline voice (STT/TTS), cross-platform KMP core extraction.

---

## 7. Initial Hardware & Resource Requirements

- **Minimum (Phase 1 Foundation)**: Android 7.0+ (API 24+), 1 GB RAM, 50 MB free storage, offline-capable.
- **Recommended (Phase 2 Compact Local Models)**: ARM64-v8a device, 4+ GB RAM (`STANDARD_LOCAL` tier), 2–4 GB free storage for Q4_K_M models.
- **High-Capacity (Phase 2+ / Phase 5)**: 8+ GB RAM (`HIGH_CAPACITY_LOCAL`), 8+ GB free storage.

---

## 8. First Functional Development Milestone (Completed)

`v0.1.0-phase1`: Cold-booting SA4C Mother Engine with persistent SQLite Room storage, 4 live modules (`Diagnostics`, `ResourceMonitor`, `SecurityAudit`, `ConfigStorage`), RBAC permission enforcement, real device telemetry, verifiable audit trail, bilingual English/Bengali UI, and automated JVM/Robolectric verification.
