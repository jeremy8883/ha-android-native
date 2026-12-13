# Haste

An Android app that shows your Home Assistant dashboards natively (drawn by the app, not a web page), alongside the
official Home Assistant companion app. It logs in to your server itself and draws the dashboards with the same rules
as Home Assistant's own frontend (version 20260624.6), ported to Kotlin component by component.

> [!IMPORTANT]
> Haste is **unofficial**. It isn't made, endorsed or supported by Home Assistant, Nabu Casa or the Open Home
> Foundation. Please don't report its problems to the Home Assistant projects; open an issue here instead.

It lives in a fork of the [Home Assistant Companion for Android](https://github.com/home-assistant/android), and
reuses its server, sign-in and connection code. The rest of the repository is upstream's, kept close to it.

## Installing

Name the module, so Gradle doesn't also build the companion app and Wear OS app (their release builds need a
`google-services.json`):

```
./gradlew :dashboard-app:installRelease   # Haste
./gradlew :dashboard-app:installDebug     # Haste Dev, installed alongside it
```

## Versions

The version mirrors the Home Assistant release whose frontend the app ports: **2026.7.4-1** is the first release of
the port of Home Assistant 2026.7.4. The number after the dash counts the app's own releases on that port, and goes
back to 1 when the port moves to a newer Home Assistant. Both are set at the top of `dashboard-app/build.gradle.kts`.
Play's version code is derived from them (2026.7.4-1 is 202607041).

## Release signing

The release build is signed with the upload key named in `dashboard-app/keystore.properties`, which is gitignored
(or the file the `HASTE_KEYSTORE_PROPERTIES` environment variable names):

```
storeFile=/path/to/haste-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

Without it the release build is signed with the debug key, with a warning: fine for testing, and Play refuses it.

## License and attribution

Apache License 2.0, like the projects Haste is built from: see [LICENSE.md](../LICENSE.md) and [NOTICE](../NOTICE).
It ports code from the [Home Assistant frontend](https://github.com/home-assistant/frontend) and
[home-assistant-js-websocket](https://github.com/home-assistant/home-assistant-js-websocket), and builds on the
[Home Assistant Companion for Android](https://github.com/home-assistant/android), all by The Home Assistant Authors.
The app lists them, and every library it uses, under Settings > About > Open-source licenses.

## When something isn't supported yet

Anything the app can't do yet opens in the official Home Assistant companion app (or the browser, when the companion
app isn't installed). A message says so first: "This isn't available here yet. Opening it in the Home Assistant app."

Cards the app can't draw natively are different: they're shown in place, inside the dashboard, by Home Assistant's
own frontend in a small web view, so the dashboard stays complete without leaving the app.

## What isn't supported natively yet

Last updated 2026-10-11.

### Pages (open in the companion app)

- **Map**: the Map page in the drawer, and any other dashboard built by a generator the app doesn't have yet
  (custom "strategy" dashboards). The page offers an "Open in the Home Assistant app" button.
- **Calendar**: the Calendar page.
- **Media**: the media browser.
- **Settings**: everything under Settings (integrations, devices, entities, automations, scenes, scripts, areas,
  zones, repairs, updates, people, add-ons, system), and links into it. That includes:
  - an automation's trace ("View trace" in Activity);
  - the device, scenes and automations headings on the Overview;
  - the Repairs, Updates and Discovered devices cards. Upstream's Discovered devices card opens the add-integration
    dialog; here it opens the integrations page.
- **Profile**: your user profile and its settings.
- **Notifications**: Home Assistant's notifications list.
- **Developer tools**, and **custom pages** added by integrations or add-ons (such as Music Assistant).

### Natively supported pages

Overview, your own dashboards, the Lights, Climate, Security and Maintenance summaries, Energy, Activity (logbook),
History and To-do lists.

### Dashboard cards (shown by the web view inside the app)

Calendar, Clock, Distribution, Entity filter, History graph, Humidifier, Iframe (web page), Logbook, Map, Picture,
Picture elements, Picture glance, Plant status, Shopping list, Statistic, Statistics graph, Toggle group, and any
custom card.

### Entity details

- **"More details"**: the full details window opens in the companion app. That's where an entity's settings, its
  device, related items, and "add to" a dashboard or automation live.
- **Create zone** (on a person's map) opens the zones settings in the companion app; upstream opens the zone editor
  with the person's location filled in.
- **Cameras that only offer WebRTC** show their slower MJPEG stream instead.
- **Script fields** of the rarer kinds (areas, devices, colours, locations and others) are edited as text.
- **Light colours**: the colour picker has no eyedropper.

### Dashboards

- **Editing dashboards** isn't possible in the app yet: adding, moving and removing cards, card settings, and the
  code editor. This is on the roadmap as a fully native editor.
- **Toolbar buttons**: the dashboard toolbar has no Search, Assist or Edit buttons yet.

### To-do lists

- Adding items by voice (Assist).
- Items are reordered with up and down buttons; upstream drags them.

### History and Activity

- History charts zoom with a pinch or double tap. After zooming, every chart's time labels change to fit; upstream
  keeps the other charts' first label style.
- The History page's "Add current view as card" menu item is missing (it needs dashboard editing).

### Companion app features this app doesn't have

Phone sensors (location, battery…), push notifications and their actions, widgets, quick settings tiles, device
controls, Wear OS, Android Auto, NFC tags, and voice Assist from the phone.

### Sign-in and servers

- Client certificates (mTLS) (planned).
- Editing a server's name after adding it (planned).

Each server has a home address, used on your home network, and another used elsewhere, or Home Assistant Cloud, as in
the companion app (Settings > the server's cog). At sign-in Haste fills them in from the server's own network settings
and Home Assistant Cloud, and asks which network is home when they differ. Telling home Wi-Fi apart needs location
access, as Android treats Wi-Fi names as location; Haste asks for it only while open (the companion app also asks
for background location), and only when you add a home Wi-Fi network.

Haste signs in as its own client, `https://jeremy8883.github.io/haste/` (a page in the
[jeremy8883/haste](https://github.com/jeremy8883/haste) repository): that's the name Home Assistant shows on its
sign-in page and in your profile's list of signed-in apps. Never change it: Home Assistant refreshes a session only for
the client it was issued to.

Servers behind a sign-in page of their own (Cloudflare Access, Authelia and similar) are supported: the app opens
the server's sign-in page when it finds one, and "Sign in with the browser" opens it on any server.
