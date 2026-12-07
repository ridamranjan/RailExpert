# Architecture

The adapter defaults to loopback for local development. On a hosted Node.js service, `RAILKIT_API_ORIGIN`, `RAILKIT_CLIENT_TOKEN`, `HOST`, and `PORT` configure the process independently of the Android build. The mobile app connects to the hosting service's HTTPS endpoint.

## Application structure

RailExpert is a single Android application module. `MainActivity` owns the Home, Other, and Settings destinations, the saved navigation state, and the app-wide theme and clock preference. Feature UIs live under `app/src/main/java/com/re/railexpert/screen`. Shared search controls, suggestion menus, and time presentation are in `screen/common`. Local catalog types and lookup code are under `data`.

The Android backend configuration is in `com.re.railexpert.backend` and its HTTP clients are in `com.re.railexpert.backend.api`. The local server entry point is `backend/server.mjs`. [SETUP.md](../SETUP.md) describes the development topology and how to run it.

## Request flow

1. The app resolves train and station names against the bundled directory or accepts a valid train number for a direct lookup.
2. A debug build with `railkit.api` and `railkit.token` configured connects to RailKit directly over HTTPS. Otherwise, if `railexpert.backend` is configured, the app sends the enquiry to the RailExpert adapter.
3. The adapter validates the request method and route shape, then forwards the lookup to the configured HTTPS RailKit Worker with its server-side bearer token.
4. The app interprets the returned data and updates the corresponding screen. The adapter sends non-cacheable response headers. Feature-specific reuse is controlled by the app.

Debug Android builds can reach the local adapter through the emulator host address or ADB reverse forwarding. The local server can read the upstream origin from `local.properties` and reads the client token from `RAILKIT_CLIENT_TOKEN`. Both entry points use the same route validation and RailKit response handling in `backend/adapter.mjs`. The Cloudflare entry point requires a Cloudflare Access context before it forwards any requests.

### Adapter routes

| Method and path | Use |
| --- | --- |
| `POST /pnr` | Reservation lookup. Body contains ten ASCII digits. |
| `GET /trains/{number}/info` | Timetable, scheduled route, and reservable classes |
| `GET /trains/between/{from}/{to}` | Station-pair train candidates |
| `GET /trains/{number}/live/{date}` | NTES v1 running report |
| `GET /v2/trains/{number}/live/{date}` | RailKit v2 alternative running report |
| `GET /seats/{number}/{from}/{to}/{date}/{class}/{quota}` | Dated seat availability and fare |
| `GET /fare/{number}/{date}/{from}/{to}/{class}/{quota}` | Journey fare breakdown |
| `GET /stations/{code}/live?hrs=8` | Eight-hour station board |
| `GET /stations/{code}/amenities` | Station amenities |
| `GET /trains/cancelled` | Cancellation, diversion, and rescheduling notices |
| `GET /trains/{number}/delays` | Historical station delay averages |

The adapter uses `DD-MM-YYYY` for dates on these routes. The live tracker maps RailKit’s missing NTES report to a missing-report response so the app can attempt v2 or present the timetable. The adapter preserves a Worker quota response as HTTP 429.

## Feature data and refresh

### PNR

The Add PNR form validates ten digits. Clipboard entry fills the form for review and requires an explicit check. A successful lookup saves the returned reservation JSON with its last successful check time. App-private storage preserves older sample records, and the backup and transfer rules exclude PNR preferences. Reopening a saved record uses its stored snapshot. Manual refresh replaces it only after success. The Bin uses the existing retention and recovery flow for both sample and live records.

### Track Train

Station-pair search displays direct services for the selected station codes. Train number lookup, a uniquely resolved name, or a selected suggestion opens the tracker directly. The tracker picks an origin date from the timetable’s running days and the train’s scheduled origin departure. It asks NTES v1 within the five-day reporting window and attempts v2 when the run is older or v1 has no report. An unavailable live report leaves the timetable visible.

NTES and v2 entries map to the existing timeline, including passing stations. The map draws the available route geometry and marks scheduled stops. Foreground GPS uses Android location, with a labeled approximate fallback when needed. Cell Tower mode matches serving-cell identifiers previously learned near scheduled stops using reliable device location. The app stores hashed associations in its no-backup directory.

### Search Train and fares

Search Train checks the chosen station pair, then uses the timetable to verify station order, classes, and the origin operating day for the boarding date. Class cards show provider status, fare, and confirmation estimate. The date strip aggregates reports the app has obtained. Booking confirmation carries the selected journey to ConfirmTkt’s seat page or opens IRCTC search for manual entry.

Fare Price Calculator supports train-first and station-first selection. Choosing a train constrains boarding and destination dropdowns to its route. Choosing stations first offers direct trains. The timetable provides reservable classes and a default valid boarding date. Class and quota remain independent. The quote screen uses the provider’s returned fare components and total.

### Station tools and disruptions

Upcoming Trains uses the eight-hour station board with separate arrival and departure timing. Station Amenities keeps reported counts and availability distinct from missing values. The cancellation board shows each disruption category, including its reported affected segment, reasons, and schedule changes. Train Delays displays provider averages and completed-run counts for the reported time window.

### Refresh cadence

| Feature | Manual behavior | Automatic behavior |
| --- | --- | --- |
| PNR | Explicit refresh of a saved record | Reuses the last saved snapshot |
| Tracker | 60-second cooldown | Attempts refresh every two minutes in the foreground |
| Seats | 60-second cooldown for refreshing visible dates | Reuses five-minute reports, including dated entries returned in one response, with up to three simultaneous requests |
| Upcoming Trains | Five-minute cooldown | Reuses a station report for 15 minutes and checks expired reports in the foreground |
| Station Amenities | 24-hour cooldown | Reuses stored station data for seven days and checks expiry on open |
| Cancelled Train List | Two-minute cooldown | Checks on open when stale and every five minutes in the foreground. Recent snapshots are reused, and prior-day or ten-minute-old results are identified as stale |
| Fare Price Calculator | Runs on **Calculate fare** | Route and station-pair dependencies update when the selection changes |
| Train Delays | Runs on **Show delay history** | Uses the reported aggregation period |

## Settings, privacy, and attribution

The global 12- or 24-hour preference is provided at the app shell. Schedules and timestamps are formatted for display while API date formats and India-time calculations retain their original semantics. The theme preference controls appearance, palette, background style, background design, and motion.

Help & Support contains in-app policy information, MIT license text, third-party notices, and GitHub redirect confirmations. The **More information** footer is unavailable until a policy site is configured. The optional repository URL comes from the local build configuration.

The offline directories and map geometry are bundled in `app/src/main/assets/railway`. Their sources and licenses are listed in the [railway data notice](../app/src/main/assets/railway/NOTICE.txt). The [project license](../LICENSE) governs RailExpert source.
