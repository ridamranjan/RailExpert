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

The live enquiry flows integrate with the adapter. Home, Railway tools, and Settings include the route map, fare and delay views, and custom theme imports. The remaining UI work includes further polish and device testing. The hosted information link in Policies and Legal is currently unavailable.

## Home

### PNR

- Open **Add PNR** with the plus button. Enter ten digits or use **Try a sample PNR**. When the clipboard contains a ten-digit PNR, the app can fill the field for review before you submit it.
- A successful check saves the reservation and opens details. Live details show the reported train, route, passenger statuses, and ticket information, including booking fare when available. Saved cards show station codes, and check, booking, and journey clocks use minute precision.
- Open a saved card to see its last successful snapshot. Use **Refresh** to check again. A failed refresh preserves the saved result. The copy action copies the PNR.
- Deleting a saved PNR moves it to the **Bin**. Open it from Settings to recover or permanently delete a record. Retention defaults to 30 days and can be changed. Saved and binned PNR data stays in app-private storage and is excluded from Android backup and device transfer.

### Track Train

- Choose From and To stations and select **Show Trains** to find direct services. Tap a result card to open its tracker. You can also enter a complete train number, resolve a unique train name, or select a suggestion to open tracking directly.
- RailExpert reads the timetable and uses the running days and origin departure time to select the latest scheduled run. It uses NTES v1 inside the provider window and attempts RailKit v2 when v1 has no report or the origin date is outside the NTES window. The timetable remains available when live tracking is unavailable.
- The timeline includes scheduled stops and expandable intermediate stations. The map labels Indian states and union territories. Timetable coordinates fill gaps in live reports where available. The route line breaks where coordinates are missing or a jump exceeds the reported rail distance by a substantial margin. The line and scheduled-stop markers stay aligned as you pan and zoom.
- Switch to **GPS** for foreground device location and speed when supplied by Android. The app can display an approximate fused or network location while waiting for a satellite fix. **Cell Tower** uses serving cells matched to route stops learned on that device. To learn a route, enable learning in GPS mode while traveling near scheduled stops.

### Search Train

- Select From and To stations, a boarding date, and a quota. Results show direct trains on a separate screen with a top-right quota badge, a date strip, and class cards. The timetable verifies that the train serves the stations in order and accounts for trains whose origin departure was on an earlier day.
- Class cards show RailKit’s seat status, fare, and confirmation estimate when reported. Classes that aren’t offered on the selected segment are omitted. A waitlist prediction is an estimate.
- Tap a class card to review the train, stations, date, class, and quota. **Open ConfirmTkt** carries those selections in its booking link. **Open IRCTC** opens the official search page for manual entry. The external provider handles login and booking.

## Other railway tools

| Tool | What it shows |
| --- | --- |
| **Upcoming Trains** | An eight-hour station board with scheduled arrivals and departures, changed expected times, readable delays, and an on-time indicator below the platform. Search by train name or number and filter by movement, delay, or platform. |
| **Station Amenities** | Reported platform information, waiting and seating facilities, toilets, water, accessibility features, and travel services. Facilities are grouped by category, with an icon for each amenity and a red mark for unavailable services. Tap a facility tile for details. |
| **Cancelled Train List** | Full and partial cancellations, diversions, and reschedules. Filter by disruption type, search by train or station, and expand a notice to see the affected segment, reason, or revised departure when reported. |
| **Fare Price Calculator** | Enter a train and choose stops along its route, or select stations first and choose a direct train. Class and quota selections are independent. Longer class lists scroll within the menu. The app suggests a scheduled boarding date and displays RailKit’s fare breakdown. |
| **Train Delays** | A dedicated results screen with train and destination delay averages, the reporting period, and a timeline of reported station averages at scheduled stops. |

Refresh buttons stay enabled during cooldowns. Repeat taps during a cooldown do not send another request.

## Settings and support

- **App Theme** offers 20 appearances, 24 palettes, eight background styles, and 32 optional background designs. **Background Image** also offers Coastal Sunrise, Hill Country, and Night Express. Use **Import background** to select a JPEG, PNG, GIF, or WebP up to 20 MB. Preview the recommended appearance and palette, choose your own, or cancel the import. **Moving** pans still images and animates the starter scenes. GIF and animated WebP play on Android 9 and later. **Static** shows the first frame.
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

RailExpert’s source is available under the [MIT License](LICENSE). The [railway data and basemap notice](app/src/main/assets/railway/NOTICE.txt) identifies the bundled datasets and their licenses. The app’s License screen includes the project license and third-party notices. The architecture guide records the [booking app icon sources](docs/architecture.md#settings-privacy-and-attribution). RailExpert is an independent railway enquiry app.
