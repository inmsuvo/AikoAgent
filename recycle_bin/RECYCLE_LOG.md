# Recycle Log

Files removed from active source are moved here (never permanently deleted).

## v4.0_aiko_inapp_linux_3in1 (2026-12-30)

- `app/src/main/java/com/inmsuvo/aiko/cli/AikoTermuxBridge.kt` -> `recycle_bin/v4.0_aiko_inapp_linux_3in1/app/src/main/java/com/inmsuvo/aiko/cli/AikoTermuxBridge.kt`
  - **Why deleted:** Replaced by self-contained in-app Linux runtime (`AikoLinuxRuntime.kt`, `AikoLinuxBootstrap.kt`, `AikoPathRelocator.kt`) so Hey Aiko needs zero external Termux app and zero `RUN_COMMAND` permission.
  - **Previous job:** Dispatched `com.termux.RUN_COMMAND` intents to an external Termux installation and polled for stdout/stderr results.

- `app/src/main/java/com/inmsuvo/aiko/cli/AikoTermuxReceiver.kt` -> `recycle_bin/v4.0_aiko_inapp_linux_3in1/app/src/main/java/com/inmsuvo/aiko/cli/AikoTermuxReceiver.kt`
  - **Why deleted:** No longer needed once external Termux `PendingIntent` callbacks were replaced by direct in-app `ProcessBuilder` execution.
  - **Previous job:** BroadcastReceiver that captured exit code, stdout, and stderr returned by external Termux `RUN_COMMAND` executions.

## v5.0_aiko_f01_fresh_shell (2026-12-30)
- `app/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/`, `.github/`, `README.md` -> `recycle_bin/v5.0_aiko_f01_fresh_shell/`
  - **Why deleted:** User requested a clean fresh start on branch `aiko-fresh` with package `com.suvo.aiko` and one-feature-at-a-time porting.
  - **Previous job:** Old v4.0 prototype project files.
