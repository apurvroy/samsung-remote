# Samsung Remote: Wi-Fi and IR TV remote for Android

A Samsung TV remote for Android phones. Buttons go to the TV **over Wi-Fi** through the TV's own
network API, so no IR blaster is needed. If the phone has an IR blaster, it's used as a backup
(through `ConsumerIrManager.transmit()`) when Wi-Fi isn't connected, and to turn on a TV that's off.

## How buttons reach the TV

| Situation | What the app does |
|---|---|
| TV connected over Wi-Fi | Sends the button as a Samsung remote key (`KEY_VOLUP`, `KEY_HOME`, …) over the TV's WebSocket. |
| Wi-Fi not connected, phone has IR | Sends the button over IR (Samsung32), and tries to reconnect Wi-Fi in the background. |
| Wi-Fi not connected, no IR | Reconnects to the remembered TV, then sends over Wi-Fi. |
| **Power** while the TV is on | `KEY_POWER` over Wi-Fi, which turns it off. |
| **Power** while the TV is off or in standby, phone has IR | IR, plus a **Wake-on-LAN** packet to the TV's MAC address. |
| **Power** while the TV is in standby but still connected, no IR | `KEY_POWER` over Wi-Fi first, then Wake-on-LAN. |
| **Power** while the TV is off, no IR | Wake-on-LAN, then the app retries the TV's address for about 30 seconds until it has started. |

The top of the screen shows the TV's name and the current route: **Wi-Fi** with the TV's address,
**IR**, or the connection step in progress. Tap it to see the TV, search again, enter an IP
address, or forget the TV.

### Phones without an IR blaster

The whole remote works over Wi-Fi, so no IR blaster is needed. Until a TV is connected, such a
phone shows a **Connect to your TV** card with a **Find my TV** button, floating over the
dimmed main control area.
When the phone itself is the Wi-Fi hotspot the TV uses, the TV is found on the hotspot's network.

### Controls

* One main control area that switches between **Keys** (D-pad) and **Touch** (swipe to move,
  tap for OK; a long swipe moves several steps). It grows with the screen, so a tall phone has no
  empty band above it.
* A **keyboard** key next to the switch opens the phone's number keyboard, with nothing else on
  screen. Each digit goes to the TV as a number key as it is typed, and Enter presses OK.
* The volume and channel rockers, with **Back, Home, Mute** and **Play/Pause** between them.
  Play/Pause is one key: the TV has separate play and pause keys and doesn't report which
  applies, so presses alternate, starting with pause.
* The phone's own **volume keys** change the TV's volume while the remote can reach the TV.

### Connecting automatically

No IP address is needed. At start, when the app comes back to the foreground, and after an IR
fallback, `TvAutoConnector`:

1. Reconnects to the remembered TV's last address.
2. If that fails, scans the phone's Wi-Fi network (the /24 around the phone's own IP) for
   Samsung TVs by asking each address for `http://<ip>:8001/api/v2/`. The scan takes a few seconds.
   An SSDP search (`UdpSsdpSearch`) runs at the same time and adds TVs that answer from outside
   that /24, which happens on large home and office networks.
3. Picks the remembered TV by its **id or MAC address**, so a new IP address from the router is
   handled without pairing again. On first run, if there's exactly one TV, it connects to it. If
   there are several, the app asks which one.

The first time, the TV shows **Allow / Deny**. Press Allow. The TV's access token is saved, so it
doesn't ask again. The secure connection (`wss://<tv>:8002`) pins the TV's certificate on first
use (`PinningTrustManager`). Older TVs without port 8002 use `ws://<tv>:8001`.

### Turning the TV on without IR

A TV that is off can't receive Wi-Fi commands. The app sends a Wake-on-LAN packet, which Samsung
TVs honour only when **Settings › General › Network › Expert Settings › Power On with Mobile** is
enabled. Many TVs do this only on a wired connection. On a phone with IR, IR turns the TV on
reliably.

The packet goes to the limited broadcast address, the Wi-Fi network's own broadcast address and
the TV's last IP address, on UDP ports 9 and 7, because routers differ in which one they pass on.
A TV in standby often keeps its Wi-Fi connection open; in that case the power key is sent over
Wi-Fi as well. Neither was tested on a real TV in this change.

### Typing on the TV

The keyboard sends numbers only (`KEY_0` … `KEY_9`). A full keyboard was built and removed.
What it showed, tested on a 2020 Samsung (`20_KANTS2_FHD`), is worth keeping:

* Letters can only go into a text box that uses the TV's own on-screen keyboard, such as the
  TV's Search. When such a box opens the TV sends `ms.remote.imeStart`, and text sent as
  `SendInputString` (the box's whole content, base64) is accepted: the TV enabled its Done key
  as soon as text arrived. `ms.remote.imeUpdate` and `ms.remote.imeEnd` follow the session.
* YouTube's search did not start a text session, which fits YouTube drawing its own keyboard.
  Whether the search page was really open could not be seen from the test machine.

Earlier versions of this README said this TV ignores text from phone apps. That was wrong: text
is ignored only when no text session is open.

### What was removed, and why

Voice search and the YouTube/Hotstar shortcuts were removed. The WebSocket app-launch message
(`ed.apps.launch`) is ignored by this TV and it never answers app-list requests. An empty `POST` to
`http://<tv>:8001/api/v2/applications/111299001912` did open YouTube when sent from a computer
on the same network; the in-app shortcut built on it was reported not to work and was removed
before that difference was looked into. Hotstar's app id isn't published.

### Debugging against a real TV

Debug builds log every message exchanged with the TV (access token removed) under the
`SamsungTv` tag, and include `DebugTvReceiver`, which sends any key from a computer:

```
adb logcat -s SamsungTv
adb shell am broadcast -n com.example.samsungremote/.DebugTvReceiver \
    -a com.example.samsungremote.DEBUG_TV --es key KEY_SEARCH
```

Neither is in release builds.

## Run it

1. Open the project in Android Studio (AGP 9.1, JDK 17+).
2. Plug in any Android phone and press *Run*, or run `./gradlew :app:installDebug`.
3. Make sure the phone and TV are on the same Wi-Fi. The app finds the TV; press **Allow** on
   the TV the first time. On a phone with an IR blaster, point the top of the phone at the TV to
   use IR when Wi-Fi isn't connected.

On an emulator the app runs but finds no TV, so it shows the **Connect to your TV** card.

## Tests

```
./gradlew :app:testDebugUnitTest
```

The 122 JVM unit tests cover:

* Samsung32 and NEC IR encoding, the command mappings, and every IR error path;
* the Samsung Wi-Fi client, run against a local fake TV built with OkHttp `MockWebServer`
  (pairing, tokens, rejection, key presses, dropped connections);
* network discovery (subnet ranges, a fake TV on localhost, an SSDP search against a local UDP
  responder, parsing a real 2020 TV's device description) and Wake-on-LAN packets and targets;
* auto-connect (first run, IP change, several TVs, typed address);
* `CommandRouter` (Wi-Fi first, IR fallback, power on and off, with and without IR);
* the ViewModel (including reconnecting after a wake-up and the phone's volume keys).

Fakes stand in for the IR hardware and the TV, so no device is needed.

## Architecture

```
RemoteScreen / ConnectionSheet (Compose)                        ui/
   ↓ RemoteActions
RemoteViewModel → RemoteUiState (wifi, search, messages)        ui/
   ├─ CommandRouter ── picks Wi-Fi, IR or Wake-on-LAN per press remote/
   └─ TvAutoConnector ── remembered TV → subnet scan → pick     network/
         │                                     │
   IR transport                           Wi-Fi transport
   RemoteRepository → IrRemoteController  WifiTvRemote → SamsungTvRemote (OkHttp WebSocket)
   → IrHardware → ConsumerIrManager (ir/) TvDiscovery → SamsungLanDiscovery (/api/v2/ scan + SSDP)
                                          WakeOnLan (UDP magic packet)
```

```
app/src/main/java/com/example/samsungremote/
├── MainActivity.kt, RemoteApplication.kt, AppContainer.kt   (manual DI)
├── ir/        IrSignal, IrHardware, ConsumerIrHardware, IrRemoteController
├── protocol/  IrProtocol, Samsung32Protocol, NecProtocol, PulseDistance, IrProtocolRegistry
├── profile/   TvProfile (IR codes + Wi-Fi key names + TvPlatform), RemoteCommand,
│              TvProfileRepository, catalog/ (Samsung, LG)
├── remote/    CommandRouter, RemoteRepository, RemoteResult / RemoteError
├── network/   WifiTvRemote, TvConnectionStore, TvDiscovery, Ipv4Subnet, AndroidLocalNetwork,
│              SsdpSearch, TvAutoConnector, WakeOnLan, samsung/ (SamsungTvRemote, SamsungLanDiscovery,
│              SamsungTvMessages, PinningTrustManager)
└── ui/        RemoteViewModel, RemoteScreen, ErrorMessages, CommandLabels,
               components/ (RemoteKey, D-pad, TouchPad, rockers, number pad, media keys,
               ConnectionSheet), theme/
```

The UI only calls ViewModel methods. `CommandRouter` is the only place that decides between Wi-Fi
and IR. Failures travel up as `RemoteError` values and are shown as localised messages.

To support another brand over Wi-Fi, add `wifiKeys` to its `TvProfile` and implement
`WifiTvRemote` and `TvDiscovery` for its platform (e.g. LG webOS).

## App icon

The launcher icon is generated from `icon.png` (a Samsung-style remote on a blue circle):

* an adaptive icon (white background, the remote as the foreground inside the safe zone);
* a monochrome layer for Android 13 themed icons (the remote outline with its buttons and D-pad cut out);
* square and round PNGs for Android 7;
* a 512 px `ic_launcher-playstore.png`.

All come in mdpi to xxxhdpi.

## Which phones support this?

Any Android 7+ phone controls a Samsung smart TV (2016 or later) over Wi-Fi. IR is an extra: it
works without Wi-Fi and turns on a TV that is off. For IR you need a phone with a **built-in IR
transmitter**, usually a small dark window on the top edge.

* **Current models that commonly have one:** Xiaomi, Redmi and POCO (most models), and many Honor,
  Huawei, Vivo, iQOO, Realme, Tecno, Infinix and TCL phones. Check the spec sheet for "IR blaster".
* **Older flagships:** Samsung Galaxy S4 to S6, Note 3 and 4; LG G2 to G5; HTC One M7 and M8;
  Huawei Mate and P series before about 2020.
* **No IR:** Pixel phones, iPhones, and Samsung phones since the Galaxy S7.

The manifest also declares `ACCESS_LOCAL_NETWORK`. Android 17 requires it for apps that target
API 37; this app targets 36, so `MainActivity` only asks for it once `targetSdk` is raised.

The app detects IR at runtime with `hasIrEmitter()`. The manifest declares
`android.hardware.consumerir` with `required="false"`, so the app can be installed on any phone.

## Limitations of ConsumerIrManager

* **Transmit only.** You can't receive or "learn" codes from an existing remote.
* **transmit() blocks** until the whole burst is sent (roughly 55 to 70 ms per frame). The app runs it on
  `Dispatchers.IO` behind a mutex, so rapid taps never overlap.
* **Two seconds maximum** per pattern. Longer patterns throw `IllegalArgumentException`, so the
  app checks this before calling transmit().
* **Carrier ranges are often unreported.** `getCarrierFrequencies()` may return `null` on some
  devices. The app only rejects a frequency when ranges *are* reported and none of them match.
* **Needs `TRANSMIT_IR`.** This is a normal permission, granted at install. There is no runtime
  prompt.
* **Timing accuracy depends on the device.** Each vendor's IR HAL has its own jitter and minimum
  pulse length. Very old Samsung firmware (before Android 4.4.3) read patterns as pulse counts
  instead of microseconds. `minSdk 24` avoids that problem.
* **Line of sight** is required, and range is usually shorter than a real remote's.

## How IR carrier frequency and timing patterns work

An IR LED doesn't just switch on and off. During each "on" period (a **mark**) it flashes at a
**carrier frequency**, typically 36 to 40 kHz (38 kHz for Samsung and NEC). The TV's receiver is tuned to that
frequency, which lets it ignore sunlight and lamps. During an "off" period (a **space**) the LED is
dark.

`transmit(frequency, pattern)` takes that frequency plus an `IntArray` of alternating
mark/space durations in **microseconds**, always starting with a mark.

Samsung32 encodes data in the length of the spaces:

| Part | Mark | Space |
|---|---|---|
| Leader | 4500 µs | 4500 µs |
| Bit 0 | 560 µs | 560 µs |
| Bit 1 | 560 µs | 1690 µs |
| Stop | 560 µs | — |

A frame sends 32 bits, least significant bit first: `address, address, command, ~command`.
Samsung TVs use address 0x07. Power is command 0x02, written `0xE0E040BF` in IR databases, which
`Samsung32Protocol.codeFromMsbFirstHex()` decodes. While a key is held, the full frame is sent again.

NEC (used by LG) works the same way but with different timing:

| Part | Mark | Space |
|---|---|---|
| Leader | 9000 µs | 4500 µs |
| Bit 0 | 562 µs | 562 µs |
| Bit 1 | 562 µs | 1687 µs |
| Stop | 562 µs | — |
| Repeat frame (key held) | 9000 µs | 2250 µs, then a 562 µs mark |

A frame sends 32 bits, least significant bit first: `address, ~address, command, ~command`.
If the address is above 0xFF (extended NEC), both address bytes carry it instead of the inverse.
For LG Power (address 0x04, command 0x08), the pattern is
`[9000, 4500, 562, 562, 562, 562, 562, 1687, …, 562]`. It has 67 entries and lasts 68 030 µs.

IR databases (LIRC, IRremote, forums) usually write NEC codes as MSB-first hex, for example
`0x20DF10EF`. `NecProtocol.codeFromMsbFirstHex()` converts those to `IrCode(address, command)`.

## Adding another TV manufacturer (same protocol)

1. Create `profile/catalog/<Brand>TvProfiles.kt`:
   ```kotlin
   object SomeBrandTvProfiles {
       val tv = TvProfile(
           id = "somebrand-nec",
           manufacturer = "SomeBrand",
           protocol = IrProtocolType.NEC,
           carrierFrequencyHz = 38_000,
           commands = mapOf(
               RemoteCommand.POWER to NecProtocol.codeFromMsbFirstHex(0x00FF00FF),
               // ...
           ),
       )
   }
   ```
2. Add it to the list in `BuiltInTvProfileRepository`. The first entry is used by default.
   The app has no brand picker right now; `RemoteViewModel.onProfileSelected()` is ready for one.
3. Add a test like `TvProfileTest` that checks the mapping against the published codes.

Buttons you leave out of `commands` show an "isn't available for this TV" message.

To load profiles from JSON, a database or a server, implement `TvProfileRepository` and pass it in
`AppContainer`.

## Adding another IR protocol (e.g. Sony SIRC, RC5)

1. Add a value to `IrProtocolType`.
2. Implement `IrProtocol` in `protocol/`: `encode(code, carrierHz)` returns an `IrSignal`
   containing the microsecond mark/space pattern. Throw `IrEncodingException` for codes the
   protocol can't represent.
3. Register the protocol in `IrProtocolRegistry`'s default list.
4. Write JVM tests for the exact pattern, like `NecProtocolTest`.

`Samsung32Protocol` is a small worked example. Sony SIRC uses pulse-width marks at 40 kHz,
and RC5 uses Manchester coding at 36 kHz.
Neither the UI nor the ViewModel needs any change.
