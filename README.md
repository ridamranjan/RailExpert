# RailExpert

RailExpert is a Kotlin and Jetpack Compose Android app for railway enquiries. The frontend and UI/theme milestones are complete. The current build uses offline catalogs and synthetic enquiries. Backend and API integration is pending.

| Destination | What to try |
| --- | --- |
| Home → PNR | See saved journey cards first. Tap the plus in the compact header to open Add PNR, enter ten digits or try a sample. If the clipboard contains a ten-digit number, the empty field types it in without submitting. A successful check saves the journey and opens details. Copy the full PNR, refresh it, or delete it. Open the Bin from the red icon in the center of the PNR header. Recover or permanently delete binned records, or use the gear to jump to retention in Settings. |
| Home → Track Train | Search by station pair or use the separate full-width train name or number form with offline suggestions, reuse starter or recent searches, compare departure and arrival cards, and open the 2D timeline or offline geographic map. Switch between simulated NTES, GPS, and Cell Tower modes. |
| Home → Search Train | Use the calendar and ticket cards to choose an IST journey date and quota, pick stations from offline suggestions, and swap them with the swap button. Results show a date strip and mock availability and fares by class. |
| Other | Two-column grid with Search Upcoming Trains, Search Station Amenities, Cancelled Ticket, Fare Price Calculator, and Train Delays. A Settings-style header introduces five mock tools. The fare form accepts a train number and a journey date from today onward, with a calendar card and side-by-side class and quota dropdowns. Valid fare requests open a dedicated breakdown. Upcoming Trains and Cancelled Ticket use filter and sort sheets. |
| Settings | Choose from 20 appearances, 24 palettes, eight background styles, and 32 optional background designs in dropdowns. Palette swatches and design thumbnails preview each option. Background Motion defaults to Static. Animated moves the selected design after a battery-use confirmation. Reset restores System, Ocean, Simplified, no design and Static. Settings also offers clock previews, a PNR Bin retention editor and direct Bin access, and Help & Support placeholders. |

The three feature tabs appear on Home and are hidden in PNR subpages and train or seat search results. Mock enquiries run locally. PNR saves persist on the device and are excluded from Android backup and transfer. Reopening a saved PNR retains its last check and passenger status. Use sample numbers for this prototype. Passenger and train details are synthetic, and the app makes no network requests. Track Train searches a bundled offline catalog of 8,966 station codes and 5,298 train numbers. Route and tracking previews use sample data for selected services. The map displays an offline India basemap and approximate sample station positions. See the [railway data notice](app/src/main/assets/railway/NOTICE.txt) for attribution. GPS, Cell Tower, and route learning are UI previews.

## Build and verify

Open the project in Android Studio with Android SDK 37 and a JDK 25 Gradle runtime. The app supports Android 8.0 (API 26) or later.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

The second command uses a connected device or emulator. UI coverage includes theme choices, animation confirmation, filter and sort sheets, fare estimate navigation, and the PNR Bin shortcut. The debug APK is under `app/build/outputs/apk/debug/`.

See [Architecture](docs/architecture.md) for the screen architecture and planned integration and [LICENSE](LICENSE) for the MIT terms.
