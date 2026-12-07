# RailExpert setup

This guide covers a Windows checkout with PowerShell. Use the Gradle wrapper from the project root. On other platforms, use `./gradlew` and the equivalent SDK and environment-variable commands.

## Requirements

| Component | Requirement |
| --- | --- |
| Android tooling | Android Studio, Android SDK Platform 37, and Android SDK Platform-Tools |
| Gradle runtime | JDK 25, as specified by the Gradle daemon configuration |
| Device | Android 8.0 (API 26) or later for app verification |
| Live adapter | Node.js 22 or later and an authorized RailKit Worker client token |

Clone the repository and open it in Android Studio. Let Android Studio generate `local.properties`, then sync the project. If you create the file manually, use your actual SDK path. Forward slashes work in Java properties files on Windows.

```properties
sdk.dir=C:/Users/YOUR_NAME/AppData/Local/Android/Sdk
```

The repository ignores `local.properties`. Keep machine paths, the configured Worker origin, and credentials out of commits. For adapter-based development, set the Worker token in the adapter process environment. Direct access is a separate opt-in for personal debug builds.

## Offline build

Leave `railexpert.backend` and `railkit.token` unset to use the bundled directory and sample enquiry flows.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Run the app from Android Studio or install the resulting APK with ADB.

```powershell
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

When more than one device is attached, prefix the ADB command with `adb -s DEVICE_SERIAL` in place of `adb`.

## Live enquiries

The Android app sends requests to the RailExpert adapter. The adapter listens on `127.0.0.1:8787` on the development host and adds the Worker bearer token before forwarding requests over HTTPS. It is a loopback development service.

For always-on hosting, run `node backend/server.mjs` on a Node.js host and set `RAILKIT_API_ORIGIN` and `RAILKIT_CLIENT_TOKEN` in the host environment. Set `HOST=0.0.0.0` if the hosting platform needs the process to listen on all interfaces. The adapter uses the platform's `PORT` when supplied. Put the adapter behind the host's HTTPS endpoint and restrict access or apply rate limits at the hosting layer before making it reachable over the internet. Set `railexpert.backend` to the resulting HTTPS base URL in your local Android configuration, then rebuild and install the APK.

### 1. Configure the host and app

Add the Worker origin and the app-facing adapter origin to `local.properties`. Replace the example host with your authorized Worker host. Use an origin without a path, query, or fragment.

```properties
railkit.api=https://your-railkit-worker.example
railexpert.backend=http://127.0.0.1:8787
github.repo.URL=https://github.com/OWNER/REPOSITORY
```

`github.repo.URL` is optional. It enables GitHub links in Help & Support and can be configured independently of live enquiries.

### 2. Start the adapter

In a PowerShell session, enter a Worker development client token when prompted. It applies to the server process started from that shell.

```powershell
$workerToken = Read-Host 'RailKit Worker development token' -AsSecureString
$env:RAILKIT_CLIENT_TOKEN = [System.Net.NetworkCredential]::new('', $workerToken).Password
Remove-Variable workerToken
node backend/server.mjs
```

Keep that terminal open while testing. Stop the adapter with **Ctrl+C**. Remove the token from that shell when finished.

```powershell
Remove-Item Env:RAILKIT_CLIENT_TOKEN
```

Check the server in a second terminal with a public train lookup. A successful request consumes the applicable Worker quota.

```powershell
Invoke-RestMethod 'http://127.0.0.1:8787/trains/12002/info'
```

### 3. Connect the phone or emulator

For a USB-connected phone, enable USB debugging, authorize the development computer, and forward the adapter port with ADB. This also works on an emulator.

```powershell
adb -s DEVICE_SERIAL reverse tcp:8787 tcp:8787
adb -s DEVICE_SERIAL reverse --list
```

With this approach, keep `railexpert.backend=http://127.0.0.1:8787`. For an Android Studio emulator you may instead set `railexpert.backend=http://10.0.2.2:8787` to reach the host directly. Loopback HTTP is permitted in debug builds. Rebuild and reinstall the APK after changing `local.properties`.

```powershell
.\gradlew.bat :app:assembleDebug
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Try a public train lookup in Track Train or an Upcoming Trains station board. Use a PNR you are authorized to check when testing live PNR. To try GPS or Cell Tower mode, switch to that mode in the tracker and grant precise location when prompted. Cell Tower positioning requires serving cells that the device learned for the route.

## Verification

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
```

For deterministic end-to-end sample workflows, leave both `railexpert.backend` and `railkit.token` unset, rebuild, and run the instrumentation suite on an authorized test device or emulator.

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

The instrumentation suite includes UI workflows and Android data tests for PNR, journeys, seat and fare results, station reports, and settings. Focused checks include `LiveTrackDataTest` for map coordinate handling, `CustomBackgroundTest` for image imports and theme recommendations, and `FareClassDropdownTest` for menu sizing and scrolling. When checking refresh, tap again within the feature’s cooldown and verify that the control stays enabled and the second tap sends no request. To run a specific test class, pass its fully qualified name.

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.re.railexpert.SettingsSupportTest'
```

## Direct RailKit access for personal debug builds

Set `railkit.api` to your RailKit HTTPS origin and `railkit.token` to your development token in the ignored `local.properties` file. Rebuild and reinstall the debug APK. With both settings present, the debug app uses RailKit directly over Wi-Fi or mobile data. The debug APK contains the token, so keep the APK private. Release builds omit the token and can use the adapter when configured.

## Private Cloudflare deployment

`backend/wrangler.toml` defines a separate RailExpert Worker with public routes disabled by default. Configure `RAILKIT_API_ORIGIN` and `RAILKIT_CLIENT_TOKEN` as Worker secrets. Protect the new Worker with Cloudflare Access, allow the intended user identities, and require the posture check for the enrolled Android clients. Enable authentication via WARP for the Access application. The Worker rejects requests that lack a Cloudflare-authenticated Access context.

Once the HTTPS hostname is configured, set `railexpert.backend` to that origin in `local.properties`, rebuild and install the APK. Verify the app on mobile data through the enrolled Cloudflare One Client. Also verify that requests from an unenrolled phone are denied.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| Android Studio cannot find the SDK | Install SDK Platform 37 and check `sdk.dir`. |
| The app only shows samples | Add `railexpert.backend`, rebuild, and reinstall the debug APK. |
| The app cannot reach the adapter | Check the server terminal, the configured port, and `adb reverse --list` for the selected device. Check the host URL when using an emulator. |
| The adapter cannot reach RailKit | Check the Worker HTTPS origin and that `RAILKIT_CLIENT_TOKEN` is a valid Worker client token for that environment. Use the train-info check above to isolate the adapter from Android. |
| The app reports a quota limit | The Worker returned HTTP 429. Check the applicable quota in your Worker account. |
| Tracking opens a timetable | The selected train run has no usable live report. The footer gives the reason, and the timetable is still available. |
| A route line has a gap | Check whether both adjacent stops have usable coordinates and whether their reported rail distance supports the map segment. |
| GPS reports an approximate location or waits for a fix | Check device location and precise permission. Satellite reception depends on the device and its surroundings. |
| The fare calculator shows several classes | Scroll inside the Class menu to reach the remaining options. |
| An imported background is still in preview | Choose **Import with recommended theme** or **Import with custom theme** to apply it. |
| An imported background stays still | Select **Moving** in **Background Motion**. Native GIF and animated WebP playback requires Android 9 or later. |
| A GitHub link is unavailable | Set `github.repo.URL` to the HTTPS repository URL and rebuild. Access to the linked page follows the repository’s GitHub permissions. |
