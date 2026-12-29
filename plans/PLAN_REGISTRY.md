# Plan Registry — Hey Aiko (`com.inmsuvo.aiko` / `in.aiko.os`)

- **Active Project:** Hey Aiko (`namespace = com.inmsuvo.aiko`, `applicationId = in.aiko.os`)
- **Current Version:** `v4.0_aiko_inapp_linux_3in1`
- **State:** `PLAN_LOCKED`
- **Plans Folder:** `plans/`
- **Recycle Bin Folder:** `recycle_bin/`

## Plan History
| Version | File | Status | Summary |
| :--- | :--- | :--- | :--- |
| `v1.0_hey_aiko_init` | `plans/update_v1.0_hey_aiko_init.md` | `VERIFIED_DONE` | Initial Hey Aiko Android Agent Harness + dual-screen control (Chat/Main/Virtual), multi-provider LLM customization, 75% auto-compaction, Memory/Skills/Tools harness |
| `v1.0.1_aidl_ids` | *(Quick Mode)* | `VERIFIED_DONE` | Assigned explicit AIDL transaction IDs `= 1..12` in `IAikoUserService.aidl` |
| `v1.1_flat_ui_redesign` | `plans/update_v1.1_flat_ui_redesign.md` | `VERIFIED_DONE` | Original airy light-flat UI overhaul across MainScreen and grouped Settings Hub |
| `v1.1.1_app_icon` | *(Quick Mode)* | `VERIFIED_DONE` | Updated `ic_launcher_foreground.xml` and synced `ic_aiko_mark.xml` with curved-bar `A` vector + blue dot |
| `v2.0_harness_vdisplay_ui_overhaul` | `plans/update_v2.0_harness_vdisplay_ui_overhaul.md` | `VERIFIED_DONE` | Fixed Shizuku VirtualDisplay UID crash (`com.android.shell` context), dual UI-tree + screenshot perception, `find_app`, `update_plan`, clean JSON error parsing, light `AikoTheme`, crisp `1dp` white surfaces, and floating white overlay pill |
| `v3.0_aiko_3in1_unified_agent` | `plans/update_v3.0_autonomous_harness_providers_ui.md` | `VERIFIED_DONE` | 3-in-1 Hey Aiko: unlimited SSE autonomous harness, Virtual-First semantic-tree + Android 12–16 VirtualDisplay flags, Native BYOK catalog + Anthropic + `/models` fetch, CLI agents + local `AikoMcpServer`, zero-bounce UI |
| `v3.0.1_java_process_import_fix` | *(Quick Mode)* | `VERIFIED_DONE` | Removed `import android.os.Process` shadowing `java.lang.Process` in `AikoUserService.java` (uses `android.os.Process.myUid()`) |
| `v4.0_aiko_inapp_linux_3in1` | `plans/update_v4.0_aiko_inapp_linux_3in1.md` | `VERIFIED_DONE` | Replaced external Termux `RUN_COMMAND` bridge with self-contained in-app Linux bootstrap + 10-char byte-for-byte relocator (`in.aiko.os`) + direct `ProcessBuilder` CLI runner (`agy`/`claude`/`opencode`/`codex`/`dsh`) + 1-tap installer & inline shell |

## Don't Break List
- App name `Hey Aiko`, Kotlin `namespace = "com.inmsuvo.aiko"`, 10-char `applicationId = "in.aiko.os"`, curved-bar `A` + blue dot icon.
- `SUPERSEDED` (by `v3.0_aiko_3in1_unified_agent`): Manual 3-mode switcher (`Virtual / Main / Chat`) and fixed `maxSteps = 25` cap.
- `SUPERSEDED` (by `v4.0_aiko_inapp_linux_3in1`): External Termux `RUN_COMMAND` bridge (`AikoTermuxBridge`, `AikoTermuxReceiver`, `com.termux.permission.RUN_COMMAND`).
- Self-contained in-app Linux runtime (`AikoLinuxBootstrap`, `AikoPathRelocator`, `AikoLinuxRuntime`, `DPkg::Pre-Install-Pkgs` hook) running `agy`, `claude`, `opencode`, `codex`, `dsh` directly inside Hey Aiko with local loopback `AikoMcpServer` (`127.0.0.1`).
- Strict Display 0 isolation in Virtual Screen mode, `com.android.shell` context + `android.os.Process.myUid()` in `AikoUserService.java`, Android 11–16 VirtualDisplay flags + `setDisplayImePolicy(HIDE)`, and explicit AIDL IDs `1..15` + `destroy`.
- Multi-provider OpenAI-compatible + native Anthropic profiles with `AikoProviderCatalog`, live `/models` fetch, per-provider thinking, temperature, maxTokens, maxContextWindow, Fastest/Smartest/Custom presets, optional Summary Provider, and 75% + overflow auto-compaction.
- User + Model managed Memory, Skills, and Tools (`linux_exec`), plus Voice input.
- Crisp zero-bounce light-flat UI with `AikoTheme`, `1dp` hairline borders on white surfaces, live streaming bubble, interactive virtual display preview, and floating white overlay pill.

## v5.0 — Aiko Fresh 3-in-1 (`com.suvo.aiko`, branch `aiko-fresh`)
- **Plan File:** `FEATURES.md`
- **Status:** `IN_PROGRESS` (F01 built, awaiting phone confirmation before F02)
- **Active Rules:** Original Aiko Compose UI, zero old app names anywhere, port real logic one feature at a time, mark DONE only after phone test.
