# Macros Lite — Design Spec

**Date:** 2026-05-25
**Status:** Draft, pending implementation plan

## 1. Purpose

A personal nutrition tracker. Logs food eaten per meal per day against user-defined daily targets for calories, protein, fat, and carbohydrates. Works fully offline; synchronises with a custom server when online; uses OpenFoodFacts as the shared product database.

The home screen mirrors the layout in `screenshot.jpg`: a header with today's progress bars per macro and total kcal, followed by three meal cards (Breakfast, Lunch, Dinner) each listing its foods and per-meal totals.

## 2. Scope

### In scope
- Compose Multiplatform UI targeting Android, iOS, and Desktop (JVM).
- Offline-first local store using SQLDelight.
- Two-way sync with a custom Ktor server (HTTP Basic over TLS).
- OpenFoodFacts integration: authenticated barcode lookup, text search, "add new product" contribution flow.
- Manual barcode entry only — no camera/scanner integration on any platform.
- Settable daily targets, per-day progress, browsable history.
- Three fixed meal slots: BREAKFAST, LUNCH, DINNER.
- Foods entered in grams; nutrition scales linearly from a per-100g profile.

### Out of scope
- Camera-based barcode scanning.
- Snacks or user-defined meal slots.
- Recipes/multi-ingredient foods (a "food" is a single product).
- Multi-user signup on the custom server (one or a few accounts are provisioned out-of-band).
- Non-gram units (ml, oz, "1 cup"). Future work.

## 3. Tech stack

| Concern | Choice |
|---|---|
| UI | Compose Multiplatform 1.7.x |
| Navigation | Google Nav 3 (`androidx.navigation3`) |
| Local DB | SQLDelight 2.x |
| HTTP | Ktor 3.x (client + server) |
| Serialization | kotlinx-serialization JSON |
| Time | kotlinx-datetime |
| Coroutines | kotlinx-coroutines |
| Image loading | Coil 3.x (multiplatform) |
| Build | Gradle (Kotlin DSL), version catalog in `gradle/libs.versions.toml` |
| Kotlin | 2.1.x |

## 4. Module layout

```
macros-lite/
├── composeApp/
│   ├── src/androidMain/        Android entry, AndroidSqliteDriver wiring
│   ├── src/iosMain/            iOS entry, NativeSqliteDriver wiring
│   ├── src/desktopMain/        Desktop entry, JdbcSqliteDriver wiring
│   └── src/commonMain/         All UI: screens, ViewModels (StateFlow), DI
├── shared/
│   ├── domain/                 Entities, use cases, sync orchestrator (commonMain only)
│   ├── db/                     SQLDelight schema + generated queries
│   ├── network/                Ktor client, OFF API client, custom server API client
│   └── api/                    Shared request/response DTOs (used by client AND server)
├── server/                     Ktor JVM server (Netty), SQLite storage
├── docs/superpowers/specs/     Design docs
├── gradle/libs.versions.toml
└── settings.gradle.kts
```

Why this split: the server reuses `:shared:api` (DTOs) and `:shared:db` (schema), so request/response shapes and table definitions can't drift between client and server. UI lives entirely in `composeApp/commonMain` to keep cross-platform behavior identical.

## 5. Data model

SQLDelight schema, identical on client and server, with server-side adjustments noted at the end of this section.

```sql
-- Daily targets. Single row per user on the client (no user_id locally).
CREATE TABLE daily_target (
  id INTEGER NOT NULL PRIMARY KEY DEFAULT 1 CHECK (id = 1),
  calories_kcal INTEGER NOT NULL,
  protein_g INTEGER NOT NULL,
  fat_g INTEGER NOT NULL,
  carbs_g INTEGER NOT NULL,
  updated_at INTEGER NOT NULL              -- epoch ms
);

-- Foods (custom-saved + cached-from-OFF)
CREATE TABLE food (
  id TEXT NOT NULL PRIMARY KEY,            -- UUID v4, client-generated
  source TEXT NOT NULL,                    -- 'off' | 'custom'
  off_barcode TEXT,
  name TEXT NOT NULL,
  brand TEXT,
  per_100g_calories REAL NOT NULL,
  per_100g_protein_g REAL NOT NULL,
  per_100g_fat_g REAL NOT NULL,
  per_100g_carbs_g REAL NOT NULL,
  image_url TEXT,
  updated_at INTEGER NOT NULL,
  deleted INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX food_barcode_idx ON food(off_barcode);
CREATE INDEX food_name_idx ON food(name);

-- Daily log entries
CREATE TABLE log_entry (
  id TEXT NOT NULL PRIMARY KEY,            -- UUID v4
  date TEXT NOT NULL,                      -- 'YYYY-MM-DD' local date
  meal TEXT NOT NULL,                      -- 'BREAKFAST' | 'LUNCH' | 'DINNER'
  food_id TEXT NOT NULL,
  grams REAL NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted INTEGER NOT NULL DEFAULT 0,
  FOREIGN KEY(food_id) REFERENCES food(id)
);
CREATE INDEX log_entry_date_idx ON log_entry(date);

-- OFF read-through caches (client only)
CREATE TABLE off_product_cache (
  barcode TEXT NOT NULL PRIMARY KEY,
  json TEXT NOT NULL,
  fetched_at INTEGER NOT NULL
);
CREATE TABLE off_search_cache (
  query TEXT NOT NULL PRIMARY KEY,
  barcodes_json TEXT NOT NULL,             -- JSON array of barcodes
  fetched_at INTEGER NOT NULL
);

-- Sync bookkeeping (client only)
CREATE TABLE sync_state (
  table_name TEXT NOT NULL PRIMARY KEY,    -- 'food' | 'log_entry' | 'daily_target'
  last_pulled_at INTEGER NOT NULL DEFAULT 0,
  last_pushed_at INTEGER NOT NULL DEFAULT 0
);
```

**Server-side schema deltas:**
- Every row-bearing table (`daily_target`, `food`, `log_entry`) gets a `user_id TEXT NOT NULL` column.
- Primary key becomes composite: `(user_id, id)` on `food` and `log_entry`; `(user_id)` on `daily_target` (the `id=1` CHECK is dropped server-side since the per-user-singleton role is enforced by the user-scoped PK).
- The server does NOT have the `off_*_cache` or `sync_state` tables.

Notes:
- `id` is a client-generated UUID v4 so offline-created rows never collide with server-generated ids.
- `updated_at` is epoch milliseconds (UTC). Time-of-creation drives LWW.
- Deletes are soft: rows are marked `deleted=1` and remain until a 30-day GC sweep.
- `date` is stored as the user's *local* date string; we do not store timezone separately. The motivation is "what day did I count this against?" — once chosen, the user shouldn't see entries jump days when they travel.

## 6. Sync model

**Algorithm: Last-Write-Wins per row, keyed by `updated_at`.**

1. Every mutation (insert/update/delete) on the client sets `updated_at = currentTimeMillis()`.
2. `sync()` is triggered:
   - On app foreground.
   - After every successful mutation (debounced 500ms).
   - On manual pull-to-refresh in Settings.
3. Push phase: `POST /api/sync` with `{ foods: [...], log_entries: [...], daily_target?: ... }` containing all rows where `updated_at > sync_state.last_pushed_at`. Server acks with the new `last_pushed_at` (server's clock).
4. Pull phase: `GET /api/sync?since=<sync_state.last_pulled_at>` returns all server rows with `updated_at > since`. Client merges per-row: if local row exists and `local.updated_at >= remote.updated_at`, keep local; else overwrite.
5. `sync_state.last_pulled_at` advances to server's reported "now".

**Conflict edge cases:**
- Two devices edit the same `log_entry` while offline → whichever device syncs *with the later `updated_at`* wins. Acceptable for single-user.
- Clock skew: server-side, we trust the client's `updated_at` for ordering but stamp a separate `server_received_at` for audit. We do **not** require monotonic client clocks.

**Tombstones:** rows with `deleted=1` are kept on both sides for 30 days, then GC'd. GC runs on the server (a background sweep on startup + every 24h) and on the client at app start. A row that pulls in as `deleted=1` overrides any local non-deleted row if remote's `updated_at` is greater. `daily_target` has no `deleted` column — it cannot be deleted, only edited.

## 7. OpenFoodFacts integration

Base URL: `https://world.openfoodfacts.org`

**Required headers on every request:**
```
User-Agent: MacrosLite/1.0 (n@kulikov.uk)
```

**Auth:** HTTP Basic auth using user's OFF credentials (stored in settings). Authenticated reads dodge anonymous rate limits; writes require auth anyway.

**Endpoints used:**

| Purpose | Method/URL |
|---|---|
| Barcode lookup | `GET /api/v2/product/{barcode}.json?fields=product_name,brands,nutriments,image_url` |
| Text search | `GET /cgi/search.pl?search_terms=<q>&json=1&page_size=20&fields=code,product_name,brands,nutriments,image_url` |
| Add product | `POST /cgi/product_jqm2.php` with form fields: `code`, `product_name`, `brands`, `nutriment_energy-kcal_100g`, `nutriment_proteins_100g`, `nutriment_fat_100g`, `nutriment_carbohydrates_100g`, `user_id`, `password` |

**Caching:** every successful product fetch is written to `off_product_cache`; every search to `off_search_cache`. TTL: 30 days. Stale cache is still shown but a background refresh kicks off.

**Mapping OFF → `food`:**
- `name = product_name` (fallback to barcode)
- `brand = brands` (first comma-separated entry)
- `per_100g_calories = nutriments["energy-kcal_100g"]` (fallback: derive from kJ)
- `per_100g_protein_g = nutriments["proteins_100g"]`
- `per_100g_fat_g = nutriments["fat_100g"]`
- `per_100g_carbs_g = nutriments["carbohydrates_100g"]`
- `image_url = image_url`
- `source = 'off'`, `off_barcode = code`

Missing nutrient → 0 with a UI warning ("Some nutrition data missing — values shown may be incomplete").

## 8. Custom server

**Stack:** Ktor 3.x (Netty), Kotlin/JVM, SQLDelight + SQLite (file: `macros.db`).

**Auth:** HTTP Basic. Admin user(s) configured via env vars at boot:
```
MACROS_ADMIN_USER=n
MACROS_ADMIN_PASS=<secret>
```
Passwords are stored hashed (bcrypt). On startup, the server upserts the env-configured user.

**Endpoints:**

```
GET    /healthz                       → 200 "ok"
POST   /api/auth/check                → 200 if Basic Auth valid, 401 otherwise
GET    /api/sync?since=<ms>           → SyncPullResponse
POST   /api/sync                      → SyncPushRequest body, returns SyncPushResponse
```

**DTOs (in `:shared:api`):**

```kotlin
@Serializable data class FoodDto(
    val id: String, val source: String, val offBarcode: String?,
    val name: String, val brand: String?,
    val per100gCalories: Double, val per100gProteinG: Double,
    val per100gFatG: Double, val per100gCarbsG: Double,
    val imageUrl: String?,
    val updatedAt: Long, val deleted: Boolean,
)
@Serializable data class LogEntryDto(
    val id: String, val date: String, val meal: String,
    val foodId: String, val grams: Double,
    val updatedAt: Long, val deleted: Boolean,
)
@Serializable data class DailyTargetDto(
    val caloriesKcal: Int, val proteinG: Int, val fatG: Int, val carbsG: Int,
    val updatedAt: Long,
)
@Serializable data class SyncPullResponse(
    val foods: List<FoodDto>, val logEntries: List<LogEntryDto>,
    val dailyTarget: DailyTargetDto?, val serverNow: Long,
)
@Serializable data class SyncPushRequest(
    val foods: List<FoodDto>, val logEntries: List<LogEntryDto>,
    val dailyTarget: DailyTargetDto?,
)
@Serializable data class SyncPushResponse(val serverNow: Long)
```

**Server-side LWW:** for each incoming row, server compares `incoming.updated_at` vs stored `updated_at`; takes the larger. Rows are scoped per user; the same row id from different users is treated as different rows (server primary key = `(user_id, id)`).

**Run:** `./gradlew :server:run` starts on `0.0.0.0:8080`. Dockerfile builds a fat-jar image. For local dev the client points to `http://10.0.2.2:8080` (Android emulator → host) and `http://localhost:8080` (Desktop/iOS sim).

## 9. UI

### 9.1 Screens

| Route | Description |
|---|---|
| `Home(date)` | Today screen. Header: progress bars + "X / Y g" per macro and total kcal. Body: three meal cards with food rows. Header arrows step ±1 day; the title shows "Today" if it's today's date, else `YYYY-MM-DD`. |
| `History` | List of past dates with daily totals. Tap → `Home(date)`. |
| `AddFood(meal, date)` | Tabs: Barcode / Search / Manual. |
| `BarcodeEntry(meal, date)` | TextField for barcode + lookup button. If found locally → `Portion`. If not, hit OFF. If OFF doesn't have it → "Add new product" → `ManualFood` pre-filled with that barcode. |
| `Search(meal, date)` | Search box. Results = local foods matching name LIKE `%q%` ∪ OFF search hits. Tap → `Portion`. |
| `ManualFood(meal, date, prefillBarcode?)` | Form: name, brand, per-100g macros, optional barcode. Save → adds to local `food` table. If `prefillBarcode` is set, also offer "Contribute to OpenFoodFacts" checkbox. |
| `Portion(foodId, meal, date)` | Slider/numeric input for grams; preview of computed macros; Add button. |
| `Settings` | Daily targets editor; OFF credentials (user/pass); custom server URL + credentials; "Test connection" buttons; "Sync now" button; last-sync timestamp. |

### 9.2 Navigation

Google Nav 3 (`androidx.navigation3`). The nav graph is a single `NavDisplay` with typed routes (data classes). Bottom bar (matches screenshot's four icons): Profile, Stats (Pie), Diary (book — selected on home), Settings.

For the four icons in the screenshot:
- Person → `Settings` (profile/account info)
- Pie chart → `History` (statistics)
- Book (highlighted) → `Home(today)`
- Gear → `Settings`

(Profile and Settings collapse into one screen for v1; the profile icon also goes to Settings.)

### 9.3 ViewModels & state

Hand-rolled `ViewModel` class in `commonMain`:

```kotlin
abstract class ViewModel {
    protected val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    open fun onCleared() { scope.cancel() }
}
```

Screens hold `StateFlow<UiState>` and emit events via `Channel<Event>`. Repositories expose `Flow<List<Food>>` etc. from SQLDelight `asFlow()`.

### 9.4 DI

Hand-rolled `AppContainer` (no Koin/Kodein) initialized in each platform's entry point and passed down via Compose `CompositionLocal`. The container holds: `Database`, `OffClient`, `MacrosApiClient`, `SettingsRepository`, `SyncOrchestrator`, all repos.

## 10. Settings storage

Multiplatform settings via `com.russhwolf:multiplatform-settings-no-arg`. Stored keys:
- `server.baseUrl` (default `http://10.0.2.2:8080` on Android, `http://localhost:8080` elsewhere)
- `server.user`, `server.password`
- `off.user`, `off.password`
- `targets.*` (mirrored from `daily_target` table for first-launch defaults)
- `lastSyncAt`

Passwords are stored in the Settings backing store as-is (Android: SharedPreferences; iOS: NSUserDefaults; Desktop: file). For v1 this is acceptable; a follow-up could promote to Keystore/Keychain.

## 11. Error handling

- **Network errors during OFF lookup:** show inline error + "Retry"; cached data still usable.
- **Sync failure:** silent retry with exponential backoff (1s, 2s, 4s, 8s, then 1 min); UI shows last-sync time and a banner if last sync >24h ago.
- **OFF add-product failure:** keep the food saved locally (`source='custom'`); a background retry attempts to contribute to OFF when network returns.
- **Invalid input:** form-level validation (e.g., grams > 0, macros ≥ 0).
- **First run with no daily target set:** seed defaults (2300 kcal / 288g carbs / 115g protein / 77g fat — matching the screenshot) and prompt user in Settings.

## 12. Testing

- `:shared:domain`: pure-Kotlin unit tests for the sync orchestrator (LWW merge, tombstone handling, push/pull cycles).
- `:shared:db`: SQLDelight verifier; query-level tests using `JdbcSqliteDriver` in-memory.
- `:server`: Ktor `testApplication` integration tests covering `/api/sync` round-trips.
- `:composeApp`: smoke test that the app launches on Android with `connectedAndroidTest` (or a Roborazzi screenshot if practical).

## 13. Build & run

**Server:**
```
./gradlew :server:run
# or
docker build -t macros-server ./server && docker run -p 8080:8080 -e MACROS_ADMIN_USER=n -e MACROS_ADMIN_PASS=secret macros-server
```

**Android (verification target):**
```
./gradlew :composeApp:installDebug
adb shell am start -n uk.kulikov.macroslite/.MainActivity
```

**Desktop:**
```
./gradlew :composeApp:run
```

**iOS:** build with Xcode via the generated `iosApp` workspace (out of scope for emulator verification but build must succeed).

## 14. Verification (acceptance criteria)

App launches in Android emulator and:
1. Home screen renders with the four progress bars and three meal cards.
2. Settings allows configuring server + OFF credentials and daily targets.
3. Adding a food manually persists across app restart.
4. Adding a food via barcode (with the server running) populates from OFF cache.
5. After a manual edit and a sync, the server's `/api/sync` reflects the new row.
6. Stopping the server, making more edits offline, then restarting the server: edits flow up on next sync.
7. **Full-state restore after reinstall:** with the server populated from prior steps, uninstall the app (`adb uninstall uk.kulikov.macroslite`), reinstall (`./gradlew :composeApp:installDebug`), open it, enter server + OFF credentials in Settings, and trigger a sync. The app must restore: daily targets, all custom foods, the OFF-cached foods present on the server, and every prior `log_entry` (including past days viewable via History). After restore, the Home screen for "today" must match its pre-uninstall state byte-for-byte (same entries, same grams, same totals).

## 15. Open questions / future work

- Promote password storage to platform secure storage (Keystore/Keychain).
- Snacks meal slot + custom meal slots.
- Non-gram units.
- Recipes / multi-ingredient foods.
- Camera-based barcode scanning.
- Multi-user signup on the server.
