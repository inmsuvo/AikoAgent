# Aiko (3-in-1) — Master Feature & Porting Plan

- **App Name:** Aiko
- **Package / Application ID:** `com.suvo.aiko`
- **Status:** `STEP 1 — AWAITING APPROVAL` (zero source code written yet)
- **UI Rule:** Brand-new Aiko Jetpack Compose UI (no copied layouts or screens from the 3 source repos).
- **Logic Rule:** Port real working logic directly from the 3 repos and wire it end-to-end. No stubs, dummy data, fake delays, or empty click handlers.
- **Naming Rule:** Zero remnants of the 3 old app names anywhere (packages, folders, files, classes, resources, strings, manifest, Gradle, prefs/DB names, logs, comments). Third-party libraries stay untouched; upstream licenses (`Apache-2.0`, `MIT`, `GPL-3.0`) stay preserved in `THIRD_PARTY_NOTICES.md`.
- **Completion Rule:** A feature is marked `[x] DONE` **only** after user confirms it works on their physical phone.

---

## New Aiko Navigation & Screens (Original UI)

Aiko uses 5 clean top-level hubs instead of copying the 3 old UIs:
1. **Chat Hub (`AikoChatScreen`)** — Unified chat, branch switcher, streaming + thinking blocks, tool cards, image/file attachments, model/provider picker (Cloud + Local LiteRT-LM + CLI agents), live task controls (Pause/Resume/Stop/Approve).
2. **Control Hub (`AikoControlScreen`)** — Virtual Display live preview & touch pass-through, Physical Screen Accessibility/Shizuku status, Floating Companion / Overlay toggle, Quick Actions, App Launcher.
3. **Lab Hub (`AikoLabScreen`)** — In-app Linux Terminal (PTY), Code Editor (Sora), Workspace File Manager, Python/Shell Runner, APK Inspector, Mini Apps launcher.
4. **Automate Hub (`AikoAutomateScreen`)** — Scheduled tasks & routines, Auto-Reply rules, App Install Alert, NetGuard VPN Firewall, Network Traffic Inspector, Multi-Agent Teams/Office, MCP & Plugins, Connectors (IMAP/SMTP/Browser/SSH).
5. **Settings Hub (`AikoSettingsScreen`)** — Providers & API Keys, On-Device Models (LiteRT-LM), Voice/Hands-Free/Call, Memory & Skills, Permissions & Shizuku/ADB Pairing, Private Space (Biometric), Storage & Backup, About & Notices.

---

## Feature Porting Roadmap (One Feature at a Time)

### F01 — Core App Shell, Theme, Navigation & Crash Handler
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `App.java`, `DebugActivity.java`, `data/Settings.java`
  - `antigem`: `crash/CrashActivity.kt`, `data/preferences/*`
- **New Aiko Files:**
  - `com/suvo/aiko/AikoApp.kt`
  - `com/suvo/aiko/ui/MainActivity.kt`
  - `com/suvo/aiko/ui/theme/AikoTheme.kt`
  - `com/suvo/aiko/ui/nav/AikoNavHost.kt`
  - `com/suvo/aiko/crash/AikoCrashActivity.kt`
  - `com/suvo/aiko/data/AikoPrefs.kt`
- **Permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`
- **Services / Components:** `MainActivity`, `AikoCrashActivity` (`android:process=":crash"`)
- **Dependencies:** `androidx.core:core-ktx`, `androidx.activity:activity-compose`, Compose BOM + Material 3, `androidx.datastore:datastore-preferences`, `kotlinx-serialization-json`
- **New Screen:** Base 5-tab Aiko shell + Crash report screen.

---

### F02 — Autonomous Agent Harness (Loop, Streaming, Guards, Retry, Compaction)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `core/agent/AgentLoop.java`, `AgentConfig.java`, `AgentHost.java`, `AgentListener.java`, `CompletionCheck.java`, `FollowThrough.java`, `HistorySanitizer.java`, `PromptAssembler.java`, `TaskState.java`, `core/llm/*` (13 files), `core/tools/*` (16 files), `agent/AgentForegroundService.java`, `agent/ApprovalReceiver.java`
  - `zafiro`: `libs/okia/src/commonMain/kotlin/com/niki914/okia/loop/RealAgentLoop.kt` (hook pipeline, `StopReason.Length` safe tool-call commit, live tool snapshot), `runtime/service/AgentRuntimeService.kt` (resident notification Stop/Approve/Decline + preemption)
- **New Aiko Files:**
  - `com/suvo/aiko/core/agent/AikoAgentLoop.kt` (plus `AikoCompletionCheck.kt`, `AikoFollowThrough.kt`, `AikoHistorySanitizer.kt`, `AikoPromptAssembler.kt`, `AikoTaskState.kt`)
  - `com/suvo/aiko/core/llm/*` (`AikoLlmClient.kt`, `SseParser.kt`, `StreamAccumulator.kt`, `ChatModels.kt`)
  - `com/suvo/aiko/core/tools/*` (`AikoToolRegistry.kt`, `AikoToolExecutor.kt`, `ApprovalPolicy.kt`)
  - `com/suvo/aiko/service/AikoAgentService.kt`, `AikoApprovalReceiver.kt`
- **Permissions:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `WAKE_LOCK`, `POST_NOTIFICATIONS`
- **Services:** `AikoAgentService` (`foregroundServiceType="specialUse"`), `AikoApprovalReceiver`
- **Dependencies:** `com.squareup.okhttp3:okhttp:4.12.0`, `okhttp-sse:4.12.0`, `kotlinx-coroutines-core`
- **New Screen:** `AikoChatScreen` (live streaming, thinking block, Pause/Resume/Stop bar, inline approval card).

---

### F03 — Conversation Storage, Branch Tree & Persistent Memory (SQLite + FTS4 + Room)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `core/memory/*` (9 files: `SqlMemoryStore`, `MemoryRanker`, `MemoryExtractor`, `SecretFilter`, `ContextCompactor`), `data/DbHelper.java`, `data/ConversationStore.java`
  - `zafiro`: `app/conversation/*` (`ConversationBranchTree.kt`, Room entities/DAOs)
- **New Aiko Files:**
  - `com/suvo/aiko/data/db/AikoDatabase.kt` (Room DB: `aiko_chat.db`)
  - `com/suvo/aiko/data/db/ConversationBranchTree.kt`
  - `com/suvo/aiko/core/memory/*` (`AikoMemoryStore.kt`, `MemoryRanker.kt`, `MemoryExtractor.kt`, `SecretFilter.kt`, `ContextCompactor.kt`)
- **Permissions:** None
- **Services:** None
- **Dependencies:** `androidx.room:room-runtime:2.7.2`, `room-ktx:2.7.2`, `ksp(room-compiler)`
- **New Screen:** Chat Drawer (threads + branch navigator) & `AikoMemoryScreen` (search, pin, edit, delete memories).

---

### F04 — Cloud LLM Providers & Secure Key Storage
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `data/ProviderStore.java`, `core/llm/OpenAiClient.java`, `core/llm/AnthropicClient.java`
  - `antigem`: `data/agent/agy/AgyProvider.kt` (AndroidKeyStore AES-GCM encryption), `data/agent/codex/CodexProviders.kt` (`@provider/model` routing, per-model context/reasoning efforts/vision, connection test, model fetch)
- **New Aiko Files:**
  - `com/suvo/aiko/data/providers/AikoProviderStore.kt`
  - `com/suvo/aiko/data/providers/AikoKeyVault.kt` (AndroidKeyStore AES-GCM)
  - `com/suvo/aiko/data/providers/ProviderModels.kt`
- **Permissions:** `INTERNET`
- **Services:** None
- **Dependencies:** `okhttp`, `kotlinx-serialization-json`
- **New Screen:** `AikoProvidersScreen` (add/edit/test providers, fetch models, set default & reasoning effort).

---

### F05 — On-Device Inbuilt Offline LLM (LiteRT-LM GPU/CPU)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `antigem`: `data/localllm/LocalLlm.kt`, `LocalLlmEngine.kt` (LiteRT-LM `0.18.1`, dynamic `System.load` of `liblitertlm_jni.so`, `Backend.GPU()` with `Backend.CPU()` fallback, GPU vision TGA encoder, `MAX_SLOTS=2` KV cache, 10-min idle unload, Gemma 4 thinking stream), `LocalLlmBridgeClient.kt`, `data/agent/local/LocalChatBackend.kt`, `agy_ide_bridge/pkg/localllm/localllm.go` + `download.go` (runtime AAR fetcher + model catalog: Gemma 4 E2B/E4B, Qwen2.5 1.5B, Gemma 3n E2B/E4B, custom `.litertlm` URL)
- **New Aiko Files:**
  - `com/suvo/aiko/localllm/AikoLocalLlmEngine.kt`
  - `com/suvo/aiko/localllm/AikoLocalLlmDownloader.kt` (pure Kotlin AAR `.so` + Hugging Face `.litertlm` downloader with progress & cancel, no Go bridge required for offline chat)
  - `com/suvo/aiko/localllm/AikoLocalLlmCatalog.kt`
  - `com/suvo/aiko/localllm/AikoLocalLlmClient.kt` (plugs directly into `AikoLlmClient` interface)
- **Permissions:** `INTERNET`, `FOREGROUND_SERVICE_DATA_SYNC` (for large model downloads)
- **Services:** Download foreground service
- **Dependencies:** `com.google.ai.edge.litertlm:litertlm-android:0.18.1` (with `excludes += "**/liblitertlm_jni.so"` in `packaging.jniLibs` so APK stays small)
- **New Screen:** `AikoLocalModelsScreen` (runtime install, model catalog download/cancel/delete, HF token for gated models, GPU/CPU toggle, context slider, custom URL).

---

### F06 — Virtual-First Shizuku Device Control & Display Isolation
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `zafiro`: `libs/shizuku/src/main/aidl/.../IShizukuVirtualDisplayService.aidl`, `ShizukuVirtualDisplayService.kt` (`createVirtualDisplay`, `setDisplayImePolicy`, `isForegroundOnMain`, `startActivityAsUser`, `InputInjector` via `InputManagerGlobal.injectInputEvent` + `setDisplayId`, `HostDeathWatcher`), `VirtualDisplayController.kt`, `app/screen/VirtualDisplayFrames.kt`, `VirtualDisplayTouchLayout.kt`, `PhoneScreenAccess.kt`, `assets/skills/phone-use/SKILL.md`
  - `antigem`: `data/adb/*` (wireless ADB pairing service), `data/vscreen/*`
- **New Aiko Files:**
  - `com/suvo/aiko/device/shizuku/IAikoVirtualDisplayService.aidl`
  - `com/suvo/aiko/device/shizuku/AikoVirtualDisplayService.kt`
  - `com/suvo/aiko/device/shizuku/AikoVirtualDisplayController.kt`
  - `com/suvo/aiko/device/adb/AikoAdbPairingService.kt`
  - `com/suvo/aiko/tools/AikoVirtualDisplayTools.kt`
- **Permissions:** `SYSTEM_ALERT_WINDOW`, `WRITE_SECURE_SETTINGS` (optional ADB connect), `QUERY_ALL_PACKAGES`
- **Services / Providers:** `rikka.shizuku.ShizukuProvider`, `AikoAdbPairingService`
- **Dependencies:** `dev.rikka.shizuku:api:13.1.5`, `dev.rikka.shizuku:provider:13.1.5`
- **New Screen:** `AikoControlScreen` (live Virtual Display preview card, touch pass-through, app picker, Shizuku/ADB status).

---

### F07 — Multi-Display Accessibility, Screen Actions, Tap Indicator & Screen Capture
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `device/accessibility/AgentAccessibilityService.java`, `ScreenReader.java`, `ScreenActions.java`, `ScreenHistory.java`, `device/capture/ScreenCaptureService.java`, `ProjectionRequestActivity.java`, `device/TapIndicator.java`, `device/shizuku/ShellUserService.java`, `ShizukuManager.java`, `tools/ScreenTools.java`, `tools/ShizukuTools.java`, `device/lock/ScreenUnlocker.java`
  - `zafiro`: `mod/feat/ZafiroAccessibilityService.kt` (Android 13+ per-display `event.displayId` routing), `accessibility/*` (9 files)
- **New Aiko Files:**
  - `com/suvo/aiko/device/accessibility/AikoAccessibilityService.kt`
  - `com/suvo/aiko/device/accessibility/AikoScreenReader.kt`
  - `com/suvo/aiko/device/accessibility/AikoScreenActions.kt`
  - `com/suvo/aiko/device/accessibility/AikoScreenHistory.kt`
  - `com/suvo/aiko/device/capture/AikoScreenCaptureService.kt`, `AikoProjectionActivity.kt`
  - `com/suvo/aiko/device/shizuku/IAikoShellService.aidl`, `AikoShellUserService.kt`, `AikoShizukuManager.kt`
  - `com/suvo/aiko/tools/AikoScreenTools.kt`
- **Permissions:** `BIND_ACCESSIBILITY_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `SYSTEM_ALERT_WINDOW`
- **Services / Activities:** `AikoAccessibilityService`, `AikoScreenCaptureService`, `AikoProjectionActivity`
- **Dependencies:** `dev.rikka.shizuku:api:13.1.5`
- **New Screen:** `AikoControlScreen` (Accessibility toggle, Screen Capture consent, Tap Indicator toggle, live element inspector).

---

### F08 — In-App Linux Environment, Relocated Termux Bootstrap, PTY Terminal & CLI Agents
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `antigem`: `data/local/TermuxBootstrap.kt` (GitHub asset `digest: sha256:...` + `expanded_assets` fallback), `TermuxRelocation.kt` (byte-for-byte ELF/script path relocation using `/data/data/<pkg>/files/usr`, skipping `.apk/.jar/.zip`), `LocalEnvironmentManager.kt`, `data/local/chroot/*`, `termux-terminal-emulator`, `data/agent/{agy,claude,codex,opencode,dsh}/*`, `agy_ide_bridge/pkg/{term,relocate,claude,codex,opencode,dsh,hub}/*`
  - `zafiro`: `libs/libterm/*` (`libterm-core`, `libterm-runtime`, `libterm-backend-shizuku`, `libterm-backend-libsu`, `libterm-backend-ssh`)
- **New Aiko Files:**
  - `com/suvo/aiko/linux/AikoLinuxBootstrap.kt`
  - `com/suvo/aiko/linux/AikoPathRelocator.kt`
  - `com/suvo/aiko/linux/AikoLinuxEnv.kt`
  - `com/suvo/aiko/linux/AikoTerminalService.kt`
  - `com/suvo/aiko/linux/AikoCliAgents.kt` (PTY-backed Claude / Codex / OpenCode / Shell)
  - `:aiko-terminal-emulator` module (renamed from `termux-terminal-emulator`)
- **Permissions:** `FOREGROUND_SERVICE_SPECIAL_USE`, `WAKE_LOCK`, `MANAGE_EXTERNAL_STORAGE`
- **Services:** `AikoTerminalService` (`foregroundServiceType="specialUse"`)
- **Dependencies:** `org.apache.commons:commons-compress:1.26.1`, `org.tukaani:xz:1.9`, `coreLibraryDesugaring`
- **New Screen:** `AikoTerminalScreen` inside Lab Hub (interactive PTY terminal, extra keys bar, bootstrap setup/progress, CLI agent login/status).

---

### F09 — Built-in Tool Suite (Files, Web, HTTP, Apps, SSH, Code Execution, Python Worker)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `tools/{AppTools,FileTools,FileTransferTool,WebTools,HttpsRequestTool,CodeTools,RunCodeTool,WaitTool,DiscoveryTools,MemorySkillTools}.java`, `files/*` (8 files incl. `FileOpsService`, `ShizukuFs`, `WorkspaceProvider`, `CaptureProvider`), `mcp/*` (2 files), `plugins/*` (9 files)
  - `zafiro`: `agent-runtime/.../chat/agentic/{python/PythonWorkerService,codemode,shell,device,image}/*`, `libs/codemode/*`, `libs/dex-compiler/*`, `agent-runtime/.../mcp/*`
- **New Aiko Files:**
  - `com/suvo/aiko/tools/*` (all renamed to `Aiko*Tool.kt`)
  - `com/suvo/aiko/files/AikoFileOpsService.kt`, `AikoShizukuFs.kt`, `AikoFileProvider.kt`, `AikoDocumentsProvider.kt`
  - `com/suvo/aiko/mcp/AikoMcpManager.kt`
  - `com/suvo/aiko/python/AikoPythonWorkerService.kt` (`android:process=":python"`)
- **Permissions:** `FOREGROUND_SERVICE_DATA_SYNC`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `MANAGE_EXTERNAL_STORAGE`, `REQUEST_INSTALL_PACKAGES`, `REQUEST_DELETE_PACKAGES`, `CAMERA`
- **Services / Providers:** `AikoFileOpsService`, `AikoPythonWorkerService`, `AikoFileProvider`, `AikoDocumentsProvider`
- **Dependencies:** `com.github.mwiede:jsch:2.28.8`, `org.bouncycastle:bcprov-jdk18on:1.85`, `org.jsoup:jsoup:1.18.3`
- **New Screen:** `AikoLabScreen` (Files + Code Runner) & `AikoAutomateScreen` (Tools toggle, MCP servers, Plugins).

---

### F10 — Code Editor (Sora), Markdown + LaTeX Renderer & Workspace IDE
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `antigem`: `data/files/*`, `data/ide/*`, `data/git/*`, `data/github/*`, `data/gitlab/*`, Sora Editor integration
  - `zafiro`: Markdown + KaTeX LaTeX rendering setup
- **New Aiko Files:**
  - `com/suvo/aiko/ide/AikoEditorController.kt`
  - `com/suvo/aiko/ide/AikoGitManager.kt`
  - `com/suvo/aiko/ui/components/AikoMarkdownView.kt`
- **Permissions:** Storage permissions (shared with F09)
- **Services:** None
- **Dependencies:** `io.github.rosemoe:editor:0.23.7`, `language-textmate:0.23.7`, `language-java:0.23.7`, `io.noties.markwon:ext-latex:4.6.2`, `ru.noties:jlatexmath-android:0.2.0`, `io.coil-kt:coil-compose:2.7.0`, `coil-svg:2.7.0`
- **New Screen:** `AikoCodeEditorScreen` inside Lab Hub.

---

### F11 — Voice Pipeline (Offline Wake Word, Whisper STT, TTS, Voice Call, Audio DSP)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `voice/*` (17 files), `voice/stt/*` (4 files), `core/audio/*` (7 files), `cpp/{CMakeLists.txt,dsp_core.cpp,dsp_core.h,native_audio.cpp,native_dsp.cpp}`, `nativebridge/*`
  - `antigem`: `data/jarvis/*` (20 files), `data/voice/*` (9 files), `data/audio/speech/*` (6 files), `data/media/MediaPlaybackService.kt`
- **New Aiko Files:**
  - `com/suvo/aiko/voice/AikoHandsFreeService.kt`
  - `com/suvo/aiko/voice/AikoCallService.kt`
  - `com/suvo/aiko/voice/AikoSttEngine.kt` (Vosk wake word + Sherpa-ONNX Whisper)
  - `com/suvo/aiko/voice/AikoTtsEngine.kt`
  - `com/suvo/aiko/voice/AikoMediaService.kt`
  - `app/src/main/cpp/*` (CMake C++17 audio DSP)
- **Permissions:** `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `FOREGROUND_SERVICE_MICROPHONE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `USE_FULL_SCREEN_INTENT`, `VIBRATE`
- **Services:** `AikoHandsFreeService`, `AikoCallService`, `AikoMediaService`
- **Dependencies:** `net.java.dev.jna:jna:5.13.0@aar`, `com.alphacephei:vosk-android:0.3.47@aar`, `sherpa-onnx.aar` (fetched in CI)
- **New Screen:** `AikoVoiceCallScreen` + Voice settings inside `AikoSettingsScreen`.

---

### F12 — Floating Companion (3D VRM Character) & System Entry Points (Assist, Tiles, Widgets, Share/Text Selection)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `character/*` (8 files), `character/vrm/*` (9 files), `core/character/*` (8 files), `launch/*` (Tiles, `AssistantWidget`, `ReplyReceiver`), `ui/AssistActivity.java`
  - `zafiro`: `app/trigger/TextActionActivity.kt`
  - `antigem`: `data/homescreen/*` (12 files), Glance widgets, `ScriptControlsService`
- **New Aiko Files:**
  - `com/suvo/aiko/companion/AikoFloatingCompanionService.kt`
  - `com/suvo/aiko/companion/vrm/*`
  - `com/suvo/aiko/launch/AikoAssistActivity.kt`, `AikoTextActionActivity.kt`, `AikoTiles.kt`, `AikoWidgets.kt`, `AikoScriptControlsService.kt`
- **Permissions:** `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE_SPECIAL_USE`, `BIND_QUICK_SETTINGS_TILE`, `BIND_CONTROLS`, `INSTALL_SHORTCUT`
- **Services / Receivers:** `AikoFloatingCompanionService`, Quick Settings Tiles, Glance Widget Receivers
- **Dependencies:** `androidx.glance:glance-appwidget:1.2.0`, `glance-material3:1.2.0`
- **New Screen:** `AikoCompanionSettingsScreen` + Assist bottom sheet + Home widgets.

---

### F13 — Automation Suite (Scheduler, Auto-Reply, App Install Alert, Connectors: Browser/IMAP/SMTP, Teams)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `autoreply/*` (5 files), `appalert/*` (3 files), `connectors/*` (9 files incl. `BrowserService`), `agent/ScheduleReceiver.java`, `tools/TeamTools.java`, `core/office/*`
  - `antigem`: `data/teams/*` (timers, mail, tasks, routines)
- **New Aiko Files:**
  - `com/suvo/aiko/automate/AikoScheduleReceiver.kt`
  - `com/suvo/aiko/automate/AikoAutoReplyListener.kt`, `AikoDraftReceiver.kt`
  - `com/suvo/aiko/automate/AikoAppAlertJob.kt`
  - `com/suvo/aiko/connectors/AikoBrowserService.kt`, `AikoMailConnector.kt`
  - `com/suvo/aiko/teams/AikoTeamEngine.kt`
- **Permissions:** `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `BIND_JOB_SERVICE`
- **Services / Receivers:** `AikoAutoReplyListener`, `AikoAppAlertJob`, `AikoBrowserService`, `AikoScheduleReceiver`
- **Dependencies:** `com.sun.mail:android-mail:1.6.7`, `android-activation:1.6.7`, `androidx.webkit:webkit:1.12.1`, `androidx.work:work-runtime-ktx:2.10.5`
- **New Screen:** `AikoAutomateScreen` (sub-views for Schedules, Auto-Reply, App Alerts, Connectors, Teams).

---

### F14 — Network & Security Suite (NetGuard VPN Firewall, Traffic Interceptor, APK Decompiler, Private Space, Device Admin)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `your-friend`: `netgate/*` (4 files: `NetGateService`), `apkscan/*` (2 files), `core/apkscan/*`, `tools/ApkDecompileTool.java`
  - `antigem`: `data/netcap/*` (15 files: `NetcapVpnService`, `NetcapConsentActivity`, `NetcapTileService`), `data/privatespace/*` (5 files, BiometricPrompt), `data/admin/AntiGemDeviceAdminReceiver.kt`
- **New Aiko Files:**
  - `com/suvo/aiko/net/AikoFirewallVpnService.kt`
  - `com/suvo/aiko/net/AikoTrafficVpnService.kt`
  - `com/suvo/aiko/apk/AikoApkInspector.kt` (JADX)
  - `com/suvo/aiko/security/AikoPrivateSpace.kt`, `AikoDeviceAdminReceiver.kt`
- **Permissions:** `BIND_VPN_SERVICE`, `USE_BIOMETRIC`, `BIND_DEVICE_ADMIN`
- **Services / Receivers:** `AikoFirewallVpnService`, `AikoTrafficVpnService`, `AikoDeviceAdminReceiver`
- **Dependencies:** `io.github.skylot:jadx-core:1.5.1`, `jadx-dex-input:1.5.1`, `androidx.biometric:biometric`
- **New Screen:** `AikoSecurityScreen` inside Automate/Settings Hub + `AikoApkInspectorScreen` inside Lab Hub.

---

### F15 — Mini Apps Runtime & DeviceLink (Optional / Final Wave)
- **Status:** `[ ] PENDING`
- **Source Files:**
  - `antigem`: `data/miniapps/*` (17 files), `data/devicelink/*` (12 files), `data/x11/*`
- **New Aiko Files:**
  - `com/suvo/aiko/miniapps/*` (`AikoMiniAppManager.kt`, `AikoMiniAppActivity.kt`, `AikoMiniAppInstaller.kt`)
  - `com/suvo/aiko/devicelink/*` (`AikoDeviceLinkManager.kt`)
- **Permissions:** `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `CAMERA` (QR pairing via ZXing)
- **Services / Activities:** `AikoMiniAppActivity`, `AikoMiniAppInstallActivity`, `AikoMiniAppAlarmReceiver`
- **Dependencies:** `com.google.zxing:core:3.5.3`
- **New Screen:** `AikoMiniAppsScreen` inside Lab Hub.

---

## External-Service Names & Decisions Needed Before Step 2

Per your Naming Rule, these names are tied to external URLs, system flags, or upstream services — please confirm before we change or keep them:

1. **Git Branch & GitHub Actions Push:**
   - Current workspace (`/working_dir/c_606718f53e4348ff`) is not a git repository yet and has no GitHub remote/credentials inside the VM.
   - How do you want to handle commits/push/CI? (Option A: I init git + new branch `aiko-fresh` locally + write `.github/workflows/build.yml` and deliver ZIPs each feature for you to push, OR Option B: provide your repo URL/token if you want direct push — never paste secrets in chat if avoidable.)
2. **Deep Links & Custom File Extensions:**
   - `yourfriend://chat`, `yourfriend://assist`, `antigem://`, `antigem-miniapp://app/` -> rename to `aiko://chat`, `aiko://assist`, `aiko-miniapp://app/`?
   - `.antigem` / `.agapp` (`application/vnd.antigem.agapp`) -> rename to `.aiko` / `.aikoapp` (`application/vnd.aiko.app`)?
3. **Upstream Hardcoded Download URLs & Telemetry:**
   - `zafiro` has `TELEMETRY_BASE_URL = "https://zafiro-telemetry.niki27687.workers.dev"` -> strip telemetry completely?
   - `antigem` downloads `netcap` binary from `github.com/antigem/antigem/releases/...` and mini-app catalog from AntiGem's GitHub -> keep upstream URLs, point to your own repo, or skip remote catalog?
   - `antigem` uses `targetSdk = 28` + `sharedUserId` so in-app Linux binaries can `exec()` on Android 10+ (W^X restriction), whereas `your-friend` uses `targetSdk = 35`. Should Aiko use `targetSdk = 28` (required for in-app Linux/CLI execution) or `targetSdk = 35`?
   - `zafiro` includes Xposed module hooks (`com.heytap.speechassist` / `com.miui.voiceassist`) -> keep or skip?
4. **License Notice:**
   - Combining `your-friend` (Apache-2.0), `zafiro` (MIT), and `antigem` (GPL-3.0) requires keeping upstream license notices in `LICENSE` + `THIRD_PARTY_NOTICES.md`. Confirmed?
