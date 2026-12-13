# Native Dashboard — Progress & Handover

Living checklist for the native Jetpack Compose Lovelace renderer. **Read this first when picking up work.**
Update it in the same commit as the work it describes.

## Context

- **Goal:** native Compose/Material 3 renderer for *existing* Home Assistant dashboards. No new dashboard format: HA stays the source of truth.
- **Repo:** fork of `home-assistant/android` → `jeremy8883/ha-android-native`.
  - `main` mirrors upstream (sync via GitHub "Sync fork" or `git fetch upstream && git merge upstream/main`).
  - Work happens on `native-dashboard`. Merge upstream `main` into it regularly.
  - `upstream` push URL is disabled on purpose. Upstream's [AI policy](AI_POLICY.md) forbids autonomous PRs/issues/comments, so **never** open anything against `home-assistant/*`.
- **Reference clones** (shallow, read-only) live at `~/projects/ha-refs/`: `frontend` (main), `frontend-20260624.6` (the **primary port reference**, matching HA 2026.7.x), and `core`.
- **Test server:** `tools/test-ha/up.sh` starts HA 2026.7.4 in podman at `http://localhost:8124` (login dev/dev). It runs `demo` plus seeded floors, areas, a stored `dashboard-test` dashboard and home favourites. Reads and writes are both fine here. See `tools/test-ha/README.md`.
- **Probe:** `tools/ha-probe/ha_ro.py` targets the test server by default; pass `--allow-write` to send writes. `--live` targets a real server and is strictly read-only. Output goes to `tools/ha-probe/out/` (gitignored). Never commit dumps from a real server; anonymize them first.
- **Investigation docs:** `docs/investigation/`.
- **Differences from upstream:** the dashboard copies upstream's behaviour and looks unless there's a reason not to. Every deliberate difference gets a `// UPSTREAM-DIFF:` comment where it happens, saying what upstream does instead and why ours differs, so `grep -rn UPSTREAM-DIFF` lists them all. Ask the user before adding one, and add the marker in the same change.
- **Date and time pickers:** a date or time that fills in a field (date range fields, due dates, script fields, date/time helpers, event start and end) uses Android's own pickers (Material 3 `DatePicker`, `DateRangePicker`, `TimePicker`), not a port of the frontend's. Only calendars drawn in a page (the Calendar panel and the calendar card) are ported. The user decided this (2026-10-11); each site is marked `UPSTREAM-DIFF`.
- **UI-heavy work** (visual design, card polish) is delegated to **Astra**; see **`docs/ui-handover.md`** for ownership, the card-model contract and how to run it. Logic stays in pure, testable Kotlin in `:dashboard-core`.

## Upstream versions tracked

| Repo | Commit | Date |
|---|---|---|
| home-assistant/android | `eaa2122730ace117bbe7181361b2a86f12be9aac` | 2026-10-06 |
| home-assistant/frontend | `20260624.6` (`2dabc28e`), the port reference | ships with HA 2026.7.4 |
| home-assistant/frontend (main) | `bc21992178b1d11a2e3b5f652760c64bb633a39c` | 2026-10-07 |
| home-assistant/core | `767937befd80fae899a4718b65c7b7626024466a` | 2026-10-08 |

## Milestone 1 — Native dashboard rendering

### Step 0 — Setup
- [x] Fork repo, configure `origin`/`upstream` remotes, `native-dashboard` branch
- [x] Clone frontend + core references
- [x] Create progress.md

### Step 1 — Repository investigation
- [x] Frontend Lovelace investigation → `docs/investigation/frontend-lovelace.md`
- [x] Android app reuse investigation → `docs/investigation/android-reuse.md`
- [x] Core backend / WS protocol investigation → `docs/investigation/core-backend.md`
- [x] Architecture overview + recommendations → `docs/architecture.md`
  - [x] Fork vs separate decision
  - [x] APIs and data structures for dashboard rendering
  - [x] Kotlin module structure
  - [x] Card and layout inventory
  - [x] M1 implementation sequence
  - [x] Risks and open questions

### Step 2 — Android foundation
- [x] Generic raw WS API in `:common` (`sendRawMessage`, `subscribeRaw`, opt-in `rawEvents`). **Carried upstream-file patch:** WebSocketCore/Impl, WebSocketRequest, WebSocketRepository/Impl
- [x] `:dashboard-core` (pure JVM): config wrappers that preserve unknown keys; `applyEntityEvent` (port of js-websocket `processEvent`)
- [x] Local test HA container plus fixture capture (`tools/test-ha/`)
- [x] `:dashboard-core` derivations: `isActive` (port of `stateActive`), basic `tileModel`
- [x] `:dashboard` Android module wired into the build. Upstream edits: `settings.gradle.kts`, plus one line in `app/build.gradle.kts`
- [x] Reuse existing auth / ServerManager / WebSocket (`DashboardRepository`)
- [x] Entry point: `DashboardActivity`; debug builds get a separate "Native dashboard" launcher icon

### Step 3 — Vertical slice (connect → load → render → live)
- [ ] Port the `home` dashboard strategy (pure fn: states + registries → config), needed when no stored dashboard exists
  - [x] Dashboard level (`homeDashboard`) and area views (`homeAreaView`), plus helpers. **Golden-tested** against the real frontend output (14/14, admin and non-admin)
  - [x] Wired into the app: the default dashboard falls back to the generated home dashboard on `config_not_found`
  - [x] Overview view (`home-overview`) and the `common-controls` section strategy, golden-tested (20/20 with section and full expansion)
  - [x] `home-media-players`, `home-other-devices` views, golden-tested (24/24 strategy goldens)
  - [ ] Native rendering of the cards these views use. Basic heading and area cards exist; still to do: more entity row types, vertical tiles (`vertical: true`, e.g. the overview's Devices tile on tablets)
    - [x] tile features used by the home strategy: light-brightness (slider), cover-open-close and lock-commands (buttons), fan-speed (speed segments or slider), alarm-modes (mode segments), target-temperature (+/- with 1 s debounce, single or range). Models in `feature/TileFeatures.kt`; protected lock/alarm calls use the entity's default code or ask for one (`CodeDialog`). Verified on the test instance (brightness, fan speed, alarm arming with code)
    - [x] Sections view sidebar (the home overview's Summaries on large screens): a column of its own beside the content, or Home/Summaries tabs on narrow (≤ 870dp) screens, following `hui-sections-view`; checked at 411, 800 and 1066dp
    - [x] conditional card: hidden (taking no space) while its conditions fail, otherwise its card; inner cards get their templates and snapshots
    - [x] picture-entity: camera snapshots signed with `auth/sign_path` and refreshed every 10 s like `hui-image`, configured/image/person pictures; media artwork. Images load through the app's Coil image loader (coil-compose added) against the server's current URL (`LocalServerUrl`). The test dashboard has a Cameras section
    - [x] shortcut card (label and icon from area targets, URLs, Assist; panel and service names not resolved yet)
    - [x] entities (toggle, button, input button, scene, script and lock rows; text rows otherwise), media-control (title, description, upstream's controls; no artwork or progress yet) and empty-state cards. Fixed translation references (`[%key:...%]`) in the extracted bundle
    - [x] markdown: templates rendered by the server (`render_template`, variables `config` and `user`) and kept live, shown with multiplatform-markdown-renderer-m3 (new dependency); `show_empty: false` hiding. View header: header card and view entity badges (`layout/ViewHeader.kt`)
    - [x] heading: badges (entity and button) with their visibility conditions, actions and colours; chevron when actionable. Colours port `stateColorCss`/`computeCssColor` as `DisplayColor`, resolved against the frontend's default palette (`ui/theme/FrontendColors.kt`, generated by `tools/theme/extract_colors.py`)
    - [x] repairs, updates, discovered-devices: `InfoTileModel`s with live repairs (`repairs/list_issues`, refetched on `repairs_issue_registry_updated`) and discovery flows (`config_entries/flow/subscribe`); self-hiding (admin only, `hide_empty`) takes them out of the layout. Golden-tested against the frontend's cards (admin and non-admin)
    - [x] home-summary: `HomeSummaryModel` golden-tested against `hui-home-summary-card` (outputs/cards.json); rendered with the tile layout. Energy stays "loading" until energy statistics are fetched
    - [x] UI polish for the initial tile, heading and compact area renderers: shared HA-token card surface, active/unavailable treatment, and safe dynamic MDI icons
  - [x] View navigation like upstream: tabs only for non-subviews, `navigate` actions open subviews, back arrow plus system back
  - [x] Weather attribute units (`getWeatherUnit`); every tile of the generated dashboard is golden-tested for name and secondary line (outputs/entity-display.json `tiles`)
  - [x] Entity icons (`ha-state-icon`: registry, attribute, server icon translations, built-in state icons, domain fallback), entity names (`formatEntityName`), formatted states (`formatEntityState`, attribute values) and the tile secondary line (`state-display`, incl. relative times), golden-tested per entity against the real frontend (outputs/entity-display.json)
  - [x] Sections layout: card sizes from each card type's `getGridOptions` plus `grid_options`/`layout_options`, CSS-grid auto-placement in each section's 12×span grid, sections placed in the view's columns (hidden sections take no space). Rendered by `ui/lovelace/views/DashboardGrid.kt`; fixed-row cards get a 56dp-row minimum height. Not yet: the overview sidebar, `dense_section_placement`, masonry columns, a golden test against browser placement
  - [x] More-info: a native quick view (`MoreInfoModel`: name and area/device, state and when it changed, toggle, the domain's main control reusing tile features, media controls, attributes filtered like `ha-attributes`) in a bottom sheet, with "More details" opening upstream's full dialog through the app's `homeassistant://navigate?more-info-entity-id=` deep link
  - [x] Actions: tap/hold/double-tap (and the tile icon) resolve through a port of `handleAction` (`action/`): toggle (turnOnOffEntity), perform-action/call-service via `call_service`, navigate (views of this dashboard), url, confirmation dialogs with exemptions, upstream's failure toasts. Assist, fire-dom-event and navigation outside the dashboard show "not available yet" for now. Verified toggling on the test instance
  - [x] Visibility conditions: all types (state, numeric_state, and/or/not, user, location, time, screen, view_columns, legacy), with upstream's tests ported. Section and card visibility in rendering; `view_columns` uses upstream's sections column formula
- [x] List dashboards (`lovelace/dashboards/list`)
- [x] Navigation sidebar logic (`navigation/Sidebar.kt`): panels, default panel and the user's order/hidden panels like `ha-sidebar`, golden-tested against the real sidebar (admin with a custom order, non-admin default). Phase A of the app integration is in (docs/architecture.md section 10), behind `WIPFeature.USE_NATIVE_DASHBOARD` (debug builds): the app starts on the native dashboards (`NativeDashboardRoute` in `:app` `nativedashboard/`), the native drawer opens other panels, Settings and the profile in the web frontend, which hides its sidebar (`hasSidebar` in `config/get`) and whose menu button (`sidebar/show`) brings back the native drawer. Native `navigate` actions to `/...` and dashboard paths go through `DashboardViewModel.onOpenPath`. Unit tests force the flag off (`TestStateResetPlatformListener`) except the new ones. Phase B: route changes inside the frontend (links, its own back, `/` redirects) to a dashboard path hand over to the native dashboards (`NativeDashboardHandOff`, `NativeDashboardPaths`; `?edit=1` stays web for the editor). Phase C: deep links to dashboard paths and `more-info-entity-id` start native (the native screen sits at the bottom and opens other paths in the frontend on top; links for a non-active server stay web), back from another dashboard returns to the default one, and a Switch server drawer entry (several servers) activates a server and restarts the native screen for it. One WebView is now kept between web visits (`NativeDashboardShell`): the native dashboards and the frontend share the destination, the frontend is created on the first web page (never at launch) and kept hidden while native shows, and later pages open in it through the `navigate` command (`FrontendViewModel.openPath`) instead of loading it again. Native server switching now takes effect (`NativeDashboardServers`; activating a server doesn't change `serversFlow`, so it was never picked up). The hidden frontend is paused (its lifecycle capped at CREATED, so the WebView and its JavaScript timers stop) and a page opened in it waits for it to resume. The native drawer wraps both layers, so the frontend's menu button opens it over the web page (`NativeDashboardWeb`, `ScreenLayer`); it is sized like Material's phone drawer (screen less 56dp, at most 320dp). "More details" opens the frontend's more-info dialog over the current dashboard and returns to native when it closes: the frontend marks its URL on `dialog-closed`, since the dialog's script-pushed history entry is skipped by `WebView.canGoBack`. The frontend's own `mdi:` logos (`music-assistant`, `home-assistant`, `esphome`, `matter`) are generated by `tools/icons/extract_custom_icons.py`. Still open: offline behaviour
- [x] Load dashboard config (`lovelace/config`)
- [x] Parse config, preserving unknown fields
- [x] Render view structure plus one card type (tile); other types show a placeholder
- [x] Live entity updates (`subscribe_entities`)
- [x] React to `lovelace_updated`
- [x] Slice verified on a physical device (2026-10-08) against the test container via `adb reverse tcp:8124 tcp:8124`: tiles render, a light toggled on the server updates within ~2 s, and a `lovelace/config/save` re-renders within ~3 s

### Step 4 — Card renderers
- [x] Entities (rows with their controls; `EntitiesModel`, golden-tested against `hui-entities-card`)
- [x] Tile (with its features; `TileModel`)
- [x] Button (`ButtonCardModel`: name, icon or picture, state, the state colour; golden-tested against `hui-button-card`)
- [x] Entity and sensor (`EntityCardModel`: value and unit apart via `formatEntityStateParts`; the sensor's graph is `SensorGraph`, from a `history/stream` per graph in `CardDataLoader`; golden-tested, coordinates included)
- [x] Gauge (`GaugeCardModel`: min, max, severity or segments, needle; warnings as upstream's)
- [x] Glance (`GlanceCardModel`: title, columns, each entity's name, icon or picture, state or relative time, `state-badge`'s colour)
- [x] Light (`LightCardModel`; 20260624.6 still draws `round-slider`, ported as `RoundSlider`)
- [x] Thermostat (`ThermostatCardModel`: the details' dial, with the current temperature under it; no features or `show_current_as_primary` yet)
- [x] Alarm panel (`AlarmPanelCardModel`: mode buttons, code field and keypad unless the registry entry has a default code, read per shown card)
- [x] Weather forecast (`WeatherForecastCardModel`, drawn conditions in `weather/WeatherIcons.kt`, `weather/subscribe_forecast` per configured card; regular height only, no compact layout)
- [x] Markdown (templates rendered by the server)
- [x] Conditional (see Step 3)
- [x] Unsupported-card placeholder (`UnsupportedCard`); the WebView fallback is under the dashboard app below
- [x] Layouts: masonry, sections, panel, sidebar (`layout/ViewLayout.kt`)
- [x] Vertical/horizontal stacks and grid (`StackCard`; cards in a row aren't stretched to the tallest)

### Step 5 — Reactive state and actions
- [x] Derived display state (state display, icons, colours: see the icon colour audit)
- [x] Actions: toggle, perform-action, navigate, more-info
- [x] Unavailable / unknown / disconnected handling (offline bar, cached states)

### Step 6 — Offline foundations
- [x] Persist last dashboard config (Room, `data/cache/`)
- [x] Persist last known entity states (a row per entity, written when changed)
- [x] Render from cache with a visible "cached" indicator (offline bar with "Updated …"; refresh bar while loading again)
- [x] Explicit connection status, resubscribe on reconnect (`connectionStatus()` in `:common`; data reloads on reconnection, the next states snapshot replaces the old states)
- [x] Failures are never shown as empty data: `Loadable`/`LoadError`, last good value kept, retries, error screen with Retry, refresh bar, offline bar (docs/architecture.md section 4)
- [x] Action failures like upstream: translated exception messages, 10s message, haptic, toggles flip back after 2s without a state update
- [x] Offline, controls stay enabled and a failed action says so (decided 2026-10-09, instead of disabling them)

### The dashboard app (`:dashboard-app`, `net.jeremycasey.haste`, named Haste)
Decided 2026-10-09: the native dashboards are an app of their own, installed alongside the companion app (which keeps notifications, location and setup), also meant for family members who only control devices. It lives in this fork and builds on `:dashboard` and `:common`; the companion app's own module (`:app`) goes back to upstream.
- [x] Module, own app id, Hilt bindings `:common` needs (`AppModule`), no WebView: HTTP calls opt out of WebView cookies (`@WebViewCookies` in `:common`), so starting the app doesn't load the WebView
- [x] Native login through Home Assistant's login API (`login/`): server discovery (copy of the companion app's `HomeAssistantSearcher`) or an address, the server's login forms (password, two-factor, trusted networks), then the code exchanged as the companion app does; no mobile device registration
- [x] Drawer Settings entry: servers (switch, add, log out, which revokes the session), server switcher sheet
- [x] Pages the dashboards don't show open in the companion app (`homeassistant://navigate`), or the browser without it
- [x] Revert the native dashboard integration in `:app` (`bd0c95983`; `app/` is as at the branch point); the web layer, hand-off and standalone debug activity are gone from `:dashboard` too
- [x] Setting "Open other pages in the Home Assistant app" (off by default): off, the drawer lists only dashboards, More details is hidden, and links to other pages say they aren't available; on, they open in the companion app or the browser
- [x] Server list and switcher look like the companion app's chooser (avatar or initials, check badge on the active server; `ServerUserAvatarUseCase` copied)
- [x] Images load through the app's HTTP client (Coil set up as the companion app's `HomeAssistantApplication` does)
- [x] Port the summary panels the overview links to (`/light`, `/climate`, `/security`, `/maintenance`: `strategy/summary/`, golden-tested in `SummaryStrategyGoldenTest`; `83b94075c`)
- [ ] Dashboards generated by strategies not ported yet (such as Map) say "This dashboard isn't available here yet" with an "Open in the Home Assistant app" button; port them
- [x] Unsupported features open in the companion app (2026-10-11, the user's decision): the "open other pages" setting is gone, every link out opens in the companion app (the browser without it) after a toast ("This isn't available here yet. Opening it in the Home Assistant app."), shown as a toast so it stays over the other app. The list of what isn't native is in `dashboard-app/README.md`; keep it up to date
- [x] To-do lists can be created and deleted (2026-10-11): "Create list" (admins, after the lists in the picker) runs the `local_todo` config flow natively (`flow/ConfigFlow.kt`: steps, forms, texts and values as the frontend's data entry flow dialog; `ConfigFlowRepository` over the REST API; `ui/dialogs/configflow/ConfigFlowDialog.kt`), then shows the new list; "Delete list" (local lists, in the list's menu) removes its config entry after confirming, saying when Home Assistant must restart. Not ported: the dialog is a dialog, not full screen as upstream's on a phone, and has no documentation button
- [x] Date presets on the page (2026-10-11, the user's request): History's and Activity's presets are chips on a scrolling row above the period's field, the period's one selected (`RangePreset.matching`; "Last hour" and the like stay selected for a minute as the clock moves on); the field opens only Android's date range picker and the times (`UPSTREAM-DIFF`)
- [x] Drawer (2026-10-11): upstream's "Home Assistant" header on top, the native pages in the sidebar's order, then the pages that open in the companion app under "In the Home Assistant app" (`panels/NativePanels.kt`: `PanelInfo.isNative`, `groupedByNative`). Dashboards generated by unported strategies (Map) can't be told from their panel alone, so they stay with the native pages and say they aren't supported when opened
- [ ] Dashboard editing, fully native (the user plans to write parts of it): edit mode (add, move, resize, delete cards and sections, with drag and drop), the card picker with live previews, card settings (61 of upstream's 77 card editors are `ha-form` schemas, so a native schema form covers most), the YAML editor, views, badges, "take control" of generated dashboards; then History's "Add current view as card"
- [x] Home and away addresses. Settings > the server's cog: `settings/connection/ConnectionSettingsScreen.kt`, a port of the companion app's "Connection information" (Home Assistant URL and Home Assistant Cloud, internal connection URL, home network: Wi-Fi names, VPN, ethernet, which address when unknown). At sign-in `AddServer` fills them in (`ConnectionPrefill.kt`): a local address signed in at becomes the home one and the server's `external_url` the main one; an outside one stays main and the server's `internal_url` becomes home; the cloud address comes from `cloud/status` (`https://<remote_domain>` when signed in with remote access on), since this app makes no `mobile_app` registration. When there's a home address, `HomeNetworkScreen` asks which Wi-Fi is home, as the companion app's onboarding. Location permission while in use only (UPSTREAM-DIFF: no background location), asked from those screens. Still missing: editing the server's name
- [ ] Client certificates (mTLS) (planned, sign-in part 3): Android's `KeyChain` picker when the server asks, in the native login, the web sign-in (`onReceivedClientCertRequest`, now cancelled) and the connection, as the companion app does (`TLSHelper`, `TLSWebViewClient`)
- [x] Sign in through the server's own sign-in page (2026-10-11, sign-in part 1): an in-app web view at `/auth/authorize` as the companion app's client (`login/WebSignIn.kt`, `WebSignInContent.kt`), ending at `homeassistant://auth-callback` (caught in the web view, as the scheme belongs to the companion app), then the usual code exchange. It opens by itself when a sign-in page answers in the server's place (`auth/providers` not answered with JSON and redirected to another host, or 401/403: `isSignInPage`), and from "Sign in with the browser" under Connect and under the login form. Certificates that aren't trusted are never accepted; other apps' links don't load in it. The proxy's cookies: the app keeps the WebView's cookie store off at start (`@WebViewCookies` false, so the WebView isn't loaded at launch); `SignInPageCookies` (an `OkHttpConfigurator`) sends them with every request and WebSocket once a web sign-in has been used on the device. Verified on the emulator through a stand-in proxy (redirect to a sign-in page on another host, cookie set back on the server's host): the token exchange and the WebSocket carried its cookie
- [x] WebView fallback for cards not drawn natively yet, created only when a dashboard has one (`ui/lovelace/cards/web/`, see the 2026-10-11 note)
- [ ] Widgets and notification-drawer actions, ported from the companion app

### Pages outside the dashboards
Every place the dashboards lead out of the app. With "Open other pages in the Home Assistant app" off (the default), cards that only lead there are hidden, headings keep their title without the link, the drawer lists only dashboards, and More details is hidden. Tick an item off when it opens natively, or decide it belongs to the companion app.

Overview summaries (generated home dashboard):
- [x] Lights → `/light` (native; port of `panels/light/strategies/light-view-strategy.ts`)
- [x] Climate → `/climate` (native; `panels/climate/strategies/climate-view-strategy.ts`; the `trend-graph` tile feature is not native yet and leaves blank space)
- [x] Security → `/security` (native; `panels/security/strategies/security-view-strategy.ts`; the Activity sidebar's `logbook` card is not native yet)
- [x] Maintenance → `/maintenance` (native; `panels/maintenance/strategies/maintenance-view-strategy.ts`)
- [ ] Energy → `/energy` (opens natively; the cards are being ported, see Energy below)
- [x] Media players → `media-players` view (native)
- [x] Weather → more-info (native)

Overview admin cards (companion app only; hidden when off):
- [x] Repairs → `/config/repairs`
- [x] Updates → `/config/updates`
- [ ] Discovered devices → upstream opens the add-integration dialog; the native card has no tap yet

Room and device views (generated):
- [x] Section headings Lights / Climate / Security → the summary pages above (native; back returns to the room)
- [x] Media players heading → `media-players` view (native)
- [ ] Device headings → `/config/devices/device/<id>` (opens in the companion app)
- [ ] Scenes heading → `/config/scene/dashboard`, Automations heading → `/config/automation/dashboard` (opens in the companion app)
- [x] "Other devices" → `/home/other-devices` (native)

Anywhere:
- [ ] Shortcuts and `navigate` actions in user dashboards to other paths (each depends on its target)
- [ ] More details → the frontend's full more-info dialog (history, logbook, settings, related); grow the native more-info sheet instead
  - [x] History in the sheet (`history/`): the last day's `history/stream` (merged and purged like `HistoryStream`, fresh after reconnecting) or a sensor's 5-minute statistics (refreshed every minute, falling back to states without statistics); `computeHistory`, the timeline bands and colours, the history lines (climate and humidifier series) and the statistics band all golden-tested against the frontend's more-info history (17 entities, the stream messages recorded by the capture). Drawn on Canvas (`ui/components/chart/`): timelines with labelled bands, stepped lines with areas, the min/max band with the smoothed mean; tap for values; "Show more" opens the History panel. The theme colour table moved to dashboard-core
  - [x] Logbook in the sheet (`logbook/`): the last day's `logbook/event_stream` (merged and purged like `ha-logbook`, fresh after reconnecting), with the users (`config/auth/list`) and trace contexts for admins; each row's text (state, run, press or event), dot colour, cause (user, automation, script, state, schedule, integration) and trace link, and the day headers, golden-tested against the rows the frontend drew (18 entities; the capture seeds runs, presses and user changes after the main capture, and the test instance has two automations and a script for them). Rows as upstream's narrow layout without names: dots on a rail, the cause badge (person picture or initials, or an icon), "View trace", the time (tap for relative times); "Show more" opens the Logbook panel
  - [ ] Domain controls beyond the tile features (`moreinfo/` in core, `ui/statecontrol/`, `ui/components/` and `ui/moreinfo/`), each golden-tested against the frontend's `more-info-<domain>` as the entity is and turned off and unavailable (more-info/controls.json), with the service call of each control recorded and compared:
    - [x] Shared controls: `ha-control-slider` (bar or cursor, handle, tooltip while dragging, tap and drag, accessibility), now also the tiles' slider, which keeps its track when off; `ha-state-control-toggle` (tall switch, or on/off buttons when assumed); the centred state header
    - [x] Light: the brightness slider in the light's colour (a switch without brightness), the brightness in the header, power/brightness/colour/temperature/white buttons, the colour wheel (`ha-hs-color-picker`, tinted by the whites) with the colour brightness and white sliders of RGBW/RGBWW lights, the temperature slider, the effect menu (`ha-control-select-menu`, with each effect's icon from the icon translations). Favourite colours from the light's registry entry (`config/entity_registry/get`; saved ones, or upstream's defaults): tap to set the light; for admins, a long press or the header's menu edits them (add and edit in a dialog that previews on the light, delete with confirmation, drag to reorder, done), and the menu resets them or copies them to the lights that take the same kinds of colour. The test instance saves favourites of every kind on one light and none on another (`bootstrap.py`). Not ported: the browser's native colour input (the eyedropper button)
    - [x] Switch, input boolean: the tall switch
    - [x] Climate: `ha-control-circular-slider` ported (`CircularSliderView`: the 270° arc, start/end/full modes, low/high pairs, the current reading, the action's glow; drags start only on the arc) inside the round state control (`CircularStateControl`: label in the action's colour, `ha-big-number`, minus/plus buttons debounced a second); the temperature dial (single target, range with a selectable end, or the reading only), the humidity dial behind a temperature/humidity toggle, the current readings row, and the mode (built-in icons), preset, fan and swing menus (icons from the icon translations). No state header, as upstream
    - [x] Water heater and humidifier: their dials (single target; a dehumidifier fills to the end), the current reading, and the operation and away mode menus, or the state and mode menus. No state header (only alarm panel, cover, fan, input boolean, lawn mower, light, lock, script, siren, switch, vacuum and valve draw one upstream)
    - [x] Cover and valve: the state with the position ("Open · 40%"), the position slider (a cover's filled from the top, `SliderMode.End`, recoloured with the open colour as upstream's style does, `DisplayColor.State.overrides`) and a cover's tilt cursor over upstream's stripes, or the open/stop/close buttons in a line or a cross (or the tall switch of one that only opens and closes), a position/buttons switch, and favourite positions (pills, the current one filled; edited like the light's, with a prompt for the value). The favourites' view model (`MoreInfoFavoritesViewModel`) and header menu (`FavoritesMenu`, from `favoritesActions`) are shared by lights, covers and valves. The test instance saves favourite positions on a cover and a valve, and none for one cover's tilt
    - [x] Fan: the speed in the header ("67%"), the named speeds as a tall vertical `ha-control-select` (`VerticalSelect`, fastest at the top) for fans with up to four speeds, else the speed slider with a power button under it, or the tall switch for a fan without speeds; the preset (icons from the icon translations), direction and oscillation menus. The test fans all have three speeds, so the capture also renders each on at a speed and on with a 1% step (the slider)
    - [x] Lock: the tall switch (locked at the top, in the state's colour, with the locking/unlocking icons), lock and unlock buttons while unknown, a jammed lock's pulsing icon with unlock and lock buttons, and the open button (tap again within 5 s to confirm, then "Door open" for 2 s). Calls ask for a code when the lock has a format and no default code, as the tile's do. The capture renders each lock also jammed, unknown, locking, unlocking and open. A change stamped ahead of the device's clock shows as now, not "in 12 seconds"
    - [x] Alarm panel: its modes as the tall select (home at the top, at least 80 dp per mode, the current one filled in the state's colour), or, while triggered, arming or pending, the pulsing icon and a disarm button; codes asked as the tile's are. The capture also renders it armed, triggered, arming, pending, and without a code (so its calls go straight out). The details no longer fall back to tile features (`MoreInfoModel.controls` removed): every domain that had one has its own controls now
    - [x] Media player: the artwork (smaller unless playing; a music note without one; only the state when unavailable), the title and artist (scrolling when long), the position (counting up each second while playing, held at the end of the bar but not in the elapsed time, as upstream), the transport buttons (repeat and previous, the filled play/pause, next and shuffle), the volume (mute, step buttons or slider, sent on release), and the source, sound mode and power buttons. No state header, as upstream. The media card gained upstream's ⋮ button opening the details. The grouping dialog (`MediaGroupingDialog`: the speakers that can join, the player itself locked on, select all; applied as one `join` with the added speakers and an `unjoin` per removed one) and the media browser (`MediaBrowserDialog`, full screen: pages of `media_player/browse_media` as cards or rows by their class, back up a page then closed, a tap opening a folder or playing the item; thumbnails from the server loaded with the user's credentials, integration logos from the brands API with its token (`brands/access_token`), centred) are golden-tested against upstream. The demo speakers advertise grouping but their `join` fails on the server (the app shows the failure) Timestamps with a `+00:00` offset are now parsed as JavaScript does (Android's `Instant.parse` rejects them, which had left the position at 0)
    - [x] Vacuum: the status as the header (when the vacuum reports one), the battery beside the time (the device's battery sensor, else the old `battery_level`), the robot drawn as upstream's SVG on a Canvas (`VacuumStatus`/`VacuumDrawing`: wandering with a spinning brush and dust drawn in while cleaning, turned for home with a bobbing arrow while returning, on its dock with a pulsing glow when docked, a warning glow on error, faded when idle), the start/pause, stop, return home, locate and clean spot buttons, and the fan speed menu. Cleaning by area (`VacuumCleanAreasDialog`): the areas mapped to the vacuum's segments grouped by floor, picked in order (numbered), sent as `vacuum.clean_area` with `cleaning_area_id`; the test instance seeds a segment mapping for the ground-floor vacuum. The controls capture takes `--domains a,b` to recapture only those domains, merged into the existing file
    - [x] Siren (the tall switch, and "More controls" opening the tone, volume and duration with on and off buttons), counter (increment, decrement and reset, each disabled at its limit), automation ("Last triggered" and "Run actions", skipping conditions), timer (the duration seeded from its configuration, then start, set, pause, cancel and finish by state) and remote (the activity menu; the test instance has no remote, so it isn't golden-tested). The shared header test now only compares upstream's new-style dialogs; the others lead with the entity's row upstream, where the details keep the state header
    - [x] Input rows, in the entities card and leading the details of those domains: numbers as a slider (set when let go, with the state beside it) or a box with its unit (`auto` numbers with up to 256 steps slide), selects as a dropdown labelled with the name, texts as a field labelled with the name (limits, password, a pattern flagged when broken; set when done or left), dates and times through the platform's pickers, and the timer counting down (paused shows "42:13 (Paused)"). Golden-tested against a real `hui-entities-card` (controls.json `rows`, captured with `--domains rows`); select and text entities send the entity as the call's target, which the capture now records. Two deliberate differences: an unavailable number box shows "Unavailable" rather than upstream's "NaN"/raw state, and an unavailable timer "Unavailable" rather than "0"
    - [x] Update: its progress while installing (a percentage or indeterminate), the title, the installed and latest versions, the release announcement (opens the browser), the release notes (fetched with `update/release_notes`: a spinner while loading, the error if it fails, nothing when there are none) or the summary, the backup switch (generic), and skip (explaining instead when it updates itself), clear skipped and update. Home Assistant's and its apps' updates (`hassio`) keep their install in the full dialog, as their backup default comes from the server's settings, which aren't ported. The test dashboard's "More devices" section now shows the demo update
    - [x] Lawn mower: the battery beside the header's time (shared with the vacuum, `DeviceBattery`), start mowing or pause, and return to dock. Golden-tested against the demo mower (the test instance now enables the demo lawn mower and remote). Upstream's drawn mower is ported on a Canvas (`MowerStatus`/`MowerDrawing`/`MowerGrass`): wandering and turning with grass flying while it mows, heading for its dock, docked, a warning glow on error
    - [x] The details sheet is one lazy list (`LazyColumn`): the header, controls and history are single items and the logbook one item per row, so a day of hundreds of entries (an energy sensor's) only builds what's on screen. On the emulator with 150 entries, flinging went from 15% to 5% janky frames (95th percentile 31 to 17 ms)
    - [x] The history bar's time axis follows the frontend's ticks for short ranges too (minutes under 3 hours, `historyTimeTicks`), and the history follows the live stream
    - [x] Remaining details (2026-10-11): upstream's state card for every domain (`state-card-content`: `StateCardRight`, golden-tested on all 180 test entities as is and unavailable), the sun, date/time/datetime/input datetime fields, image, group (its members' shared details sent to the group, then each member's card), person (CARTO map at zoom 14, "Create zone"), script (description, queue, the fields' form with native selectors, cancel and run), camera (HLS, else MJPEG; snapshot download through the system's file picker), weather (conditions, readings, forecast tabs), conversation (Assist text chat) and configurator. Scene and button have no details beyond their state card, as upstream
  - [ ] Settings and related (registry editing: companion app for now)
- [ ] Quick bar: list installed Supervisor apps (they open in the companion app)

Drawer panels (shown only when the setting is on):
- [ ] Map (a dashboard generated by the `map` strategy; shows "not supported natively yet")
- [x] Logbook ("Activity", `logbook` panel; see the 2026-10-11 drawer pages note)
- [x] To-do lists, Energy
- [x] History (`history` panel; see the 2026-10-11 drawer pages note)
- [ ] Calendar, Media browser
- [ ] Settings (`/config`), Profile, add-on and custom panels (such as Music Assistant): companion app
- [ ] Possible: basic Settings pages natively, starting with Updates (`/config/updates`, the update entities' list; each update's details already open natively from tiles) and Repairs. Upstream's Settings entry carries an updates + repairs count; it only makes sense once those pages are native (decided 2026-10-12)

### Energy
The energy panel (`/energy`) as frontend 20260624.6 builds it, in phases.
- [x] Test instance: `tools/test-ha/seed_energy.py` imports 60 days of statistics for grid (with cost and compensation), solar, battery, gas, water and devices (one included in another), with live power and flow template sensors; the capture records the energy panel
- [x] Dashboard and view strategies (`strategy/energy/`, golden-tested): Summary, Electricity, Gas, Water, Now; hidden cards from the `energy` system data
- [x] Periods (`EnergyPeriod`: the selector's ranges, previous/next, now, comparison) and what `getEnergyData` fetches for one (`EnergyFetch`, golden-tested against the frontend's requests for six periods)
- [x] `EnergyRepository` (today's data cached, other periods kept while the screen lives, hourly refresh at :20) and the view model's collections, read by cards from `hass.energy`
- [x] Date selection footer: previous/next, ranges menu, now, compare (no free date range picker yet)
- [x] Energy distribution card: `EnergyDistributionModel` (sums and consumption split ported from `data/energy.ts`) golden-tested against the frontend card's amounts, home ring and flow speeds for six periods; drawn with the frontend's SVG geometry and moving dots
- [x] Energy usage graph: series ported from `hui-energy-usage-graph-card` (incl. compare, grid-to-battery split, colour shading per source) golden-tested against the frontend chart's series; drawn by `EnergyBarChartView` (Canvas: stacked bars above/below zero, compare stacks side by side, rounded caps, round value ticks, time axis, tap tooltip, toggling legend). Vico was considered but can't stack and group bars together, so the energy bar charts are drawn directly
- [x] Energy sources table: `EnergySourcesTableModel` golden-tested against the frontend table's rows for every period and five configs (all, totals only, electricity, gas, water); scrolls sideways when the compared columns don't fit, rows open more-info
- [x] Energy gauges (self-sufficiency, grid neutrality, self-consumed solar with the battery tracked last in first out, low-carbon): golden-tested against the frontend's gauge cards for every period; drawn like `ha-gauge` (arc or levels with needle, fitted value text), info behind the info icon
- [x] Gas, water and solar graphs (`EnergySourceGraphModel`), compare banner (`EnergyCompareModel`: switch to previous year/period, stop comparing) and grid balance (`EnergyGridBalanceModel`), golden-tested against the frontend's cards for every period
- [x] Solar forecast lines on the solar graph: `energy/solar_forecast` fetched beside the plan when a solar source is forecast (the graph goes without it when it fails, as upstream), `processForecast` ported (`EnergySolarForecast.kt`) and golden-tested; drawn dashed over the bars, with the forecast in the tooltip. The test instance's forecast comes from the `test_solar_forecast` custom integration. Bars on a time axis are now as wide as the smallest gap between them, as ECharts sizes them, rather than by their count
- [x] Device cards: the detail graph (devices by period without their included devices, untracked and over-reported consumption) and the devices graph (bars or donut, switched from the header), golden-tested against the frontend's cards for every period; device colours from the graph palette (`--color-N`, now extracted)
- [x] Devices graph: the chosen bar/donut mode is kept on the device for every devices graph, as the frontend keeps it in local storage (`data/CardPreferences.kt`, provided to cards through `LocalCardPreferences`)
- [x] Energy sankey: nodes and flows (by floor and area) and the chart's layout input golden-tested against the frontend's; laid out like ECharts' sankey with `layoutIterations: 0` (`SankeyLayout`) and drawn with gradient flows, vertical on phones like the frontend; theme colours now include the core palette and `var()` fallbacks
- [x] Test data: the devices' power and flow sensors have areas (two floors, the levelless "Outside", one device without an area), so the sankeys' floor and area grouping is golden-tested; the energy statistics themselves stay external (`test:*`), which have no area. Sankey cards group by floor and area unless configured otherwise, as upstream's `DEFAULT_CONFIG`
- [x] Water sankey (`waterSankey`, sharing the devices part with the energy sankey), golden-tested
- [x] Now tab: power sankey and water flow sankey (`RateSankeyModel`, from the live states, sharing the energy sankey's device grouping), power/gas/water total badges (`layout/EnergyBadges.kt`), all golden-tested; the capture adds scenarios with states overridden in the page only (discharging, grid charging, small consumers grouped as "Other", water flowing)
- [x] Power sources graph: series golden-tested (`PowerSourcesGraphModel`, today's graph ends with the current states); drawn by `PowerLineChart` (Canvas: areas stacked above/below zero with ECharts' smoothing ported from `poly.ts`, dashed use line, tap tooltip, toggling legend). Vico 3.3 was evaluated but its line layer can't stack areas
- [x] Theme colours: the extractor also reads `semantic.globals.ts` (`--ha-color-text-*`...), so `primary-text-color` and friends resolve
- [x] Home dashboard "Today's energy" summary: its own `energy_home_dashboard` collection, always today, golden-tested against the frontend's tile; says it couldn't load rather than showing nothing

### Later — Startup time
- [ ] Cold launch straight to the dashboard: the dashboard app has no splash wait (it starts from the cache); measure it on a release-like build on a real device. The dashboard reports itself drawn (`ReportDrawnWhen`) once the page shows with its entities, so logcat's "Fully drawn" line is the time to the dashboard. Emulator, release build, median of 8 cold starts with the cache: first frame 0.19s, dashboard 0.32s before R8, 0.27s with it (a fresh install's first start: 0.52s, then 0.34s)
- [x] Don't start Chromium at launch (dashboard app: no WebView cookies)
- [x] R8 on the release build (shrunk, optimized, resources shrunk): the APK went from 22 MB to 7.3 MB. Checked: login, dashboards, details, History, Energy, To-do, the web-drawn cards. Keep `dashboard-app/proguard-rules.pro` for what a crash shows R8 removed
- [ ] Baseline profile (none in the project yet): a fully compiled build started no faster on the emulator, so it mostly helps a fresh install's first starts; measure on a real phone first

### Later — Snapshot tests (under consideration, 2026-10-12)
Not started; the user is deciding. The proposal:
- Native screenshots with Roborazzi: Robolectric on the JVM, no emulator, deterministic. It renders the real
  composables.
- Data from a real test server, recorded once per CI run:
  - start the `tools/test-ha` container with a pinned HA version and seed it with `bootstrap.py`;
  - record what the server sends, with the clock frozen;
  - render HADash from that recording (Roborazzi), and the web frontend in Playwright with its WebSocket fed the same
    recording.
  - New cases are new seeds in the test server, not hand-written data.
- Images stay out of git: about 500 shots at about 100 KB each, rewritten on every visual change. CI keeps them as
  artifacts, or on an orphan screenshots branch. A pull request gets a diff report against its base (reg-suit, or
  Argos CI's free open-source tier).
- HADash against the web: pixel diffs never match (fonts, the native look). Instead, show the pairs side by side and
  check sizes: compare each card's, row's and text's bounds from the DOM with the Compose semantics tree, and flag
  what's off. Run it on each frontend version bump.
- Order: Roborazzi with the CI diff report first, then the web pairs with the size check.

### Later — Other ideas
- History: "Add to dashboard" (needs dashboard editing).

### Step 7 — Tests
- [ ] JSON fixtures (real dashboards) and deserialization
- [ ] Config interpretation and layout
- [ ] Derived entity state
- [x] Conditions / visibility (`ConditionsTest`, `CardGroupVisibilityTest`)
- [ ] Supported features
- [ ] WS state updates and reconnection
- [x] Cached loading (`LoadedDataTest`, `KeptDataTest`)
- [ ] Unknown / unsupported configs

### Release (Play Store)

- [x] Name: Haste (HA Dash was taken by an iOS app), app id `net.jeremycasey.haste` (2026-12-13)
- [x] Release signing with an upload key (`dashboard-app/keystore.properties`, gitignored; see `dashboard-app/README.md`)
- [x] Version mirrors the ported Home Assistant release: `2026.7.4-1`, code `202607041`
- [x] License and attribution: `NOTICE`, Settings > About (unofficial notice, source code, open-source licenses)
- [x] Root README: upstream's unchanged, with a fork banner linking to `dashboard-app/README.md`
- [x] Sign in as the app's own client (2026-12-13): `https://jeremy8883.github.io/haste/` (GitHub Pages, repo
  `jeremy8883/haste`), returning to `…/haste/auth-callback` on the same host, so Home Assistant never fetches the page
  and signing in works on servers without internet. `:common` takes it as an optional `@AuthClientId` binding for the
  code exchange and token refreshes (Home Assistant refreshes a token only for its own client); unbound, the
  companion app's. Verified on the test server: native and web sign-in, and a refresh (the companion app's id is
  refused for Haste's token)
- [ ] Play Console: privacy policy URL, Data safety form, content rating, store listing and screenshots (from the test
  server), closed testing (new personal accounts need 12 testers for 14 days)
- [x] Home and away addresses (see above); the listing should say why location is asked for
- [ ] What happens on servers older or newer than 2026.7.4: a warning at least
- [ ] Crash reporting: decide whether Play vitals is enough
- [ ] Final test pass of the release build on real devices

## Decisions log

| Date | Decision | Why |
|---|---|---|
| 2026-10-08 | Public GitHub fork, with work on the `native-dashboard` branch | GitHub doesn't allow private forks. A real fork keeps upstream sync easy. |
| 2026-10-08 | Port behaviour from the frontend release matching the target server (20260624.6), not frontend main | Behaviour must match what the server actually ships |
| 2026-10-08 | Two new modules: `:dashboard-core` (pure JVM) and `:dashboard` (Android, depends on `:common`) | Pure logic stays fast to test and diff-test; minimal upstream file edits (see docs/architecture.md §2) |
| 2026-10-08 | The `home` strategy (the `/home` panel) is on the critical path for M1 | With no stored dashboard, `lovelace/config` returns `config_not_found` and the frontend shows `/home`, generated client-side by `strategies/home/*` |
| 2026-12-13 | The app is named Haste, app id `net.jeremycasey.haste` | "HA Dash" is an iOS app doing the same thing (since Feb 2026); Haste keeps the HA and the speed |
| 2026-12-13 | The version mirrors the ported Home Assistant release, plus the app's own release: `2026.7.4-1` | Says which Home Assistant the app matches |

## Golden tests

- `tools/golden/capture.mjs` (Playwright) drives the real frontend on the test instance and records raw WS inputs plus strategy outputs into `dashboard-core/src/test/resources/fixtures/home/<variant>/`. `HomeStrategyGoldenTest` feeds the same raw data to the Kotlin port and compares JSON. Re-capture after a frontend version bump; see `tools/golden/README.md`.
- `usage_prediction/common_control` depends on history and time of day, so tests must use the recorded `ws/strategy-calls.json`.

## Open questions

- Known deviations after the empty-data audit: a refused `usage_prediction/common_control` leaves the common controls section out (upstream fails that section); a template whose subscription can't be made shows its raw text until it renders, as upstream; an `subscribe_entities` addition without `s` still gets an empty state.
- `:common` shares identical subscriptions (`findSubscription`) without replaying their snapshot, so a second collector of the same `subscribe_entities` would miss it. The dashboards subscribe once per screen, so it doesn't arise today.

- How do we support several frontend versions at once? Gate on `ha_version`, and use per-version fixtures?
- Differential testing: can the TS strategies run headless in Node against fixture `hass` data?

## Build notes

- Use JDK 21; CI does, and newer JDKs may fail.
- Before any `:app` build: `cp .github/mock-google-services.json app/google-services.json`. Build with `./gradlew :app:assembleMinimalDebug`.
- `./gradlew :common:testDebugUnitTest` passes cold in about 7.5 minutes; NDK 29 installs automatically for `:microwakeword`.
- Dependency lockfiles are global, so avoid adding new libraries to `:app`/`:automotive` (merge conflicts).

## Handover notes

### 2026-10-21: release polish (Opus)
- Debug builds are named "HADash Dev" with a red "Dev" band on the launcher icon (`dashboard-app/src/debug/res`: adaptive icon layers, themed icon, and the pre-Android 8 webp icons).
- The refresh bar is drawn by the frame clock (`IndeterminateBar` in `ui/DashboardStatusViews.kt`, Material 3's timings), so it still moves with the phone's animations off.
- The data's age ("Updated 10 minutes ago") moved from the offline toast to a small grey italic line under the toolbar title (at the bottom when the toolbar shows tabs). It shows when the data is at least 5 minutes old or a refresh failed, 500ms after that becomes true, so a quick refresh doesn't flash it; a hanging refresh still shows it (`DashboardStatus.shownAge`, `rememberShownAge`).
- More room under the last card for the offline toast (96dp). An empty view header no longer takes a slot and a gap (Maintenance's large top margin).
- The notification drawer's back arrow is at the start (`UPSTREAM-DIFF`).
- The drawer's footer: Settings and Notifications, then the account (the user's badge and name over the server's name) opening the app's account sheet: the servers, then "Open your profile in the Home Assistant app" (`AccountSheet`, was `ServerSwitcherSheet`). Settings has "Open settings in the Home Assistant app".
- Number rows: the slider area grows twice as much as the name, and the state hides when it would squeeze the slider under 100dp (`RowSliderArea`, `UPSTREAM-DIFF`).
- Fixed a stuck loading bar: a subscription whose new snapshot was handled before the reconnection was noticed stayed "refreshing" (`KeptData.follow`).
- Back restores each page's scroll position: a `SaveableStateHolder` keyed by location (`KeepPageStates`, `PageHistory` from `Navigation.history`), dropping the state of pages back can no longer reach.
- The navigation drawer: a gradient banner with the logo and "HADash" (`res/drawable/hadash_logo.xml`), slimmer under 480dp of height, where everything scrolls together. The lists space their entries up to 2dp closer or 4dp further apart so the bottom entry is cut through its middle, a hint that they scroll (`ui/components/PeekColumn.kt`).

### 2026-10-11: drawer pages (Opus)
- Panels drawn natively that aren't dashboards: `NATIVE_PANELS` (`panels/NativePanels.kt`), shown in the drawer and routed to `DashboardUiState.Panel` (`ui/panels/NativePanel.kt`).
- To-do lists (`todo` panel, `ui/panels/todo/TodoPanel.kt`): the list picker, the list's details, "Add item", and the list as the to-do list card, which dashboards now draw natively too (`todo/`, `ui/lovelace/cards/TodoListCard.kt`): the add field, active / no status / completed sections, ticking, the item dialog (summary, description, due date and time, delete after confirming), removing completed items, sorting and the due date filter, reordering (with up and down buttons, `UPSTREAM-DIFF`), live from `todo/item/subscribe`. Creating and deleting lists, and Assist, stay in the frontend.
- Logbook ("Activity", `ui/panels/logbook/LogbookPanel.kt`): the period field (`panels/DateRange.kt`: the first period from the start of the last hour to the end of the next, the presets today / yesterday / this week, the arrows that move by whole months, days or the period's length, a calendar with start and end times), "Add target" with a chip per picked entity (`EntityTargetPicker`, entities only; logbook-compatible ones), refresh in the toolbar, then `logbook/event_stream` for that period and those entities (`LogbookRepository.entries(start, end, ids)`, a period not started yet has no entries). Rows as upstream's phone layout (`ha-logbook-entry` "list" with causes, `LogbookListRow`): the entity's name opening its details, the value, the area and device, the time, then the cause line ("By automation: …" linking the automation, "View trace"); golden-tested against the web panel (`capture.mjs --logbook-panel`, `logbook/panel.json`). The details' "Show more" opens it with that entity and start (`back=1` shows back); the address's entity, device and area ids are read (`panels/HistoryLogbookQuery.kt`). Panels hidden from the sidebar still get their title (`SidebarState.panelTitles`). The details' logbook and the panel share `LogbookViewModel` (`ui/panels/logbook/`). The date field is upstream's filled one, picked entities are upstream's chips (green border, the entity's icon), "Add target" opens a sheet listing each entity's icon, name, place and integration name (the `title` translations now load with the entity resources), and the last picked entities are remembered on the device under the frontend's key (`logbookPickedValue`, `CardPreferences`). "Add target" is the full `ha-target-picker` (`target/`, `ui/components/targetpicker/`): the sheet with search and the Entities / Devices / Areas / Labels chips; entities, devices (with their integration's name and logo from `config_entries/get`), areas under their floors (drawn on the floor's tree) and labels, each kept to what holds an entity the panel's filter takes (`getEntities`, `getDevices`, `getAreasAndFloors`, `getLabels` and the meets-filter rules); the search is Fuse.js's as the frontend runs it (`search/FuseSearch.kt`: Bitap matching, field-length norms, key weights, `multiTermSearch` and `multiTermSortedSearch`), and names sort as the browser's collator does (`display/StringCompare.kt`). The chips are coloured by type (a label's own colour), expand into their parts (`_handleExpand`) and are removed with ×; the panel lists what the target stands for (`resolveEntityIds`, port of `resolveEntityIDs`). The address's and the remembered target keep every type. The label registry now loads with the others. All golden-tested against the web panel's picker (`capture.mjs --target-picker`, `target-picker/logbook.json`: the items of each section for nine searches, expansions, resolved entities, chips); the test instance has three labels (`seed_labels` in `tools/test-ha/bootstrap.py`).
- Panels put their own toolbar buttons and menu in the toolbar as data (`PanelToolbar`, `PanelActions`): the Logbook's refresh, the History's "Remove all selections" and menu.
- History (`ui/panels/history/HistoryPanel.kt`, `HistoryPanelViewModel`, logic in `history/HistoryPanel.kt` and `HistoryGroups.kt`): the period field with the extended presets, the full target picker (any entity), the remembered pick (`historyPickedValue`), the address's targets and period (the details' "Show more" opens it with `back=1`). It loads `history/stream` for the period (no purge, kept up to date while the period is ahead) and the hourly mean/state statistics from an hour before it, then `computeHistory` split by device class, `convertStatisticsToHistory` and `mergeHistoryResults`: the statistics before each entity's first state are drawn half transparent. Charts as `state-history-charts` with `sync-charts` (`HistoryChartsList`): the timelines with the entities' names on the left (at most 105dp), then a line chart per unit and device class with its legend (check to hide a line, the name opens the entity's details, the current value; past six items a "More" chip), all plots starting at the same distance from the left. Climate and humidifier lines are named after their entity ("Hvac current temperature"). The time axis labels follow `formatTimeLabel` (bold dates at midnight, weekdays over two days, dates over a week, months over a quarter), for the details' charts too. The ticks are a port of ECharts 6.1.0's time scale with the frontend's `minInterval` and `hideOverlap` (`history/TimeAxis.kt`): its levels of years down to seconds, and its two label layout passes, the second of which places first the labels the first hid (so a 3-hour axis reads 1:40, 2:20, 3:20 rather than the hours); golden-tested against the web's ticks and shown labels over 3 hours, 26 hours, 7 and 30 days, full and zoomed (`capture.mjs --history-axes`, `history/axes.json`). Line and statistics charts draw a vertical grid line at every tick (the axis's ends included) and every chart a short tick under each shown label; axis labels are in the primary text colour, as the web's. Zoom (`history/ChartZoom.kt`, `ui/components/chart/ChartZoomState.kt`) as the frontend's on touch: two fingers pinch (10% per step, ECharts' `_pinchHandler`), one finger pans only while zoomed, a double tap zooms in on 30% around it or back out, the value axis fits what shows (`boundaryFilter`) and zooming hides the tooltip. On the History panel all charts zoom together with one floating "Reset zoom" button (`sync-charts`); in the details each chart zooms alone with its own reset button, top right. Pinching was tested by unit tests only (adb can't pinch). The menu's "Download data" saves `history.csv` (`historyCsv`) through the system's file picker. Golden-tested against the web panel (`capture.mjs --history-panel`, `history/panel.json`: the requests, the merged history, each line chart's series, digits and legend, the timelines' rows). Not ported: "Add current view as card" (dashboards aren't edited natively).

### 2026-10-11: web fallback for cards (Opus)
- A card the app doesn't draw (custom, or built-in and not ported) is drawn by the frontend in its own web view (`ui/lovelace/cards/web/WebCard.kt`, `assets/native_web_card.js`): signed in as the companion app's web view is (`externalApp.getExternalAuth`, `externalAuthSetToken`, and a `config/get` answer with none of its extras), it loads `/lovelace/0` so the frontend has `hui-card`, loads the dashboard resources (custom cards' scripts, as `loadLovelaceResources`), mounts the card alone over the hidden app and reports its height. Its details open natively (`hass-more-info`); pages it opens on a tap go to the app (other routing of the hidden app is left alone). While it loads, a progress bar; if it can't, the placeholder.
- Each web card loads the frontend on its own (a few seconds each, the first slowest); sharing one web view between a view's web cards would save that.
- The test instance serves a custom card (`config/www/test-card.js`, registered by `bootstrap.py`), and the test dashboard's Web view shows it with history graph, to-do list and picture-glance cards.

### 2026-10-11: domain rows, the header switch, time boxes (Opus)
- The entities card's domain rows are ported (`derive/DomainRow.kt`, `EntityRowMedia.kt`): group and valve (switch or state), cover (open/stop/close), climate and water heater, humidifier, event (when, over its type), update, media player (power and transport, the volume line with mute and slider or steps) and weather (the condition's picture, the temperature over today's extremes from the row's own forecast subscription). Golden-tested against `hui-entities-card` (`EntityDomainRowsGoldenTest`, controls.json `rows`).
- The card's header switch (`hui-entities-toggle`, `HeaderToggle`): by default with a title and two entities that toggle.
- Times are typed as hours and minutes with AM/PM on a 12-hour clock (`ha-time-input`, `TimeFields`), in rows and details; `DisplayFormats.amPm`.
- The Assist chat fills its sheet, messages from the bottom over the field.
- The test dashboard's Details view has a Rows card of these domains.

### 2026-10-11: the remaining details (Opus)
- The dialog's state card is ported from `state-card-content` (`derive/StateCardRight.kt`, `StateCardTexts.kt`, `StateCardControls.kt`), not the entities row: dates and times show as text, climate and humidifier their targets and readings, covers their open/stop/close, locks open and lock/unlock, vacuums and mowers their next action, events their type. `canToggleState` reads the server's actions (`get_services`, reloaded on `service_registered`/`service_removed`; `HassSnapshot.services`), which also give a script's fields. Golden-tested on every test entity (`StateCardsGoldenTest`, controls.json `stateCards`, `--domains statecards`).
- New details (`moreinfo/MoreInfoExtra.kt`), golden-tested in `MoreInfoExtraGoldenTest` (`--domains sun,date,datetime,time,input_datetime,image,group,person,script,camera,weather,conversation`): sun, date and time fields, image, group (a stand-in entity of the members' domain whose calls go to the group; a group of lights has no state card of its own, `computeShowNewMoreInfo`), person (map tiles drawn natively), script (the fields' form; the run uses the registry entry's unique ID), camera, weather, conversation (`assist/AssistChat.kt`, `assist_pipeline/run`), configurator.
- The test instance gained a group of lights, a mixed group, a scene, an image and a script with fields; the test dashboard a Details view listing the entities with these details.
- Camera streams need the app's HTTP client without its debug body logger (`CameraRepository.streamClient`), which otherwise waits for an endless MJPEG body. Media3 (ExoPlayer with HLS) was added to `:dashboard` for HLS cameras; the demo camera's stream can't start, so HLS isn't seen on the test instance.
- Not ported: WebRTC cameras (they show their MJPEG stream), and selectors other than text, number, boolean, select, entity, date, time, datetime, duration and constant (edited as text). Each is marked `UPSTREAM-DIFF`.

### 2026-10-10: icon colour audit and the update sheet (Opus)
- Icon colours are audited against the frontend's resolved colours (`IconColorsGoldenTest`, `icons` in more-info/controls.json): every test entity as a tile, entities row (as is and with `state_color`), glance entity, button card, entity card, heading badge and view badge. `resolveDisplayColor` (core) resolves as the app draws, fallbacks included. What was wrong, and why upstream draws what it does:
  - Tiles ignored state colours (theme blue when active, tinted card). `hui-tile-card._computeStateColor`: a configured colour while active, none for person and device tracker, a light's own colour, else `stateColorCss`, falling back to `--state-icon-color` (active) or `--state-inactive-color`; the icon sits on a circle of it at 0.2 (`ha-tile-icon`), and features take it (`--feature-color`).
  - Inactive icons in `state-badge` (rows, glance) and heading badges were grey: they set `--state-inactive-color: initial`, so a chain ending there is invalid and the icon inherits (`--state-icon-color`, or the heading badge's `--secondary-text-color`). Modelled as `DisplayColor.State.unset` (`withInactiveUnset`).
  - Button and entity cards redefine `--state-inactive-color: var(--state-icon-color)` (`withInactiveAsIcon`).
  - Entities rows were never coloured: `state-badge` colours lights by default and everything with `state_color` (the card's passes to its rows); now `StateBadge`, pictures included.
  - Lights' icons are dimmed by `stateColorBrightness` in `state-badge`, the button and the entity card; now ported.
  - Area card icons were the theme's on-primary: `--tile-color` is the configured `color`, else `--state-icon-color`.
  - Brand pictures (`/api/brands/...`, common on update entities) never loaded outside the media browser: they need the brands token, now given to all cards (`LocalBrandsToken`).
- Not audited: the details header icon (a native addition; upstream's toolbar has none), the media control card's icon (upstream's follows the artwork's colours), the area card's backdrop.
- The details follow upstream's dialog for every domain: the sheet is the screen's height less the larger of the status bar and 48px (`--ha-bottom-sheet-height`), with its toolbar (close or back, the name, the history view, a menu with the details view and the frontend's full dialog; settings and related stay in the companion app). The main view is `ha-more-info-info`: `state-card-content` (`StateCard`, with the entity's row control: a switch, buttons or an input) for domains outside `DOMAINS_WITH_NEW_MORE_INFO`, the state header only for the newer details that draw one, the controls, then history, activity and attributes only for domains without details of their own (`DOMAINS_WITH_MORE_INFO`, `DOMAINS_HIDE_DEFAULT_MORE_INFO`). Updates fill the sheet with their buttons pinned at the bottom (`DOMAINS_FULL_HEIGHT_MORE_INFO`). Back returns from the history or details view first. The details no longer reopen scrolled where the last ones were.
- Toolbar follow-ups: the area and device show above the name (upstream's breadcrumb); the history button only for `DOMAINS_WITH_MORE_INFO` (`_shouldShowHistory`), since the others show it inline; the favourites' edit, reset and copy are in the toolbar's menu as upstream's, not beside the state. The sheet's height now leaves out the navigation bar the sheet pads under its content, so it starts 48dp from the top as upstream's. The update's versions sit line after line, the announcement an underlined link.
- A flat chart labelled its axis with long decimals ("13.2000000000000000"), as the frontend does (`computeYAxisFractionDigits` on a range of rounding noise, 13.2 vs 13.199999999999998). Now a range that small counts as flat: one decimal, the line in the middle.
- Started the `// UPSTREAM-DIFF:` convention (see Context).

### 2026-10-10: update backups (Opus)
- Home Assistant, OS and app updates now install from the native details: the backup switch reads `hassio/update/config/info` and `backup/config/info` (`UpdateBackupRepository`) as `more-info-update` does, for its title, description and default. The test instance has no Supervisor, so only the generic switch can be seen there; the other cases are unit-tested (`UpdateBackupTest`).
- `ha_ro.py` allows those two commands and `entity/source` (read-only). `backup/config/info` holds the backup password: never print its output.

### 2026-10-10: stacks and the remaining entity cards (Opus)
- The six cards were ported from the 20260624.6 sources (fetched from GitHub at that tag; the test instance ships source maps naming them). The `ha-refs` checkout is a newer dev snapshot: its graph downsampling, light card slider and translations differ. Don't regenerate `frontend-en.json` from it wholesale; keys were added by hand.
- Card data beyond states (energy, graph histories, alarm default codes, forecasts) loads through `CardDataLoader`, keyed by the shown view's cards (`shownCards`, which now includes stack children).
- The Masonry test view has daily and hourly forecasts. Visual nits for Astra: stack rows aren't equal height; the weather card has no short layout.

### 2026-10-10: remaining details and simple cards (Opus)
- The state-domain colours in `FrontendColor.kt` were only partly ported (no armed alarm, binary sensor problem, media player, sun, device tracker, lawn mower, water heater or some weather colours); the whole block is now generated from upstream's `color.globals.ts`.
- `dashboard-test.json` has a "More devices" section (lawn mower, remote, update) and the button, glance and gauge cards; `bootstrap.py` seeds the vacuum's area mapping.
- The media browser's dialog is edge to edge with the bars' icons set from its surface (`DialogSystemBars`).
- History goldens allow 1 ms: the stream's purge time in the test goes through double seconds.

### 2026-10-10: light details (Opus)
- The colour conversions moved to `color/` (`ConvertColor.kt`, `ConvertLightColor.kt`); `lightColor` in `StateColor.kt` uses them.
- `MoreInfoModel` has `light` and `stateToggle`; the header's switch stays only for domains without controls of their own yet (`HEADER_TOGGLE_DOMAINS`), and `MORE_INFO_FEATURES` keeps the tile features for the others.
- `node capture.mjs --variant admin --controls-only` records only more-info/controls.json (a minute instead of fifteen).
- The capture's `captureMoreInfoControls` renders each `more-info-<domain>` directly with stateObj variants, and records the service calls of each control with `call_service` intercepted (the test instance isn't changed). Add entities to `CONTROL_ENTITIES` as domains are ported.
- `seed_energy.py` imports up to the current hour: the energy "today" goldens need it re-run on the day of a capture.
- Seen once: after the release build ran for about 1.5 hours on the emulator, the overview lost its quick tiles and the Office area showed "This is a blank canvas"; restarting the app fixed it. An audit of every data path for failures shown as empty found the likely chain, now fixed:
  - The structure (generated views) kept the first live entity states it saw, for good (`transformWhile`), so later regenerations used them; it now reads the current states each time the registries or other inputs change, and when the states become live or fail (`statesPhase`).
  - `subscribe_entities` changes arriving while a snapshot was due were applied to no states, giving an empty map shown and cached as real; they now wait for the snapshot, and `KeptData` starts a subscription again when its first messages can't start the value (a subscription joined after its snapshot was sent).
  - `usage_prediction/common_control` failures hid the common controls as "none"; it is now its own `Loadable` (`CommonControls`: not loaded, predicted, failed), keeps the last prediction through a failed refresh, and otherwise shows upstream's section error. Answers without their `entities` (registry, prediction) or `issues` (repairs) are unexpected responses, not empty. Energy preferences are absent only on the server's `not_found`.
  - Server info is loaded again on `component_loaded` and `core_config_updated`; a template is never shown as its source without a server; unknown trace contexts are `null`, not none.
  - Not changed: history and logbook windows use the device clock (a clock far ahead trims their oldest hours).

### 2026-10-09: detekt clean (Opus)
- `detektMain` passes for `:dashboard-core`, `:dashboard` and `:app` (was 136 findings), with no suppressions or config changes; commit gate is now ktlint + detekt + tests.
- `:dashboard` data is split by concern: `DashboardRepository` (configs, registries, server info, translations), `LiveDataRepository` (states, live collections, templates, cameras, connection), `ServerActionsRepository` (service calls), `ActiveServerRepository` (active server, panels), sharing `ServerSessions` (view-model scoped, carries the user's retries). `DashboardActions` runs card actions for the view model.
- `FrontendCallbacks` is an interface (`FrontendLinkCallbacks` + `FrontendWindowCallbacks`), implemented in `HANavHost`; `NativeDashboardShell` keeps its state in `ShellState`.
- Core files were split by topic (formatting, tile features, home strategy parts); behaviour unchanged (golden tests).

### 2026-10-09: failures are not empty (Opus)
- The "all rooms empty" bug: after the app was in the background for more than 5s, the dashboard's flows restarted and fetched the registries again, often before the connection was back; the failed requests became empty lists. Data now goes through `Loadable` and `KeptData`, and keeps its last value per server (`LoadedData`).
- `DashboardRepository` returns `Flow<Loadable<T>>` for every piece of data and `Fetched<T>` for one-off requests; `dashboards()` (unused) is gone. `DashboardViewModel.status` carries refreshing, offline and refresh errors for the screen; `sidebar` is a `Loadable` and the drawer shows its loading and failure.
- Then: action failures like upstream (`showActionFailed`, `EntityToggle`), and the dashboard cache behind `LoadedData` (Room, `data/cache/`), cleared when a server is removed. Back now closes the drawer (the sheet needs the drawer state).

### 2026-10-08: entity display (Opus)
- `TileModel` now carries display-ready text: `name` (formatEntityName), `state` (the full secondary line, unit included; `unit` is gone), `icon` (always resolved for existing entities). `HassSnapshot.tileModel(card, now)` needs the current time for relative timestamps; cards get it as `State<ZonedDateTime?>`.
- Locale formatting sits behind `display/DisplayFormats`; `JdkDisplayFormats` is English-accurate (golden-tested). Relative times are English only for now; the app always uses the bundled `en` strings and the server's `en` translations. Other languages need an Android implementation (ICU `RelativeDateTimeFormatter`) and translated bundles.
- Translations: `Localize(key, args)` formats ICU messages (plural/select/`#`, English plural rules) via `formatIcuMessage`. The bundle now also has `state`, `ui.card` and `ui.panel.lovelace.components`.
- Test instance: areas now have temperature/humidity sensors (bootstrap `AREA_SENSORS`); goldens re-captured.
- Sections grid is in (`layout/ViewLayout.kt` + `ui/lovelace/views/DashboardGrid.kt`). Tiles now render single-line, start-aligned text (HATextStyle.Body is centred by default, which broke narrow tiles); Astra may want to revisit.
- Cards get `onGesture(config, gesture)`; `cardActions(card)` says which gestures an element reacts to. `DashboardGrid` wraps every item in its own Box (a card drawing nothing crashed the measure otherwise).
- Feature controls are first versions: Astra may want to restyle them (the enabled lock button blends into an inactive tile).
- Not ported yet: `number_format: none`/explicit 12/24h preferences, the user's frontend locale settings (we use language formatting and the device time zone).

### 2026-10-08: Astra UI track
- Polished the initial native tile, heading and compact area renderers and split them into focused files under `dashboard/ui/cards/`.
- Added a safe `mdi:*` name-to-vector renderer using the existing MDI Compose dependency. Unknown names render no icon rather than failing.
- Compared the generated Overview against the matching local web frontend and validated Overview, Test dashboard, area navigation and system back on `emulator-5554` in light and dark modes. The picker and view tabs now use explicit HA tokens instead of Material's default purple/dark colors. No StrictMode or runtime crashes were logged.
- Polished Opus's first feature controls: enabled command buttons now use a distinct HA tonal surface (so unlock no longer disappears into an inactive tile), disabled actions retain disabled tokens, and target temperature is one compact native pill instead of three disconnected circles. Verified the controls in light/dark mode and exercised temperature +/- on the test server, restoring the original value. Weather units remain a `:dashboard-core` display-model task.
- Kept derivation in `:dashboard-core`: UI continues to read tile/area display models from `derivedStateOf`; no dashboard data or ViewModel files changed.
- Verified with `:dashboard:ktlintFormat` and `:dashboard:compileDebugKotlin` on JDK 21.
- Next UI work: render the remaining generated-home card types as their core display models become available, then add isolated interaction and screenshot coverage for meaningful card states.

### 2026-10-08: session 1, later (Opus)
- Done: generic raw WS API in `:common`, `:dashboard-core`, `:dashboard` vertical slice (tile card plus placeholders), local test HA container. `:app:assembleMinimalDebug` builds.
- App onboarding on a device/emulator: `ANDROID_SERIAL=emulator-5554 python3 tools/test-ha/onboard_app.py` (after `adb reverse tcp:8124 tcp:8124`). It refuses to type credentials unless the app's login URL is `localhost:8124`, because LAN discovery can surface other servers.
- Verified on a physical device. The headless emulator (36.4.10) segfaults on this host, so use a USB device with `adb reverse tcp:8124 tcp:8124`, then onboard to `http://localhost:8124` (dev/dev). **Discovery also finds other servers on the LAN; always use "Enter address manually".** The debug app's package is `...minimal.debug`, which doesn't clash with the store app. Launch it with `adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n io.homeassistant.companion.android.minimal.debug/io.homeassistant.companion.android.dashboard.ui.DashboardActivity`.
- Next: verify the slice; unit-test `DashboardRepository` with a fake WebSocket; then the home strategy (architecture.md §8 step 3).

### 2026-10-08: session 1 (Opus)
- Done: fork, investigation docs, `docs/architecture.md`, read-only probe tool.
- Next: Step 2 foundation (modules + generic WS patch in `:common`), then the vertical slice per architecture.md §8.
- Gotchas: the target frontend is 20260624.6, not main. The default dashboard is the `/home` panel (generated), not a stored config.
