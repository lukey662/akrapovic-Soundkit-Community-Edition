# Changelog

Android releases of Car Sound Kit Control. Store text lives in `play/listing/en-US/`.

## 0.3.10 (versionCode 13) — Play internal testing

### Fixed

- Home no longer stays on **Pairing** after the PIN is accepted. The app listened for Android's "pairing finished" broadcast with a receiver that drops broadcasts from the Bluetooth stack, so it waited out the 60 s timeout and reported **Pairing timed out** even though the phone and receiver were paired. The receiver now accepts the stack's broadcast, the app also re-checks the pairing state every second while pairing, and the timeout checks once more before giving up. Diagnostics say which of the three saw pairing finish.

The watch build is 1000013.

## 0.3.9 (versionCode 12) — Play internal testing

### Changed

- The app now explains the receiver's six-digit pairing PIN when it matters: in the onboarding Bluetooth step, under the Nearby list, and in a **Pairing** banner on Home while Android's pairing prompt is open. The PIN is still entered only in Android's own dialog; the app never sees or stores it.
- A pairing that is cancelled, fails (wrong PIN), times out (60 s), cannot start, or no longer matches the receiver shows **Pairing didn't finish** on Home with plain copy, **Try again**, and **Open Bluetooth settings** where forgetting SoundKit helps. The notification and Android Auto use the same wording.
- Removing or forgetting receivers in Settings now says the phone stays paired with SoundKit and offers **Open Bluetooth settings**. The app does not use hidden APIs to unpair.

### Fixed

- A cancelled or failed pairing no longer auto-reconnects, which re-opened Android's PIN prompt in a loop and could end as "Left the car" instead of an error. Launch, car, companion and return-to-car connects also skip pairing problems until the user taps **Try again**.
- "Could not start receiver pairing" no longer reads as "Pairing was cancelled".
- A link dropped for a pairing failure (HCI 5/6) or a notification setup rejected for insufficient authentication or encryption (GATT 5/15/137) is reported as out-of-date pairing instead of "Receiver dropped the connection".

The watch build is 1000012.

## 0.3.8 (versionCode 11) — Play internal testing

### Changed

- Open and Close on Android Auto now work while driving. They act inside the car and do not send the driver to the phone, so they no longer use `ParkedOnlyOnClickListener`.
- The car screen is one `PaneTemplate`: the valve art, the receiver name, a live status line ("Connected · Valves closed"), and two large buttons. No buttons while connecting; one **Connect** button when the link is down; otherwise **Open** and **Close**, with the button that changes the valves in the theme's button colour and the other disabled.
- The car valve image is the same art as Home, rendered at 256px with the open glow, the faded not-connected look and a busy ring while a command is in flight.
- Onboarding, the risk notice and the listing now say to change the valves only when it is safe and legal, using the Android Auto buttons while driving.

### Fixed

- Instrumented smoke tests compile again (they predated the `CarErrorLog` diagnostics parameter).

The watch build is 1000011.

## 0.3.7 (versionCode 10) — Play internal testing

### Fixed

- Android Auto no longer shows "Car Sound Kit Control has encountered an unexpected error". The `androidx.car.app.minCarApiLevel` meta-data was declared on the car service; the Car App Library reads it from the application, so every launch failed in `CarAppService.getAppInfo` before the app's screen was created. It now sits in `<application>`. Diagnostics report the level the library actually sees (`minCarApiLevel=6`, or `missing`).

- Android Auto polish, verified on the Desktop Head Unit: status text fits the tile ("Disconnected", "Failed · retry", "Opens in 2:05"), the Status tile reads "Tap to retry" when disconnected, and inert Open/Close tiles are dimmed.

The watch build is 1000010.

## 0.3.6 (versionCode 9) — Play internal testing

### Fixed

- Home while the receiver is not connected now uses the same design as the connected screen (header with receiver chip, dimmed valve, one Connect action, Drive mode / Quiet start / Receiver rows); the old "Connect" screen and the duplicate "Sound Kit" bar above Home are gone.
- Android Auto tiles send small, immutable valve images (56dp, at most 144px) and cache them per theme, keeping every refresh well under the binder transaction budget. The car screen never throws out of `onGetTemplate`: a failure shows a message template and is recorded.
- Diagnostics export gains a "LAST CAR ERROR" section and the car host package and API level, so a head-unit failure can be read from the phone.

The watch build is 1000009.

## 0.3.5 (versionCode 8) — Play internal testing

Republish of the 0.3.4 feature set. Play already had version code 7 from an earlier internal build, so the phone could not receive this binary until the version code moved to 8. The watch build is 1000008.

## 0.3.4 (versionCode 7) — Play internal testing

### Fixed

- Tapping the Quick Settings tile while disconnected no longer crashes on Android 14+; the tile no longer crashes on Android 8 and 9.
- The connection service no longer crashes when started while the “Left the car” card is showing, or before Bluetooth permission is granted (including on the Android Auto “Allow Bluetooth on phone” screen).
- After a missed confirmation, the app re-checks the valve position before allowing another tap, so a retry cannot reverse the valve.
- A BLE reconnect no longer reopens valves you closed; drive mode applies once per drive.
- Open valves, Close valves, and Valve status launcher shortcuts now launch.
- Shortcuts wait for the receiver's first status instead of failing right after connecting.
- The home-screen widget clears its live valve state when the service stops, and now refreshes while connected (its update flow was never collected).
- Bluetooth callbacks run on the main thread, removing a race that could report a false "did not confirm".
- Notification errors use plain language and offer Retry.
- Failed commands explain the cause; an unconfirmed toggle reads as "checking".

### Added

- New flat black and white design with brand-accurate garage themes and a smaller type scale.
- Detailed exhaust-tip valve art, also used for Android Auto tiles and the widget.
- Activity: every valve change with its source.
- Theme suggestion from the car's Bluetooth name.
- "Wake when the receiver is nearby" (Android 12+ companion pairing).
- Quiet-start progress countdown on Android 16.
- Wear OS tile that shows the valves and changes them through the phone (watch build 1000007).

### Changed

- Android Auto shows one stable screen (Status, Open, Close) with the title Car Sound Kit Control. Open and Close work only while parked; Status offers Retry when disconnected.
- The saved car Bluetooth address is excluded from Android backup and device transfer.
- Store listing wording now leads with “independent, unofficial” and says the app is not made by Akrapovič.

## 0.3.3 (versionCode 6) — Play internal testing

### Fixed

- Accepts the Android Auto host certificate installed on the Pixel (Android Auto 17.8.663874), fixing the unexpected error when opening the app on the car display. Release builds still allow only the hosts in `car_app_hosts.xml`.
