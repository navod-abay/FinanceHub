# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository layout

Monorepo for a personal finance tracker:
- `mobile/` — Kotlin/Jetpack Compose Android app (Gradle, `:app` module only). Offline-first and **client-authoritative**.
- `server/` — Python FastAPI + SQLAlchemy + PostgreSQL sync backend (backup/cross-device store, not the source of truth).
- `docs/SYNC_OPERATION.md` — authoritative spec for the sync protocol. Read this before touching anything in `mobile/.../sync/` or `server/app/services/atomic_sync_service.py`.
- `Analysis/` — throwaway notebooks/scripts for the tag-recommendation graph; not part of either build.

## Conventions from `.github/copilot-instructions.md` (apply to Claude too)

- Never use `fallbackToDestructiveMigration`. Every Room schema change needs a real `Migration` plus a bumped `version` in `AppDatabase`; exported schemas live in `mobile/app/schemas/`.
- Don't write tests, markdown, or other docs unless explicitly asked.
- No diagrams/flowcharts in explanations.
- Plans should be plain technical steps — no code, no user stories, no timelines or risk sections.

## Commands

### Android (run from `mobile/`)
```bash
./gradlew assembleDebug           # debug APK (API base URL http://10.0.2.2:8000/)
./gradlew installDebug
./gradlew assembleRelease         # release URL is hardcoded in app/build.gradle.kts buildConfigField
./gradlew test                    # JVM unit tests
./gradlew connectedAndroidTest    # instrumented tests (needs emulator/device)
./gradlew connectedAndroidTest --tests "com.example.financehub.MigrationTest"   # single test class
adb logcat com.example.financehub:D SyncManager:D NetworkConfig:D *:S
```

### Server (run from `server/`)
```bash
source venv/bin/activate && pip install -r requirements.txt
python dev_start.py                                              # or:
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
docker-compose up --build                                        # api + postgres
python run_migrations.py                                         # applies server/migrations/*.sql
python -m pytest test_wishlist_sync.py                           # standalone test scripts at server root
```
Swagger at `/docs`, health at `/health`. `.github/workflows/deploy-server.yml` deploys `server/**` to a Proxmox VM over Tailscale on push to `main`.

## Android architecture

No DI framework. `NavGraph.kt` is the composition root: it lazily constructs `AppDatabase`, `ApiServiceFactory.apiService`, `SyncManager`, `AnalyticsDatastore`, the repositories, and every ViewModel, then passes them into screens. Adding a screen/ViewModel means wiring it there by hand.

Layering: Compose screens in `ui/` → ViewModels in `viewmodel/` (Compose `MutableState` + `StateFlow`) → `ExpenseRepository`/`WishlistRepository` → Room DAOs. Repositories also own sync bookkeeping: every mutation marks the row `pendingSync = true` with a `syncOperation` of `CREATE`/`UPDATE`/`DELETE` and bumps `updatedAt`, then opportunistically asks `SyncManager` to push. Long lists use Paging 3 (`androidx.room.paging`).

Every synced entity carries the same metadata block: `serverId`, `lastSyncedAt`, `pendingSync`, `syncOperation`, `createdAt`, `updatedAt`. Preserve it when adding entities.

`FinanceHubApplication` supplies a `SyncWorkerFactory` to WorkManager and creates the reminder notification channel; `MainActivity` requests `ACCESS_FINE_LOCATION` (used to read SSID for connectivity decisions) and then starts `SyncTrigger` monitoring.

## Sync model

Push is **atomic-group** based. `AtomicSyncGroupBuilder` collects pending rows into `sync_groups`/`sync_group_entities` so an expense ships together with its tags and cross-refs (same for wishlist); a group is all-or-nothing server-side. `SyncManager` posts them to `POST /api/v1/sync/atomic` and pulls deltas from `GET /api/v1/sync/updated-data?since=`. Idempotency across retries comes from the server's `entity_mappings` table (local id → server UUID) — the client-side mirror table was deliberately dropped in `MIGRATION_2_TO_3`.

Conflict rule: local wins. A pull must never overwrite a row whose `pendingSync` is true.

Background execution: `ConnectivityMonitorWorker` runs every 15 min under a CONNECTED constraint and `SyncWorker` does the actual sync; both are enqueued through `SyncTrigger` as unique work.

Server side, `routes/atomic_sync.py` is a thin wrapper over `services/atomic_sync_service.py`, which is where transaction boundaries and mapping live. `routes/batch_sync.py` and `routes/sync.py` are the older endpoints kept for compatibility.

## Tag recommendations

`service/ReccommendationService.kt` runs a PageRank-style random walk over the `graph_edges` table (tag co-occurrence weights, updated whenever an expense is saved). The server mirrors this in `services/graph_service.py` — changes to the algorithm usually need to land on both sides. Note the graph array is indexed by `tagID - 1`, so tag IDs are assumed dense and 1-based.

## Network config

URLs are not runtime-configurable: they come from `buildConfigField` entries in `mobile/app/build.gradle.kts` (debug `10.0.2.2:8000`, release a hardcoded LAN IP) and are read in `network/NetworkConfig.kt`. Changing servers means editing the build file and rebuilding. Retrofit + OkHttp with kotlinx-serialization; body-level HTTP logging in debug only.
