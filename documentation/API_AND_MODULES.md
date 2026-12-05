# SA4C Internal APIs & Module Contracts

## 1. `Sa4cModule` Interface (`com.example.sa4c.core.Sa4cModule`)

Every SA4C capability module implements:
- `val descriptor: ModuleDescriptor`: Declares `id`, `name`, `version`, `category`, `requiredPermissions`, `dependencies`, and `isCritical`.
- `suspend fun initialize(context: ModuleRuntimeContext): Boolean`: Boots module with bus, config, telemetry, and context handles.
- `suspend fun execute(request: ModuleExecutionRequest): ModuleExecutionResult`: Runs bounded commands inside module scope.
- `suspend fun healthCheck(): ModuleHealthReport`: Probes live module/resource health.
- `suspend fun shutdown()`: Releases resources cleanly on disable or shutdown.

## 2. `InternalCommunicationBus` (`com.example.sa4c.core.InternalCommunicationBus`)

- Typed topics (`BusTopic`): `ENGINE_LIFECYCLE`, `MODULE_STATE`, `CONFIG_CHANGED`, `DIAGNOSTIC_REPORT`, `SECURITY_ALERT`, `TASK_EVENT`, `LOOPBACK_PING`.
- Every `publish(BusMessage)` call must pass `PermissionController.checkAndAudit(sourceModuleId, Sa4cPermission.PUBLISH_EVENTS)`.
- Unauthorized publish attempts are rejected, counted in `BusMetrics.totalRejected`, and logged as `SECURITY` events.

## 3. `PermissionController` (`com.example.sa4c.security.PermissionController`)

- Permissions (`Sa4cPermission`): `READ_CONFIG`, `WRITE_CONFIG`, `READ_DATABASE`, `WRITE_DATABASE`, `PUBLISH_EVENTS`, `EXECUTE_DIAGNOSTICS`, `MANAGE_MODULES`, `EXPORT_DATA`.
- Core Mother Engine and critical modules (`isCoreImmutable = true`) cannot have their security policies weakened or modules disabled at runtime.

## 4. `IntelligenceOrchestrator` (`com.example.sa4c.core.IntelligenceOrchestrator`)

Executes commands in 5 deterministic stages:
1. Validate caller permission via `PermissionController`.
2. Verify target module is registered, enabled, and `ACTIVE`.
3. Execute bounded `ModuleExecutionRequest` inside `TaskScheduler`.
4. Emit `BusTopic.TASK_EVENT` onto `InternalCommunicationBus`.
5. Persist verifiable `OrchestrationReport` and `AuditLogEntity`.
