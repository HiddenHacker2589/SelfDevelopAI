# SA4C Local Database Schema (`sa4c_core.db`)

**Engine:** SQLite via AndroidX Room (`version = 1`)  
**Integrity Verification:** `PRAGMA integrity_check` via `Sa4cDatabase.runIntegrityCheck()`

---

## Tables

### 1. `module_states`
Persists registered module status and user enable/disable preferences across restarts.

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `moduleId` | TEXT | PRIMARY KEY | Unique module identifier (e.g. `mod.diagnostics.core`) |
| `displayName` | TEXT | NOT NULL | Human-readable module name |
| `version` | TEXT | NOT NULL | Semantic module version |
| `category` | TEXT | NOT NULL | Functional category |
| `status` | TEXT | NOT NULL | `UNINITIALIZED`, `INITIALIZING`, `ACTIVE`, `PAUSED`, `DISABLED`, `ERROR` |
| `enabled` | INTEGER | NOT NULL | Boolean enable flag |
| `healthMessage` | TEXT | NOT NULL | Latest health probe output |
| `lastUpdatedAt` | INTEGER | NOT NULL | Epoch millis of last state transition |

### 2. `config_entries`
Stores validated Mother Engine & runtime configuration entries.

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `key` | TEXT | PRIMARY KEY | Dot-namespaced key (e.g. `engine.locale`) |
| `value` | TEXT | NOT NULL | Current persisted value |
| `valueType` | TEXT | NOT NULL | Validation schema (`BOOLEAN`, `INT(1..16)`, `ENUM(...)`) |
| `category` | TEXT | NOT NULL | Grouping (`Interface`, `Security`, `Runtime`, `Diagnostics`, `Scheduler`) |
| `description` | TEXT | NOT NULL | User-facing description |
| `isMutable` | INTEGER | NOT NULL | `0` for security-protected keys (`security.strict_permission_mode`) |
| `updatedAt` | INTEGER | NOT NULL | Epoch millis of last update |

### 3. `audit_logs`
Verifiable, append-oriented operational and security log.  
Indices: `timestamp`, `severity`, `sourceModule`.

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Monotonic log ID |
| `timestamp` | INTEGER | NOT NULL | Epoch millis |
| `severity` | TEXT | NOT NULL | `INFO`, `WARN`, `ERROR`, `SECURITY` |
| `sourceModule` | TEXT | NOT NULL | Originating module or engine component |
| `action` | TEXT | NOT NULL | Machine-readable event key |
| `details` | TEXT | NOT NULL | Structured summary of operation/result |
| `verified` | INTEGER | NOT NULL | Verification flag |

### 4. `system_tasks`
Persists Mother Engine scheduled tasks and execution durations.  
Indices: `createdAt`, `status`.

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `taskId` | TEXT | PRIMARY KEY | Generated task ID (`tsk_...`) |
| `title` | TEXT | NOT NULL | Task objective |
| `targetModuleId` | TEXT | NOT NULL | Target module |
| `priority` | TEXT | NOT NULL | `LOW`, `NORMAL`, `HIGH`, `CRITICAL` |
| `status` | TEXT | NOT NULL | `PENDING`, `RUNNING`, `COMPLETED`, `FAILED`, `CANCELLED` |
| `durationMs` | INTEGER | NOT NULL | Execution time in milliseconds |
| `resultSummary` | TEXT | NOT NULL | Verified outcome or error message |
| `createdAt` | INTEGER | NOT NULL | Creation timestamp |
| `completedAt` | INTEGER | NULLABLE | Completion timestamp |
