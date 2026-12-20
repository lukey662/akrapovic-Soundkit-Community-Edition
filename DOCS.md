# Developer Docs

## Project Layout

```text
app/src/main/java/com/akrapovic/soundkit/community/
  ble/          BLE scanning, permissions, GATT, protocol guardrails
  car/          Android Auto Car App Library surface
  data/         repositories, DataStore settings, diagnostics
  diagnostics/  diagnostics report generation, local crash capture, share intents
  domain/       app state and result models
  service/      foreground service, notification, Quick Settings tile
  ui/           Compose screens, theme, ViewModel

ios/SoundKitCommunity/
  BLE/          CoreBluetooth manager (scan, GATT, reconnect)
  Data/         SettingsStore, DiagnosticsStore
  Domain/       DriveModeEngine, QuietWindowEvaluator
  Views/        SwiftUI screens (Home, onboarding, drive mode, diagnostics)
```

## Local Development

1. Install Android Studio and JDK 17.
2. Install Android SDK 35.
3. Open the repository in Android Studio.
4. Build with `./gradlew :app:assembleDebug` (uses the committed Gradle wrapper).
5. Install on a physical Android device with BLE support.

### Android packages, build variants, and diagnostics

- The release application ID is `com.akrapovic.soundkit.community`; the debug build adds `.debug` and `-debug`. There are no product flavors.
- Before handing off an APK, run `./gradlew :app:testDebugUnitTest :app:verifyPaparazziDebug :app:assembleDebug :wear:assembleDebug :app:lintDebug`.
- The Wear OS tile reads valve state published by `WearStatePublisher` (DataItem `/soundkit/state`) and sends `/soundkit/open` or `/soundkit/close`. `WearCommandListenerService` accepts them only while the receiver is connected and runs them through `ValveCommandCoordinator` as the Watch source. Debug phone and watch builds both use `com.akrapovic.soundkit.community.debug` so they pair with each other.
- Companion pairing (Android 12+): `CompanionPairing` associates the default receiver and starts presence observation; `SoundKitCompanionService` is enabled only on API 31+ through `@bool/companion_service_enabled`.
- The Android foreground service owns connection lifetime. Every command surface—including the Compose UI, notification, Quick Settings, widget, drive mode, and Car App—uses `ValveCommandCoordinator`; only `BleConnectionManager` performs GATT discovery, subscription, and transport.
- Android launcher shortcuts provide **Open valves**, **Close valves**, and **Valve status** through the internal `AssistantActionActivity` and `VoiceValveActionRouter`. The router accepts no BLE address or command extras, resolves only the saved default receiver, reconnects only to that receiver for at most 8 seconds, waits for the first receiver status, and delegates mutations exclusively to `ValveCommandCoordinator`. A command is successful only after the coordinator's notification-confirmed hardware result.
- Static shortcuts set `targetPackage` explicitly. `app/src/debug/res/xml/shortcuts.xml` repeats them with the `.debug` package; keep both copies in sync.
- Google Assistant custom App Actions are not declared: this IoT valve case has no reliable supported built-in intent/fulfillment contract. The shipped, honest integration is guarded launcher-shortcut fulfillment; a future Assistant integration must call the same internal router after its platform verification requirements are established. It must not expose a service action or arbitrary receiver identifier.
- **More → Advanced → Diagnostics** records package/build identifiers, Car App readiness, local BLE events, and the GATT profile. Export remains user-initiated and file-only; do not add telemetry or upload paths.
- Release artifacts require environment-backed signing. Set `ANDROID_RELEASE_STORE_FILE`, `ANDROID_RELEASE_STORE_PASSWORD`, `ANDROID_RELEASE_KEY_ALIAS`, and `ANDROID_RELEASE_KEY_PASSWORD` in the build environment, or in a git-ignored `.env.local` at the repo root (copy `.env.local.example`; environment variables win); `assembleRelease`, `bundleRelease`, and `packageRelease` fail clearly when any input is missing or the keystore is unreadable. Never commit keystores or credentials. The reproducible owner-release sequence is `./gradlew :app:testDebugUnitTest :app:verifyPaparazziDebug :app:assembleRelease`, then SHA-256 `app/build/outputs/apk/release/app-release.apk`, physically smoke that exact artifact, and have a repository owner upload it and its checksum to a GitHub Release from the reviewed version tag. See `INSTALL.md` for the full procedure and publication restrictions.
- Release Car App connections accept only the project-owned signed Android Auto/Automotive host allowlist; `ALLOW_ALL_HOSTS_VALIDATOR` is limited to debuggable builds. Keep the certificate digests current with AndroidX host-rotation guidance.
- `files/crashes/`, any future `files/diagnostics/`, DataStore settings, and the `soundkit_car_mirror` preferences are excluded from Android backup and device transfer. Current share exports are in `cache/diagnostics/`, which Android excludes from backup by design.

## iOS development

**Owners:** iOS is not available for public install yet. Distribution preparation and its explicit blockers are in `INSTALL_IOS.md`; do not treat it as evidence of TestFlight completion.

**Developers:**

1. Install Xcode 15+ on macOS.
2. Open `ios/SoundKitCommunity.xcodeproj`.
3. Set your **Team** under Signing & Capabilities for device runs.
4. Build and run on a physical iPhone (BLE requires hardware).

Regenerate the project after editing `ios/project.yml`:

```bash
cd ios && xcodegen generate
```

Unit tests (Simulator, unsigned):

```bash
cd ios
xcodebuild -project SoundKitCommunity.xcodeproj -scheme SoundKitCommunity \
  -destination 'platform=iOS Simulator,name=iPhone 16,OS=18.6' \
  CODE_SIGNING_ALLOWED=NO test
```

Physical receiver validation: `TESTING.md` § iOS device smoke. Full iOS layout and dev install: `ios/SoundKitCommunity/README.md`.

### iOS settings and local diagnostics

- **More → Settings** manages up to eight iOS receiver UUIDs. Each receiver can be renamed, made default, or forgotten after confirmation.
- **Connect in CarPlay** is separate from **Connect on launch** and defaults on. CarPlay invokes only the existing connection path; valve requests still route through `ValveControlCoordinator`.
- Exported settings are JSON. Import validates the complete payload before saving. Android v1 backups retain portable preferences, but their MAC-style receiver addresses are discarded; scan again on iPhone.
- Turn on **Detailed local BLE logging** only while diagnosing a beta issue. Logs stay on-device and are included only in a user-initiated diagnostics export.
- Status `04` is a connected-not-ready state: stay parked, follow Home's readiness checklist, then retry after the receiver is ready.

### CarPlay entitlement and Siri

CarPlay is **not available or marketed** until Apple approves the driving-task entitlement. `CARPLAY_ENABLED` defaults to `NO` in `ios/project.yml`, and normal builds contain no CarPlay scene declaration or driving-task entitlement. Keep it disabled for all current distributions.

The entitlement-request package must be prepared by an Apple Developer Account holder and include: the requested `com.apple.developer.carplay-driving-task` entitlement; the intended use case and why it is appropriate while driving; safety controls (parked-only, state-gated commands, notification-confirmed results, and no blind background writes); the phone-only setup/diagnostics design; supported regions and vehicles; hardware test evidence; App Review contact and demo instructions; and the current privacy disclosure. Approval alone is insufficient: only then may an approved build set `CARPLAY_ENABLED=YES`, restore `CPTemplateApplicationSceneSessionRoleApplication` in `Info.plist`, and use a provisioning profile containing the entitlement—never bypass entitlement signing.

If Apple rejects or has not approved the request, ship Siri App Intents and the phone UI only. There is no entitlement workaround and the CarPlay scene must remain unavailable. The committed `PrivacyInfo.xcprivacy` declares no tracking or collected data and documents the `UserDefaults` required-reason API use (`CA92.1`).

Once approved and correctly provisioned, the CarPlay scene is a shallow `CPGridTemplate`: Open, Close, and a non-interactive status. It shares the app's `ValveControlCoordinator`, updates only on BLE/coordinator events, and directs setup, permissions, diagnostics, and receiver selection to the phone.

Siri shortcuts are independent of CarPlay approval:

- “Open valves in Car Sound Kit Control”
- “Close valves in Car Sound Kit Control”
- “Get valve status in Car Sound Kit Control”

They run without opening the app where iOS permits it, but never start an unsafe blind command: a result is spoken as successful only after the notification-confirmed coordinator result. If Bluetooth state cannot restore or become ready in time, Siri tells the user to unlock the phone and open the app.

### Release versions

Android is at **0.3.10** (`versionCode` 13) on Play internal testing. The watch artifact is versionCode 1000013. iOS remains
**0.3.0** (`CURRENT_PROJECT_VERSION` 3) until its next cut. Update both platform
marketing versions together for a coordinated release, while incrementing each
platform’s build number according to its store requirements.

## README screenshots

Marketing screenshots for `docs/screenshots/` and the README are recorded with [Paparazzi](https://github.com/cashapp/paparazzi) — JVM tests, no emulator or phone:

```bash
./scripts/capture-docs-screenshots.sh
```

This runs `DocsScreenshotPaparazziTest`, writes goldens under `app/src/test/snapshots/images/`, and copies friendly filenames into `docs/screenshots/`. Uses full `DeviceConfig.PIXEL_6` pixel dimensions — do not shrink `screenWidth`/`screenHeight` or buttons and labels clip. CI can gate regressions with `./gradlew :app:verifyPaparazziDebug`.

**Note:** Compose UI tests on a physical device require Espresso; Android 16 (API 36) currently breaks Espresso's `InputManager` shim, so prefer Paparazzi for doc captures on bleeding-edge phones.

## First-run onboarding

Until `onboardingCompletedAt` is set in DataStore, the app shows a single scrollable setup screen (not the main tabs) with a breadcrumb progress strip. Sections unlock in order:

1. **Risk** — short summary plus expandable full disclaimer; checkbox to accept. Collapses to “Accepted” + Review when done.
2. **Vehicle** — appears after risk is accepted. Make groups expand to pick a model; after a choice the list hides and shows Selected + Change car.
3. **Bluetooth** — appears after a compatible car is selected. Inline **Grant** when needed (API 31+ uses `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT`; older APIs use location).
4. **Notifications** — appears after Bluetooth is granted. Inline grant on API 33+ when needed.
5. **Battery** — appears when required steps are done. Optional **Open battery settings** (same intent as Settings).

**Get started** (bottom bar) finishes setup when risk is accepted, a compatible vehicle is selected, and required permissions are granted. The active section scrolls into view as each step completes.

Clearing app data resets onboarding. Existing installs see the full screen again until they tap **Get started**.

## Saved receivers and automatic connection

- Up to **8** receivers stored as JSON in DataStore (`saved_receivers_json`), with legacy `remembered_device_*` migrated on first read.
- **Settings** lists saved receivers, default star, independent **Connect on launch** and **Connect in car** toggles, and per-receiver remove.
- **Home (scan)** shows saved chips and marks default devices; connecting saves/updates the receiver and sets default when appropriate.
- **`RememberedDeviceConnector`** (domain) keeps phone launch (`connectOnLaunch`) and car session entry (`connectInCar`) policies separate from post-drop **auto reconnect** in `BleRepository`.
- A process that starts already in the car connects once when **Connect in car** and auto-reconnect are on. An away card older than 12 hours is dropped, and dismissing it forgets the session. Only the saved car’s Bluetooth link, or Android Auto itself, may wake that card.
- With **Head unit priority** on, two phones in the car do not both keep retrying. The one that loses the link waits and can take control; the one that leaves releases the receiver after a short grace.

## Drive mode

Entry: **Settings** (full controls) or **Home** shortcut → Drive mode screen.

- Set **preferred valves** (Open or Closed) applied when connected and ready.
- Optional **quiet neighbours** window (editable **Start** / **End** times in Settings; default 06:00–09:00): after each connect during the window, hold Closed for N minutes (default **3**), then apply preferred mode. While that hold is running, Home, the Drive mode row, the notification, and the Android Auto title count down to the open. The end time is saved so a service restart finishes the remainder instead of starting another full hold. Set e.g. **03:00–09:00** for early starts. If end is earlier than start (e.g. **22:00–06:00**), the window runs overnight into the next morning. Manual open/close from Home, notification, or Android Auto wins for that connect session.
- **Pause drive mode** from Settings or the foreground notification.
- Drive mode applies only when **connected**, valve state is **known**, and the receiver is **not** in status `0x04`.
- **Auto-reconnect** stops after 8 attempts (~90s backoff); honors the Settings toggle for initial failures too; use **Try again** on Home if unreachable.

## Notification and Quick Settings

- `BleConnectionService` builds notifications from connection, valve, `receiverStatusMessage`, and default receiver display name.
- Open/Close notification actions are omitted when disconnected, valve state is unknown, or the receiver reports not-ready (status `0x04`).
- Quick Settings tile uses `QsTilePresenter`; opens the app when disconnected (a `PendingIntent` on Android 14+, because the `Intent` overload throws there); shows `not ready` when status blocks commands. The subtitle is set only on Android 10+.

## UI System

The app uses a flat, true-black companion UI built from reusable Compose components in `ui/components`: solid surfaces with hairlines, no gradients or shadows, a compact type scale, and the detailed exhaust-tip valve (`ValveArt`) as the one rich element. Brand garage themes set the accent, valve glow, and button color; see `STYLE_GUIDE.md`. Garage themes are persisted in DataStore and applied app-wide through `SoundKitTheme`; each brand-inspired family has explicit Light and Dark variants plus a local `brand_*.xml` mark that can be replaced with assets the user has rights to use.

**More tab:** **Settings** and **Appearance** are the primary destinations. **Advanced** opens a hub for Diagnostics, Android Auto setup, Roadmap, and Developer (detailed logs).

**First launch:** Onboarding unlocks Risk → Vehicle → Bluetooth → Notifications → Battery. Choosing a model hides the make list and shows a “Selected” summary with Change car. Selection is stored in DataStore and included in diagnostics exports.

**Support:** Diagnostics includes **Copy email** and **Email support** for **support@appsforgood.net** — user attaches exported `.txt` manually; no auto-upload.

### Valve hero rendering

`ValveVisual` (the Home hero) is a procedural **exhaust tip**: carbon sleeve, titanium lip, dark bore, hinged disc on a horizontal axis, and amber heat when open. Closed = face-on sealed disc; open = edge-on disc with heat glow. Preview all states under **More → Advanced → Developer → Valve visual states**. The launcher uses the matching photoreal tip mark (`mipmap-*/ic_launcher_foreground.png`, iOS `AppIcon`). Optional Blender experiments live under `design/blender/` but are not used in-app.

## Testing

Use `TESTING.md` as the source of truth for unit, regression, instrumented smoke, CI, and physical receiver validation.

Local `:app:assembleDebug` runs `:app:testDebugUnitTest` first. GitHub Actions runs unit tests, explicit Paparazzi verification, phone debug assembly, and Wear debug assembly, publishing only unit-test reports plus phone and Wear debug APKs. The iOS workflow pins the iPhone 16 / iOS 18.6 simulator and also runs for shared protocol/decision changes. Dependabot proposes limited monthly Gradle and GitHub Actions updates for review through this matrix. Instrumented smoke tests (`connectedDebugAndroidTest`) are local-only — run on a phone or emulator when you change manifest, notifications, or Compose navigation.

## Diagnostics Export And Crash Logs

Diagnostics are local-only. **More → Advanced → Diagnostics** can copy a full report to the clipboard or share a generated `.txt` attachment through Android's share sheet. Reports include app version, device metadata, BLE diagnostics, and any pending crash log. The app does not request `INTERNET`, does not upload logs automatically, and uses a non-exported `FileProvider` to grant one-time access to files selected by the user.

If the app crashes, `CrashReporter` writes `files/crashes/last_crash.txt` synchronously before delegating to Android's crash handler. On next launch, Diagnostics shows a crash panel with copy/share/dismiss actions.

## Roadmap

`ROADMAP.md` distinguishes implementation shipped in the repository from
validated release gates and manual/external platform gates. Do not describe a
developer build, simulator result, CarPlay scaffold, or sideload route as
public availability without the corresponding gate evidence.

## Protocol Enablement Workflow

1. Review `APK_ANALYSIS.md` and `BLE_PROTOCOL.md` for the verified original APK evidence.
2. Connect to the physical receiver with this app and complete Android system pairing with the receiver/manual PIN if prompted.
3. Copy the `GATT PROFILE START` / `GATT PROFILE END` diagnostics block from **More → Advanced → Diagnostics**.
4. Confirm the physical receiver exposes characteristic `0000fff4-0000-1000-8000-00805f9b34fb` and CCCD `00002902-0000-1000-8000-00805f9b34fb`.
5. Confirm notification status bytes match `BLE_PROTOCOL.md` before running command smoke tests.
6. Test commands while parked with diagnostics enabled.

## Android Auto Testing

The car surface uses the Android for Cars App Library **IoT** category (`androidx.car.app.category.IOT`). It is local-only and delegates all BLE work to the same repository path as the phone UI, including state-gated toggle safety.

When the car session opens, the app starts the BLE foreground service from the application context and auto-connects to the remembered receiver only when **Connect in car** is enabled. While the link is still coming up, the car shows a loading template. Disconnected, left-car, out-of-range, and unknown states show a status message. The `GridTemplate` provides separate **Open** and **Close** actions only when the receiver is connected and status is known; the title shows that status, including a quiet-start countdown. The current-state action is inert and both are inert while a command runs. Onboarding, BLE permission, and receiver setup remain phone-only and show **Finish setup on phone** on the car display.

Diagnostics exports record Car App registration, package suffix, manifest Car API level, Bluetooth permission readiness, saved receiver, `connectInCar`, and current car-session status.

The manifest must declare `com.google.android.gms.car.application` pointing at `res/xml/automotive_app_desc.xml` (with `<uses name="template" />`). `SoundKitCarAppService` sets `android:icon` and `android:label` so the host can show the app in the launcher. The category stays IoT.

### Projected Android Auto (phone → car)

Google's car testing guide (6 October 2026) requires a real vehicle to install an Android for Cars App Library app from a trusted source. **Unknown sources does not apply** to this library, so an `adb` or APK install is absent from Customize launcher and from the car. Debug package id `com.akrapovic.soundkit.community.debug` does not change that.

The supported install is the Play **internal testing** release of `com.akrapovic.soundkit.community`. Target build is `0.3.10` (versionCode 13). It keeps the host allowlist from `0.3.3`, including the Android Auto certificate installed on the Pixel (`1ca8dcc0…b5295`), shows one stable valve pane with Open and Close buttons that work while driving. The store and launcher title is **Car Sound Kit Control**. The opt-in link is `https://play.google.com/apps/internaltest/4699579818900841316`. Open that link on the phone while signed into a listed tester account, install or update from Play, force-stop Android Auto, reconnect to the car, and enable **Car Sound Kit Control** in Customize launcher if it is listed. The package will not end in `.debug`.

That track is not a public listing. Production is unpublished, and public Android Auto has not been sent for review. A public projected listing stays a non-goal because valve control does not fit a published category. Reclassifying the service as POI or navigation would not pass the install-source check.

The debug package can stay installed. It still will not appear in the car. Until the Play package is installed, control the valves from the phone notification, the Quick Settings tile, or connect-in-car when the phone joins the car's Bluetooth.

Use the checklist in `TESTING.md` § Projected Android Auto Validation.

### Fallback without the AA launcher

If Sound Kit never appears in the car launcher, control valves while parked via:

- The **foreground notification** (Open / Close / Disconnect), and
- The **Quick Settings** tile (add from tile editor).

### Desktop Head Unit (DHU)

1. Enable Android Auto developer mode on the phone. Unknown sources does not list this Car App Library app.
2. Enable **Start head unit server** in the Android Auto developer menu.
3. Run the SDK DHU binary, e.g. `~/Library/Android/sdk/extras/google/auto/desktop-head-unit`.
4. Launch **Sound Kit** from the DHU launcher; verify toggle and status match the phone.

### Android Automotive OS

Built-in head units (Polestar, Volvo, etc.) can host IoT Car apps without phone projection. The same `SoundKitCarScreen` template applies.

### Distribution and approval boundaries

- Android Auto's IoT surface supports DHU and Automotive OS. A real car lists the Play internal install of `com.akrapovic.soundkit.community`. Production is unpublished, and a public projected Play listing is not planned.
- iOS Siri App Intents can ship independently after physical BLE validation. They fail safely if a locked/background phone cannot restore a ready BLE connection in time.
- CarPlay is entitlement-gated and not approved. Do not enable, advertise, or submit its scene until Apple approves the driving-task entitlement and the provisioning profile includes it. Approval still does not guarantee App Store acceptance for safety-, noise-, or emissions-sensitive valve control.

## Release Notes

The current build uses the verified APK toggle protocol and keeps commands state-gated. It is suitable for parked physical receiver smoke testing before public release.

## Branches

`main` is the release line: every Play upload is built from a tagged commit on `main` (`v0.3.9` for 0.3.9 / versionCode 12). Work happens on short-lived feature or `release/x.y.z` branches that are merged fast-forward and then deleted. Dependabot update branches stay open until their pull request is merged or closed.
