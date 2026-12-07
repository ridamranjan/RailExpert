# RailExpert

RailExpert is an Android app for Indian railway enquiries. Use it to check a PNR, track a running train, look up seats and fares, or check station services and disruptions. The app is built with Kotlin, Jetpack Compose, and Material 3. It includes offline train and station directories, a bundled India basemap, and sample journeys for development.

Live enquiries can use the RailExpert adapter or, in personal debug builds, connect directly to the RailKit Worker. The adapter can run locally for development or be deployed as a separate, Cloudflare Access-protected Worker. See [SETUP.md](SETUP.md) for the Android build and configuration, or [Architecture](docs/architecture.md) for the implementation and data flow.

## Project status

| Level | Status |
| --- | --- |
| 1. Project overview | Completed |
| 2. Backend and API integration | Completed |
| 3. UI and Design | Partially completed |
| 4. Optimization | Optional |

The backend milestone covers the live enquiry flows in the app and their integration with the adapter. The remaining UI work includes further polish and device testing. The hosted information link in Policies and Legal is currently unavailable.

## Home

### PNR

- Open **Add PNR** with the plus button. Enter ten digits or use **Try a sample PNR**. When the clipboard contains a ten-digit PNR, the app can fill the field for review before you submit it.
- A successful check saves the reservation and opens details. Live details show the reported train, route, passenger statuses, and ticket information, including booking fare and ticket fare when available.
- Open a saved card to see its last successful snapshot. Use **Refresh** to check again. A failed refresh preserves the saved result. The copy action copies the PNR.
- Deleting a saved PNR moves it to the **Bin**. Open it from Settings to recover or permanently delete a record. Retention defaults to 30 days and can be changed. Saved and binned PNR data stays in app-private storage and is excluded from Android backup and device transfer.

### Track Train

- Choose From and To stations and select **Show Trains** to find direct services. Tap a result card to open its tracker. You can also enter a complete train number, resolve a unique train name, or select a suggestion to open tracking directly.
- RailExpert reads the timetable and uses the running days and origin departure time to select the latest scheduled run. It uses NTES v1 inside the provider window and attempts RailKit v2 when v1 has no report or the origin date is outside the NTES window. The timetable remains available when live tracking is unavailable.
- The timeline includes scheduled stops and expandable intermediate stations. The map uses available station coordinates and the bundled India basemap. Only scheduled stops have station markers.
- Switch to **GPS** for foreground device location and speed when supplied by Android. The app can display an approximate fused or network location while waiting for a satellite fix. **Cell Tower** uses serving cells matched to route stops learned on that device. To learn a route, enable learning in GPS mode while traveling near scheduled stops.

### Search Train

- Select From and To stations, a boarding date, and a quota. Results show direct trains on a separate screen with a date strip and class cards. The timetable verifies that the train serves the stations in order and accounts for trains whose origin departure was on an earlier day.
- Class cards show RailKit’s seat status, fare, and confirmation estimate when reported. Classes that aren’t offered on the selected segment are omitted. A waitlist prediction is an estimate.
- Tap a class card to review the train, stations, date, class, and quota. **Open ConfirmTkt** carries those selections in its booking link. **Open IRCTC** opens the official search page for manual entry. The external provider handles login and booking.

## Other railway tools

| Tool | What it shows |
| --- | --- |
| **Upcoming Trains** | An eight-hour station board with scheduled and expected arrivals and departures, delays, and platforms. Search by train name or number and filter by movement, delay, or platform. |
| **Station Amenities** | Reported platform information, waiting and seating facilities, toilets, water, accessibility features, and travel services. Tap a facility tile for details. |
| **Cancelled Train List** | Full and partial cancellations, diversions, and reschedules. Filter by disruption type, search by train or station, and expand a notice to see the affected segment, reason, or revised departure when reported. |
| **Fare Price Calculator** | Enter a train and choose stops along its route, or select stations first and choose a direct train. Class and quota selections are independent. The app suggests a scheduled boarding date and displays RailKit’s fare breakdown. |
| **Train Delays** | Reported arrival and departure averages by station, the reporting period, and the number of completed runs. Missing values are omitted. |

## Settings and support

- **App Theme** offers 20 appearances, 24 palettes, eight background styles, and 32 optional background designs. Changes preview immediately and persist on the device. Background Motion defaults to Static. Animated mode asks for confirmation before moving the chosen design.
- **Time Format** applies the chosen 12-hour or 24-hour presentation to railway clocks, schedules, and timestamps throughout the app. The app calculates railway dates in India time and shows the clock without a time-zone suffix.
- **Bin retention** sets how long deleted PNRs stay recoverable. **Go to Bin** opens the saved journey Bin.
- **Help & Support** includes Policies and Legal, the project license, and third-party notices. Source Code and Report a Bug open GitHub after confirmation when a repository is configured.

## Development

Requirements are Android SDK 37, a JDK 25 Gradle runtime, and a test device or emulator for Android tests. The app supports Android 8.0 and later. Live development additionally needs Node.js and a valid Worker client token on the host.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. [SETUP.md](SETUP.md) covers building offline, configuring the adapter, running on a connected phone or emulator, and choosing the right test suite.

## Attribution

RailExpert’s source is available under the [MIT License](LICENSE). The [railway data and basemap notice](app/src/main/assets/railway/NOTICE.txt) identifies the bundled datasets and their licenses. The app’s License screen includes the project license and third-party notices. RailExpert is an independent railway enquiry app.
