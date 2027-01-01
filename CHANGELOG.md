# Changelog

Everything a player can notice, newest first. Longer notes for each version are on the [Releases](https://github.com/Oxide-Shift/FightNight3OGX/releases) page.

## Unreleased

## Alpha 84.10 - 2027-01-01

### Improved
- A device that needs more than 30 seconds to prepare its graphics is no longer stopped while it is still working.
- If Vulkan can't start at all, Fight Setup switches to Software by itself.

### Fixed
- **Crashes in the career and other menus:** a few small pieces of the original game were missing from the prepared game.
- After a graphics driver reset, the next start draws in a simpler way, meant for Adreno 619 devices that stopped at the main menu. Not tested on one.

## Alpha 84.9 - 2026-12-29

### New
- **Picture shape:** Widescreen 16:9 or Original 4:3 in Fight Setup. New installs start with the one that fits the screen.
- **Artwork for your launcher:** our own background, logo and icon, saved to Pictures / FightNight3OGX.

### Improved
- After **Later**, the question about a backup folder waits a week.
- **Join our Discord** shows the address on devices without a browser.

### Fixed
- **Career training:** the game's sound could drop out for good, and training then never ended.

## Alpha 84.8 - 2026-12-29

### New
- **Discord:** an invitation, once, and a link at the bottom of Fight Setup.

### Improved
- A clearer message when the app's own APK or the source ZIP is picked as the disc.
- Mesa Turnip 26.3.1 is no longer in the driver list: its author withdrew it.

### Fixed
- **Play Now:** full surnames, such as "JONES JR" and "DE LA HOYA".

## Alpha 84.7 - 2026-12-24

### New
- **Custom GPU drivers (Adreno):** download a community Turnip build in the app or add your own ZIP. If one can't start the game, the device's driver takes over.

## Alpha 84.6 - 2026-12-21

### Improved
- Reports and the anonymous player count go to the project's new server.

## Alpha 84.5 - 2026-12-04

### New
- A short note of your own in **Report a problem**.
- One request to rate the port on Recompa, after a few hours of play.

### Improved
- More useful game log lines in reports.

## Alpha 84.4 - 2026-12-04

### New
- **Report a problem** after a game that ended without a crash.

### Improved
- The player count runs every 5 minutes and includes the device's maker and model.

### Fixed
- Game sound that Android stops taking is started again.

## Alpha 84.3 - 2026-11-30

### Fixed
- A crash after a fight, when a sound's fade timers were removed twice.

## Alpha 84.2 - 2026-11-29

### New
- **A new Fight Setup** with real install and prepare progress, and launcher animations (Off, 30, 60 or Full).
- **Français** for Fight Setup, and for the game's text with a European disc (experimental).
- A card that asks you to turn the device when the window is tall.

### Improved
- One look for every dialog, and safer controller focus.

## Alpha 84.1 - 2026-11-28

### Fixed
- A crash during fights, most often when a boxer is staggered.

## Alpha 84 - 2026-11-28

### New
- **Older phones:** a compatibility path for Vulkan 1.1 and 1.2, and an automatic Software fallback.
- **European (PAL) discs**, experimental.
- Plain version names and an hourly update offer.

### Fixed
- The FPS counter stays up.

## Earlier versions

**Alpha 83:** 7z archives import directly; a clearer message for European discs; an anonymous player count.

**Alpha 82:** Fight Record; Play Now lower screens; your device's art in the game; a crash guard for a controller-report crash.

**Alpha 81:** button remapping; damage by region on the lower screen; a fix for stutter that built up during fights; steadier 60 FPS; transitions on both screens; redesigned career, Achievements and Music screens.

**Alpha 80:** lower-screen timekeeper; between-rounds report with corner tips; clearer disc import messages; graphics driver resets return to Fight Setup.

Anything older is on the [Releases](https://github.com/Oxide-Shift/FightNight3OGX/releases) page.
