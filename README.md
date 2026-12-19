# Bitwig APC64 Split

A customizable **Bitwig Studio Controller Extension** for the **Akai APC64**, forked from Bitwig's official open-source [bitwig-extensions](https://github.com/bitwig/bitwig-extensions) (`com.bitwig.extensions.controllers.akai.apc64`).

It installs alongside Bitwig's stock Akai APC64 extension under its own UUID (`Akai → APC64 Split`), leaving the stock mapping completely untouched.

> **Platform Note:** Currently tested only on **Linux** (Bitwig Studio 6.x). Because this is a pure Java Bitwig extension with no native dependencies, it should also work on macOS and Windows, though those platforms have not been tested yet.

---

## Differentiating Features (vs. Stock Bitwig APC64)

| Area | Stock Bitwig APC64 | **APC64 Split (v1.3)** |
| :--- | :--- | :--- |
| **8×8 Pad Grid** | Fixed 8×8 Clip Launcher | **Configurable Split Grid (`0`–`8` bottom rows):** Top `(8 − N) × 8` rows stay a non-linear Clip Launcher; bottom `N` rows become dedicated **Bitwig Remote Controls** (`Pages 1..N`, 8 pads per row). |
| **Per-Project Settings & Hardware Toggle** | Global settings only | Split Grid, Row 1–8 settings, and 4L/4R Touchstrip split are saved **per `.bwproject`** in Bitwig's **Studio I/O** panel (with dynamic show/hide and a live `Grid Map` summary). New projects default to stock 8×8 mode. Press **`Shift + Clear`** (or use the APC64 **OLED encoder menu**) to toggle Split Grid on/off instantaneously. |
| **Control Scope** | N/A | **Global (Project)** Remote Controls Pages (works across all tracks, even when groups are folded) or **By Track (Selected)** Remote Controls Pages. |
| **Per-Row Pad Behavior** | Clip launch only | Individually configurable for active rows (`Row 1`–`Row 8`): **Switch (Toggle)**, **Trigger (Momentary)** *(Shift + Pad latches)*, or **Pressure (Poly-AT)** *(continuous `0..1` via Polyphonic Aftertouch while squeezing)*. |
| **Per-Row LED Inversion & Color** | Clip/track colors only | **Normal (`Lit = On`)** or **Inverted (`Lit = Off`, e.g. Mute toggles where Lit = Playing)**, plus 10 selectable colors per row (`Pink`, `Violet`, `Amber`, `Orange`, `Yellow`, `Green`, `Cyan`, `Blue`, `Red`, `White`). Unmapped slots stay off. |
| **Touchstrip Split (`4L / 4R`)** | All 8 strips share one mode | Optional **4 Left / 4 Right split in Device mode**: Left 4 strips control **Selected Track** (or **Device**) Remote Controls 1–4 (track color); Right 4 strips control **Global Project** Remote Controls 1–4 on a configurable Project page (default **`Page 5`** to avoid colliding with bottom pad Pages 1–4; white LEDs). |
| **Startup Touchstrip Mode** | Always starts in `Volume` | Configurable startup mode: **`Device`** *(default)*, `Volume`, `Pan`, `Sends`, or `Channel`. |
| **Tap Playing Clip to Stop** | Re-launches playing clip | Configurable toggle (**On** by default): tapping a playing or queued clip triggers `track.stop()`. |

---

## Build Instructions

### Prerequisites
- **Java Development Kit (JDK) 21+**
- **Apache Maven 3.8+**

On **Arch Linux**:
```bash
sudo pacman -S jdk21-openjdk maven
```

On **Debian / Ubuntu**:
```bash
sudo apt install openjdk-21-jdk maven
```

On **macOS** (Homebrew):
```bash
brew install openjdk@21 maven
```

### Compile the `.bwextension`
```bash
git clone https://github.com/Gimmeapill/bitwig-apc64-split.git
cd bitwig-apc64-split
mvn package -DskipTests
```

This produces `target/bitwig-extensions-1-SNAPSHOT.jar` containing **only** the `APC64 Split` extension registration (`META-INF/services/com.bitwig.extension.ExtensionDefinition`).

### Install into Bitwig Studio
Copy the built JAR as `APC64-Split.bwextension` into your Bitwig Studio `Extensions` folder:

- **Linux:**
  ```bash
  cp target/bitwig-extensions-1-SNAPSHOT.jar "$HOME/Bitwig Studio/Extensions/APC64-Split.bwextension"
  ```
- **macOS:**
  ```bash
  cp target/bitwig-extensions-1-SNAPSHOT.jar "$HOME/Documents/Bitwig Studio/Extensions/APC64-Split.bwextension"
  ```
- **Windows (PowerShell):**
  ```powershell
  Copy-Item target\bitwig-extensions-1-SNAPSHOT.jar "$env:USERPROFILE\Documents\Bitwig Studio\Extensions\APC64-Split.bwextension"
  ```

---

## Setup in Bitwig Studio

1. Restart Bitwig Studio after copying `APC64-Split.bwextension`.
2. Open **Settings → Controllers**.
3. **Disable** the stock `Akai APC64` controller (toggle power off so the MIDI ports are free; no need to delete it).
4. Click **Add Controller → Akai → APC64 Split** and assign `APC64 DAW` and `APC64 Notes`.
5. Configure your global preferences in **Settings → Controllers → APC64 Split**:
   - **Grid Layout:** `Orientation determined by`
   - **Shift Button:** `Use as ALT trigger modifier`
   - **Clip Launcher:** `Tap playing clip to stop`
   - **Touchstrips:** `Startup mode` (`Device` default)
6. Configure per-project split settings in Bitwig's right-hand **Studio I/O → APC64 Split** panel (saved inside each `.bwproject`):
   - **Split Grid:** Toggle `Enable Split Grid` (or press **`Shift + Clear`** on the APC64), choose `Bottom control rows` (`0`–`8`, default `4`) and `Control scope` (`Global (Project)` or `By Track (Selected)`). Only active rows are shown, with a live `Grid Map` summary.
   - **Row 1–8:** Set `Row N — Behavior`, `Row N — LED`, and `Row N — Color` per active row.
   - **Touchstrips:** Set `4L / 4R split (in Device mode)` and `Right 4 Global Project page` (default `Page 5`).
7. Map your controls using Bitwig's native **Remote Controls** panel (not raw MIDI learn):
   - Open **Project Remote Controls** (for Global scope) or **Track Remote Controls** (for By Track scope).
   - Create pages matching your active bottom rows (`Pages 1..N`) and map any Mute, FX Bypass, or parameter to the 8 slots per page.
   - Create **Page 5** (slots 1–4) in **Project Remote Controls** for the Right 4 global touchstrips.

---

## Credits & License

Forked from [bitwig/bitwig-extensions](https://github.com/bitwig/bitwig-extensions) (MIT License).
