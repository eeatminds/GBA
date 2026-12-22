# GBA/GBC Emulator

GBA/GBC Emulator is a free, open-source retro game emulator for Android with online play.
It is based on [Lemuroid](https://github.com/Swordfish90/Lemuroid) by Filippo Scognamiglio
and uses [libretro](https://www.libretro.com/) cores.

## What's new in GBA/GBC Emulator

- **Online "Play together" rooms**: 2 to 4 players play one multiplayer game over the internet
  (NES, SNES, Mega Drive/Genesis, Master System, Game Gear, Sega CD, PC Engine, Atari 2600/7800,
  PlayStation, N64 and arcade). Every phone runs the game in lockstep, inputs are exchanged each
  frame, and the host resends its game state if players drift apart.
- **Online "Trade & battle" rooms**: link Game Boy Advance games over the internet, as with a link
  cable or wireless adapter, using the [gpSP](https://github.com/libretro/gpsp) core's network link.
- Public rooms, private rooms with a 6-letter code, invite links and room reports.
- A small room server (`server/`) you can host for free.
- **Console-style touch controls for every console** (from version 9, 1.0.4): the
  outlined, light-up keys of the Game Boy pad now drawn for PSP, PlayStation, N64, SNES, NES,
  Genesis/Mega Drive (3 and 6 buttons), Master System, Game Gear, PC Engine, Neo Geo Pocket,
  Lynx, WonderSwan, Atari 2600/7800, arcade (4 and 6 buttons) and DOS.
  - Each console shows the keys its own controller has, where that controller has them
    (PlayStation triangle, circle, cross and square; N64 C keys; Genesis A B C / X Y Z).
  - One direction control everywhere, the D-pad. On PSP, PlayStation (DualShock), N64, arcade
    and DOS it also steers the analog stick, so no second stick is drawn.
  - Shoulder keys in the top corners, L2/R2 and other small keys right under them, Select and
    Start (or Coin, Mode, Run...) in the middle; D-pad low left and action keys low right, where
    thumbs rest, in portrait and landscape. Keys shrink to fit narrow and short screens.
  - Previews of every console in both orientations: [`docs/previews/consoles`](docs/previews/consoles).
- **Room speed** (from version 10, 1.0.5): the host picks 1×, 2× or 4× when creating a room and
  every player in the room runs at that speed, so all phones stay in step. Normal fast forward
  stays off online. Rooms show their speed (for example "2× speed") in the room list.
  - Faster speeds are offered for 2D consoles (Game Boy, GBA, NES, SNES, Genesis, arcade...);
    heavier ones (PlayStation, N64, PSP, DS, 3DS) stay at normal speed online.
  - Older room servers ignore the speed and everyone plays at normal speed.
- **Speed slider**: fast forward in the game menu is now a purple slider (1×, 2×, 4×); in an online room
  the same slider shows the room speed, set by the host.
  Preview: [`docs/previews/speed-slider.png`](docs/previews/speed-slider.png).
- **Link fix** (version 10): pressing Home during a GBA link (for example on a trade screen) no
  longer leaves both phones on a black screen; the other player's game goes on.

## Building

```bash
git submodule update --init --depth 1
```

```bash
./gradlew :lemuroid-app:assemblePlayBundleDebug
```

Add `-Papp.abiFilters=arm64-v8a` for a smaller APK that runs on most phones. See
`docs/PUBLISHING.md` for release builds and the Play Store, and `server/README.md` for the room server.

## Tests

```bash
libretrodroid/src/test/cpp/run_tests.sh
```

```bash
cd server && npm test
```

### Supported Systems:
- Atari 2600 (A26) ([stella](https://docs.libretro.com/library/stella/))
- Atari 7800 (A78) ([prosystem](https://docs.libretro.com/library/prosystem/))
- Atari Lynx (Lynx) ([handy](https://docs.libretro.com/library/handy/))
- Nintendo (NES) ([fceumm](https://docs.libretro.com/library/fceumm/))
- Super Nintendo (SNES) ([snes9x](https://docs.libretro.com/library/snes9x/))
- Game Boy (GB) ([gambatte](https://docs.libretro.com/library/gambatte/))
- Game Boy Color (GBC) ([gambatte](https://docs.libretro.com/library/gambatte/))
- Game Boy Advance (GBA) ([mgba](https://docs.libretro.com/library/mgba/))
- Sega Genesis (aka Megadrive) ([genesis_plus_gx](https://docs.libretro.com/library/genesis_plus_gx/))
- Sega CD (aka Mega CD) ([genesis_plus_gx](https://docs.libretro.com/library/genesis_plus_gx/))
- Sega Master System (SMS) ([genesis_plus_gx](https://docs.libretro.com/library/genesis_plus_gx/))
- Sega Game Gear (GG) ([genesis_plus_gx](https://docs.libretro.com/library/genesis_plus_gx/))
- Nintendo 64 (N64) ([mupen64plus](https://docs.libretro.com/library/mupen64plus/))
- PlayStation (PSX) ([PCSX-ReARMed](https://docs.libretro.com/library/pcsx_rearmed/))
- PlayStation Portable (PSP) ([ppsspp](https://docs.libretro.com/library/ppsspp/))
- FinalBurn Neo (Arcade) ([fbneo](https://github.com/libretro/FBNeo/))
- Nintendo DS (NDS) ([desmume](https://docs.libretro.com/library/desmume/)/[MelonDS](https://docs.libretro.com/library/melonds/))
- NEC PC Engine (PCE) ([beetle_pce_fast](https://docs.libretro.com/library/beetle_pce_fast/))
- Neo Geo Pocket (NGP) ([mednafen_ngp](https://docs.libretro.com/library/beetle_neopop/))
- Neo Geo Pocket Color (NGC) ([mednafen_ngp](https://docs.libretro.com/library/beetle_neopop/))
- WonderSwan (WS) ([beetle_cygne](https://docs.libretro.com/library/beetle_cygne/))
- WonderSwan Color (WSC) ([beetle_cygne](https://docs.libretro.com/library/beetle_cygne/))
- Nintendo 3DS (3DS) ([citra](https://docs.libretro.com/library/citra/))

## Credits and license

GBA/GBC Emulator is licensed under the GNU General Public License v3.0 (see `COPYING`).

- [Lemuroid](https://github.com/Swordfish90/Lemuroid), Copyright (C) Filippo Scognamiglio and contributors, GPL-3.0
- [LibretroDroid](https://github.com/Swordfish90/LibretroDroid), Copyright (C) Filippo Scognamiglio, GPL-3.0
  (vendored in `libretrodroid/` with added netpacket and netplay support)
- [LemuroidCores](https://github.com/Swordfish90/LemuroidCores) and the libretro cores listed above, under their own licenses
- [gpSP](https://github.com/libretro/gpsp), GPL-2.0-or-later (see `extra-cores/README.md`)
- [Oboe](https://github.com/google/oboe), Apache-2.0, and [libretro-common](https://github.com/libretro/libretro-common), MIT

GBA/GBC Emulator does not include any games or BIOS files.
