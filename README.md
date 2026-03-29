# Anti-VM Bank

This app now includes a modular anti-VM / anti-emulator security layer for the banking demo flow.

## What it does

- Runs an anti-VM scan on app startup from a splash screen.
- Uses a weighted risk model across these groups:
  - Build
  - Artifact
  - Hardware / Sensor
  - Runtime
  - Telephony
- Uses a decision tree to keep the fast checks first and only run heavier checks when the earlier stage is suspicious.
- Caches the latest result so the transfer flow can reuse it without re-scanning.
- Blocks sensitive actions such as transfer when the device is high risk.
- Shows a production-safe blocking screen with no score, no technical reasons, and no internal details.
- Exposes a hidden dashboard for debugging and analysis.
- Lets you persist a bypass or disable the anti-VM gate from the hidden dashboard.
- Exports the latest scan result as JSON through the Android storage picker.

## Startup flow

1. `SplashActivity` starts first.
2. The anti-VM scan runs in the background.
3. The result is cached and written to shared preferences.
4. If the result is high risk and no bypass is active, the app opens the blocking screen.
5. Otherwise the app opens the normal banking UI.

## Hidden dashboard

The hidden dashboard is not shown in bottom navigation.

To open it:

- Go to the home screen.
- Tap the home icon next to the title `Tổng quan tài khoản` five times quickly.

The dashboard shows:

- Total score from 0 to 100
- Risk level
- Group breakdown
- Per-check logs with result, score contribution, and execution time

## Dashboard actions

- `Bypass / Continue` sets a persistent bypass flag and returns you to the normal app flow.
- `Disable Anti-VM` toggles the anti-VM gate on or off through shared preferences.
- `Export Logs` opens the system picker so you can export the latest JSON log to storage.

## JSON export format

The exported JSON includes:

- `score`
- `level`
- `groups`
- `checks`
- `timestamp_ms`
- `duration_ms`
- `blocked`
- `disabled`
- `bypass_enabled`

Example:

```json
{
  "score": 82,
  "level": "HIGH",
  "checks": [
    {
      "group": "BUILD",
      "name": "Build Fingerprint",
      "result": true,
      "score": 1.0,
      "weight": 0.35,
      "time_ms": 2
    }
  ]
}
```

## Sensitive action gating

Transfer is blocked in two places:

- At startup, if the scan result is high risk.
- Right before transfer submission.

If the gate is active, the app shows the blocking screen and does not expose internal details in the normal UI.

## Implementation notes

- The app stays on XML + ViewBinding.
- The anti-VM code lives in `app/src/main/java/dev/kai/anti_vmbank/security`.
- The debug dashboard reuses the existing hidden dashboard destination rather than adding a visible menu item.
- The optional NDK qemu check was not added in this pass to keep the build simple and stable.

## Build

Use the Android Studio JBR Java runtime when building locally if your default JDK is older than Java 11.

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; ./gradlew.bat assembleDebug
```
