# Bitwig APC64 Split

A customizable **Bitwig Studio Controller Extension** for the **Akai APC64**, forked from Bitwig's official open-source [bitwig-extensions](https://github.com/bitwig/bitwig-extensions) (`com.bitwig.extensions.controllers.akai.apc64`).

Installs cleanly alongside Bitwig's stock Akai APC64 extension using its own extension UUID (`Akai → APC64 Split`) without modifying or breaking the stock mapping.

## Features (v1.2)

- **Configurable Split Grid (`0` to `8` Bottom Control Rows):**
  - Splits the 8×8 RGB pad grid into a top `(8 − N) × 8` non-linear Clip Launcher and `N` bottom rows of Bitwig Remote Controls (`Page 1..N`, 8 controls per row).
  - **Control Scope:** Choose between **Global (Project)** Remote Controls Pages (works across all tracks, even when groups are folded) or **By Track (Selected)** Remote Controls Pages.
  - **Per-Row Customization (`Split Row 1`–`Split Row 8`):**
    - **Behavior:** `Switch (Toggle)`, `Trigger (Momentary)` *(Shift + Pad latches)*, or `Pressure (Poly-AT)` *(continuous Polyphonic Aftertouch `0..1` while squeezing)*.
    - **LED Mode:** `Normal (Lit = On)` or `Inverted (Lit = Off)` *(ideal for Mute toggles where Lit = Playing)*.
    - **Row Color:** `Pink`, `Violet`, `Amber`, `Cyan`, `Green`, `Blue`, `Red`, `White`.
- **4L / 4R Split Touchstrips (in Device Mode):**
  - Left 4 touchstrips control **Selected Track** (or **Device**) Remote Controls 1–4 (lit in track color).
  - Right 4 touchstrips control **Global Project** Remote Controls 1–4 on a configurable Project page (default **`Page 5`** so it never collides with bottom pad Pages 1–4; lit in white).
  - Configurable **Startup Touchstrip Mode** (`Device` default, `Volume`, `Pan`, `Sends`, `Channel`).
- **Tap Playing Clip to Stop:**
  - Optional toggle (`On` by default) so tapping a playing or queued clip in the Clip Launcher triggers `track.stop()`.

## Build & Install

Requires **JDK 21+** and **Maven**:

```bash
mvn package -DskipTests
cp target/bitwig-extensions-1-SNAPSHOT.jar "$HOME/Bitwig Studio/Extensions/APC64-Split.bwextension"
```

In Bitwig Studio:
1. Open **Settings → Controllers**.
2. Disable the stock `Akai APC64` controller (to free the MIDI ports).
3. Add **Akai → APC64 Split** and assign `APC64 DAW` + `APC64 Notes`.
4. Map your bottom pad rows via **Project Remote Controls** (Pages 1–4) and your right 4 touchstrips via **Project Remote Controls Page 5**.

## Credits & License

Forked from [bitwig/bitwig-extensions](https://github.com/bitwig/bitwig-extensions) (MIT License).
