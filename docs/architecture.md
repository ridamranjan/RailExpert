# Architecture

## Current prototype

The single Android module uses Material 3 and Compose. The app shell owns bottom navigation and exposes the PNR, Train Track, and Seat Availability tabs only on Home. Other owns the two station and disruption screens. Saveable Compose state retains each prototype screen's inputs across navigation, and Android preferences store appearance. All enquiry data is synthetic and local.

The PNR tab opens on a saved-journey list. A compact header opens the Add PNR screen, which validates ten ASCII digits, including leading zeros. Saved cards show the train, route, schedule, masked PNR, last check and status. The list groups sample journeys by their scheduled times in IST. The copy control uses the Android sensitive clipboard marker. A first check saves the number, check time and revision to app-private preferences and opens details. The train and passenger fixture is reconstructed from that record. Selecting or resubmitting a saved PNR opens the same snapshot without changing its check time. Manual refresh updates the saved check time and revision. The first refresh simulates the second passenger moving from RAC to confirmed. Android backup and device transfer rules exclude these preferences.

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
