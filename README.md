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
