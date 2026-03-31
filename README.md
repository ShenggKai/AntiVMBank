# Anti-VM Bank

Anti-VM Bank is an Android banking demo that includes a modular anti-emulator detection system. The detector evaluates build properties, emulator artifacts, hardware realism, runtime behavior, and telephony signals to estimate whether the current device is likely a virtual environment.

The system is designed for security analysis rather than absolute certainty. It produces a weighted risk score, preserves detailed per-check logs for debugging, and exposes a hidden dashboard with group-colored visual cues so reviewers can read the signal clusters quickly.

## 1. Project Overview

Anti-VM detection is used to identify Android emulators and other virtualized environments that are commonly abused for malware testing, automation, fraud, and reverse engineering. In a banking flow, that matters because emulator sessions often bypass device trust assumptions, device integrity checks, or user-behavior expectations.

This project runs its scan during app startup, caches the latest result, and uses the outcome to gate sensitive actions. The implementation stays on XML + ViewBinding and keeps the detector logic in `app/src/main/java/dev/kai/anti_vmbank/security`.

The hidden dashboard is not part of the visible navigation. It shows the overall score, the risk level, a group breakdown, and a per-check log. In the current UI, each detection group is color-coded so Build, Artifact, Hardware, Runtime, and Telephony signals are easier to distinguish.

## 2. Risk Scoring Model

The detector uses a score range from 0 to 100. Each check returns a boolean signal, and each detected signal contributes to its group according to the configured check weights. Group scores are then combined with fixed group weights to produce the final score.

Why this approach is used instead of binary detection:

- It tolerates one noisy signal without overreacting.
- It allows weak but consistent evidence to accumulate.
- It gives operators a more useful explanation than a simple pass/fail decision.
- It makes tuning easier when emulator images change over time.

### Group Weights

| Group | Weight |
|---|---:|
| Build | 50% |
| Artifact | 12% |
| Hardware | 16% |
| Runtime | 11% |
| Telephony | 11% |

### Score Interpretation

The current `RiskLevel.fromScore()` implementation maps the final score as follows:

| Score Range | Level | Meaning |
|---|---|---|
| 0-29 | SAFE | Likely a real device |
| 30-60 | SUSPICIOUS | Mixed evidence, possible emulator |
| 61-100 | HIGH | Strong emulator indicators |

## 3. Detection Pipeline (Decision Tree)

The scanner uses a progressive decision tree.

1. Fast checks run first. Build properties and file-based emulator artifacts are cheap to evaluate and usually provide the strongest early signals.
2. If the early stage is not already decisive, the detector continues to hardware and telephony checks.
3. Runtime checks are evaluated last because they are more situational and are usually used as supporting evidence.

This order reduces overhead, avoids unnecessary work on obvious cases, and keeps startup cost low on real devices.

The pipeline can also stop early when the evidence is already strong enough. In the current implementation, the scan short-circuits if any of these conditions are met:

- `ro.kernel.qemu` is enabled.
- Build fingerprint and build hardware both match emulator patterns.
- Three or more strong signals have already been observed.
- The intermediate score reaches the high-risk stop threshold used by the engine.

## 4. Detection Groups

### 4.1 Build Properties (Weight: 50%)

This group inspects the device identity exposed by `android.os.Build` and related system properties. Emulator images often reuse generic or test-oriented build values, which makes this group the most important signal source in the model.

- **Build Fingerprint**
  - Description: Flags fingerprints containing `generic`, `unknown`, `emulator`, `test-keys`, `vbox`, or `sdk_gphone`.
  - Reason: Emulator images often ship with obvious generic fingerprints.

- **Build Model**
  - Description: Flags model names such as `android sdk built for x86`, `emulator`, `sdk`, or `genymotion`.
  - Reason: Virtual devices frequently expose obvious model strings.

- **Build Product**
  - Description: Flags products containing `sdk`, `emulator`, `generic`, or `vbox`.
  - Reason: Product names often remain aligned with emulator templates.

- **Build Hardware**
  - Description: Flags hardware values such as `ranchu`, `goldfish`, or `vbox`.
  - Reason: These strings are strongly associated with Android virtual device stacks.

- **Build Board**
  - Description: Flags board names containing `goldfish`, `ranchu`, or `qemu`.
  - Reason: Emulator board identifiers are commonly left in place.

- **Build Host**
  - Description: Flags hosts containing `android-build`.
  - Reason: Test and emulator builds often expose build-host metadata that real consumer devices do not.

- **Build Bootloader**
  - Description: Flags bootloaders containing `unknown` or `emulator`.
  - Reason: Emulator bootloaders are often simplified or generic.

- **CPU / ABI**
  - Description: Flags ABIs containing `x86`, `amd64`, or `i686`.
  - Reason: Most production Android phones are ARM-based, while emulators often present x86 ABIs.

- **CPU Core Count**
  - Description: Flags common fixed processor counts such as 4 or 8.
  - Reason: Emulator templates often use round, predefined CPU layouts.

- **Memory Size**
  - Description: Flags total memory sizes such as 2 GB, 4 GB, 6 GB, or 8 GB.
  - Reason: Rounded memory sizes are more typical of emulator profiles than physical phones.

- **ro.kernel.qemu**
  - Description: Checks whether the kernel property indicates QEMU.
  - Reason: This is a high-confidence emulator indicator and acts as a hard rule.

- **ro.product.device**
  - Description: Flags device names containing `generic`, `sdk`, or `emulator`.
  - Reason: Emulator device identities are usually synthetic.

- **ro.hardware**
  - Description: Flags hardware values containing `ranchu`, `goldfish`, or `vbox`.
  - Reason: These hardware tags are closely associated with emulator platforms.

### 4.2 Emulator Artifacts (Weight: 12%)

This group uses file-based detection. Modern emulators often try to hide these artifacts, but they remain valuable because they are hard to reproduce on a real consumer device.

- **QEMU Socket**
  - Description: Checks for `/dev/socket/qemud` and `/dev/socket/qemu_pipe`.
  - Reason: These socket paths are common emulator fingerprints.

- **QEMU Pipe**
  - Description: Checks for `/dev/qemu_pipe`.
  - Reason: QEMU pipe interfaces are normally absent on physical devices.

- **QEMU Library**
  - Description: Checks for `/system/lib/libc_malloc_debug_qemu.so` and `/system/lib64/libc_malloc_debug_qemu.so`.
  - Reason: Debug-oriented QEMU libraries are strong emulator artifacts.

- **QEMU Trace**
  - Description: Checks for `/sys/qemu_trace` and `/dev/qemu_trace`.
  - Reason: QEMU trace nodes are not expected on production phones.

- **TTY Drivers Goldfish**
  - Description: Reads `/proc/tty/drivers` and looks for `goldfish`.
  - Reason: Goldfish is a classic Android emulator hardware profile.

### 4.3 Hardware / Sensors (Weight: 16%)

This group evaluates whether the device exposes realistic hardware sensors. Emulators often omit sensors entirely or expose only a minimal set, while real phones usually provide a richer sensor surface.

- **Accelerometer Missing**
  - Description: Checks whether the accelerometer sensor is unavailable.
  - Reason: Real devices almost always include an accelerometer.

- **Gyroscope Missing**
  - Description: Checks whether the gyroscope sensor is unavailable.
  - Reason: A missing gyroscope is another sign of a simplified device profile.

- **Light Sensor Missing**
  - Description: Checks whether the ambient light sensor is unavailable.
  - Reason: Virtual devices often omit environmental sensors.

- **Proximity Sensor Missing**
  - Description: Checks whether the proximity sensor is unavailable.
  - Reason: The absence of proximity sensing is common in emulator environments.

### 4.4 Runtime Behavior (Weight: 11%)

This group looks at how the process behaves at runtime. It is meant to capture dynamic symptoms such as debugging and suspicious timing behavior.

- **Debugger Connected**
  - Description: Checks `Debug.isDebuggerConnected()` and `Debug.waitingForDebugger()`.
  - Reason: Active debugging is a strong signal during security analysis or instrumentation.

- **Timing Drift**
  - Description: Measures whether a short sleep behaves unusually fast or unusually slow.
  - Reason: Virtualized or instrumented environments can distort timing assumptions.

- **Hook Delay**
  - Description: Measures scheduling and yield behavior for abnormal latency.
  - Reason: Hooking, throttling, or virtualization layers can leave timing artifacts.

### 4.5 Telephony (Weight: 11%)

This group checks whether the device behaves like a real phone. Many emulators either disable telephony completely or expose incomplete telephony state.

- **Telephony Feature Missing**
  - Description: Checks whether the telephony system feature is absent.
  - Reason: A non-telephony device profile is unusual for a standard handset.

- **Phone Type None**
  - Description: Checks whether the phone type is `NONE`.
  - Reason: This often indicates a device that is not acting like a real cellular phone.

- **No SIM Card**
  - Description: Checks whether the telephony manager reports no ICC card.
  - Reason: Emulators commonly omit SIM state.

- **Operator Empty**
  - Description: Checks whether the network operator name is blank.
  - Reason: A missing operator string is another sign of incomplete telephony emulation.

## 5. Hard Rules (Override Logic)

Some conditions override normal weighted scoring and short-circuit the decision tree.

- If `ro.kernel.qemu == 1`, the detector treats the result as a hard emulator signal.
- If Build Fingerprint and Build Hardware both match emulator patterns, the detector escalates immediately.
- If three or more strong signals are already present, the scan is considered sufficiently strong to stop early.

Hard rules are useful because they capture high-confidence cases that do not need more evidence. When one is triggered, the engine records the reason in `hard_rule_reason`, marks `triggered_hard_rule = true`, and can return a score of 100.

## 6. Example Output

The exported JSON contains the complete scan result. A simplified summary can look like this:

```json
{
  "score": 82,
  "level": "HIGH",
  "reasons": ["generic fingerprint", "qemu detected"]
}
```

This simplified form is useful for reports and dashboards. In the actual export format, the detailed evidence is stored in `checks[]`, `groups[]`, `triggered_hard_rule`, and `hard_rule_reason`. A real export can therefore explain exactly which signals pushed the score into a given band.

For a real device, the output should typically stay in the SAFE band unless several emulator-like traits are present. For an emulator, the score commonly lands in the HIGH band because Build, Artifact, and Runtime signals tend to stack quickly.

## 7. Limitations

- False positives are possible on low-end, unusual, or heavily customized devices.
- Some x86 developer devices or test rigs can resemble emulators.
- Modern emulator stacks may hide file artifacts and spoof build properties.
- Hooking and instrumentation tools can reduce the reliability of runtime timing checks.

Because of these limits, the detector should be treated as a risk estimator, not a perfect emulator oracle.

## 8. Future Improvements

- Native checks through the NDK for lower-level environment inspection.
- Machine learning scoring to combine signals more adaptively.
- Anti-hook detection to identify instrumentation frameworks and code patching.

## Operational Notes

### Startup Flow

1. `SplashActivity` starts first.
2. The anti-VM scan runs in the background.
3. The result is cached and written to shared preferences.
4. If the result is high risk and no bypass is active, the app opens the blocking screen.
5. Otherwise the app opens the normal banking UI.

### Hidden Dashboard

The hidden dashboard is not shown in bottom navigation.

To open it:

- Go to the home screen.
- Tap the home icon next to the title `Tổng quan tài khoản` five times quickly.
- If the device is blocked, tap the warning popup icon five times quickly instead.

The dashboard shows:

- Total score from 0 to 100
- Risk level
- Group breakdown
- Per-check logs with result, score contribution, and execution time

### Dashboard Actions

- `Bypass / Continue` sets a persistent bypass flag and returns you to the normal app flow.
- `Disable Anti-VM` toggles the anti-VM gate on or off through shared preferences.
- `Export Logs` opens the system picker so you can export the latest JSON log to storage.

### JSON Export Fields

The exported JSON includes:

- `score`
- `level`
- `triggered_hard_rule`
- `hard_rule_reason`
- `strong_signal_count`
- `weak_signal_count`
- `groups`
- `checks`
- `timestamp_ms`
- `duration_ms`
- `blocked`
- `disabled`
- `bypass_enabled`
- `signal_strength` for each check
- `hard_rule` for each check

## Build

Use the Android Studio JBR Java runtime when building locally if your default JDK is older than Java 11.

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; ./gradlew.bat assembleDebug
```
