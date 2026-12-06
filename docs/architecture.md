# Architecture

## Current prototype

Level 3 (UI and theme) is complete. Level 4 (backend and API integration) remains pending.

The single Android module uses Material 3 and Compose. Shared theme, typography, palette and background code lives in `com.re.railexpert.ui`. The app shell owns bottom navigation and exposes the PNR, Track Train, and Search Train tabs only on Home. Other uses a two-column home grid in `screen.others.home`. The grid opens independent screens in `screen.others.upcomingtrains`, `stationamenities`, `cancelledticket`, `farepricecalculator`, and `traindelays` under the same parent package. Saveable Compose state retains each prototype screen's inputs across navigation, and Android preferences store the theme preferences and the selected clock format. All enquiry data is synthetic and local.

The PNR tab opens on a saved-journey list. A compact header opens the Add PNR screen, which validates ten ASCII digits, including leading zeros. On entry, a foreground Add PNR screen fills a blank field with a ten-digit plain-text clipboard value one digit at a time. Manual edits stop the animation, and a clipboard fill never submits a check. Saved cards show the train, route, schedule, full PNR, last check and status. The list groups sample journeys by their scheduled times in IST. Copy places the full PNR on the standard Android clipboard. A first check saves the number, check time and revision to app-private preferences and opens details. The train and passenger fixture is reconstructed from that record. The original check date anchors the mock schedule even after a refresh. Selecting or resubmitting a saved PNR opens the same snapshot without changing its check time. Manual refresh updates the saved check time and revision. The first refresh simulates the second passenger moving from RAC to confirmed. Android backup and device transfer rules exclude these preferences.

The screens, actions and mock store live under `com.re.railexpert.screen.pnr`. The PNR Check header opens Add PNR and Bin. The Home feature tabs are hidden on Add PNR, PNR Details and Bin. The Bin gear scrolls to and highlights the retention card in Settings. The user opens the editor with Change retention. Former archived records are read as active again. Confirmed deletion sends an active journey to the Bin. Recovery returns it to the active list, and permanent deletion applies only to the Bin. Retention defaults to 30 elapsed days and is changed in Settings. Custom retention defaults to three hours and accepts years (365 days), months (30 days), days, hours, minutes and seconds. The foreground cleanup schedules its next check around the oldest binned record. Shortening retention requires confirmation and removes already-expired entries immediately. Automatic cleanup also runs while RailExpert is in the foreground. The Details train card shows departure → destination with their respective times. Details use PNR-specific accent surfaces, badge colors and icons that adapt to the selected light or dark theme. The passenger card shows only the current status for a confirmed passenger, and keeps separate booking and current badges for other passengers.

## Track Train prototype

The screens live under `com.re.railexpert.screen.track`. The search page uses the shared `data.station` and `data.train` catalogs for offline suggestions by code or name. The catalog assets contain identifiers and names, preserving leading zeros. On first use the search history shows starter mock searches. Later writes persist up to five entries, including an intentionally cleared list. The search page supports station swapping and can open a catalog-only train entry when there is no mock timetable. Station-pair results show an app bar with the station codes and outlined journey cards for sample trains that stop at both stations in the selected order. Each card shows the service metadata, duration and separate departure and arrival columns. Train results use a dark tracking surface with arrival and departure columns, day markers, expandable intermediate stations, a station timing sheet, a pan-and-zoom route map with offline state boundaries, and a draggable tracking footer. The route spine distinguishes stops, passing stations, the current position, and the next stop. Header and footer icons indicate the current tracking source and refresh action. The map plots approximate fixture coordinates. The footer enforces the existing 60-second manual refresh cooldown against simulated reports.

NTES is the default source shown in the UI. GPS, Cell Tower, and route learning demonstrate screen behavior with mock positions. The prototype includes no provider client, network calls, location permissions, cell collection or route learning storage. App appearance remains available in the bottom Settings tab.

## Search Train prototype

The home screen and results live in `com.re.railexpert.screen.searchtrain`. The form uses the shared offline station directory and keeps the journey date and quota. Matching calendar and ticket cards open the date picker and quota menu. Search Train and Track Train share their station fields, swap control, and keyboard-aware suggestion menus. Track Train also uses this suggestion menu for its separate train lookup. Results use a fourteen-day strip, train and station badges, and horizontally scrollable class cards with simulated status and fare. Refresh updates the mock reports for visible dates and preserves the 60-second cooldown.

## Planned integration

1. Add a RailExpert backend with an adapter for the existing `railkit-api-v1` API. Store bearer tokens in the backend and keep the Android client on the RailExpert contract.
2. Build shared train and station search and schedule models. Use NTES v1 for live tracking and preserve its stoppage and intermediate-station entries. Key a running snapshot by train number and origin date.
3. Add public-data snapshots, shared fetch deduplication, fetch timestamps, and retry handling. Keep station live data and amenities separate. Key seat data by train, station pair, boarding date, class, and quota. Share disruption snapshots by IST date.
4. Replace the mock PNR store with app-private persistence for verified reservation snapshots and retain backup exclusions. Keep PNR payloads out of shared caches and analytics. A saved PNR only refreshes on an explicit user action.

## Refresh behavior for live integration

| Feature | Manual cooldown | Automatic behavior |
| --- | --- | --- |
| Tracking | 60 seconds | Every two minutes on the foreground tracking screen. |
| Seats | 60 seconds | Reuse five-minute results and check up to three visible dates in parallel. |
| Station live board | Five minutes | Foreground expiry at 15 minutes. |
| Station amenities | 24 hours | Refresh on open after seven days. |
| Disruptions | Two minutes | Check on open if stale and every five minutes while foregrounded. Space automatic attempts at least one minute apart. Treat ten-minute-old or prior-IST-day snapshots as stale. Allow backend reuse within two minutes for forced lookups. |
| PNR | Explicit action | No automatic polling. Suppress duplicate in-flight requests. |

Keep this document and the README aligned with each implementation change. Revisit ignore rules when a change adds generated output or machine-local configuration.

## Other tab mock workflows

- Search Upcoming Trains and Search Station Amenities share the offline station directory and keep independent histories of their six most recent searches. The train board puts filter and sort icons next to search. The sheets support multiple movements and platforms, a delayed-only option, and single-choice sorting. Station and Track Train search histories share the same tappable row design. Amenities retain the RailExpert header above StationMaster-inspired category cards, facility tiles, and details.
- Cancelled Ticket shows a sample disruption board with an IST clock, color-coded disruption counts, inline train and station search with multi-select filter and single-choice sort sheets, and expandable notices.
- Fare Price Calculator validates a five-digit train number and matches the station pair against its sample route. The journey date is today or later in IST. Classes are 2S, SL, 3E, 3A, 2A, 1A, CC and EC. Quotas are General, Tatkal, Ladies, and Lower Berth / Senior Citizen. The date control shares the Search Train calendar card. Class and quota use adjacent dropdowns with seat and ticket icons. Valid requests open a separate estimate with journey details and a fare breakdown. Back and Calculate another fare both return to the prefilled form. Fares are illustrative local calculations.
- Train Delays accepts a train name or number and shows sample daily arrival delays, their average, and the longest delay for supported trains.
- Refresh is simulated locally. The sample controls retain the reference cooldowns of 5 minutes for upcoming trains, 24 hours for amenities, and 2 minutes for cancellations.

## Settings

Settings screens live in `com.re.railexpert.screen.settings`. The overview opens App Theme and Help & Support as separate screens. App Theme applies appearance and palette immediately to the Material theme and updates the app shell background. Shared headers, navigation and search inputs use the selected palette. Foreground text follows the appearance even on gradient backgrounds. The sample card uses the same colors and background as the shell. Choices persist in Android preferences. Appearance, palette, background style and background design use dropdowns. The palette menu shows swatches, and the background style and design menus show thumbnails. The design is saved independently of the background style. Gradient fills and line designs draw with Compose and use the selected palette. Background Motion defaults to Static. Animated mode asks for confirmation about battery use, then drifts the selected design through randomized positions in the app shell and Live Preview while the app is visible. With no design selected, there is no pattern to animate. The app shell shows a small battery-use warning icon in the lower-right corner when Animated is enabled. Reset restores System appearance, Ocean palette, Simplified background, no design and Static motion. The tracking timeline and map use their dedicated dark theme. Help & Support displays placeholder entries for Policies and Legal, Report a Bug, Source Code and License.

The launcher and Android launch screen share the RailExpert train mark with the Track Train header. Time Format uses selectable clock examples and saves the user's 12-hour or 24-hour preference and applies it to railway clocks, timestamps and timetables while keeping displayed railway times in IST. The Bin retention card opens a themed editor with selectable presets and custom duration fields. Go to Bin opens the PNR Bin from the Settings card. The Bin gear returns to Settings and highlights the card.
