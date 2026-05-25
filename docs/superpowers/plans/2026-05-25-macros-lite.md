# Macros Lite Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a Compose Multiplatform nutrition tracker (Android/iOS/Desktop) backed by a Ktor server, with offline-first SQLDelight storage, LWW sync, and OpenFoodFacts integration.

**Architecture:** Multi-module Gradle build. `composeApp` for UI (Nav 3 + StateFlow ViewModels), `shared/{api,db,domain,network}` for cross-platform logic, `server` for a Ktor JVM sync endpoint. Two-way sync via per-row `updated_at` LWW. OpenFoodFacts is the read-mostly product DB; the custom server stores user-scoped foods, logs, and targets.

**Tech Stack:** Kotlin 2.1.0, Compose Multiplatform 1.7.3, Ktor 3.0.3, SQLDelight 2.0.2, Nav 3 (`androidx.navigation3` alpha), kotlinx-serialization 1.7.3, kotlinx-coroutines 1.9.0, kotlinx-datetime 0.6.1, Coil 3.0.4, multiplatform-settings 1.2.0, JDK 17, Android compile/target SDK 35, min SDK 26.

**Spec:** `docs/superpowers/specs/2026-05-25-macros-lite-design.md`

**Working directory:** `/Users/lionzxy/private/macros-lite` (currently empty except for `screenshot.jpg` and `docs/`)

---

## File structure (target)

```
macros-lite/
├── .gitignore
├── build.gradle.kts                       # root, plugins block only
├── settings.gradle.kts                    # module declarations
├── gradle.properties
├── gradle/libs.versions.toml              # version catalog
├── gradle/wrapper/                        # gradle-wrapper.jar + .properties
├── gradlew, gradlew.bat
├── composeApp/
│   ├── build.gradle.kts
│   ├── src/androidMain/AndroidManifest.xml
│   ├── src/androidMain/kotlin/uk/kulikov/macroslite/
│   │   ├── MainActivity.kt
│   │   ├── MacrosApplication.kt
│   │   └── AndroidAppContainer.kt
│   ├── src/commonMain/kotlin/uk/kulikov/macroslite/
│   │   ├── App.kt                         # root composable
│   │   ├── AppContainer.kt                # DI container interface
│   │   ├── LocalAppContainer.kt           # CompositionLocal
│   │   ├── core/ViewModel.kt              # hand-rolled base
│   │   ├── core/Uuid.kt                   # cross-platform UUID
│   │   ├── core/Clock.kt                  # time abstraction (for tests)
│   │   ├── nav/Routes.kt                  # typed nav routes
│   │   ├── nav/NavGraph.kt                # NavDisplay setup
│   │   ├── ui/home/HomeScreen.kt
│   │   ├── ui/home/HomeViewModel.kt
│   │   ├── ui/home/MacroProgress.kt
│   │   ├── ui/home/MealCard.kt
│   │   ├── ui/add/AddFoodScreen.kt
│   │   ├── ui/add/BarcodeEntryScreen.kt
│   │   ├── ui/add/SearchScreen.kt
│   │   ├── ui/add/ManualFoodScreen.kt
│   │   ├── ui/portion/PortionScreen.kt
│   │   ├── ui/portion/PortionViewModel.kt
│   │   ├── ui/history/HistoryScreen.kt
│   │   ├── ui/history/HistoryViewModel.kt
│   │   ├── ui/settings/SettingsScreen.kt
│   │   └── ui/settings/SettingsViewModel.kt
│   ├── src/desktopMain/kotlin/uk/kulikov/macroslite/
│   │   ├── Main.kt
│   │   └── DesktopAppContainer.kt
│   └── src/iosMain/kotlin/uk/kulikov/macroslite/
│       ├── MainViewController.kt
│       └── IosAppContainer.kt
├── shared/
│   ├── api/                               # DTOs shared client ↔ server
│   │   ├── build.gradle.kts
│   │   └── src/commonMain/kotlin/uk/kulikov/macroslite/api/
│   │       ├── Dtos.kt
│   │       └── Routes.kt
│   ├── db/
│   │   ├── build.gradle.kts
│   │   ├── src/commonMain/sqldelight/uk/kulikov/macroslite/db/macros.sq
│   │   ├── src/commonMain/kotlin/uk/kulikov/macroslite/db/DbFactory.kt
│   │   ├── src/androidMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt
│   │   ├── src/iosMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt
│   │   └── src/jvmMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt
│   ├── domain/
│   │   ├── build.gradle.kts
│   │   └── src/commonMain/kotlin/uk/kulikov/macroslite/domain/
│   │       ├── model/                     # Food, LogEntry, DailyTarget, Meal
│   │       ├── repo/FoodRepository.kt
│   │       ├── repo/LogEntryRepository.kt
│   │       ├── repo/DailyTargetRepository.kt
│   │       └── sync/SyncOrchestrator.kt
│   └── network/
│       ├── build.gradle.kts
│       └── src/commonMain/kotlin/uk/kulikov/macroslite/network/
│           ├── MacrosApiClient.kt
│           ├── OffApiClient.kt
│           ├── OffCacheRepository.kt
│           └── HttpClientFactory.kt
└── server/
    ├── build.gradle.kts
    ├── Dockerfile
    ├── src/main/kotlin/uk/kulikov/macroslite/server/
    │   ├── Application.kt
    │   ├── Auth.kt
    │   ├── Storage.kt
    │   └── SyncRoutes.kt
    ├── src/main/sqldelight/uk/kulikov/macroslite/server/db/server.sq
    ├── src/main/resources/logback.xml
    └── src/test/kotlin/uk/kulikov/macroslite/server/
        ├── AuthTest.kt
        └── SyncRoutesTest.kt
```

---

## Task index

1. Project scaffolding (Gradle, version catalog, modules, git init)
2. SQLDelight client schema + per-platform drivers + tests
3. Shared API DTOs + JSON round-trip tests
4. Domain repositories (Food, LogEntry, DailyTarget) + tests
5. Sync orchestrator (LWW merge logic) + tests
6. Server scaffolding (Ktor + Basic Auth + healthz) + tests
7. Server sync endpoints + tombstone GC + tests
8. Network client — Macros API + integration test vs Ktor testApplication
9. Network client — OpenFoodFacts client + cache + tests
10. composeApp scaffold (Android entry, Nav 3, AppContainer) + Settings storage
11. Settings screen (targets, credentials, sync trigger)
12. Home screen (progress header + meal cards) wired to repositories
13. Add Food flow (tabs + Barcode/Search/Manual screens)
14. Portion screen
15. History screen
16. Sync wiring (foreground + mutation debounce + result banner)
17. iOS + Desktop entry points
18. Run on Android emulator + verification checklist

---

## Task 1: Project scaffolding

**Files:**
- Create: `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
- Create: `gradle/wrapper/gradle-wrapper.properties` (jar fetched by wrapper task)
- Create: `composeApp/build.gradle.kts` (empty for now, just plugin), `shared/api/build.gradle.kts`, `shared/db/build.gradle.kts`, `shared/domain/build.gradle.kts`, `shared/network/build.gradle.kts`, `server/build.gradle.kts`

- [ ] **Step 1: Init git repository**

```bash
cd /Users/lionzxy/private/macros-lite
git init
git add screenshot.jpg docs/
git commit -m "chore: initial commit with spec and screenshot"
```

- [ ] **Step 2: Write `.gitignore`**

Create `/Users/lionzxy/private/macros-lite/.gitignore`:

```
.gradle/
build/
*.iml
.idea/
.kotlin/
local.properties
*.log
.DS_Store
out/
captures/
*.hprof
xcuserdata/
*.xcworkspace/xcuserdata/
iosApp/Pods/
iosApp/build/
node_modules/
```

- [ ] **Step 3: Write `gradle.properties`**

Create `/Users/lionzxy/private/macros-lite/gradle.properties`:

```properties
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=false
kotlin.code.style=official
android.useAndroidX=true
android.nonTransitiveRClass=true
```

- [ ] **Step 4: Write version catalog `gradle/libs.versions.toml`**

Create `/Users/lionzxy/private/macros-lite/gradle/libs.versions.toml`:

```toml
[versions]
kotlin = "2.1.0"
agp = "8.7.3"
compose-multiplatform = "1.7.3"
ktor = "3.0.3"
sqldelight = "2.0.2"
kotlinx-coroutines = "1.9.0"
kotlinx-serialization = "1.7.3"
kotlinx-datetime = "0.6.1"
coil = "3.0.4"
multiplatform-settings = "1.2.0"
nav3 = "1.0.0-alpha02"
androidx-activity = "1.9.3"
androidx-lifecycle = "2.8.7"
bcrypt = "0.10.2"
logback = "1.5.12"
junit = "5.11.3"

[libraries]
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "kotlinx-coroutines" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "kotlinx-coroutines" }
kotlinx-coroutines-android = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "kotlinx-coroutines" }
kotlinx-coroutines-swing = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-swing", version.ref = "kotlinx-coroutines" }
kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "kotlinx-serialization" }
kotlinx-datetime = { module = "org.jetbrains.kotlinx:kotlinx-datetime", version.ref = "kotlinx-datetime" }

ktor-client-core = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
ktor-client-cio = { module = "io.ktor:ktor-client-cio", version.ref = "ktor" }
ktor-client-darwin = { module = "io.ktor:ktor-client-darwin", version.ref = "ktor" }
ktor-client-okhttp = { module = "io.ktor:ktor-client-okhttp", version.ref = "ktor" }
ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
ktor-client-auth = { module = "io.ktor:ktor-client-auth", version.ref = "ktor" }
ktor-client-logging = { module = "io.ktor:ktor-client-logging", version.ref = "ktor" }
ktor-serialization-json = { module = "io.ktor:ktor-serialization-kotlinx-json", version.ref = "ktor" }

ktor-server-core = { module = "io.ktor:ktor-server-core", version.ref = "ktor" }
ktor-server-netty = { module = "io.ktor:ktor-server-netty", version.ref = "ktor" }
ktor-server-content-negotiation = { module = "io.ktor:ktor-server-content-negotiation", version.ref = "ktor" }
ktor-server-auth = { module = "io.ktor:ktor-server-auth", version.ref = "ktor" }
ktor-server-status-pages = { module = "io.ktor:ktor-server-status-pages", version.ref = "ktor" }
ktor-server-call-logging = { module = "io.ktor:ktor-server-call-logging", version.ref = "ktor" }
ktor-server-test = { module = "io.ktor:ktor-server-test-host", version.ref = "ktor" }

sqldelight-android-driver = { module = "app.cash.sqldelight:android-driver", version.ref = "sqldelight" }
sqldelight-native-driver = { module = "app.cash.sqldelight:native-driver", version.ref = "sqldelight" }
sqldelight-sqlite-driver = { module = "app.cash.sqldelight:sqlite-driver", version.ref = "sqldelight" }
sqldelight-coroutines-extensions = { module = "app.cash.sqldelight:coroutines-extensions", version.ref = "sqldelight" }

coil-compose = { module = "io.coil-kt.coil3:coil-compose", version.ref = "coil" }
coil-network-ktor = { module = "io.coil-kt.coil3:coil-network-ktor3", version.ref = "coil" }

multiplatform-settings = { module = "com.russhwolf:multiplatform-settings", version.ref = "multiplatform-settings" }
multiplatform-settings-coroutines = { module = "com.russhwolf:multiplatform-settings-coroutines", version.ref = "multiplatform-settings" }
multiplatform-settings-no-arg = { module = "com.russhwolf:multiplatform-settings-no-arg", version.ref = "multiplatform-settings" }

androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "androidx-activity" }
androidx-lifecycle-runtime = { module = "androidx.lifecycle:lifecycle-runtime-ktx", version.ref = "androidx-lifecycle" }
androidx-navigation3-runtime = { module = "androidx.navigation3:navigation3-runtime", version.ref = "nav3" }
androidx-navigation3-ui = { module = "androidx.navigation3:navigation3-ui", version.ref = "nav3" }

bcrypt = { module = "at.favre.lib:bcrypt", version.ref = "bcrypt" }
logback-classic = { module = "ch.qos.logback:logback-classic", version.ref = "logback" }

junit-jupiter-api = { module = "org.junit.jupiter:junit-jupiter-api", version.ref = "junit" }
junit-jupiter-engine = { module = "org.junit.jupiter:junit-jupiter-engine", version.ref = "junit" }

[plugins]
kotlin-multiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
compose-multiplatform = { id = "org.jetbrains.compose", version.ref = "compose-multiplatform" }
compose-compiler = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
sqldelight = { id = "app.cash.sqldelight", version.ref = "sqldelight" }
ktor = { id = "io.ktor.plugin", version.ref = "ktor" }
```

- [ ] **Step 5: Write `settings.gradle.kts`**

Create `/Users/lionzxy/private/macros-lite/settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    }
}

rootProject.name = "macros-lite"

include(":composeApp")
include(":shared:api")
include(":shared:db")
include(":shared:domain")
include(":shared:network")
include(":server")
```

- [ ] **Step 6: Write root `build.gradle.kts`**

Create `/Users/lionzxy/private/macros-lite/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.ktor) apply false
}
```

- [ ] **Step 7: Write Gradle wrapper properties**

Create `/Users/lionzxy/private/macros-lite/gradle/wrapper/gradle-wrapper.properties`:

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.11.1-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

- [ ] **Step 8: Bootstrap Gradle wrapper**

```bash
cd /Users/lionzxy/private/macros-lite
# Use system gradle (or any gradle ≥ 8) to bootstrap; if not installed, use this jar fetch:
curl -L -o gradle/wrapper/gradle-wrapper.jar https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradle/wrapper/gradle-wrapper.jar
curl -L -o gradlew https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradlew
curl -L -o gradlew.bat https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradlew.bat
chmod +x gradlew
```

Expected: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` all exist.

- [ ] **Step 9: Write empty stub `build.gradle.kts` files per module**

Create `/Users/lionzxy/private/macros-lite/composeApp/build.gradle.kts`:

```kotlin
// composeApp module – populated in Task 10
plugins {
    // intentionally empty; filled in Task 10
}
```

Create `/Users/lionzxy/private/macros-lite/shared/api/build.gradle.kts`:

```kotlin
// shared/api – populated in Task 3
plugins {}
```

Create the same one-line placeholder for `shared/db/build.gradle.kts`, `shared/domain/build.gradle.kts`, `shared/network/build.gradle.kts`, and `server/build.gradle.kts`.

```bash
for m in shared/db shared/domain shared/network server; do
  printf "// %s – populated in a later task\nplugins {}\n" "$m" > "/Users/lionzxy/private/macros-lite/$m/build.gradle.kts"
done
```

- [ ] **Step 10: Run `./gradlew help` to validate scaffolding**

```bash
cd /Users/lionzxy/private/macros-lite
./gradlew help --console=plain
```

Expected: `BUILD SUCCESSFUL`. If wrapper jar mismatches Gradle 8.11.1, the build may bootstrap-download; that's fine.

- [ ] **Step 11: Commit**

```bash
git add .
git commit -m "chore: gradle scaffolding (version catalog, settings, wrapper, module stubs)"
```

---

## Task 2: SQLDelight client schema + per-platform drivers + tests

**Files:**
- Create: `shared/db/build.gradle.kts` (KMP + sqldelight plugin)
- Create: `shared/db/src/commonMain/sqldelight/uk/kulikov/macroslite/db/macros.sq`
- Create: `shared/db/src/commonMain/kotlin/uk/kulikov/macroslite/db/DbFactory.kt`
- Create: `shared/db/src/androidMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt`
- Create: `shared/db/src/iosMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt`
- Create: `shared/db/src/jvmMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt`
- Test: `shared/db/src/commonTest/kotlin/uk/kulikov/macroslite/db/MacrosDatabaseTest.kt`
- Test driver: `shared/db/src/jvmTest/kotlin/uk/kulikov/macroslite/db/InMemoryDriver.kt`

- [ ] **Step 1: Replace `shared/db/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.sqldelight)
}

kotlin {
    androidTarget {
        compilations.all { kotlinOptions { jvmTarget = "17" } }
    }
    iosX64(); iosArm64(); iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.sqldelight.coroutines.extensions)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies { implementation(libs.sqldelight.android.driver) }
        jvmMain.dependencies { implementation(libs.sqldelight.sqlite.driver) }
        iosMain.dependencies { implementation(libs.sqldelight.native.driver) }
        jvmTest.dependencies { implementation(libs.sqldelight.sqlite.driver) }
    }
}

android {
    namespace = "uk.kulikov.macroslite.db"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

sqldelight {
    databases {
        create("MacrosDatabase") {
            packageName.set("uk.kulikov.macroslite.db")
        }
    }
}
```

- [ ] **Step 2: Write SQL schema**

Create `shared/db/src/commonMain/sqldelight/uk/kulikov/macroslite/db/macros.sq`:

```sql
CREATE TABLE daily_target (
  id INTEGER NOT NULL PRIMARY KEY DEFAULT 1 CHECK (id = 1),
  calories_kcal INTEGER NOT NULL,
  protein_g INTEGER NOT NULL,
  fat_g INTEGER NOT NULL,
  carbs_g INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE food (
  id TEXT NOT NULL PRIMARY KEY,
  source TEXT NOT NULL,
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

CREATE TABLE log_entry (
  id TEXT NOT NULL PRIMARY KEY,
  date TEXT NOT NULL,
  meal TEXT NOT NULL,
  food_id TEXT NOT NULL,
  grams REAL NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted INTEGER NOT NULL DEFAULT 0,
  FOREIGN KEY(food_id) REFERENCES food(id)
);
CREATE INDEX log_entry_date_idx ON log_entry(date);

CREATE TABLE off_product_cache (
  barcode TEXT NOT NULL PRIMARY KEY,
  json TEXT NOT NULL,
  fetched_at INTEGER NOT NULL
);
CREATE TABLE off_search_cache (
  query TEXT NOT NULL PRIMARY KEY,
  barcodes_json TEXT NOT NULL,
  fetched_at INTEGER NOT NULL
);

CREATE TABLE sync_state (
  table_name TEXT NOT NULL PRIMARY KEY,
  last_pulled_at INTEGER NOT NULL DEFAULT 0,
  last_pushed_at INTEGER NOT NULL DEFAULT 0
);

-- Daily target
selectDailyTarget:
SELECT * FROM daily_target WHERE id = 1;

upsertDailyTarget:
INSERT OR REPLACE INTO daily_target(id, calories_kcal, protein_g, fat_g, carbs_g, updated_at)
VALUES (1, ?, ?, ?, ?, ?);

-- Food
selectAllFoods:
SELECT * FROM food WHERE deleted = 0 ORDER BY name COLLATE NOCASE;

selectFoodById:
SELECT * FROM food WHERE id = ?;

selectFoodByBarcode:
SELECT * FROM food WHERE off_barcode = ? AND deleted = 0;

searchFoodsByName:
SELECT * FROM food WHERE deleted = 0 AND name LIKE ('%' || :q || '%') COLLATE NOCASE
ORDER BY name COLLATE NOCASE LIMIT 50;

upsertFood:
INSERT OR REPLACE INTO food(
  id, source, off_barcode, name, brand,
  per_100g_calories, per_100g_protein_g, per_100g_fat_g, per_100g_carbs_g,
  image_url, updated_at, deleted
) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);

markFoodDeleted:
UPDATE food SET deleted = 1, updated_at = ? WHERE id = ?;

selectFoodsChangedSince:
SELECT * FROM food WHERE updated_at > ?;

-- Log entry
selectLogEntriesByDate:
SELECT * FROM log_entry WHERE date = ? AND deleted = 0 ORDER BY meal, updated_at;

selectAllLogEntries:
SELECT * FROM log_entry WHERE deleted = 0 ORDER BY date DESC, meal;

selectLogEntriesByDateRange:
SELECT * FROM log_entry WHERE date BETWEEN :from AND :to AND deleted = 0 ORDER BY date DESC, meal;

upsertLogEntry:
INSERT OR REPLACE INTO log_entry(id, date, meal, food_id, grams, updated_at, deleted)
VALUES (?, ?, ?, ?, ?, ?, ?);

markLogEntryDeleted:
UPDATE log_entry SET deleted = 1, updated_at = ? WHERE id = ?;

selectLogEntriesChangedSince:
SELECT * FROM log_entry WHERE updated_at > ?;

-- OFF cache
upsertProductCache:
INSERT OR REPLACE INTO off_product_cache(barcode, json, fetched_at) VALUES (?, ?, ?);

selectProductCache:
SELECT * FROM off_product_cache WHERE barcode = ?;

upsertSearchCache:
INSERT OR REPLACE INTO off_search_cache(query, barcodes_json, fetched_at) VALUES (?, ?, ?);

selectSearchCache:
SELECT * FROM off_search_cache WHERE query = ?;

pruneCacheOlderThan:
DELETE FROM off_product_cache WHERE fetched_at < ?;
pruneSearchCacheOlderThan:
DELETE FROM off_search_cache WHERE fetched_at < ?;

-- Sync state
selectSyncState:
SELECT * FROM sync_state WHERE table_name = ?;

upsertSyncState:
INSERT OR REPLACE INTO sync_state(table_name, last_pulled_at, last_pushed_at) VALUES (?, ?, ?);

-- Tombstone GC
gcFoods:
DELETE FROM food WHERE deleted = 1 AND updated_at < ?;
gcLogEntries:
DELETE FROM log_entry WHERE deleted = 1 AND updated_at < ?;
```

- [ ] **Step 3: Common `DbFactory`**

Create `shared/db/src/commonMain/kotlin/uk/kulikov/macroslite/db/DbFactory.kt`:

```kotlin
package uk.kulikov.macroslite.db

import app.cash.sqldelight.db.SqlDriver

expect class DbDriverFactory {
    fun create(): SqlDriver
}

fun createDatabase(factory: DbDriverFactory): MacrosDatabase =
    MacrosDatabase(factory.create())
```

- [ ] **Step 4: Android driver**

Create `shared/db/src/androidMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt`:

```kotlin
package uk.kulikov.macroslite.db

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

actual class DbDriverFactory(private val context: Context) {
    actual fun create(): SqlDriver =
        AndroidSqliteDriver(MacrosDatabase.Schema, context, "macros.db")
}
```

- [ ] **Step 5: iOS driver**

Create `shared/db/src/iosMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt`:

```kotlin
package uk.kulikov.macroslite.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver

actual class DbDriverFactory {
    actual fun create(): SqlDriver =
        NativeSqliteDriver(MacrosDatabase.Schema, "macros.db")
}
```

- [ ] **Step 6: JVM driver (Desktop + tests)**

Create `shared/db/src/jvmMain/kotlin/uk/kulikov/macroslite/db/DbDriver.kt`:

```kotlin
package uk.kulikov.macroslite.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties

actual class DbDriverFactory(private val dbFile: File? = null) {
    actual fun create(): SqlDriver {
        val url = if (dbFile == null) JdbcSqliteDriver.IN_MEMORY
                  else "jdbc:sqlite:${dbFile.absolutePath}"
        val driver = JdbcSqliteDriver(url, Properties())
        MacrosDatabase.Schema.create(driver)
        return driver
    }
}
```

Note: the JVM driver applies `Schema.create` directly (no migrations needed yet). On Android/iOS the SQLDelight driver handles schema bootstrap internally.

- [ ] **Step 7: Write the failing test**

Create `shared/db/src/commonTest/kotlin/uk/kulikov/macroslite/db/MacrosDatabaseTest.kt`:

```kotlin
package uk.kulikov.macroslite.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MacrosDatabaseTest {

    private fun freshDb(): MacrosDatabase = createDatabase(DbDriverFactory())

    @Test fun roundtrip_food() {
        val db = freshDb()
        db.macrosQueries.upsertFood(
            id = "f1", source = "custom", off_barcode = null,
            name = "Oats", brand = null,
            per_100g_calories = 379.0, per_100g_protein_g = 13.0,
            per_100g_fat_g = 7.0, per_100g_carbs_g = 67.0,
            image_url = null, updated_at = 100L, deleted = 0L,
        )
        val rows = db.macrosQueries.selectAllFoods().executeAsList()
        assertEquals(1, rows.size)
        assertEquals("Oats", rows[0].name)
    }

    @Test fun soft_delete_excluded_from_select_all() {
        val db = freshDb()
        db.macrosQueries.upsertFood(
            id = "f1", source = "custom", off_barcode = null,
            name = "X", brand = null,
            per_100g_calories = 0.0, per_100g_protein_g = 0.0,
            per_100g_fat_g = 0.0, per_100g_carbs_g = 0.0,
            image_url = null, updated_at = 1L, deleted = 0L,
        )
        db.macrosQueries.markFoodDeleted(updated_at = 2L, id = "f1")
        assertEquals(emptyList(), db.macrosQueries.selectAllFoods().executeAsList())
        assertNotNull(db.macrosQueries.selectFoodById("f1").executeAsOneOrNull())
    }

    @Test fun daily_target_singleton() {
        val db = freshDb()
        db.macrosQueries.upsertDailyTarget(2300, 115, 77, 288, 1L)
        db.macrosQueries.upsertDailyTarget(2400, 120, 80, 290, 2L)
        val t = db.macrosQueries.selectDailyTarget().executeAsOne()
        assertEquals(2400, t.calories_kcal)
        assertEquals(2L, t.updated_at)
    }

    @Test fun log_entry_changed_since() {
        val db = freshDb()
        db.macrosQueries.upsertFood(
            "f1","custom",null,"X",null,0.0,0.0,0.0,0.0,null, updated_at = 1L, deleted = 0L
        )
        db.macrosQueries.upsertLogEntry("l1", "2026-05-25", "BREAKFAST", "f1", 100.0, 5L, 0L)
        db.macrosQueries.upsertLogEntry("l2", "2026-05-25", "LUNCH",     "f1", 50.0,  3L, 0L)
        val changed = db.macrosQueries.selectLogEntriesChangedSince(4L).executeAsList()
        assertEquals(1, changed.size)
        assertEquals("l1", changed[0].id)
    }

    @Test fun gc_tombstones() {
        val db = freshDb()
        db.macrosQueries.upsertFood("f1","custom",null,"X",null,0.0,0.0,0.0,0.0,null,1L,1L)
        db.macrosQueries.gcFoods(threshold = 2L)
        assertNull(db.macrosQueries.selectFoodById("f1").executeAsOneOrNull())
    }
}
```

The test uses `DbDriverFactory()` with no args — for that to compile in commonTest we need a JVM-only test running the in-memory driver. Since `commonTest` cannot resolve platform-specific `DbDriverFactory()` directly without an `actual` constructor on every platform, we restrict tests to `jvmTest`:

- Move the file to `shared/db/src/jvmTest/kotlin/uk/kulikov/macroslite/db/MacrosDatabaseTest.kt` (same content, change `freshDb()` call site if needed — it already uses the JVM `DbDriverFactory()` no-arg constructor).

- [ ] **Step 8: Run the failing test**

```bash
./gradlew :shared:db:jvmTest --console=plain
```

Expected: FAIL — schema or queries not generated yet. After Step 1-7 are in place, the failure is "SQLDelight has not generated MacrosDatabase yet"; subsequent runs after `:generateMacrosDatabaseInterface` succeed.

- [ ] **Step 9: Run tests to verify they pass**

```bash
./gradlew :shared:db:jvmTest --console=plain
```

Expected: PASS, all 5 tests green.

- [ ] **Step 10: Commit**

```bash
git add shared/db
git commit -m "feat(db): SQLDelight schema, per-platform drivers, JVM tests"
```

---

## Task 3: Shared API DTOs + JSON round-trip tests

**Files:**
- Create: `shared/api/build.gradle.kts`
- Create: `shared/api/src/commonMain/kotlin/uk/kulikov/macroslite/api/Dtos.kt`
- Create: `shared/api/src/commonMain/kotlin/uk/kulikov/macroslite/api/Routes.kt`
- Test: `shared/api/src/jvmTest/kotlin/uk/kulikov/macroslite/api/DtosTest.kt`

- [ ] **Step 1: Replace `shared/api/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    androidTarget {
        compilations.all { kotlinOptions { jvmTarget = "17" } }
    }
    iosX64(); iosArm64(); iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

android {
    namespace = "uk.kulikov.macroslite.api"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
```

- [ ] **Step 2: Write the failing test**

Create `shared/api/src/jvmTest/kotlin/uk/kulikov/macroslite/api/DtosTest.kt`:

```kotlin
package uk.kulikov.macroslite.api

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class DtosTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test fun food_roundtrip() {
        val dto = FoodDto(
            id = "f1", source = "custom", offBarcode = "1234",
            name = "Oats", brand = "Quaker",
            per100gCalories = 379.0, per100gProteinG = 13.0,
            per100gFatG = 7.0, per100gCarbsG = 67.0,
            imageUrl = null, updatedAt = 1L, deleted = false,
        )
        val encoded = json.encodeToString(FoodDto.serializer(), dto)
        val decoded = json.decodeFromString(FoodDto.serializer(), encoded)
        assertEquals(dto, decoded)
    }

    @Test fun sync_push_request_with_partial_payload() {
        val req = SyncPushRequest(
            foods = listOf(),
            logEntries = listOf(
                LogEntryDto("l1", "2026-05-25", "BREAKFAST", "f1", 140.0, 1L, false)
            ),
            dailyTarget = null,
        )
        val encoded = json.encodeToString(SyncPushRequest.serializer(), req)
        val decoded = json.decodeFromString(SyncPushRequest.serializer(), encoded)
        assertEquals(req, decoded)
    }

    @Test fun log_entry_meal_field_uses_uppercase_strings() {
        val e = LogEntryDto("l", "2026-05-25", "BREAKFAST", "f", 100.0, 1L, false)
        val encoded = json.encodeToString(LogEntryDto.serializer(), e)
        kotlin.test.assertTrue(encoded.contains("\"meal\":\"BREAKFAST\""))
    }
}
```

- [ ] **Step 3: Run test (expected to fail)**

```bash
./gradlew :shared:api:jvmTest
```

Expected: compile error — `FoodDto`, `SyncPushRequest`, `Meal` don't exist.

- [ ] **Step 4: Create DTOs**

Create `shared/api/src/commonMain/kotlin/uk/kulikov/macroslite/api/Dtos.kt`:

```kotlin
package uk.kulikov.macroslite.api

import kotlinx.serialization.Serializable

@Serializable
data class FoodDto(
    val id: String,
    val source: String,
    val offBarcode: String?,
    val name: String,
    val brand: String?,
    val per100gCalories: Double,
    val per100gProteinG: Double,
    val per100gFatG: Double,
    val per100gCarbsG: Double,
    val imageUrl: String?,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Serializable
data class LogEntryDto(
    val id: String,
    val date: String,
    val meal: String,
    val foodId: String,
    val grams: Double,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Serializable
data class DailyTargetDto(
    val caloriesKcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val updatedAt: Long,
)

@Serializable
data class SyncPullResponse(
    val foods: List<FoodDto>,
    val logEntries: List<LogEntryDto>,
    val dailyTarget: DailyTargetDto?,
    val serverNow: Long,
)

@Serializable
data class SyncPushRequest(
    val foods: List<FoodDto>,
    val logEntries: List<LogEntryDto>,
    val dailyTarget: DailyTargetDto?,
)

@Serializable
data class SyncPushResponse(val serverNow: Long)
```

- [ ] **Step 5: Create routes constants**

Create `shared/api/src/commonMain/kotlin/uk/kulikov/macroslite/api/Routes.kt`:

```kotlin
package uk.kulikov.macroslite.api

object ApiRoutes {
    const val HEALTHZ = "/healthz"
    const val AUTH_CHECK = "/api/auth/check"
    const val SYNC = "/api/sync"
    const val SINCE_PARAM = "since"
}
```

- [ ] **Step 6: Run tests**

```bash
./gradlew :shared:api:jvmTest
```

Expected: PASS, all 3 tests green.

- [ ] **Step 7: Commit**

```bash
git add shared/api
git commit -m "feat(api): shared DTOs and route constants with JSON roundtrip tests"
```

---

## Task 4: Domain repositories + tests

**Files:**
- Create: `shared/domain/build.gradle.kts`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/model/Models.kt`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/Clock.kt`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/Uuid.kt`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/Mappers.kt`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/repo/FoodRepository.kt`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/repo/LogEntryRepository.kt`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/repo/DailyTargetRepository.kt`
- Test: `shared/domain/src/jvmTest/kotlin/uk/kulikov/macroslite/domain/RepositoriesTest.kt`

- [ ] **Step 1: Replace `shared/domain/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
}

kotlin {
    androidTarget { compilations.all { kotlinOptions { jvmTarget = "17" } } }
    iosX64(); iosArm64(); iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:api"))
            implementation(project(":shared:db"))
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.sqldelight.coroutines.extensions)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmTest.dependencies { implementation(libs.sqldelight.sqlite.driver) }
    }
}

android {
    namespace = "uk.kulikov.macroslite.domain"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
```

- [ ] **Step 2: Write domain models**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/model/Models.kt`:

```kotlin
package uk.kulikov.macroslite.domain.model

import kotlinx.datetime.LocalDate

enum class Meal { BREAKFAST, LUNCH, DINNER }

data class Food(
    val id: String,
    val source: String,           // "off" | "custom"
    val offBarcode: String?,
    val name: String,
    val brand: String?,
    val per100gCalories: Double,
    val per100gProteinG: Double,
    val per100gFatG: Double,
    val per100gCarbsG: Double,
    val imageUrl: String?,
    val updatedAt: Long,
    val deleted: Boolean,
)

data class LogEntry(
    val id: String,
    val date: LocalDate,
    val meal: Meal,
    val foodId: String,
    val grams: Double,
    val updatedAt: Long,
    val deleted: Boolean,
)

data class DailyTarget(
    val caloriesKcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val updatedAt: Long,
) {
    companion object {
        val SCREENSHOT_DEFAULT = DailyTarget(2300, 115, 77, 288, 0L)
    }
}
```

- [ ] **Step 3: Write Clock + Uuid abstractions**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/Clock.kt`:

```kotlin
package uk.kulikov.macroslite.domain

import kotlinx.datetime.Clock as KxClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun interface NowMillis {
    fun now(): Long
}

object SystemClockMillis : NowMillis {
    override fun now(): Long = KxClock.System.now().toEpochMilliseconds()
}

fun today(zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
    KxClock.System.now().toLocalDateTime(zone).date
```

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/Uuid.kt`:

```kotlin
package uk.kulikov.macroslite.domain

import kotlin.random.Random

fun interface IdGen {
    fun next(): String
}

object Uuid4Gen : IdGen {
    private val hex = "0123456789abcdef"
    override fun next(): String {
        val bytes = ByteArray(16).also { Random.nextBytes(it) }
        // Set version (4) and variant (10xx) bits
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        val sb = StringBuilder(36)
        for (i in 0 until 16) {
            val b = bytes[i].toInt() and 0xFF
            sb.append(hex[b ushr 4]).append(hex[b and 0x0F])
            if (i == 3 || i == 5 || i == 7 || i == 9) sb.append('-')
        }
        return sb.toString()
    }
}
```

- [ ] **Step 4: Write DB ↔ Domain ↔ DTO mappers**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/Mappers.kt`:

```kotlin
package uk.kulikov.macroslite.domain

import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.api.DailyTargetDto
import uk.kulikov.macroslite.api.FoodDto
import uk.kulikov.macroslite.api.LogEntryDto
import uk.kulikov.macroslite.db.Daily_target as DbDailyTarget
import uk.kulikov.macroslite.db.Food as DbFood
import uk.kulikov.macroslite.db.Log_entry as DbLogEntry
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal

// ---- DB → Domain ----
fun DbFood.toDomain() = Food(
    id, source, off_barcode, name, brand,
    per_100g_calories, per_100g_protein_g, per_100g_fat_g, per_100g_carbs_g,
    image_url, updated_at, deleted == 1L,
)

fun DbLogEntry.toDomain() = LogEntry(
    id = id,
    date = LocalDate.parse(date),
    meal = Meal.valueOf(meal),
    foodId = food_id,
    grams = grams,
    updatedAt = updated_at,
    deleted = deleted == 1L,
)

fun DbDailyTarget.toDomain() = DailyTarget(
    caloriesKcal = calories_kcal.toInt(),
    proteinG = protein_g.toInt(),
    fatG = fat_g.toInt(),
    carbsG = carbs_g.toInt(),
    updatedAt = updated_at,
)

// ---- Domain → DTO ----
fun Food.toDto() = FoodDto(
    id, source, offBarcode, name, brand,
    per100gCalories, per100gProteinG, per100gFatG, per100gCarbsG,
    imageUrl, updatedAt, deleted,
)

fun LogEntry.toDto() = LogEntryDto(
    id, date.toString(), meal.name, foodId, grams, updatedAt, deleted,
)

fun DailyTarget.toDto() = DailyTargetDto(
    caloriesKcal, proteinG, fatG, carbsG, updatedAt,
)

// ---- DTO → Domain ----
fun FoodDto.toDomain() = Food(
    id, source, offBarcode, name, brand,
    per100gCalories, per100gProteinG, per100gFatG, per100gCarbsG,
    imageUrl, updatedAt, deleted,
)

fun LogEntryDto.toDomain() = LogEntry(
    id, LocalDate.parse(date), Meal.valueOf(meal), foodId, grams, updatedAt, deleted,
)

fun DailyTargetDto.toDomain() = DailyTarget(
    caloriesKcal, proteinG, fatG, carbsG, updatedAt,
)
```

- [ ] **Step 5: Write FoodRepository**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/repo/FoodRepository.kt`:

```kotlin
package uk.kulikov.macroslite.domain.repo

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.toDomain

class FoodRepository(
    private val db: MacrosDatabase,
    private val now: NowMillis,
    private val ids: IdGen,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    fun observeAll(): Flow<List<Food>> =
        db.macrosQueries.selectAllFoods().asFlow().mapToList(io).map { it.map { r -> r.toDomain() } }

    suspend fun byId(id: String): Food? = withContext(io) {
        db.macrosQueries.selectFoodById(id).executeAsOneOrNull()?.toDomain()
    }

    suspend fun byBarcode(barcode: String): Food? = withContext(io) {
        db.macrosQueries.selectFoodByBarcode(barcode).executeAsOneOrNull()?.toDomain()
    }

    suspend fun search(query: String): List<Food> = withContext(io) {
        if (query.isBlank()) emptyList()
        else db.macrosQueries.searchFoodsByName(query).executeAsList().map { it.toDomain() }
    }

    suspend fun upsert(food: Food): Food = withContext(io) {
        val saved = food.copy(updatedAt = now.now())
        db.macrosQueries.upsertFood(
            id = saved.id, source = saved.source, off_barcode = saved.offBarcode,
            name = saved.name, brand = saved.brand,
            per_100g_calories = saved.per100gCalories, per_100g_protein_g = saved.per100gProteinG,
            per_100g_fat_g = saved.per100gFatG, per_100g_carbs_g = saved.per100gCarbsG,
            image_url = saved.imageUrl, updated_at = saved.updatedAt,
            deleted = if (saved.deleted) 1L else 0L,
        )
        saved
    }

    suspend fun create(food: Food): Food = upsert(food.copy(id = food.id.ifEmpty { ids.next() }))

    suspend fun softDelete(id: String) = withContext(io) {
        db.macrosQueries.markFoodDeleted(updated_at = now.now(), id = id)
    }
}
```

- [ ] **Step 6: Write LogEntryRepository**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/repo/LogEntryRepository.kt`:

```kotlin
package uk.kulikov.macroslite.domain.repo

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.toDomain

class LogEntryRepository(
    private val db: MacrosDatabase,
    private val now: NowMillis,
    private val ids: IdGen,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    fun observeByDate(date: LocalDate): Flow<List<LogEntry>> =
        db.macrosQueries.selectLogEntriesByDate(date.toString())
            .asFlow().mapToList(io).map { it.map { r -> r.toDomain() } }

    suspend fun byDateRange(from: LocalDate, to: LocalDate): List<LogEntry> = withContext(io) {
        db.macrosQueries.selectLogEntriesByDateRange(from.toString(), to.toString())
            .executeAsList().map { it.toDomain() }
    }

    suspend fun upsert(entry: LogEntry): LogEntry = withContext(io) {
        val saved = entry.copy(
            id = entry.id.ifEmpty { ids.next() },
            updatedAt = now.now(),
        )
        db.macrosQueries.upsertLogEntry(
            id = saved.id, date = saved.date.toString(), meal = saved.meal.name,
            food_id = saved.foodId, grams = saved.grams, updated_at = saved.updatedAt,
            deleted = if (saved.deleted) 1L else 0L,
        )
        saved
    }

    suspend fun softDelete(id: String) = withContext(io) {
        db.macrosQueries.markLogEntryDeleted(updated_at = now.now(), id = id)
    }
}
```

- [ ] **Step 7: Write DailyTargetRepository**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/repo/DailyTargetRepository.kt`:

```kotlin
package uk.kulikov.macroslite.domain.repo

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.toDomain

class DailyTargetRepository(
    private val db: MacrosDatabase,
    private val now: NowMillis,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    fun observe(): Flow<DailyTarget?> =
        db.macrosQueries.selectDailyTarget().asFlow().mapToOneOrNull(io)
            .map { it?.toDomain() }

    suspend fun get(): DailyTarget? = withContext(io) {
        db.macrosQueries.selectDailyTarget().executeAsOneOrNull()?.toDomain()
    }

    suspend fun upsert(t: DailyTarget): DailyTarget = withContext(io) {
        val saved = t.copy(updatedAt = now.now())
        db.macrosQueries.upsertDailyTarget(
            calories_kcal = saved.caloriesKcal.toLong(),
            protein_g = saved.proteinG.toLong(),
            fat_g = saved.fatG.toLong(),
            carbs_g = saved.carbsG.toLong(),
            updated_at = saved.updatedAt,
        )
        saved
    }

    suspend fun seedIfMissing(default: DailyTarget) = withContext(io) {
        if (get() == null) upsert(default)
    }
}
```

- [ ] **Step 8: Write the failing test**

Create `shared/domain/src/jvmTest/kotlin/uk/kulikov/macroslite/domain/RepositoriesTest.kt`:

```kotlin
package uk.kulikov.macroslite.domain

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private class FixedClock(var t: Long = 100L) : NowMillis { override fun now(): Long = t }
private class StaticIds(prefix: String = "id") : IdGen {
    private var i = 0
    private val p = prefix
    override fun next(): String = "${p}-${++i}"
}

private fun freshDb(): MacrosDatabase {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
    MacrosDatabase.Schema.create(driver)
    return MacrosDatabase(driver)
}

class RepositoriesTest {

    @Test fun food_create_observe_softDelete() = runTest {
        val db = freshDb(); val clock = FixedClock(); val ids = StaticIds("f")
        val repo = FoodRepository(db, clock, ids)

        val saved = repo.create(Food(
            id = "", source = "custom", offBarcode = null,
            name = "Oats", brand = null,
            per100gCalories = 379.0, per100gProteinG = 13.0,
            per100gFatG = 7.0, per100gCarbsG = 67.0,
            imageUrl = null, updatedAt = 0L, deleted = false,
        ))
        assertEquals("f-1", saved.id)
        assertEquals(100L, saved.updatedAt)

        clock.t = 200L
        repo.softDelete(saved.id)
        val byId = repo.byId(saved.id)
        assertNotNull(byId)
        assertEquals(true, byId.deleted)
        assertEquals(emptyList(), repo.search("Oats"))
    }

    @Test fun log_entry_lifecycle() = runTest {
        val db = freshDb(); val clock = FixedClock(); val ids = StaticIds("l")
        val foods = FoodRepository(db, clock, StaticIds("f"))
        val food = foods.create(Food("","custom",null,"X",null,0.0,0.0,0.0,0.0,null,0L,false))
        val repo = LogEntryRepository(db, clock, ids)
        val entry = repo.upsert(LogEntry("", LocalDate.parse("2026-05-25"), Meal.BREAKFAST, food.id, 140.0, 0L, false))
        assertEquals("l-1", entry.id)
        assertEquals(1, repo.byDateRange(entry.date, entry.date).size)
    }

    @Test fun daily_target_seed_and_upsert() = runTest {
        val db = freshDb(); val clock = FixedClock()
        val repo = DailyTargetRepository(db, clock)
        repo.seedIfMissing(DailyTarget.SCREENSHOT_DEFAULT)
        val t = repo.get()
        assertNotNull(t)
        assertEquals(2300, t.caloriesKcal)
        clock.t = 500L
        val updated = repo.upsert(t.copy(caloriesKcal = 2500))
        assertEquals(500L, updated.updatedAt)
    }

    @Test fun id_generator_returns_uuid_v4_shape() {
        val id = Uuid4Gen.next()
        // 8-4-4-4-12 hex
        assertEquals(36, id.length)
        assertEquals('4', id[14])      // version nibble
        assertNull(Regex("[^0-9a-f-]").find(id))
    }
}
```

- [ ] **Step 9: Run tests**

```bash
./gradlew :shared:domain:jvmTest
```

Expected: PASS, all 4 tests green.

- [ ] **Step 10: Commit**

```bash
git add shared/domain
git commit -m "feat(domain): models, repositories, mappers, clock+uuid abstractions"
```

---

## Task 5: Sync orchestrator (LWW merge) + tests

**Files:**
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/sync/SyncApi.kt`
- Create: `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/sync/SyncOrchestrator.kt`
- Test: `shared/domain/src/jvmTest/kotlin/uk/kulikov/macroslite/domain/sync/SyncOrchestratorTest.kt`

- [ ] **Step 1: Define the API surface the orchestrator depends on**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/sync/SyncApi.kt`:

```kotlin
package uk.kulikov.macroslite.domain.sync

import uk.kulikov.macroslite.api.SyncPullResponse
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.api.SyncPushResponse

interface MacrosSyncApi {
    suspend fun pull(since: Long): SyncPullResponse
    suspend fun push(req: SyncPushRequest): SyncPushResponse
}

sealed interface SyncResult {
    data class Ok(val pulledRows: Int, val pushedRows: Int, val serverNow: Long) : SyncResult
    data class Error(val message: String, val cause: Throwable? = null) : SyncResult
}
```

- [ ] **Step 2: Write the failing test**

Create `shared/domain/src/jvmTest/kotlin/uk/kulikov/macroslite/domain/sync/SyncOrchestratorTest.kt`:

```kotlin
package uk.kulikov.macroslite.domain.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.test.runTest
import uk.kulikov.macroslite.api.*
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import java.util.Properties
import kotlin.test.*

private class FakeClock(var t: Long = 100L) : NowMillis { override fun now() = t }
private class FakeIds(prefix: String) : IdGen { private var n = 0; private val p = prefix; override fun next() = "${p}-${++n}" }

private class FakeApi : MacrosSyncApi {
    var nextPull: SyncPullResponse = SyncPullResponse(emptyList(), emptyList(), null, serverNow = 0L)
    var lastPush: SyncPushRequest? = null
    var pushReturn: SyncPushResponse = SyncPushResponse(0L)
    var failPull = false
    var failPush = false
    override suspend fun pull(since: Long): SyncPullResponse {
        if (failPull) error("pull boom")
        return nextPull
    }
    override suspend fun push(req: SyncPushRequest): SyncPushResponse {
        if (failPush) error("push boom")
        lastPush = req
        return pushReturn
    }
}

private fun freshDb(): MacrosDatabase {
    val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
    MacrosDatabase.Schema.create(d)
    return MacrosDatabase(d)
}

class SyncOrchestratorTest {

    @Test fun first_sync_pushes_local_changes_then_pulls() = runTest {
        val db = freshDb(); val clock = FakeClock(); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        // Local change at t=100
        foods.create(Food("","custom",null,"Apple",null,52.0,0.3,0.2,14.0,null,0L,false))
        targets.upsert(DailyTarget.SCREENSHOT_DEFAULT)

        // Server has a different food at t=200
        api.nextPull = SyncPullResponse(
            foods = listOf(FoodDto("remote","off","1","Bread",null,250.0,8.0,3.0,49.0,null, updatedAt = 200L, deleted = false)),
            logEntries = emptyList(), dailyTarget = null, serverNow = 250L,
        )
        api.pushReturn = SyncPushResponse(serverNow = 250L)

        val result = sync.syncNow()
        assertTrue(result is SyncResult.Ok)
        assertNotNull(api.lastPush)
        assertEquals(1, api.lastPush!!.foods.size)
        assertEquals("Apple", api.lastPush!!.foods[0].name)
        assertNotNull(api.lastPush!!.dailyTarget)

        // After pull, the remote food is in local DB
        val remote = foods.byId("remote")
        assertNotNull(remote)
        assertEquals("Bread", remote.name)

        // Next push should see nothing new (last_pushed_at = 250L > 100L)
        val r2 = sync.syncNow()
        assertTrue(r2 is SyncResult.Ok)
        assertEquals(0, api.lastPush!!.foods.size)
    }

    @Test fun lww_local_wins_when_newer() = runTest {
        val db = freshDb(); val clock = FakeClock(t = 500L); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        foods.create(Food("","custom",null,"Mine",null,1.0,1.0,1.0,1.0,null,0L,false))
        val mine = foods.byId("f-1")!!  // updated_at = 500L

        api.nextPull = SyncPullResponse(
            foods = listOf(FoodDto(mine.id,"custom",null,"Stale",null,2.0,2.0,2.0,2.0,null, updatedAt = 100L, deleted = false)),
            logEntries = emptyList(), dailyTarget = null, serverNow = 600L,
        )
        sync.syncNow()
        assertEquals("Mine", foods.byId(mine.id)!!.name)
    }

    @Test fun lww_remote_wins_when_newer_including_tombstone() = runTest {
        val db = freshDb(); val clock = FakeClock(t = 100L); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        foods.create(Food("","custom",null,"Mine",null,1.0,1.0,1.0,1.0,null,0L,false))
        val mine = foods.byId("f-1")!!  // updated_at = 100L

        api.nextPull = SyncPullResponse(
            foods = listOf(FoodDto(mine.id,"custom",null,"Mine",null,1.0,1.0,1.0,1.0,null, updatedAt = 500L, deleted = true)),
            logEntries = emptyList(), dailyTarget = null, serverNow = 600L,
        )
        sync.syncNow()
        val after = foods.byId(mine.id)
        assertNotNull(after)
        assertTrue(after.deleted)
        assertEquals(500L, after.updatedAt)
    }

    @Test fun push_error_reports_failure_and_does_not_advance_cursor() = runTest {
        val db = freshDb(); val clock = FakeClock(); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        foods.create(Food("","custom",null,"A",null,0.0,0.0,0.0,0.0,null,0L,false))
        api.failPush = true
        val r = sync.syncNow()
        assertTrue(r is SyncResult.Error)
        // Next time succeeds and pushes the same row again
        api.failPush = false
        sync.syncNow()
        assertEquals(1, api.lastPush!!.foods.size)
    }
}
```

- [ ] **Step 3: Run test (expected to fail)**

```bash
./gradlew :shared:domain:jvmTest --tests '*SyncOrchestratorTest*'
```

Expected: compile error — `SyncOrchestrator` does not exist.

- [ ] **Step 4: Implement `SyncOrchestrator`**

Create `shared/domain/src/commonMain/kotlin/uk/kulikov/macroslite/domain/sync/SyncOrchestrator.kt`:

```kotlin
package uk.kulikov.macroslite.domain.sync

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import uk.kulikov.macroslite.domain.toDomain
import uk.kulikov.macroslite.domain.toDto

private const val T_FOOD = "food"
private const val T_LOG  = "log_entry"
private const val T_TGT  = "daily_target"

class SyncOrchestrator(
    private val db: MacrosDatabase,
    private val api: MacrosSyncApi,
    private val foods: FoodRepository,
    private val logs: LogEntryRepository,
    private val targets: DailyTargetRepository,
    private val now: NowMillis,
) {
    private val mutex = Mutex()

    suspend fun syncNow(): SyncResult = mutex.withLock {
        try {
            val q = db.macrosQueries

            // ---- PUSH ----
            val lastPushed = listOf(T_FOOD, T_LOG, T_TGT).associateWith {
                q.selectSyncState(it).executeAsOneOrNull()?.last_pushed_at ?: 0L
            }
            val pushFoods = q.selectFoodsChangedSince(lastPushed[T_FOOD]!!).executeAsList()
                .map { it.toDomain().toDto() }
            val pushLogs  = q.selectLogEntriesChangedSince(lastPushed[T_LOG]!!).executeAsList()
                .map { it.toDomain().toDto() }
            val curTarget = q.selectDailyTarget().executeAsOneOrNull()
            val pushTarget = curTarget
                ?.takeIf { it.updated_at > lastPushed[T_TGT]!! }
                ?.toDomain()?.toDto()

            val pushResp = api.push(SyncPushRequest(pushFoods, pushLogs, pushTarget))
            // advance pushed cursor only after successful push
            val pushedCursor = pushResp.serverNow
            listOf(T_FOOD, T_LOG, T_TGT).forEach { table ->
                val prev = q.selectSyncState(table).executeAsOneOrNull()
                q.upsertSyncState(table, prev?.last_pulled_at ?: 0L, pushedCursor)
            }

            // ---- PULL ----
            val pullCursor = q.selectSyncState(T_FOOD).executeAsOneOrNull()?.last_pulled_at ?: 0L
            val pull = api.pull(pullCursor)
            var pulledRows = 0

            for (f in pull.foods) {
                val existing = q.selectFoodById(f.id).executeAsOneOrNull()
                if (existing == null || f.updatedAt > existing.updated_at) {
                    q.upsertFood(
                        id = f.id, source = f.source, off_barcode = f.offBarcode,
                        name = f.name, brand = f.brand,
                        per_100g_calories = f.per100gCalories, per_100g_protein_g = f.per100gProteinG,
                        per_100g_fat_g = f.per100gFatG, per_100g_carbs_g = f.per100gCarbsG,
                        image_url = f.imageUrl, updated_at = f.updatedAt,
                        deleted = if (f.deleted) 1L else 0L,
                    )
                    pulledRows++
                }
            }
            for (e in pull.logEntries) {
                val existing = q.selectLogEntriesChangedSince(-1).executeAsList().firstOrNull { it.id == e.id }
                if (existing == null || e.updatedAt > existing.updated_at) {
                    q.upsertLogEntry(
                        id = e.id, date = e.date, meal = e.meal, food_id = e.foodId,
                        grams = e.grams, updated_at = e.updatedAt,
                        deleted = if (e.deleted) 1L else 0L,
                    )
                    pulledRows++
                }
            }
            pull.dailyTarget?.let { t ->
                val existing = q.selectDailyTarget().executeAsOneOrNull()
                if (existing == null || t.updatedAt > existing.updated_at) {
                    q.upsertDailyTarget(
                        calories_kcal = t.caloriesKcal.toLong(),
                        protein_g = t.proteinG.toLong(),
                        fat_g = t.fatG.toLong(),
                        carbs_g = t.carbsG.toLong(),
                        updated_at = t.updatedAt,
                    )
                    pulledRows++
                }
            }

            // advance pulled cursor
            listOf(T_FOOD, T_LOG, T_TGT).forEach { table ->
                val prev = q.selectSyncState(table).executeAsOneOrNull()
                q.upsertSyncState(table, pull.serverNow, prev?.last_pushed_at ?: pushedCursor)
            }

            // GC tombstones older than 30 days
            val gcCutoff = now.now() - 30L * 24 * 60 * 60 * 1000
            q.gcFoods(gcCutoff)
            q.gcLogEntries(gcCutoff)

            SyncResult.Ok(pulledRows = pulledRows, pushedRows = pushFoods.size + pushLogs.size + (if (pushTarget != null) 1 else 0), serverNow = pull.serverNow)
        } catch (t: Throwable) {
            SyncResult.Error(message = t.message ?: "sync failed", cause = t)
        }
    }
}
```

- [ ] **Step 5: Run tests**

```bash
./gradlew :shared:domain:jvmTest --tests '*SyncOrchestratorTest*'
```

Expected: PASS — all 4 tests green.

- [ ] **Step 6: Commit**

```bash
git add shared/domain
git commit -m "feat(domain): LWW sync orchestrator with push/pull and tombstone GC"
```

---

## Task 6: Server scaffolding (Ktor + Basic Auth + healthz) + tests

**Files:**
- Create: `server/build.gradle.kts`
- Create: `server/src/main/resources/logback.xml`
- Create: `server/src/main/kotlin/uk/kulikov/macroslite/server/Application.kt`
- Create: `server/src/main/kotlin/uk/kulikov/macroslite/server/Auth.kt`
- Create: `server/src/main/sqldelight/uk/kulikov/macroslite/server/db/server.sq`
- Test: `server/src/test/kotlin/uk/kulikov/macroslite/server/AuthTest.kt`

- [ ] **Step 1: Replace `server/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktor)
    alias(libs.plugins.sqldelight)
    application
}

application {
    mainClass.set("uk.kulikov.macroslite.server.ApplicationKt")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=${System.getProperty("io.ktor.development", "false")}")
}

dependencies {
    implementation(project(":shared:api"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.serialization.json)
    implementation(libs.sqldelight.sqlite.driver)
    implementation(libs.bcrypt)
    implementation(libs.logback.classic)

    testImplementation(libs.ktor.server.test)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testImplementation(kotlin("test"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.test { useJUnitPlatform() }

sqldelight {
    databases {
        create("ServerDatabase") {
            packageName.set("uk.kulikov.macroslite.server.db")
        }
    }
}

ktor { fatJar { archiveFileName.set("macros-server.jar") } }
```

- [ ] **Step 2: Write logback config**

Create `server/src/main/resources/logback.xml`:

```xml
<configuration>
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>
    <root level="INFO">
        <appender-ref ref="STDOUT"/>
    </root>
</configuration>
```

- [ ] **Step 3: Server schema (user-scoped tables)**

Create `server/src/main/sqldelight/uk/kulikov/macroslite/server/db/server.sq`:

```sql
CREATE TABLE app_user (
  user_id TEXT NOT NULL PRIMARY KEY,
  password_hash TEXT NOT NULL
);

CREATE TABLE daily_target (
  user_id TEXT NOT NULL PRIMARY KEY,
  calories_kcal INTEGER NOT NULL,
  protein_g INTEGER NOT NULL,
  fat_g INTEGER NOT NULL,
  carbs_g INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE food (
  user_id TEXT NOT NULL,
  id TEXT NOT NULL,
  source TEXT NOT NULL,
  off_barcode TEXT,
  name TEXT NOT NULL,
  brand TEXT,
  per_100g_calories REAL NOT NULL,
  per_100g_protein_g REAL NOT NULL,
  per_100g_fat_g REAL NOT NULL,
  per_100g_carbs_g REAL NOT NULL,
  image_url TEXT,
  updated_at INTEGER NOT NULL,
  deleted INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY(user_id, id)
);

CREATE TABLE log_entry (
  user_id TEXT NOT NULL,
  id TEXT NOT NULL,
  date TEXT NOT NULL,
  meal TEXT NOT NULL,
  food_id TEXT NOT NULL,
  grams REAL NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY(user_id, id)
);

upsertUser:
INSERT OR REPLACE INTO app_user(user_id, password_hash) VALUES (?, ?);

selectUser:
SELECT * FROM app_user WHERE user_id = ?;

selectDailyTarget:
SELECT * FROM daily_target WHERE user_id = ?;

upsertDailyTarget:
INSERT OR REPLACE INTO daily_target(user_id, calories_kcal, protein_g, fat_g, carbs_g, updated_at)
VALUES (?, ?, ?, ?, ?, ?);

selectFoodsChangedSince:
SELECT * FROM food WHERE user_id = :user_id AND updated_at > :since;

selectFoodById:
SELECT * FROM food WHERE user_id = ? AND id = ?;

upsertFood:
INSERT OR REPLACE INTO food(
  user_id, id, source, off_barcode, name, brand,
  per_100g_calories, per_100g_protein_g, per_100g_fat_g, per_100g_carbs_g,
  image_url, updated_at, deleted
) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);

selectLogEntriesChangedSince:
SELECT * FROM log_entry WHERE user_id = :user_id AND updated_at > :since;

selectLogEntryById:
SELECT * FROM log_entry WHERE user_id = ? AND id = ?;

upsertLogEntry:
INSERT OR REPLACE INTO log_entry(user_id, id, date, meal, food_id, grams, updated_at, deleted)
VALUES (?, ?, ?, ?, ?, ?, ?, ?);

gcFoods:
DELETE FROM food WHERE deleted = 1 AND updated_at < ?;
gcLogEntries:
DELETE FROM log_entry WHERE deleted = 1 AND updated_at < ?;
```

- [ ] **Step 4: Write Auth module**

Create `server/src/main/kotlin/uk/kulikov/macroslite/server/Auth.kt`:

```kotlin
package uk.kulikov.macroslite.server

import at.favre.lib.crypto.bcrypt.BCrypt
import io.ktor.server.application.*
import io.ktor.server.auth.*
import uk.kulikov.macroslite.server.db.ServerDatabase

object Passwords {
    fun hash(plain: String): String =
        BCrypt.withDefaults().hashToString(10, plain.toCharArray())
    fun verify(plain: String, hashed: String): Boolean =
        BCrypt.verifyer().verify(plain.toCharArray(), hashed).verified
}

data class UserPrincipal(val userId: String) : Principal

fun Application.installAuth(db: ServerDatabase) {
    install(Authentication) {
        basic("auth-basic") {
            realm = "MacrosLite"
            validate { creds ->
                val row = db.serverQueries.selectUser(creds.name).executeAsOneOrNull() ?: return@validate null
                if (Passwords.verify(creds.password, row.password_hash)) UserPrincipal(row.user_id) else null
            }
        }
    }
}

fun bootstrapAdmin(db: ServerDatabase) {
    val user = System.getenv("MACROS_ADMIN_USER")
    val pass = System.getenv("MACROS_ADMIN_PASS")
    if (user.isNullOrBlank() || pass.isNullOrBlank()) {
        println("WARN: MACROS_ADMIN_USER/MACROS_ADMIN_PASS not set; no users will exist.")
        return
    }
    db.serverQueries.upsertUser(user, Passwords.hash(pass))
    println("INFO: provisioned user '$user'")
}
```

- [ ] **Step 5: Application bootstrap**

Create `server/src/main/kotlin/uk/kulikov/macroslite/server/Application.kt`:

```kotlin
package uk.kulikov.macroslite.server

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.callloging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.http.*
import kotlinx.serialization.json.Json
import uk.kulikov.macroslite.api.ApiRoutes
import uk.kulikov.macroslite.server.db.ServerDatabase
import java.io.File
import java.util.Properties

fun buildDatabase(path: String): ServerDatabase {
    val driver = JdbcSqliteDriver("jdbc:sqlite:$path", Properties())
    // Create schema if missing
    try { ServerDatabase.Schema.create(driver) } catch (_: Throwable) {}
    return ServerDatabase(driver)
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val dbPath = System.getenv("MACROS_DB_PATH") ?: "macros.db"
    val db = buildDatabase(dbPath)
    bootstrapAdmin(db)

    embeddedServer(Netty, port = port, host = "0.0.0.0") {
        configure(db)
    }.start(wait = true)
}

fun Application.configure(db: ServerDatabase) {
    install(CallLogging)
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; explicitNulls = false })
    }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            call.respondText(text = cause.message ?: "Internal error", status = HttpStatusCode.InternalServerError)
        }
    }
    installAuth(db)
    routing {
        get(ApiRoutes.HEALTHZ) { call.respondText("ok") }
        authenticate("auth-basic") {
            post(ApiRoutes.AUTH_CHECK) {
                val u = call.principal<UserPrincipal>()!!
                call.respondText("ok for ${u.userId}")
            }
            // sync routes filled in Task 7
        }
    }
}
```

- [ ] **Step 6: Write the failing test**

Create `server/src/test/kotlin/uk/kulikov/macroslite/server/AuthTest.kt`:

```kotlin
package uk.kulikov.macroslite.server

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.plugins.auth.*
import io.ktor.client.plugins.auth.providers.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import uk.kulikov.macroslite.server.db.ServerDatabase

class AuthTest {

    private fun freshDb(): ServerDatabase {
        val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        ServerDatabase.Schema.create(d)
        return ServerDatabase(d)
    }

    @Test fun healthz_is_open() = testApplication {
        val db = freshDb()
        application { configure(db) }
        val resp = client.get("/healthz")
        assertEquals(HttpStatusCode.OK, resp.status)
        assertEquals("ok", resp.bodyAsText())
    }

    @Test fun auth_check_rejects_anonymous() = testApplication {
        val db = freshDb()
        application { configure(db) }
        val resp = client.post("/api/auth/check")
        assertEquals(HttpStatusCode.Unauthorized, resp.status)
    }

    @Test fun auth_check_accepts_valid_creds() = testApplication {
        val db = freshDb()
        db.serverQueries.upsertUser("n", Passwords.hash("secret"))
        application { configure(db) }
        val authedClient = createClient {
            install(Auth) {
                basic { credentials { BasicAuthCredentials("n", "secret") }; sendWithoutRequest { true } }
            }
        }
        val resp = authedClient.post("/api/auth/check")
        assertEquals(HttpStatusCode.OK, resp.status)
        assertEquals("ok for n", resp.bodyAsText())
    }

    @Test fun password_hash_roundtrip() {
        val h = Passwords.hash("hunter2")
        kotlin.test.assertTrue(Passwords.verify("hunter2", h))
        kotlin.test.assertFalse(Passwords.verify("wrong", h))
    }
}
```

Add to test classpath `io.ktor:ktor-client-content-negotiation` and `io.ktor:ktor-client-auth`:

```kotlin
// in server/build.gradle.kts -> dependencies block, append:
testImplementation(libs.ktor.client.content.negotiation)
testImplementation(libs.ktor.client.auth)
testImplementation(libs.ktor.serialization.json)
```

- [ ] **Step 7: Run tests**

```bash
./gradlew :server:test
```

Expected: PASS — all 4 tests green.

- [ ] **Step 8: Commit**

```bash
git add server
git commit -m "feat(server): Ktor scaffold, Basic Auth, healthz, bcrypt password store"
```

---

## Task 7: Server sync endpoints + tombstone GC + tests

**Files:**
- Create: `server/src/main/kotlin/uk/kulikov/macroslite/server/Storage.kt`
- Create: `server/src/main/kotlin/uk/kulikov/macroslite/server/SyncRoutes.kt`
- Modify: `server/src/main/kotlin/uk/kulikov/macroslite/server/Application.kt` (add sync routes + GC ticker)
- Test: `server/src/test/kotlin/uk/kulikov/macroslite/server/SyncRoutesTest.kt`

- [ ] **Step 1: Write the failing test**

Create `server/src/test/kotlin/uk/kulikov/macroslite/server/SyncRoutesTest.kt`:

```kotlin
package uk.kulikov.macroslite.server

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.call.*
import io.ktor.client.plugins.auth.*
import io.ktor.client.plugins.auth.providers.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import uk.kulikov.macroslite.api.*
import uk.kulikov.macroslite.server.db.ServerDatabase
import java.util.Properties
import kotlin.test.*

class SyncRoutesTest {

    private fun freshDb(): ServerDatabase {
        val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        ServerDatabase.Schema.create(d)
        return ServerDatabase(d).also { it.serverQueries.upsertUser("n", Passwords.hash("s")) }
    }

    private fun ApplicationTestBuilder.authed() = createClient {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
        install(Auth) { basic { credentials { BasicAuthCredentials("n","s") }; sendWithoutRequest { true } } }
    }

    @Test fun pull_returns_empty_initially() = testApplication {
        val db = freshDb(); application { configure(db) }
        val resp: SyncPullResponse = authed().get("/api/sync?since=0").body()
        assertEquals(emptyList(), resp.foods)
        assertEquals(emptyList(), resp.logEntries)
        assertNull(resp.dailyTarget)
        assertTrue(resp.serverNow > 0)
    }

    @Test fun push_then_pull_roundtrip() = testApplication {
        val db = freshDb(); application { configure(db) }
        val client = authed()
        val push = SyncPushRequest(
            foods = listOf(FoodDto("f1","custom",null,"Oats",null,379.0,13.0,7.0,67.0,null,100L,false)),
            logEntries = listOf(LogEntryDto("l1","2026-05-25","BREAKFAST","f1",140.0,100L,false)),
            dailyTarget = DailyTargetDto(2300,115,77,288,100L),
        )
        val pushResp: SyncPushResponse = client.post("/api/sync") {
            contentType(ContentType.Application.Json); setBody(push)
        }.body()
        assertTrue(pushResp.serverNow > 0)

        val pull: SyncPullResponse = client.get("/api/sync?since=0").body()
        assertEquals(1, pull.foods.size); assertEquals("Oats", pull.foods[0].name)
        assertEquals(1, pull.logEntries.size); assertEquals("l1", pull.logEntries[0].id)
        assertNotNull(pull.dailyTarget); assertEquals(2300, pull.dailyTarget!!.caloriesKcal)
    }

    @Test fun lww_server_takes_newer_row() = testApplication {
        val db = freshDb(); application { configure(db) }
        val client = authed()
        client.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(FoodDto("f1","custom",null,"v1",null,1.0,1.0,1.0,1.0,null,100L,false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        // Stale push (lower updated_at) is ignored
        client.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(FoodDto("f1","custom",null,"stale",null,1.0,1.0,1.0,1.0,null,50L,false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        val pull: SyncPullResponse = client.get("/api/sync?since=0").body()
        assertEquals(1, pull.foods.size)
        assertEquals("v1", pull.foods[0].name)
    }

    @Test fun since_filter_returns_only_newer() = testApplication {
        val db = freshDb(); application { configure(db) }
        val client = authed()
        client.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(
                    FoodDto("a","custom",null,"A",null,0.0,0.0,0.0,0.0,null,100L,false),
                    FoodDto("b","custom",null,"B",null,0.0,0.0,0.0,0.0,null,200L,false),
                ),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        val pull: SyncPullResponse = client.get("/api/sync?since=150").body()
        assertEquals(1, pull.foods.size)
        assertEquals("b", pull.foods[0].id)
    }

    @Test fun per_user_scoping() = testApplication {
        val db = freshDb()
        db.serverQueries.upsertUser("other", Passwords.hash("o"))
        application { configure(db) }
        val n = authed()
        n.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(FoodDto("x","custom",null,"mine",null,0.0,0.0,0.0,0.0,null,100L,false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        val other = createClient {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
            install(Auth) { basic { credentials { BasicAuthCredentials("other","o") }; sendWithoutRequest { true } } }
        }
        val pull: SyncPullResponse = other.get("/api/sync?since=0").body()
        assertEquals(emptyList(), pull.foods)
    }
}
```

- [ ] **Step 2: Run test (expected to fail)**

```bash
./gradlew :server:test --tests '*SyncRoutesTest*'
```

Expected: 404 / route not found.

- [ ] **Step 3: Implement storage helpers**

Create `server/src/main/kotlin/uk/kulikov/macroslite/server/Storage.kt`:

```kotlin
package uk.kulikov.macroslite.server

import uk.kulikov.macroslite.api.*
import uk.kulikov.macroslite.server.db.ServerDatabase

class Storage(private val db: ServerDatabase) {

    fun pull(userId: String, since: Long): SyncPullResponse {
        val q = db.serverQueries
        val foods = q.selectFoodsChangedSince(userId, since).executeAsList().map {
            FoodDto(it.id, it.source, it.off_barcode, it.name, it.brand,
                it.per_100g_calories, it.per_100g_protein_g, it.per_100g_fat_g, it.per_100g_carbs_g,
                it.image_url, it.updated_at, it.deleted == 1L)
        }
        val logs = q.selectLogEntriesChangedSince(userId, since).executeAsList().map {
            LogEntryDto(it.id, it.date, it.meal, it.food_id, it.grams, it.updated_at, it.deleted == 1L)
        }
        val targetRow = q.selectDailyTarget(userId).executeAsOneOrNull()
            ?.takeIf { it.updated_at > since }
        val target = targetRow?.let {
            DailyTargetDto(it.calories_kcal.toInt(), it.protein_g.toInt(), it.fat_g.toInt(), it.carbs_g.toInt(), it.updated_at)
        }
        return SyncPullResponse(foods, logs, target, serverNow = System.currentTimeMillis())
    }

    fun push(userId: String, req: SyncPushRequest): SyncPushResponse {
        val q = db.serverQueries
        for (f in req.foods) {
            val existing = q.selectFoodById(userId, f.id).executeAsOneOrNull()
            if (existing != null && existing.updated_at >= f.updatedAt) continue
            q.upsertFood(userId, f.id, f.source, f.offBarcode, f.name, f.brand,
                f.per100gCalories, f.per100gProteinG, f.per100gFatG, f.per100gCarbsG,
                f.imageUrl, f.updatedAt, if (f.deleted) 1L else 0L)
        }
        for (e in req.logEntries) {
            val existing = q.selectLogEntryById(userId, e.id).executeAsOneOrNull()
            if (existing != null && existing.updated_at >= e.updatedAt) continue
            q.upsertLogEntry(userId, e.id, e.date, e.meal, e.foodId, e.grams,
                e.updatedAt, if (e.deleted) 1L else 0L)
        }
        req.dailyTarget?.let { t ->
            val existing = q.selectDailyTarget(userId).executeAsOneOrNull()
            if (existing == null || t.updatedAt > existing.updated_at) {
                q.upsertDailyTarget(userId, t.caloriesKcal.toLong(), t.proteinG.toLong(),
                    t.fatG.toLong(), t.carbsG.toLong(), t.updatedAt)
            }
        }
        return SyncPushResponse(serverNow = System.currentTimeMillis())
    }

    fun gcOlderThan(cutoff: Long) {
        db.serverQueries.gcFoods(cutoff)
        db.serverQueries.gcLogEntries(cutoff)
    }
}
```

- [ ] **Step 4: Implement sync routes**

Create `server/src/main/kotlin/uk/kulikov/macroslite/server/SyncRoutes.kt`:

```kotlin
package uk.kulikov.macroslite.server

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import uk.kulikov.macroslite.api.ApiRoutes
import uk.kulikov.macroslite.api.SyncPushRequest

fun Route.syncRoutes(storage: Storage) {
    get(ApiRoutes.SYNC) {
        val user = call.principal<UserPrincipal>()!!
        val since = call.request.queryParameters[ApiRoutes.SINCE_PARAM]?.toLongOrNull() ?: 0L
        call.respond(storage.pull(user.userId, since))
    }
    post(ApiRoutes.SYNC) {
        val user = call.principal<UserPrincipal>()!!
        val body = call.receive<SyncPushRequest>()
        call.respond(HttpStatusCode.OK, storage.push(user.userId, body))
    }
}
```

- [ ] **Step 5: Wire routes + GC ticker into Application**

Edit `server/src/main/kotlin/uk/kulikov/macroslite/server/Application.kt`:

Replace the `routing { ... }` block in `fun Application.configure(db: ServerDatabase)` with:

```kotlin
    val storage = Storage(db)
    routing {
        get(ApiRoutes.HEALTHZ) { call.respondText("ok") }
        authenticate("auth-basic") {
            post(ApiRoutes.AUTH_CHECK) {
                val u = call.principal<UserPrincipal>()!!
                call.respondText("ok for ${u.userId}")
            }
            syncRoutes(storage)
        }
    }
    // GC tombstones at startup, then every 24h. Skipped under tests via env flag.
    if (System.getenv("MACROS_DISABLE_GC") != "1") {
        launch {
            while (true) {
                storage.gcOlderThan(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000)
                kotlinx.coroutines.delay(24L * 60 * 60 * 1000)
            }
        }
    }
```

Add the import line to the file: `import io.ktor.server.application.launch` — Ktor 3 exposes a CoroutineScope on `Application`; use `this.launch { ... }`.

If `launch` isn't directly available on `Application`, replace with:

```kotlin
    val gcScope = io.ktor.utils.io.CoroutineScope(kotlinx.coroutines.Dispatchers.Default)
    if (System.getenv("MACROS_DISABLE_GC") != "1") {
        gcScope.launch { ... same body ... }
    }
```

- [ ] **Step 6: Run tests**

```bash
./gradlew :server:test
```

Expected: PASS, all sync tests green (plus prior auth tests still pass).

- [ ] **Step 7: Smoke-run the server locally**

```bash
MACROS_ADMIN_USER=n MACROS_ADMIN_PASS=secret MACROS_DB_PATH=/tmp/macros-smoke.db ./gradlew :server:run &
SERVER_PID=$!
sleep 3
curl -s http://localhost:8080/healthz
curl -s -u n:secret -X POST http://localhost:8080/api/auth/check
kill $SERVER_PID
rm /tmp/macros-smoke.db
```

Expected:
- `healthz` → `ok`
- auth check → `ok for n`

- [ ] **Step 8: Commit**

```bash
git add server
git commit -m "feat(server): sync endpoints (push/pull) with LWW and tombstone GC"
```

---

## Task 8: Network client — Macros API + integration test vs Ktor testApplication

**Files:**
- Create: `shared/network/build.gradle.kts`
- Create: `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/HttpClientFactory.kt`
- Create: `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/MacrosApiClient.kt`
- Create: `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/Credentials.kt`
- Test: `shared/network/src/jvmTest/kotlin/uk/kulikov/macroslite/network/MacrosApiClientTest.kt`

- [ ] **Step 1: Replace `shared/network/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    androidTarget { compilations.all { kotlinOptions { jvmTarget = "17" } } }
    iosX64(); iosArm64(); iosSimulatorArm64()
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:api"))
            implementation(project(":shared:domain"))
            implementation(project(":shared:db"))
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.auth)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies { implementation(libs.ktor.client.okhttp) }
        jvmMain.dependencies { implementation(libs.ktor.client.cio) }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmTest.dependencies {
            implementation(project(":server"))
            implementation(libs.ktor.server.test)
            implementation(libs.sqldelight.sqlite.driver)
        }
    }
}

android {
    namespace = "uk.kulikov.macroslite.network"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
```

- [ ] **Step 2: Credentials model**

Create `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/Credentials.kt`:

```kotlin
package uk.kulikov.macroslite.network

data class ServerCredentials(
    val baseUrl: String,
    val user: String,
    val password: String,
)

data class OffCredentials(
    val user: String,
    val password: String,
    val userAgent: String = "MacrosLite/1.0 (n@kulikov.uk)",
)
```

- [ ] **Step 3: HTTP client factory**

Create `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/HttpClientFactory.kt`:

```kotlin
package uk.kulikov.macroslite.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BasicAuthCredentials
import io.ktor.client.plugins.auth.providers.basic
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object HttpClientFactory {

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun create(
        engine: HttpClientEngine? = null,
        basicAuth: BasicAuthCredentials? = null,
        userAgent: String = "MacrosLite/1.0",
        block: HttpClientConfig<*>.() -> Unit = {},
    ): HttpClient {
        val config: HttpClientConfig<*>.() -> Unit = {
            install(ContentNegotiation) { json(this@HttpClientFactory.json) }
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
            }
            install(UserAgent) { agent = userAgent }
            if (basicAuth != null) {
                install(Auth) { basic { credentials { basicAuth }; sendWithoutRequest { true } } }
            }
            install(Logging)
            block()
        }
        return if (engine == null) HttpClient(config) else HttpClient(engine, config)
    }
}
```

- [ ] **Step 4: Macros API client**

Create `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/MacrosApiClient.kt`:

```kotlin
package uk.kulikov.macroslite.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.providers.BasicAuthCredentials
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.takeFrom
import uk.kulikov.macroslite.api.ApiRoutes
import uk.kulikov.macroslite.api.SyncPullResponse
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.api.SyncPushResponse
import uk.kulikov.macroslite.domain.sync.MacrosSyncApi

class MacrosApiClient(
    private val creds: ServerCredentials,
    engine: HttpClientEngine? = null,
) : MacrosSyncApi {

    val http: HttpClient = HttpClientFactory.create(
        engine = engine,
        basicAuth = BasicAuthCredentials(creds.user, creds.password),
        userAgent = "MacrosLite/1.0 (client)",
    )

    private fun url(path: String): String = creds.baseUrl.trimEnd('/') + path

    suspend fun authCheck(): Boolean {
        val r: HttpResponse = http.post(url(ApiRoutes.AUTH_CHECK))
        return r.status == HttpStatusCode.OK
    }

    override suspend fun pull(since: Long): SyncPullResponse =
        http.get(url("${ApiRoutes.SYNC}?${ApiRoutes.SINCE_PARAM}=$since")).body()

    override suspend fun push(req: SyncPushRequest): SyncPushResponse =
        http.post(url(ApiRoutes.SYNC)) {
            contentType(ContentType.Application.Json)
            setBody(req)
        }.body()

    fun close() = http.close()
}
```

- [ ] **Step 5: Write the failing test (in-process Ktor test)**

Create `shared/network/src/jvmTest/kotlin/uk/kulikov/macroslite/network/MacrosApiClientTest.kt`:

```kotlin
package uk.kulikov.macroslite.network

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.engine.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.test.runTest
import uk.kulikov.macroslite.api.FoodDto
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.server.Passwords
import uk.kulikov.macroslite.server.configure
import uk.kulikov.macroslite.server.db.ServerDatabase
import java.net.ServerSocket
import java.util.Properties
import kotlin.test.*

private fun freePort(): Int = ServerSocket(0).use { it.localPort }

class MacrosApiClientTest {

    @Test fun push_and_pull_via_embedded_server() = runTest {
        val port = freePort()
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        ServerDatabase.Schema.create(driver)
        val db = ServerDatabase(driver).also { it.serverQueries.upsertUser("n", Passwords.hash("s")) }

        val server = embeddedServer(Netty, port = port) { configure(db) }.start(wait = false)
        try {
            val client = MacrosApiClient(ServerCredentials("http://127.0.0.1:$port", "n", "s"))
            assertTrue(client.authCheck())
            val pushResp = client.push(SyncPushRequest(
                foods = listOf(FoodDto("f1","custom",null,"Test",null,1.0,1.0,1.0,1.0,null,100L,false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
            assertTrue(pushResp.serverNow > 0)
            val pull = client.pull(0)
            assertEquals(1, pull.foods.size)
            assertEquals("Test", pull.foods[0].name)
            client.close()
        } finally {
            server.stop(100, 500)
        }
    }
}
```

- [ ] **Step 6: Run tests**

```bash
./gradlew :shared:network:jvmTest
```

Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add shared/network
git commit -m "feat(network): MacrosApiClient with basic auth + integration tests"
```

---

## Task 9: Network client — OpenFoodFacts + cache + tests

**Files:**
- Create: `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffDtos.kt`
- Create: `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffApiClient.kt`
- Create: `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffMapper.kt`
- Create: `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffCacheRepository.kt`
- Test: `shared/network/src/jvmTest/kotlin/uk/kulikov/macroslite/network/OffApiClientTest.kt`
- Test: `shared/network/src/jvmTest/kotlin/uk/kulikov/macroslite/network/OffCacheRepositoryTest.kt`

- [ ] **Step 1: OFF DTOs**

Create `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffDtos.kt`:

```kotlin
package uk.kulikov.macroslite.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OffProductResponse(
    val status: Int = 0,
    @SerialName("status_verbose") val statusVerbose: String? = null,
    val code: String? = null,
    val product: OffProduct? = null,
)

@Serializable
data class OffSearchResponse(
    val count: Int = 0,
    val page: Int = 0,
    val products: List<OffProduct> = emptyList(),
)

@Serializable
data class OffProduct(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    val brands: String? = null,
    val nutriments: OffNutriments? = null,
    @SerialName("image_url") val imageUrl: String? = null,
)

@Serializable
data class OffNutriments(
    @SerialName("energy-kcal_100g") val energyKcal100g: Double? = null,
    @SerialName("energy-kj_100g") val energyKj100g: Double? = null,
    @SerialName("proteins_100g") val proteins100g: Double? = null,
    @SerialName("fat_100g") val fat100g: Double? = null,
    @SerialName("carbohydrates_100g") val carbohydrates100g: Double? = null,
)
```

- [ ] **Step 2: OFF → domain mapper**

Create `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffMapper.kt`:

```kotlin
package uk.kulikov.macroslite.network

import uk.kulikov.macroslite.domain.model.Food

fun OffProduct.toFood(idForNew: String, now: Long): Food {
    val n = nutriments
    val kcal = n?.energyKcal100g ?: (n?.energyKj100g?.let { it / 4.184 }) ?: 0.0
    return Food(
        id = idForNew,
        source = "off",
        offBarcode = code,
        name = productName?.takeIf { it.isNotBlank() } ?: (code ?: "Unknown"),
        brand = brands?.split(",")?.firstOrNull()?.trim(),
        per100gCalories = kcal,
        per100gProteinG = n?.proteins100g ?: 0.0,
        per100gFatG = n?.fat100g ?: 0.0,
        per100gCarbsG = n?.carbohydrates100g ?: 0.0,
        imageUrl = imageUrl,
        updatedAt = now,
        deleted = false,
    )
}
```

- [ ] **Step 3: OFF client**

Create `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffApiClient.kt`:

```kotlin
package uk.kulikov.macroslite.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.providers.BasicAuthCredentials
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.Parameters

class OffApiClient(
    private val creds: OffCredentials,
    private val baseUrl: String = "https://world.openfoodfacts.org",
    engine: HttpClientEngine? = null,
) {
    val http: HttpClient = HttpClientFactory.create(
        engine = engine,
        basicAuth = BasicAuthCredentials(creds.user, creds.password),
        userAgent = creds.userAgent,
    )

    suspend fun lookupByBarcode(barcode: String): OffProductResponse =
        http.get("$baseUrl/api/v2/product/$barcode.json") {
            parameter("fields", "code,product_name,brands,nutriments,image_url")
        }.body()

    suspend fun search(query: String, pageSize: Int = 20): OffSearchResponse =
        http.get("$baseUrl/cgi/search.pl") {
            parameter("search_terms", query)
            parameter("json", "1")
            parameter("page_size", pageSize.toString())
            parameter("fields", "code,product_name,brands,nutriments,image_url")
        }.body()

    /** Returns true on HTTP 200; OFF returns 200 even on logical failures, so caller treats as best-effort. */
    suspend fun addProduct(
        barcode: String,
        productName: String,
        brand: String?,
        per100gCalories: Double,
        per100gProtein: Double,
        per100gFat: Double,
        per100gCarbs: Double,
    ): Boolean {
        val resp = http.post("$baseUrl/cgi/product_jqm2.php") {
            setBody(FormDataContent(Parameters.build {
                append("code", barcode)
                append("product_name", productName)
                if (!brand.isNullOrBlank()) append("brands", brand)
                append("nutriment_energy-kcal_100g", per100gCalories.toString())
                append("nutriment_proteins_100g", per100gProtein.toString())
                append("nutriment_fat_100g", per100gFat.toString())
                append("nutriment_carbohydrates_100g", per100gCarbs.toString())
                append("user_id", creds.user)
                append("password", creds.password)
            }))
        }
        return resp.status.value in 200..299
    }

    fun close() = http.close()
}
```

- [ ] **Step 4: Cache repository**

Create `shared/network/src/commonMain/kotlin/uk/kulikov/macroslite/network/OffCacheRepository.kt`:

```kotlin
package uk.kulikov.macroslite.network

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis

class OffCacheRepository(
    private val db: MacrosDatabase,
    private val client: OffApiClient,
    private val now: NowMillis,
    private val ttlMs: Long = 30L * 24 * 60 * 60 * 1000,
    private val json: Json = HttpClientFactory.json,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    private val barcodeListSerializer = ListSerializer(String.serializer())

    suspend fun lookupBarcode(barcode: String, forceFresh: Boolean = false): OffProductResponse? = withContext(io) {
        val cached = db.macrosQueries.selectProductCache(barcode).executeAsOneOrNull()
        val fresh = cached != null && (now.now() - cached.fetched_at) < ttlMs
        if (!forceFresh && cached != null && fresh) {
            return@withContext json.decodeFromString(OffProductResponse.serializer(), cached.json)
        }
        try {
            val live = client.lookupByBarcode(barcode)
            db.macrosQueries.upsertProductCache(barcode, json.encodeToString(OffProductResponse.serializer(), live), now.now())
            live
        } catch (_: Throwable) {
            cached?.let { json.decodeFromString(OffProductResponse.serializer(), it.json) }
        }
    }

    suspend fun search(query: String): OffSearchResponse = withContext(io) {
        val cached = db.macrosQueries.selectSearchCache(query).executeAsOneOrNull()
        val fresh = cached != null && (now.now() - cached.fetched_at) < ttlMs
        if (cached != null && fresh) {
            val barcodes = json.decodeFromString(barcodeListSerializer, cached.barcodes_json)
            val products = barcodes.mapNotNull { lookupBarcode(it)?.product }
            return@withContext OffSearchResponse(count = products.size, page = 1, products = products)
        }
        val live = client.search(query)
        val codes = live.products.mapNotNull { it.code }
        db.macrosQueries.upsertSearchCache(query, json.encodeToString(barcodeListSerializer, codes), now.now())
        // also store each individual product
        live.products.forEach { p ->
            p.code?.let { code ->
                val wrapped = OffProductResponse(status = 1, code = code, product = p)
                db.macrosQueries.upsertProductCache(code, json.encodeToString(OffProductResponse.serializer(), wrapped), now.now())
            }
        }
        live
    }

    suspend fun prune() = withContext(io) {
        val cutoff = now.now() - ttlMs
        db.macrosQueries.pruneCacheOlderThan(cutoff)
        db.macrosQueries.pruneSearchCacheOlderThan(cutoff)
    }
}
```

- [ ] **Step 5: Write the failing tests**

Create `shared/network/src/jvmTest/kotlin/uk/kulikov/macroslite/network/OffApiClientTest.kt`:

```kotlin
package uk.kulikov.macroslite.network

import io.ktor.client.engine.mock.*
import io.ktor.http.*
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class OffApiClientTest {

    private fun mockEngine(json: String, expectedPath: String): MockEngine = MockEngine { req ->
        assertTrue(req.url.encodedPath.startsWith(expectedPath), "path = ${req.url.encodedPath}")
        respond(ByteReadChannel(json), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    @Test fun barcode_lookup_parses_response() = runTest {
        val payload = """{"status":1,"code":"123","product":{"code":"123","product_name":"Oats","brands":"Quaker","nutriments":{"energy-kcal_100g":379,"proteins_100g":13,"fat_100g":7,"carbohydrates_100g":67},"image_url":"http://x/y.jpg"}}"""
        val engine = mockEngine(payload, "/api/v2/product/123.json")
        val client = OffApiClient(OffCredentials("u","p"), engine = engine)
        val r = client.lookupByBarcode("123")
        assertEquals(1, r.status)
        assertEquals("Oats", r.product?.productName)
        assertEquals(379.0, r.product?.nutriments?.energyKcal100g)
    }

    @Test fun mapper_handles_kj_only() {
        val p = OffProduct(code = "1", productName = "x", nutriments = OffNutriments(energyKj100g = 1000.0))
        val f = p.toFood("new", now = 1L)
        // 1000 kJ ≈ 239 kcal
        assertEquals(239.0, kotlin.math.round(f.per100gCalories))
    }
}
```

Create `shared/network/src/jvmTest/kotlin/uk/kulikov/macroslite/network/OffCacheRepositoryTest.kt`:

```kotlin
package uk.kulikov.macroslite.network

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis
import java.util.Properties
import kotlin.test.*

private class TickClock(start: Long = 1_000_000L, val step: Long = 1) : NowMillis {
    var t = start
    override fun now(): Long { val v = t; t += step; return v }
}

class OffCacheRepositoryTest {

    private fun freshDb(): MacrosDatabase {
        val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        MacrosDatabase.Schema.create(d)
        return MacrosDatabase(d)
    }

    @Test fun second_lookup_hits_cache() = runTest {
        val db = freshDb()
        var hits = 0
        val engine = MockEngine { _ ->
            hits++
            respond(ByteReadChannel("""{"status":1,"code":"1","product":{"code":"1","product_name":"X"}}"""),
                HttpStatusCode.OK, headersOf("Content-Type","application/json"))
        }
        val client = OffApiClient(OffCredentials("u","p"), engine = engine)
        val repo = OffCacheRepository(db, client, TickClock())
        repo.lookupBarcode("1"); repo.lookupBarcode("1"); repo.lookupBarcode("1")
        assertEquals(1, hits)
    }
}
```

- [ ] **Step 6: Add mock engine dependency for tests**

Append to `shared/network/build.gradle.kts` `sourceSets { jvmTest.dependencies { ... } }` block:

```kotlin
implementation("io.ktor:ktor-client-mock:3.0.3")
```

- [ ] **Step 7: Run tests**

```bash
./gradlew :shared:network:jvmTest
```

Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add shared/network
git commit -m "feat(network): OpenFoodFacts client with read-through cache + write product"
```

---

## Task 10: composeApp scaffold (Android entry, Nav 3, AppContainer, Settings storage)

**Files:**
- Create: `composeApp/build.gradle.kts`
- Create: `composeApp/src/androidMain/AndroidManifest.xml`
- Create: `composeApp/src/androidMain/kotlin/uk/kulikov/macroslite/MacrosApplication.kt`
- Create: `composeApp/src/androidMain/kotlin/uk/kulikov/macroslite/MainActivity.kt`
- Create: `composeApp/src/androidMain/kotlin/uk/kulikov/macroslite/AndroidAppContainer.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/App.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/AppContainer.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/LocalAppContainer.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/core/ViewModel.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/core/SettingsRepository.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/nav/Routes.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/nav/NavGraph.kt`

- [ ] **Step 1: Replace `composeApp/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    androidTarget { compilations.all { kotlinOptions { jvmTarget = "17" } } }
    jvm("desktop")
    iosX64(); iosArm64(); iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:api"))
            implementation(project(":shared:db"))
            implementation(project(":shared:domain"))
            implementation(project(":shared:network"))

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)

            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
            implementation(libs.multiplatform.settings)
            implementation(libs.multiplatform.settings.no.arg)
            implementation(libs.multiplatform.settings.coroutines)
            implementation(libs.androidx.navigation3.runtime)
            implementation(libs.androidx.navigation3.ui)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.lifecycle.runtime)
            implementation(libs.kotlinx.coroutines.android)
        }
        val desktopMain by getting
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

android {
    namespace = "uk.kulikov.macroslite"
    compileSdk = 35
    defaultConfig {
        applicationId = "uk.kulikov.macroslite"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes { release { isMinifyEnabled = false } }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

compose.desktop {
    application {
        mainClass = "uk.kulikov.macroslite.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg)
            packageName = "MacrosLite"
        }
    }
}
```

- [ ] **Step 2: Android manifest**

Create `composeApp/src/androidMain/AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">
    <uses-permission android:name="android.permission.INTERNET"/>
    <application
        android:name=".MacrosApplication"
        android:label="Macros Lite"
        android:allowBackup="true"
        android:usesCleartextTraffic="true"
        android:theme="@android:style/Theme.Material.Light.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
```

`usesCleartextTraffic=true` is required to talk to the local Ktor server over `http://10.0.2.2:8080` from the Android emulator.

- [ ] **Step 3: Common ViewModel base**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/core/ViewModel.kt`:

```kotlin
package uk.kulikov.macroslite.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

abstract class ViewModel {
    protected val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    open fun onCleared() { scope.cancel() }
}

@Composable
inline fun <reified VM : ViewModel> rememberViewModel(crossinline factory: () -> VM): VM {
    val vm = remember { factory() }
    DisposableEffect(vm) { onDispose { vm.onCleared() } }
    return vm
}
```

- [ ] **Step 4: Settings repository (wraps multiplatform-settings)**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/core/SettingsRepository.kt`:

```kotlin
package uk.kulikov.macroslite.core

import com.russhwolf.settings.Settings
import com.russhwolf.settings.contains
import uk.kulikov.macroslite.network.OffCredentials
import uk.kulikov.macroslite.network.ServerCredentials

class SettingsRepository(private val store: Settings) {
    private object K {
        const val SRV_URL = "server.baseUrl"
        const val SRV_USER = "server.user"
        const val SRV_PASS = "server.password"
        const val OFF_USER = "off.user"
        const val OFF_PASS = "off.password"
        const val LAST_SYNC = "lastSyncAt"
    }

    fun getServerCredentials(): ServerCredentials? {
        if (K.SRV_URL !in store || K.SRV_USER !in store) return null
        return ServerCredentials(
            baseUrl = store.getString(K.SRV_URL, ""),
            user    = store.getString(K.SRV_USER, ""),
            password = store.getString(K.SRV_PASS, ""),
        )
    }
    fun setServerCredentials(c: ServerCredentials) {
        store.putString(K.SRV_URL, c.baseUrl)
        store.putString(K.SRV_USER, c.user)
        store.putString(K.SRV_PASS, c.password)
    }

    fun getOffCredentials(): OffCredentials? {
        if (K.OFF_USER !in store) return null
        return OffCredentials(
            user = store.getString(K.OFF_USER, ""),
            password = store.getString(K.OFF_PASS, ""),
        )
    }
    fun setOffCredentials(c: OffCredentials) {
        store.putString(K.OFF_USER, c.user)
        store.putString(K.OFF_PASS, c.password)
    }

    fun setLastSync(ts: Long) = store.putLong(K.LAST_SYNC, ts)
    fun getLastSync(): Long = store.getLong(K.LAST_SYNC, 0L)
}
```

- [ ] **Step 5: AppContainer (DI interface)**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/AppContainer.kt`:

```kotlin
package uk.kulikov.macroslite

import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.SystemClockMillis
import uk.kulikov.macroslite.domain.Uuid4Gen
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import uk.kulikov.macroslite.domain.sync.SyncOrchestrator
import uk.kulikov.macroslite.network.MacrosApiClient
import uk.kulikov.macroslite.network.OffApiClient
import uk.kulikov.macroslite.network.OffCacheRepository
import uk.kulikov.macroslite.network.OffCredentials
import uk.kulikov.macroslite.network.ServerCredentials

interface AppContainer {
    val db: MacrosDatabase
    val settings: SettingsRepository
    val now: NowMillis
    val ids: IdGen
    val foodRepo: FoodRepository
    val logRepo: LogEntryRepository
    val targetRepo: DailyTargetRepository

    /** Rebuilt whenever credentials change. */
    fun macrosApi(): MacrosApiClient?
    fun offApi(): OffApiClient?
    fun offCache(): OffCacheRepository?
    fun syncOrchestrator(): SyncOrchestrator?
}

abstract class BaseAppContainer(
    override val db: MacrosDatabase,
    override val settings: SettingsRepository,
) : AppContainer {
    override val now: NowMillis = SystemClockMillis
    override val ids: IdGen = Uuid4Gen
    override val foodRepo by lazy { FoodRepository(db, now, ids) }
    override val logRepo by lazy { LogEntryRepository(db, now, ids) }
    override val targetRepo by lazy { DailyTargetRepository(db, now) }

    private var cachedMacros: Pair<ServerCredentials, MacrosApiClient>? = null
    private var cachedOff: Pair<OffCredentials, OffApiClient>? = null

    override fun macrosApi(): MacrosApiClient? {
        val creds = settings.getServerCredentials() ?: return null
        cachedMacros?.let { if (it.first == creds) return it.second else it.second.close() }
        val client = MacrosApiClient(creds)
        cachedMacros = creds to client
        return client
    }
    override fun offApi(): OffApiClient? {
        val creds = settings.getOffCredentials() ?: return null
        cachedOff?.let { if (it.first == creds) return it.second else it.second.close() }
        val client = OffApiClient(creds)
        cachedOff = creds to client
        return client
    }
    override fun offCache(): OffCacheRepository? =
        offApi()?.let { OffCacheRepository(db, it, now) }
    override fun syncOrchestrator(): SyncOrchestrator? =
        macrosApi()?.let { SyncOrchestrator(db, it, foodRepo, logRepo, targetRepo, now) }
}
```

- [ ] **Step 6: CompositionLocal for the container**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/LocalAppContainer.kt`:

```kotlin
package uk.kulikov.macroslite

import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
```

- [ ] **Step 7: Nav routes**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/nav/Routes.kt`:

```kotlin
package uk.kulikov.macroslite.nav

import kotlinx.serialization.Serializable

sealed interface Route {
    @Serializable data class Home(val isoDate: String) : Route
    @Serializable data object History : Route
    @Serializable data class AddFood(val isoDate: String, val meal: String) : Route
    @Serializable data class BarcodeEntry(val isoDate: String, val meal: String) : Route
    @Serializable data class Search(val isoDate: String, val meal: String) : Route
    @Serializable data class ManualFood(val isoDate: String, val meal: String, val prefillBarcode: String? = null) : Route
    @Serializable data class Portion(val isoDate: String, val meal: String, val foodId: String) : Route
    @Serializable data object Settings : Route
}
```

- [ ] **Step 8: NavGraph using Nav 3**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/nav/NavGraph.kt`:

```kotlin
package uk.kulikov.macroslite.nav

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.entry
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
import uk.kulikov.macroslite.ui.add.AddFoodScreen
import uk.kulikov.macroslite.ui.add.BarcodeEntryScreen
import uk.kulikov.macroslite.ui.add.ManualFoodScreen
import uk.kulikov.macroslite.ui.add.SearchScreen
import uk.kulikov.macroslite.ui.history.HistoryScreen
import uk.kulikov.macroslite.ui.home.HomeScreen
import uk.kulikov.macroslite.ui.portion.PortionScreen
import uk.kulikov.macroslite.ui.settings.SettingsScreen

@Composable
fun MacrosNavGraph(initialIsoDate: String) {
    val backStack: NavBackStack = rememberNavBackStack(Route.Home(initialIsoDate))
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<Route.Home> { key ->
                HomeScreen(
                    date = LocalDate.parse(key.isoDate),
                    onPickDate = { d -> backStack.add(Route.Home(d.toString())) },
                    onOpenSettings = { backStack.add(Route.Settings) },
                    onOpenHistory = { backStack.add(Route.History) },
                    onAddFood = { meal -> backStack.add(Route.AddFood(key.isoDate, meal.name)) },
                )
            }
            entry<Route.History> {
                HistoryScreen(onOpenDate = { d -> backStack.add(Route.Home(d.toString())) })
            }
            entry<Route.AddFood> { key ->
                AddFoodScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    onBarcode = { backStack.add(Route.BarcodeEntry(key.isoDate, key.meal)) },
                    onSearch = { backStack.add(Route.Search(key.isoDate, key.meal)) },
                    onManual = { backStack.add(Route.ManualFood(key.isoDate, key.meal)) },
                )
            }
            entry<Route.BarcodeEntry> { key ->
                BarcodeEntryScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    onFoundFood = { foodId -> backStack.add(Route.Portion(key.isoDate, key.meal, foodId)) },
                    onNotFound = { code -> backStack.add(Route.ManualFood(key.isoDate, key.meal, code)) },
                )
            }
            entry<Route.Search> { key ->
                SearchScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    onPick = { foodId -> backStack.add(Route.Portion(key.isoDate, key.meal, foodId)) },
                )
            }
            entry<Route.ManualFood> { key ->
                ManualFoodScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    prefillBarcode = key.prefillBarcode,
                    onSaved = { foodId -> backStack.add(Route.Portion(key.isoDate, key.meal, foodId)) },
                )
            }
            entry<Route.Portion> { key ->
                PortionScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal), foodId = key.foodId,
                    onAdded = { repeat(backStack.size - 1) { backStack.removeLastOrNull() } },
                )
            }
            entry<Route.Settings> { SettingsScreen() }
        },
    )
}
```

- [ ] **Step 9: Root App composable**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/App.kt`:

```kotlin
package uk.kulikov.macroslite

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.nav.MacrosNavGraph

@Composable
fun App(container: AppContainer) {
    LaunchedEffect(container) {
        container.targetRepo.seedIfMissing(DailyTarget.SCREENSHOT_DEFAULT)
    }
    CompositionLocalProvider(LocalAppContainer provides container) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    MacrosNavGraph(initialIsoDate = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault()).toString())
                }
            }
        }
    }
}
```

- [ ] **Step 10: Android entry**

Create `composeApp/src/androidMain/kotlin/uk/kulikov/macroslite/MacrosApplication.kt`:

```kotlin
package uk.kulikov.macroslite

import android.app.Application

class MacrosApplication : Application() {
    lateinit var container: AppContainer
    override fun onCreate() {
        super.onCreate()
        container = AndroidAppContainer(this)
    }
}
```

Create `composeApp/src/androidMain/kotlin/uk/kulikov/macroslite/AndroidAppContainer.kt`:

```kotlin
package uk.kulikov.macroslite

import android.content.Context
import com.russhwolf.settings.SharedPreferencesSettings
import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.DbDriverFactory
import uk.kulikov.macroslite.db.createDatabase

class AndroidAppContainer(context: Context) : BaseAppContainer(
    db = createDatabase(DbDriverFactory(context.applicationContext)),
    settings = SettingsRepository(
        SharedPreferencesSettings(context.applicationContext.getSharedPreferences("macros", Context.MODE_PRIVATE))
    ),
)
```

Create `composeApp/src/androidMain/kotlin/uk/kulikov/macroslite/MainActivity.kt`:

```kotlin
package uk.kulikov.macroslite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as MacrosApplication).container
        setContent { App(container) }
    }
}
```

- [ ] **Step 11: Stub UI screen files (placeholders for Tasks 11–15)**

The nav graph references screens that don't exist yet. Create minimal placeholder composables so the build compiles. Each placeholder shows a single Text composable; later tasks replace them in full.

```bash
mkdir -p /Users/lionzxy/private/macros-lite/composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/{home,add,portion,history,settings}
```

Create the following placeholder files; each contains just the function signature referenced from `NavGraph.kt` plus a `Text("...")` body:

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/HomeScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.home
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
@Composable fun HomeScreen(
    date: LocalDate, onPickDate: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit, onOpenHistory: () -> Unit,
    onAddFood: (Meal) -> Unit,
) { Text("Home placeholder for $date") }
```

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/AddFoodScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
@Composable fun AddFoodScreen(
    date: LocalDate, meal: Meal,
    onBarcode: () -> Unit, onSearch: () -> Unit, onManual: () -> Unit,
) { Text("AddFood placeholder") }
```

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/BarcodeEntryScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
@Composable fun BarcodeEntryScreen(
    date: LocalDate, meal: Meal,
    onFoundFood: (String) -> Unit, onNotFound: (String) -> Unit,
) { Text("BarcodeEntry placeholder") }
```

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/SearchScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
@Composable fun SearchScreen(
    date: LocalDate, meal: Meal,
    onPick: (String) -> Unit,
) { Text("Search placeholder") }
```

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/ManualFoodScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
@Composable fun ManualFoodScreen(
    date: LocalDate, meal: Meal, prefillBarcode: String?,
    onSaved: (String) -> Unit,
) { Text("ManualFood placeholder") }
```

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/portion/PortionScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.portion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
@Composable fun PortionScreen(
    date: LocalDate, meal: Meal, foodId: String,
    onAdded: () -> Unit,
) { Text("Portion placeholder for $foodId") }
```

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/history/HistoryScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.history
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
@Composable fun HistoryScreen(onOpenDate: (LocalDate) -> Unit) { Text("History placeholder") }
```

`composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/settings/SettingsScreen.kt`:
```kotlin
package uk.kulikov.macroslite.ui.settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
@Composable fun SettingsScreen() { Text("Settings placeholder") }
```

- [ ] **Step 12: Build the Android APK**

```bash
./gradlew :composeApp:assembleDebug --console=plain
```

Expected: BUILD SUCCESSFUL. APK at `composeApp/build/outputs/apk/debug/composeApp-debug.apk`.

- [ ] **Step 13: Commit**

```bash
git add composeApp
git commit -m "feat(app): composeApp scaffold with Nav 3, AppContainer, Settings, placeholder screens"
```

---

## Task 11: Settings screen

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/settings/SettingsScreen.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/settings/SettingsViewModel.kt`

- [ ] **Step 1: SettingsViewModel**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/settings/SettingsViewModel.kt`:

```kotlin
package uk.kulikov.macroslite.ui.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.core.ViewModel
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.network.OffCredentials
import uk.kulikov.macroslite.network.ServerCredentials

data class SettingsUiState(
    val serverUrl: String = "",
    val serverUser: String = "",
    val serverPass: String = "",
    val offUser: String = "",
    val offPass: String = "",
    val targetCals: String = "",
    val targetProtein: String = "",
    val targetFat: String = "",
    val targetCarbs: String = "",
    val testServerResult: String? = null,
    val syncBanner: String? = null,
)

class SettingsViewModel(private val app: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        scope.launch {
            val srv = app.settings.getServerCredentials()
            val off = app.settings.getOffCredentials()
            val target = app.targetRepo.get() ?: DailyTarget.SCREENSHOT_DEFAULT
            _state.update {
                it.copy(
                    serverUrl = srv?.baseUrl ?: defaultServerUrl(),
                    serverUser = srv?.user ?: "",
                    serverPass = srv?.password ?: "",
                    offUser = off?.user ?: "",
                    offPass = off?.password ?: "",
                    targetCals = target.caloriesKcal.toString(),
                    targetProtein = target.proteinG.toString(),
                    targetFat = target.fatG.toString(),
                    targetCarbs = target.carbsG.toString(),
                )
            }
        }
    }

    private fun defaultServerUrl(): String = "http://10.0.2.2:8080"

    fun onServerUrl(v: String) = _state.update { it.copy(serverUrl = v) }
    fun onServerUser(v: String) = _state.update { it.copy(serverUser = v) }
    fun onServerPass(v: String) = _state.update { it.copy(serverPass = v) }
    fun onOffUser(v: String) = _state.update { it.copy(offUser = v) }
    fun onOffPass(v: String) = _state.update { it.copy(offPass = v) }
    fun onCals(v: String) = _state.update { it.copy(targetCals = v.filter(Char::isDigit)) }
    fun onProtein(v: String) = _state.update { it.copy(targetProtein = v.filter(Char::isDigit)) }
    fun onFat(v: String) = _state.update { it.copy(targetFat = v.filter(Char::isDigit)) }
    fun onCarbs(v: String) = _state.update { it.copy(targetCarbs = v.filter(Char::isDigit)) }

    fun save() {
        val s = _state.value
        app.settings.setServerCredentials(ServerCredentials(s.serverUrl.trim(), s.serverUser.trim(), s.serverPass))
        app.settings.setOffCredentials(OffCredentials(s.offUser.trim(), s.offPass))
        scope.launch {
            app.targetRepo.upsert(DailyTarget(
                caloriesKcal = s.targetCals.toIntOrNull() ?: 0,
                proteinG = s.targetProtein.toIntOrNull() ?: 0,
                fatG = s.targetFat.toIntOrNull() ?: 0,
                carbsG = s.targetCarbs.toIntOrNull() ?: 0,
                updatedAt = 0L,
            ))
        }
    }

    fun testServer() {
        scope.launch {
            save()
            val api = app.macrosApi()
            val ok = runCatching { api?.authCheck() ?: false }.getOrDefault(false)
            _state.update { it.copy(testServerResult = if (ok) "Server: ok" else "Server: failed") }
        }
    }

    fun syncNow() {
        scope.launch {
            save()
            val sync = app.syncOrchestrator()
            val result = runCatching { sync?.syncNow() }.getOrNull()
            val banner = when {
                sync == null -> "Configure server first"
                result == null -> "Sync error"
                result.toString().startsWith("Ok") -> "Sync ok"
                else -> "Sync error"
            }
            _state.update { it.copy(syncBanner = banner) }
            app.settings.setLastSync(app.now.now())
        }
    }
}
```

- [ ] **Step 2: Settings UI**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/settings/SettingsScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.core.rememberViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val container = LocalAppContainer.current
    val vm = rememberViewModel { SettingsViewModel(container) }
    val state by vm.state.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Daily targets", style = MaterialTheme.typography.titleMedium)
            NumField("Calories (kcal)", state.targetCals, vm::onCals)
            NumField("Protein (g)", state.targetProtein, vm::onProtein)
            NumField("Fat (g)", state.targetFat, vm::onFat)
            NumField("Carbohydrates (g)", state.targetCarbs, vm::onCarbs)

            Divider()
            Text("Server", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = state.serverUrl, onValueChange = vm::onServerUrl, label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = state.serverUser, onValueChange = vm::onServerUser, label = { Text("User") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = state.serverPass, onValueChange = vm::onServerPass, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::testServer) { Text("Test connection") }
                Button(onClick = vm::syncNow) { Text("Sync now") }
            }
            state.testServerResult?.let { Text(it) }
            state.syncBanner?.let { Text(it) }

            Divider()
            Text("OpenFoodFacts", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = state.offUser, onValueChange = vm::onOffUser, label = { Text("User") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = state.offPass, onValueChange = vm::onOffPass, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(16.dp))
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth()) { Text("Save") }
        }
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
```

- [ ] **Step 3: Build**

```bash
./gradlew :composeApp:assembleDebug
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/settings
git commit -m "feat(ui): settings screen with server/OFF creds and targets"
```

---

## Task 12: Home screen (progress header + meal cards)

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/HomeScreen.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/HomeViewModel.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/MacroProgress.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/MealCard.kt`

- [ ] **Step 1: HomeViewModel**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/HomeViewModel.kt`:

```kotlin
package uk.kulikov.macroslite.ui.home

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.core.ViewModel
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal

data class HomeMealEntry(
    val entry: LogEntry,
    val food: Food?,
) {
    val kcal get() = food?.let { it.per100gCalories * entry.grams / 100.0 } ?: 0.0
    val protein get() = food?.let { it.per100gProteinG * entry.grams / 100.0 } ?: 0.0
    val fat get() = food?.let { it.per100gFatG * entry.grams / 100.0 } ?: 0.0
    val carbs get() = food?.let { it.per100gCarbsG * entry.grams / 100.0 } ?: 0.0
}

data class HomeUiState(
    val date: LocalDate,
    val target: DailyTarget = DailyTarget.SCREENSHOT_DEFAULT,
    val entriesByMeal: Map<Meal, List<HomeMealEntry>> = Meal.entries.associateWith { emptyList() },
) {
    val totalKcal: Double get() = entriesByMeal.values.flatten().sumOf { it.kcal }
    val totalProtein: Double get() = entriesByMeal.values.flatten().sumOf { it.protein }
    val totalFat: Double get() = entriesByMeal.values.flatten().sumOf { it.fat }
    val totalCarbs: Double get() = entriesByMeal.values.flatten().sumOf { it.carbs }
}

class HomeViewModel(
    private val app: AppContainer,
    initialDate: LocalDate,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(date = initialDate))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init { observe(initialDate) }

    fun setDate(d: LocalDate) {
        _state.update { it.copy(date = d) }
        observe(d)
    }

    fun delete(entryId: String) {
        scope.launch { app.logRepo.softDelete(entryId) }
    }

    private var watcher: kotlinx.coroutines.Job? = null
    private fun observe(date: LocalDate) {
        watcher?.cancel()
        watcher = scope.launch {
            combine(
                app.logRepo.observeByDate(date),
                app.foodRepo.observeAll(),
                app.targetRepo.observe(),
            ) { entries, foods, target ->
                val foodById = foods.associateBy { it.id }
                val byMeal = entries.groupBy { it.meal }
                    .mapValues { (_, list) -> list.map { HomeMealEntry(it, foodById[it.foodId]) } }
                val full = Meal.entries.associateWith { byMeal[it].orEmpty() }
                HomeUiState(date = date, target = target ?: DailyTarget.SCREENSHOT_DEFAULT, entriesByMeal = full)
            }.collect { ui -> _state.value = ui }
        }
    }
}
```

- [ ] **Step 2: Macro progress component**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/MacroProgress.kt`:

```kotlin
package uk.kulikov.macroslite.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun MacroBar(label: String, current: Double, target: Int, color: Color) {
    val pct = if (target > 0) (current / target).coerceIn(0.0, 1.0).toFloat() else 0f
    Column(Modifier.padding(horizontal = 6.dp)) {
        Text(label, color = color, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { pct },
            color = color,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        Text(
            text = "${current.toInt()} / $target g",
            color = color,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

object MacroColors {
    val Carbs   = Color(0xFFE91E63)
    val Protein = Color(0xFF1E88E5)
    val Fat     = Color(0xFFFFC107)
    val Kcal    = Color(0xFF1E88E5)
}
```

- [ ] **Step 3: Meal card component**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/MealCard.kt`:

```kotlin
package uk.kulikov.macroslite.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Meal

private fun perMealTarget(target: Int): Int = (target / 4f).toInt()  // rough split for the visual

@Composable
fun MealCard(
    meal: Meal,
    entries: List<HomeMealEntry>,
    target: DailyTarget,
    onAdd: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val mealTitle = meal.name.lowercase().replaceFirstChar(Char::titlecase)
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mealTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { /* meal-level menu placeholder */ }) {
                    Icon(Icons.Default.MoreVert, contentDescription = null)
                }
            }
            // Three-stripe meal accent (carb/protein/fat)
            Row(Modifier.fillMaxWidth().height(3.dp)) {
                Box(Modifier.weight(1f).background(MacroColors.Carbs))
                Box(Modifier.weight(1f).background(MacroColors.Protein))
                Box(Modifier.weight(1f).background(MacroColors.Fat))
            }
            Spacer(Modifier.height(8.dp))

            entries.forEach { item ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.food?.name ?: "(deleted food)", fontWeight = FontWeight.Medium)
                        Text("${item.food?.brand ?: ""}${if (item.food?.brand != null) ", " else ""}${item.entry.grams.toInt()} g",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                    Text("${item.kcal.toInt()}", fontWeight = FontWeight.Bold, color = MacroColors.Kcal)
                    IconButton(onClick = { onDelete(item.entry.id) }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "delete")
                    }
                }
            }

            // Per-meal totals bar
            val kcal = entries.sumOf { it.kcal }
            val p = entries.sumOf { it.protein }
            val f = entries.sumOf { it.fat }
            val c = entries.sumOf { it.carbs }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                MealMacro("${c.toInt()} / ${perMealTarget(target.carbsG)}", "Carbohydrate", MacroColors.Carbs)
                MealMacro("${p.toInt()} / ${perMealTarget(target.proteinG)}", "Protein", MacroColors.Protein)
                MealMacro("${f.toInt()} / ${perMealTarget(target.fatG)}", "Fat", MacroColors.Fat)
                MealMacro("${kcal.toInt()} / ${perMealTarget(target.caloriesKcal)}", "Calories", MacroColors.Kcal)
            }

            TextButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null, tint = MacroColors.Carbs)
                Spacer(Modifier.width(6.dp))
                Text("Add food", color = MacroColors.Carbs)
            }
        }
    }
}

@Composable
private fun MealMacro(value: String, label: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

```

At the top of the file, add these two imports (if not already present):

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
```

- [ ] **Step 4: Home screen layout**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home/HomeScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.core.rememberViewModel
import uk.kulikov.macroslite.domain.model.Meal

private val Brand = Color(0xFFFF6E5B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    date: LocalDate,
    onPickDate: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onAddFood: (Meal) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm = rememberViewModel { HomeViewModel(container, date) }
    val state by vm.state.collectAsState()

    val today = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault())
    val title = if (state.date == today) "Today" else state.date.toString()

    Scaffold(
        topBar = {
            Column(Modifier.background(Brand)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onPickDate(state.date.minus(DatePeriod(days = 1))) }) {
                        Icon(Icons.Default.ChevronLeft, null, tint = Color.White)
                    }
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { onPickDate(state.date.plus(DatePeriod(days = 1))) }) {
                        Icon(Icons.Default.ChevronRight, null, tint = Color.White)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.MoreVert, null, tint = Color.White)
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = false, onClick = onOpenSettings,
                    icon = { Icon(androidx.compose.material.icons.Icons.Default.Person, null) }, label = { Text("Profile") })
                NavigationBarItem(selected = false, onClick = onOpenHistory,
                    icon = { Icon(androidx.compose.material.icons.Icons.Default.PieChart, null) }, label = { Text("Stats") })
                NavigationBarItem(selected = true, onClick = { /* already home */ },
                    icon = { Icon(androidx.compose.material.icons.Icons.Default.Book, null) }, label = { Text("Diary") })
                NavigationBarItem(selected = false, onClick = onOpenSettings,
                    icon = { Icon(androidx.compose.material.icons.Icons.Default.Settings, null) }, label = { Text("Settings") })
            }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.weight(1f)) { MacroBar("Carbohydrate", state.totalCarbs, state.target.carbsG, MacroColors.Carbs) }
                        Box(Modifier.weight(1f)) { MacroBar("Protein",      state.totalProtein, state.target.proteinG, MacroColors.Protein) }
                        Box(Modifier.weight(1f)) { MacroBar("Fat",          state.totalFat, state.target.fatG, MacroColors.Fat) }
                    }
                    LinearProgressIndicator(
                        progress = { ((state.totalKcal / state.target.caloriesKcal).coerceIn(0.0, 1.0)).toFloat() },
                        color = MacroColors.Kcal,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    )
                    Text(
                        "${state.totalKcal.toInt()} / ${state.target.caloriesKcal} kcal",
                        color = MacroColors.Kcal, modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
            items(Meal.entries) { meal ->
                MealCard(
                    meal = meal,
                    entries = state.entriesByMeal[meal].orEmpty(),
                    target = state.target,
                    onAdd = { onAddFood(meal) },
                    onDelete = vm::delete,
                )
            }
        }
    }
}
```

- [ ] **Step 5: Build**

```bash
./gradlew :composeApp:assembleDebug
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
git add composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/home
git commit -m "feat(ui): home screen with macro progress and meal cards"
```

---

## Task 13: Add food flow (tabs + Barcode/Search/Manual)

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/AddFoodScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/BarcodeEntryScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/SearchScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/ManualFoodScreen.kt`

- [ ] **Step 1: AddFoodScreen (entry tabs)**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/AddFoodScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.add

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(
    date: LocalDate, meal: Meal,
    onBarcode: () -> Unit, onSearch: () -> Unit, onManual: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Add to ${meal.name.lowercase()}") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBarcode, modifier = Modifier.fillMaxWidth()) { Text("Enter barcode") }
            Button(onClick = onSearch, modifier = Modifier.fillMaxWidth()) { Text("Search") }
            Button(onClick = onManual, modifier = Modifier.fillMaxWidth()) { Text("Add new food manually") }
        }
    }
}
```

- [ ] **Step 2: BarcodeEntry ViewModel + screen**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/BarcodeEntryScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.add

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeEntryScreen(
    date: LocalDate, meal: Meal,
    onFoundFood: (String) -> Unit, onNotFound: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    var barcode by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(topBar = { TopAppBar(title = { Text("Barcode") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = barcode, onValueChange = { barcode = it.filter(Char::isDigit) },
                label = { Text("Barcode") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = {
                status = "Looking up…"
                scope.launch {
                    val local = container.foodRepo.byBarcode(barcode)
                    if (local != null) { onFoundFood(local.id); return@launch }
                    val cache = container.offCache()
                    val resp = runCatching { cache?.lookupBarcode(barcode) }.getOrNull()
                    val product = resp?.product
                    if (product == null) { status = "Not found"; onNotFound(barcode); return@launch }
                    val saved = container.foodRepo.upsert(
                        Food(
                            id = container.ids.next(), source = "off",
                            offBarcode = product.code, name = product.productName ?: barcode,
                            brand = product.brands?.split(",")?.firstOrNull()?.trim(),
                            per100gCalories = product.nutriments?.energyKcal100g ?: 0.0,
                            per100gProteinG = product.nutriments?.proteins100g ?: 0.0,
                            per100gFatG = product.nutriments?.fat100g ?: 0.0,
                            per100gCarbsG = product.nutriments?.carbohydrates100g ?: 0.0,
                            imageUrl = product.imageUrl, updatedAt = 0L, deleted = false,
                        )
                    )
                    onFoundFood(saved.id)
                }
            }, enabled = barcode.length >= 6, modifier = Modifier.fillMaxWidth()) { Text("Look up") }
            status?.let { Text(it) }
        }
    }
}
```

- [ ] **Step 3: Search screen**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/SearchScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.Meal
import uk.kulikov.macroslite.network.toFood

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(date: LocalDate, meal: Meal, onPick: (String) -> Unit) {
    val container = LocalAppContainer.current
    var q by remember { mutableStateOf("") }
    var localHits by remember { mutableStateOf<List<Food>>(emptyList()) }
    var remoteHits by remember { mutableStateOf<List<Food>>(emptyList()) }
    val scope = rememberCoroutineScope()

    Scaffold(topBar = { TopAppBar(title = { Text("Search") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = q, onValueChange = { q = it }, label = { Text("Query") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                scope.launch {
                    localHits = container.foodRepo.search(q)
                    val cache = container.offCache()
                    remoteHits = runCatching { cache?.search(q)?.products.orEmpty().map { it.toFood(container.ids.next(), container.now.now()) } }.getOrDefault(emptyList())
                }
            }, enabled = q.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Search") }
            LazyColumn(Modifier.weight(1f)) {
                if (localHits.isNotEmpty()) {
                    item { Text("Saved (${localHits.size})", style = MaterialTheme.typography.titleSmall) }
                    items(localHits, key = { "L:" + it.id }) { f -> ResultRow(f) { onPick(f.id) } }
                }
                if (remoteHits.isNotEmpty()) {
                    item { Text("OpenFoodFacts (${remoteHits.size})", style = MaterialTheme.typography.titleSmall) }
                    items(remoteHits, key = { "R:" + it.offBarcode + it.id }) { f ->
                        ResultRow(f) {
                            scope.launch {
                                val saved = container.foodRepo.upsert(f)
                                onPick(saved.id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(f: Food, onPick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onPick)) {
        Column(Modifier.padding(12.dp)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium)
            Text("${f.brand ?: "—"}  ·  ${f.per100gCalories.toInt()} kcal/100g",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
```

- [ ] **Step 4: Manual food screen**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add/ManualFoodScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.add

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualFoodScreen(
    date: LocalDate, meal: Meal, prefillBarcode: String?,
    onSaved: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf(prefillBarcode ?: "") }
    var cals by remember { mutableStateOf("") }
    var prot by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var carb by remember { mutableStateOf("") }
    var contribute by remember { mutableStateOf(prefillBarcode != null) }
    var status by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text("New food") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            field("Name", name) { name = it }
            field("Brand", brand) { brand = it }
            field("Barcode", barcode, KeyboardType.Number) { barcode = it.filter(Char::isDigit) }
            field("Calories per 100g", cals, KeyboardType.Decimal) { cals = it.filter { ch -> ch.isDigit() || ch == '.' } }
            field("Protein per 100g", prot, KeyboardType.Decimal) { prot = it.filter { ch -> ch.isDigit() || ch == '.' } }
            field("Fat per 100g", fat, KeyboardType.Decimal) { fat = it.filter { ch -> ch.isDigit() || ch == '.' } }
            field("Carbs per 100g", carb, KeyboardType.Decimal) { carb = it.filter { ch -> ch.isDigit() || ch == '.' } }
            if (barcode.isNotBlank()) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = contribute, onCheckedChange = { contribute = it })
                    Text("Contribute to OpenFoodFacts")
                }
            }
            Button(onClick = {
                if (name.isBlank()) { status = "Name required"; return@Button }
                scope.launch {
                    val food = container.foodRepo.upsert(Food(
                        id = container.ids.next(),
                        source = if (barcode.isNotBlank()) "custom" else "custom",
                        offBarcode = barcode.ifBlank { null },
                        name = name.trim(), brand = brand.ifBlank { null },
                        per100gCalories = cals.toDoubleOrNull() ?: 0.0,
                        per100gProteinG = prot.toDoubleOrNull() ?: 0.0,
                        per100gFatG = fat.toDoubleOrNull() ?: 0.0,
                        per100gCarbsG = carb.toDoubleOrNull() ?: 0.0,
                        imageUrl = null, updatedAt = 0L, deleted = false,
                    ))
                    if (contribute && barcode.isNotBlank()) {
                        runCatching {
                            container.offApi()?.addProduct(
                                barcode, name.trim(), brand.ifBlank { null },
                                cals.toDoubleOrNull() ?: 0.0,
                                prot.toDoubleOrNull() ?: 0.0,
                                fat.toDoubleOrNull() ?: 0.0,
                                carb.toDoubleOrNull() ?: 0.0,
                            )
                        }
                    }
                    onSaved(food.id)
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
            status?.let { Text(it) }
        }
    }
}

@Composable
private fun field(label: String, value: String, kt: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = kt), modifier = Modifier.fillMaxWidth())
}
```

- [ ] **Step 5: Build**

```bash
./gradlew :composeApp:assembleDebug
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
git add composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/add
git commit -m "feat(ui): add-food flow (barcode/search/manual with OFF contribute)"
```

---

## Task 14: Portion screen

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/portion/PortionScreen.kt`

- [ ] **Step 1: Portion screen with computed macros**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/portion/PortionScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.portion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortionScreen(date: LocalDate, meal: Meal, foodId: String, onAdded: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var food by remember { mutableStateOf<Food?>(null) }
    var gramsText by remember { mutableStateOf("100") }

    LaunchedEffect(foodId) { food = container.foodRepo.byId(foodId) }

    val grams = gramsText.toDoubleOrNull() ?: 0.0
    val f = food
    val kcal = f?.let { it.per100gCalories * grams / 100.0 } ?: 0.0
    val prot = f?.let { it.per100gProteinG * grams / 100.0 } ?: 0.0
    val fat  = f?.let { it.per100gFatG * grams / 100.0 } ?: 0.0
    val carb = f?.let { it.per100gCarbsG * grams / 100.0 } ?: 0.0

    Scaffold(topBar = { TopAppBar(title = { Text("Portion") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(f?.name ?: "Loading…", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = gramsText, onValueChange = { gramsText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Grams") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Calories: ${kcal.toInt()} kcal")
                Text("Protein:  ${prot.toInt()} g")
                Text("Fat:      ${fat.toInt()} g")
                Text("Carbs:    ${carb.toInt()} g")
            } }
            Button(
                enabled = f != null && grams > 0,
                onClick = {
                    scope.launch {
                        container.logRepo.upsert(LogEntry(
                            id = "", date = date, meal = meal, foodId = foodId,
                            grams = grams, updatedAt = 0L, deleted = false,
                        ))
                        onAdded()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Add to ${meal.name.lowercase()}") }
        }
    }
}
```

- [ ] **Step 2: Build**

```bash
./gradlew :composeApp:assembleDebug
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/portion
git commit -m "feat(ui): portion screen with live macro calculation"
```

---

## Task 15: History screen

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/history/HistoryScreen.kt`
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/history/HistoryViewModel.kt`

- [ ] **Step 1: HistoryViewModel**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/history/HistoryViewModel.kt`:

```kotlin
package uk.kulikov.macroslite.ui.history

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.core.ViewModel

data class HistoryDay(
    val date: LocalDate,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val entryCount: Int,
)

class HistoryViewModel(private val app: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow<List<HistoryDay>>(emptyList())
    val state: StateFlow<List<HistoryDay>> = _state.asStateFlow()

    init {
        scope.launch {
            val today = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault())
            val from = today.minus(DatePeriod(days = 60))
            val entries = app.logRepo.byDateRange(from, today)
            val foodMap = mutableMapOf<String, uk.kulikov.macroslite.domain.model.Food>()
            // resolve foods one by one (cheap, ids are limited)
            entries.map { it.foodId }.toSet().forEach { id ->
                app.foodRepo.byId(id)?.let { foodMap[id] = it }
            }
            val byDate = entries.groupBy { it.date }
            _state.value = byDate.toSortedMap(compareByDescending { it }).map { (d, list) ->
                val items = list.map { e ->
                    val f = foodMap[e.foodId]
                    Quad(
                        f?.let { it.per100gCalories * e.grams / 100.0 } ?: 0.0,
                        f?.let { it.per100gProteinG * e.grams / 100.0 } ?: 0.0,
                        f?.let { it.per100gFatG * e.grams / 100.0 } ?: 0.0,
                        f?.let { it.per100gCarbsG * e.grams / 100.0 } ?: 0.0,
                    )
                }
                HistoryDay(d,
                    kcal = items.sumOf { it.a },
                    protein = items.sumOf { it.b },
                    fat = items.sumOf { it.c },
                    carbs = items.sumOf { it.d },
                    entryCount = list.size,
                )
            }
        }
    }

    private data class Quad(val a: Double, val b: Double, val c: Double, val d: Double)
}
```

- [ ] **Step 2: HistoryScreen**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/history/HistoryScreen.kt`:

```kotlin
package uk.kulikov.macroslite.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.core.rememberViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpenDate: (LocalDate) -> Unit) {
    val container = LocalAppContainer.current
    val vm = rememberViewModel { HistoryViewModel(container) }
    val days by vm.state.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("History") }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            items(days, key = { it.date.toString() }) { d ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onOpenDate(d.date) }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(d.date.toString(), style = MaterialTheme.typography.titleMedium)
                        Text("${d.kcal.toInt()} kcal · ${d.entryCount} entries")
                        Text("C ${d.carbs.toInt()}g · P ${d.protein.toInt()}g · F ${d.fat.toInt()}g",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 3: Build**

```bash
./gradlew :composeApp:assembleDebug
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/ui/history
git commit -m "feat(ui): history screen aggregating last 60 days"
```

---

## Task 16: Sync wiring (foreground + mutation debounce + result banner)

**Files:**
- Create: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/core/SyncController.kt`
- Modify: `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/App.kt`

- [ ] **Step 1: SyncController**

Create `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/core/SyncController.kt`:

```kotlin
package uk.kulikov.macroslite.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.domain.sync.SyncResult

class SyncController(
    private val app: AppContainer,
    private val scope: CoroutineScope,
) {
    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val triggers = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val triggerFlow = triggers.asSharedFlow()

    init { scope.launch { runFromForeground() } }

    fun requestSync() { triggers.tryEmit(Unit) }

    private var debounce: Job? = null
    fun mutationHappened() {
        debounce?.cancel()
        debounce = scope.launch {
            delay(500)
            sync()
        }
    }

    private suspend fun runFromForeground() {
        sync()
        triggers.collect { sync() }
    }

    private suspend fun sync() {
        val sync = app.syncOrchestrator() ?: run {
            _status.value = "Sync: configure server"; return
        }
        var attempt = 0
        var delayMs = 1_000L
        while (attempt < 4) {
            val r = sync.syncNow()
            if (r is SyncResult.Ok) {
                app.settings.setLastSync(app.now.now())
                _status.value = "Synced (${r.pulledRows} in, ${r.pushedRows} out)"
                return
            }
            delay(delayMs); delayMs *= 2; attempt++
        }
        _status.value = "Sync failed"
    }
}
```

- [ ] **Step 2: Wire SyncController into App**

Replace `composeApp/src/commonMain/kotlin/uk/kulikov/macroslite/App.kt`:

```kotlin
package uk.kulikov.macroslite

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.core.SyncController
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.nav.MacrosNavGraph

val LocalSyncController = staticCompositionLocalOf<SyncController> { error("SyncController not provided") }

@Composable
fun App(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val sync = remember(container) { SyncController(container, scope) }
    val syncStatus by sync.status.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(container) { container.targetRepo.seedIfMissing(DailyTarget.SCREENSHOT_DEFAULT) }
    LaunchedEffect(syncStatus) { syncStatus?.let { snackbar.showSnackbar(it) } }

    CompositionLocalProvider(LocalAppContainer provides container, LocalSyncController provides sync) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    MacrosNavGraph(
                        initialIsoDate = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault()).toString(),
                    )
                    SnackbarHost(snackbar)
                }
            }
        }
    }
}
```

- [ ] **Step 3: Trigger debounced sync after each mutation**

Wire `LocalSyncController.current.mutationHappened()` into:

- `BarcodeEntryScreen` after `container.foodRepo.upsert(...)` (Task 13)
- `SearchScreen` after picking a remote result
- `ManualFoodScreen` after `container.foodRepo.upsert(...)`
- `PortionScreen` after `container.logRepo.upsert(...)`
- `SettingsScreen` "Sync now" button (replace direct call with `sync.requestSync()`)
- `HomeViewModel.delete` after `softDelete(...)` — but the VM doesn't have access to CompositionLocal, so pass `onDeleted: () -> Unit` from `HomeScreen` and trigger sync from the screen layer.

Concretely for each screen, add at the top:

```kotlin
val sync = uk.kulikov.macroslite.LocalSyncController.current
```

and call `sync.mutationHappened()` immediately after the relevant `upsert`/`softDelete` succeeds (still inside the `scope.launch { ... }` block, before navigating).

For `HomeScreen`, change the call site from `onDelete = vm::delete` to:
```kotlin
onDelete = { id ->
    vm.delete(id)
    sync.mutationHappened()
},
```

- [ ] **Step 4: Build**

```bash
./gradlew :composeApp:assembleDebug
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add composeApp
git commit -m "feat(sync): SyncController wired to foreground + debounced mutations"
```

---

## Task 17: iOS + Desktop entry points

**Files:**
- Create: `composeApp/src/desktopMain/kotlin/uk/kulikov/macroslite/Main.kt`
- Create: `composeApp/src/desktopMain/kotlin/uk/kulikov/macroslite/DesktopAppContainer.kt`
- Create: `composeApp/src/iosMain/kotlin/uk/kulikov/macroslite/MainViewController.kt`
- Create: `composeApp/src/iosMain/kotlin/uk/kulikov/macroslite/IosAppContainer.kt`

- [ ] **Step 1: Desktop container**

Create `composeApp/src/desktopMain/kotlin/uk/kulikov/macroslite/DesktopAppContainer.kt`:

```kotlin
package uk.kulikov.macroslite

import com.russhwolf.settings.PreferencesSettings
import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.DbDriverFactory
import uk.kulikov.macroslite.db.createDatabase
import java.io.File
import java.util.prefs.Preferences

class DesktopAppContainer : BaseAppContainer(
    db = createDatabase(DbDriverFactory(File(System.getProperty("user.home"), ".macroslite/macros.db").also { it.parentFile?.mkdirs() })),
    settings = SettingsRepository(PreferencesSettings(Preferences.userRoot().node("uk.kulikov.macroslite"))),
)
```

- [ ] **Step 2: Desktop main**

Create `composeApp/src/desktopMain/kotlin/uk/kulikov/macroslite/Main.kt`:

```kotlin
package uk.kulikov.macroslite

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() {
    val container = DesktopAppContainer()
    application {
        Window(onCloseRequest = ::exitApplication, title = "Macros Lite") {
            App(container)
        }
    }
}
```

- [ ] **Step 3: iOS container**

Create `composeApp/src/iosMain/kotlin/uk/kulikov/macroslite/IosAppContainer.kt`:

```kotlin
package uk.kulikov.macroslite

import com.russhwolf.settings.NSUserDefaultsSettings
import platform.Foundation.NSUserDefaults
import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.DbDriverFactory
import uk.kulikov.macroslite.db.createDatabase

class IosAppContainer : BaseAppContainer(
    db = createDatabase(DbDriverFactory()),
    settings = SettingsRepository(NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults())),
)
```

- [ ] **Step 4: iOS entry view controller**

Create `composeApp/src/iosMain/kotlin/uk/kulikov/macroslite/MainViewController.kt`:

```kotlin
package uk.kulikov.macroslite

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController

fun MainViewController() = ComposeUIViewController {
    val container = remember { IosAppContainer() }
    App(container)
}
```

- [ ] **Step 5: Build desktop and verify**

```bash
./gradlew :composeApp:packageDistributionForCurrentOS
```

Expected: BUILD SUCCESSFUL. (We don't run the desktop binary in verification — Android is the target — but the desktop target must compile.)

- [ ] **Step 6: Compile (not run) iOS framework target**

```bash
./gradlew :composeApp:linkPodDebugFrameworkIosSimulatorArm64 || ./gradlew :composeApp:compileKotlinIosSimulatorArm64
```

Expected: BUILD SUCCESSFUL. Linking the framework is enough; we don't need to build a `.app` for verification.

- [ ] **Step 7: Commit**

```bash
git add composeApp/src/desktopMain composeApp/src/iosMain
git commit -m "feat(app): iOS and Desktop entry points and platform containers"
```

---

## Task 18: Run on Android emulator + verification checklist

**Files:**
- Create: `server/Dockerfile`
- Create: `README.md` (top-level, run instructions)

- [ ] **Step 1: Dockerfile**

Create `server/Dockerfile`:

```dockerfile
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY build/libs/macros-server.jar /app/macros-server.jar
ENV MACROS_DB_PATH=/data/macros.db
VOLUME /data
EXPOSE 8080
CMD ["java", "-jar", "/app/macros-server.jar"]
```

- [ ] **Step 2: README**

Create `/Users/lionzxy/private/macros-lite/README.md`:

```markdown
# Macros Lite

Personal nutrition tracker (CMP Android/iOS/Desktop + Ktor server).

## Run the server

```bash
MACROS_ADMIN_USER=n MACROS_ADMIN_PASS=secret MACROS_DB_PATH=/tmp/macros.db ./gradlew :server:run
```

## Run on Android emulator

```bash
./gradlew :composeApp:installDebug
adb shell am start -n uk.kulikov.macroslite/.MainActivity
```

Configure server URL `http://10.0.2.2:8080`, user `n`, password `secret` in Settings.

## Build all

```bash
./gradlew build
```
```

- [ ] **Step 3: Start an Android emulator**

```bash
# List AVDs
$ANDROID_HOME/emulator/emulator -list-avds
# If none, create one (run only once)
echo "no" | $ANDROID_HOME/cmdline-tools/latest/bin/avdmanager create avd -n macros_test -k "system-images;android-35;google_apis;arm64-v8a" 2>/dev/null || true
$ANDROID_HOME/emulator/emulator -avd macros_test -no-snapshot-load -no-audio -no-window &
adb wait-for-device
adb shell 'while [[ -z $(getprop sys.boot_completed) ]]; do sleep 1; done'
```

Expected: `adb devices` shows `emulator-5554 device`.

- [ ] **Step 4: Start the server in the background**

```bash
rm -f /tmp/macros-verify.db
MACROS_ADMIN_USER=n MACROS_ADMIN_PASS=secret MACROS_DB_PATH=/tmp/macros-verify.db \
  ./gradlew :server:run --console=plain > /tmp/macros-server.log 2>&1 &
echo $! > /tmp/macros-server.pid
sleep 5
curl -s http://localhost:8080/healthz
```

Expected: `ok`.

- [ ] **Step 5: Install app on emulator**

```bash
./gradlew :composeApp:installDebug
adb shell am start -n uk.kulikov.macroslite/.MainActivity
```

Expected: app launches. Home screen renders with the orange header, three progress bars, calories bar, three meal cards.

- [ ] **Step 6: Verify check #1 — Home renders**

```bash
adb shell screencap -p /sdcard/screen.png
adb pull /sdcard/screen.png /tmp/macros-home.png
```

Compare visually to `screenshot.jpg`: header orange, three macro labels, three meal cards in order Breakfast / Lunch / Dinner.

- [ ] **Step 7: Verify check #2 — Settings persists credentials and targets**

Manually (via emulator UI or `adb shell input`):
1. Open Settings.
2. Set Calories=2300, Protein=115, Fat=77, Carbs=288.
3. Server URL `http://10.0.2.2:8080`, user `n`, pass `secret`.
4. OFF user/pass blank for now.
5. Save → Test connection.

Expected: "Server: ok".

```bash
adb shell run-as uk.kulikov.macroslite ls databases/
```
Expected: `macros.db` present.

- [ ] **Step 8: Verify check #3 — Add a food manually**

In the app: Home → Breakfast → Add food → Add new food manually. Enter name "Oats", per100g Cals=379, P=13, F=7, C=67. Save → Portion → 100g → Add to breakfast.

Expected: Home Breakfast card shows "Oats … 100 g · 379".

Kill and restart the app:
```bash
adb shell am force-stop uk.kulikov.macroslite
adb shell am start -n uk.kulikov.macroslite/.MainActivity
```
Expected: Oats entry still present.

- [ ] **Step 9: Verify check #4 — Barcode lookup via OFF**

In Settings, enter OFF user (any registered OFF account) + pass. Save. Open Add → Barcode, enter `3017620422003` (Nutella). Expected: lookup completes, food is auto-saved and Portion opens. Enter 30g → Add.

If you don't have an OFF account, skip this step but note it as a manual follow-up.

- [ ] **Step 10: Verify check #5 — Sync up to server**

Tap Settings → Sync now. Expected banner: "Synced (… in, … out)". Then on host:

```bash
sqlite3 /tmp/macros-verify.db "SELECT name FROM food;"
sqlite3 /tmp/macros-verify.db "SELECT date, meal, grams FROM log_entry;"
```

Expected: rows for "Oats" (and "Nutella" if step 9 ran), and log entries.

- [ ] **Step 11: Verify check #6 — Offline → online**

Stop server: `kill $(cat /tmp/macros-server.pid)`.
In the app, add another manual food and log it. Sync now → banner "Sync failed".
Restart server:
```bash
MACROS_ADMIN_USER=n MACROS_ADMIN_PASS=secret MACROS_DB_PATH=/tmp/macros-verify.db \
  ./gradlew :server:run --console=plain > /tmp/macros-server.log 2>&1 &
echo $! > /tmp/macros-server.pid
sleep 5
```
Sync now → banner "Synced (…)". Verify via `sqlite3` that the new row arrived on the server.

- [ ] **Step 12: Verify check #7 — Full-state restore after reinstall**

```bash
adb uninstall uk.kulikov.macroslite
./gradlew :composeApp:installDebug
adb shell am start -n uk.kulikov.macroslite/.MainActivity
```

Configure server URL + user `n` + pass `secret` in Settings → Save → Sync now.

Expected:
- Daily targets restored (Settings shows 2300 / 115 / 77 / 288 if those were saved).
- Home for today shows all entries from before uninstall (Oats, Nutella, etc.).
- History shows the same day with same totals.

- [ ] **Step 13: Tear down**

```bash
kill $(cat /tmp/macros-server.pid) || true
rm -f /tmp/macros-server.pid /tmp/macros-server.log /tmp/macros-verify.db /tmp/macros-home.png
adb emu kill || true
```

- [ ] **Step 14: Final commit**

```bash
git add server/Dockerfile README.md
git commit -m "chore: Dockerfile and README; close out verification"
```

- [ ] **Step 15: Run the full test suite once more**

```bash
./gradlew check
```

Expected: BUILD SUCCESSFUL with all tests across `:shared:db`, `:shared:api`, `:shared:domain`, `:shared:network`, `:server`.

---

