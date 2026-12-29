# Torch Dimmer

Flashlight widgets with brightness steps (todo sbnv, 2026-12-08). Plain Kotlin, no dependencies,
minSdk 29. Package `net.you.torchdimmer`.

![widgets on the emulator](docs/emulator-widgets.png)

## Widgets
- **1x1 "Torch: tap to brighten"**: tap = on at the dimmest step. Each tap within 5 s of the last =
  one step brighter. A tap at full brightness, or after a pause of more than 5 s, = off.
  Dots under the icon show the step; the tile gets more yellow as it gets brighter.
- **4x1 "Torch: brightness buttons"**: OFF plus one button per step, labelled in percent of full.
  The current one is lit. Resizable down to 2 cells wide.
- The app screen shows what the phone's torch supports and has "Add ... widget" buttons
  (pins the widget straight onto the home screen; Nova supports this).

## How brightness works
Android 13+ `CameraManager.turnOnTorchWithStrengthLevel`; the phone reports how many levels it has
(`FLASH_INFO_STRENGTH_MAXIMUM_LEVEL`). The app uses up to 6 steps spaced geometrically from 1 to
max (eyes see brightness roughly logarithmically), e.g. 10 levels -> 1, 2, 3, 4, 6, 10. A phone with
only on/off gets a plain toggle. No permissions needed.

## Color temperature
No Android phone lets apps set the flashlight's color temperature: the camera API has a strength
level and nothing else for the torch. Some phones have dual-tone (warm + cool) flash LEDs, but
only the camera's own processing mixes them when taking photos; the flashlight is a fixed color.
The only warm-light option on a phone is the screen.

## Decisions (made without asking, per the MVP rule; easy to change)
- 5 s tap window and up to 6 steps: `Steps.kt` (`TAP_WINDOW_MS`, `MAX_STEPS`).
- Slider: Android home-screen widgets can't host a real slider (RemoteViews has no SeekBar),
  so the big widget uses step buttons, which the task also suggested.
- Known gap: if the torch is switched off elsewhere (quick settings), the widgets show the old state
  until the next tap. The tap itself reads the real torch state first, so it still does the right thing.
- Emulator quirk handled in `Torch.set`: its HAL changes the level without turning the torch on, so
  after the brightness call the app checks and, only if still off, switches it on. Real phones turn on
  with the brightness call alone, so there's no bright flash first.

## Build / install
```
./gradlew testDebugUnitTest assembleDebug --offline
~/.claude/skills/connect-phone/phone install app/build/outputs/apk/debug/app-debug.apk
```
Real Pixel 8 (Android 17), 2026-12-14: installed; camera service reports torch
`strengthMaximumLevel` 45, default 21 (`FLASH_INFO_STRENGTH_DEFAULT_LEVEL`, what a plain torch-on uses). So the steps
are 1, 2, 5, 10, 21, 45: step 5 matches the default flashlight and step 6 is about twice that level.
Widgets not yet tried on the real phone (it was face-down on the charger; todo re-check queued).

Tested 2026-12-08 on the AlexPixel8 emulator (Android 16, emulated torch with 10 levels): full
1x1 cycle 1-2-3-4-6-10-off, pause tap = off, 4x1 buttons, both widgets stay in sync.
