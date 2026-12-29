> **AI Disclaimer.** I wanted to play the Xbox version of *Fight Night Round 3* on my AYN Thor and use the bottom screen to work the corner between rounds. I directed the project and tested it on my Thor. OpenAI’s Codex and Anthropic’s Claude Code helped write the port, launcher and touchscreen features.

---

# FightNight3OGX

**The original Xbox *Fight Night Round 3*, rebuilt to run natively on Android, with a second screen that works your corner.**

The broadcast stays on the top screen. The bottom screen is ringside: the clock, both fighters' health and stamina, every punch landed, where each boxer is getting hurt, the judges' cards, and the cutman's stool between rounds.

**[⬇ Download for Android](https://github.com/Oxide-Shift/FightNight3OGX/releases/latest)** · [Why not just emulate it?](#why-not-just-emulate-it) · [Getting started](#getting-started) · [What's new](#whats-new-in-alpha-849)

<p align="center"><img src="docs/screenshots/fight-hud.jpg" width="680" alt="Gatti and Ward trading in round one at Aragon with 23 seconds left, captured on an AYN Thor. The lower screen shows a centered 0:23 | R1 timekeeper with round tacks either side, both fighter cards with records, health and stamina, punch counts, and the top of the Damage this bout panel with both boxers in their guard."></p>

<p align="center"><sub>Round one at Aragon on an AYN Thor. Ward has landed 47 of 54.</sub></p>

> **Bring your own disc.** You need your own North American original Xbox *Fight Night Round 3* ISO. The app recompiles the game on your device; the APK and this repository contain no game code, fighters, arenas or EA Trax recordings. FightNight3OGX is an independent fan project, not affiliated with or endorsed by Electronic Arts.

## Why not just emulate it?

Because this isn't an emulator. FightNight3OGX translates the game's own Xbox code into native Android code on your device, then runs it directly, and builds a whole second screen around it.

- **Runs like a native game.** 60 FPS fights at up to 1080p with widescreen, VSync, sharpening, MSAA and filtering. On the AYN Thor, live rounds hold 60 FPS. The original fight timing is kept, so rounds last as long as they should.
- **Your corner on the second screen.** A live HUD during rounds, a between-rounds report with corner tips, a damage map that heats up where each boxer is being hurt, and the official scorecard round by round.
- **Take the cutman's stool.** Choose Manual at the bell and treat cuts and swelling by sweeping the touchscreen while you watch the boxer's face up top.
- **A lifetime Fight Record.** Every bout counted: knockouts, knockdowns, staggers, streaks, accuracy, your punch mix and a heat map of where your punches land.
- **The tale of the tape before every Play Now fight.** Records, reach and all eight ratings head to head, read straight from the game's roster.
- **100 achievements**, including the eight Xbox 360 career awards, with their own shelves and a medal that strikes in when you earn one.
- **EA Trax in the ring**, plus nine expanded tracks, with now-playing and music keys on the lower screen.
- **Remap any button**, bring your career over from hakuX and back, back it up automatically, and update from inside the app.
- **Made for your device.** The controls guide and the corner-select icon show your handheld, phone or tablet. It's fully tested on the AYN Thor.

## Work the corner

During a round the lower screen is your broadcast desk: a big centred clock with round tacks that light up for each round a fighter wins on the cards, both fighter cards, punches landed and thrown, and **Damage this bout**. Each boxer's eyes, nose, mouth, jaws and body heat from green to red as they take punishment, flash where a shot lands, and recover between rounds.

<p align="center"><img src="docs/screenshots/fighter-health-81.jpg" width="560" alt="The lower screen early in round three, 1:48 on the clock, captured on an AYN Thor. Gatti, blue corner, is at 59 percent health and 100 percent stamina; Ward, red corner, at 97 and 92. Punches landed over thrown: 35 of 56 and 141 of 157. Below, Damage this bout: two boxer silhouettes in a high guard with corner-coloured gloves; Gatti's face glows yellow around the eyes and mouth, Ward's is still green."></p>

Between rounds you get the next round, health, stamina, accuracy and up to two corner tips worked out from the numbers. Choose **Manual** at the bell to take the cutman's stool: pick a side, switch between cuts and swelling, and sweep across the touchscreen.

<p align="center"><img src="docs/screenshots/cutman-sweep-81.jpg" width="530" alt="Between rounds one and two at Aragon, captured on an AYN Thor. Upper screen: Gatti's face in close-up with damage readouts either side and the game's Select side, Cuts and Heal prompts. Lower screen: the Cutman pad at 0:08, a ringed sweep circle with Sweep to treat, Start anywhere, Lift to recenter, and Left side, Switch tool and Right side buttons."></p>

## Your Fight Record

**Career Central → Fight Record** keeps your lifetime record in two books, **Career** and **All bouts** (career plus Play Now). Up top: wins, losses, draws, knockouts, stoppages, streaks, knockdowns, haymakers, staggers and personal bests. Below: your accuracy against your opponents', your punch mix and where your punches land.

<p align="center"><img src="docs/screenshots/fight-record-82.jpg" width="860" alt="Fight Record captured on an AYN Thor with a sample record. Upper screen: Fight Record, 11-2-1 in 14 career bouts, with knockout wins, stoppages, rounds and streaks, then knockdowns, haymakers and opponents staggered. Lower screens: accuracy gauges at 48 percent for you and 32 for opponents with thrown, landed and taken tiles and a head and body split; and where you land, a head and torso heat map with left body most hit at 18 percent."></p>

<p align="center"><sub>Fight Record on both screens (captured on a Thor with a sample record).</sub></p>

## Set up the fight

In Play Now, the lower screen lights up the corner you take, puts the two highlighted boxers' tale of the tape side by side as you browse, and bills the fight like a poster for the venue you pick.

<p align="center"><img src="docs/screenshots/play-now-82.jpg" width="860" alt="Three Play Now lower screens captured on an AYN Thor. Choose your corner: blue and red halves with corner posts and ropes; the red half is lit and reads Player 1. Tale of the tape: Arturo Gatti, 39-7-0 with 30 knockouts, against Oscar De La Hoya, 37-4-0 with 29; height, reach, weight and knockout rate, then eight ratings as mirrored bars, dead even. Pick your ring: a Play Now tonight poster for Gatti versus Hoya, live from Windy City Boxing Gym, over a ring with rig lights."></p>

In your career, the scouting report shows the purse, any bonus objective and a tale of the tape against your next opponent. Training shows your ratings and what the drill could change, and the trophy case gives every trophy its own shape.

<p align="center"><img src="docs/screenshots/career-lower-81.jpg" width="820" alt="Four lower screens: a scouting report on Micky Ward with the purse and tale of the tape; Heavy Bag training with a forecast table and a radar of now versus potential; the trophy cabinet with fourteen differently shaped trophies; and Hire a Trainer, short by 700 dollars with a wallet versus fee gauge. Rendered on a PC from the app's own screens with sample data."></p>

## Chase 100 achievements and take EA Trax into the ring

**Achievements** in the main menu holds **100 illustrated awards worth 6,155 Fight Score** on seven shelves, including the eight Xbox 360 career awards with their original point values. *Second wind* pays 75 for getting knocked down twice and still winning; *Zero on the ledger* pays 125 for reaching 50 wins with no losses or draws.

**Music** lets the soundtrack carry into the ring (it fades down when the opening bell rings), adds nine **FN3 Expanded** tracks, and opens the original **EA Trax** playlist editor. The lower screen shows what's playing on a turning record with Back, Play/Pause and Next.

<p align="center"><img src="docs/screenshots/menus-top-81.jpg" width="860" alt="Achievements and Music menus on the upper screen. Achievements: category tabs with progress meters, an overall 35 percent ring, and award cards with gold rims for earned ones. Music: On during fights switched on, FN3 Expanded off, and EA Trax Open. Rendered on a PC from the app's own screens."></p>

## What's new in Alpha 84.9

- **A fix for career training that never ends.** After a training session (combo dummy, heavy bag, weights) some players got silence and never saw their results. We found a way for the game's sound to drop out for good, and training waits for the sound. That is fixed, and if the sound is ever lost this way, the game now brings it back by itself. If training still hangs for you, please use **Report a problem**.
- **Picture shape.** Fight Setup → **Settings** has two buttons, **Widescreen 16:9** and **Original 4:3**. New installs start with the one that fits the screen; your current choice is kept. In 4:3 the menus fill a 4:3 screen, while training and fights keep the bars above and below that the original game draws.
- **Artwork for your launcher.** Fight Night now has its own logo. A background, logo and icon are saved to **Pictures / FightNight3OGX** the first time you open the app, for use in launchers like Cocoon or ES-DE. **Save & sound** has a button that saves them again if they are gone. All of it is our own drawing.
- **Fewer questions.** If you answer **Later** when asked where to back up your career, Fight Setup now waits a week before asking again. You can still choose a folder under **Save & sound**.
- **Join our Discord** shows the address on devices without a browser.
- **Updating:** install over Alpha 84.8, then tap **Prepare game** once. It takes seconds; the game itself isn't rebuilt.

## Alpha 84.8

- **We have a Discord.** Get help, show off your knockouts and share ideas at [oxideshift.com/discord](https://oxideshift.com/discord). Fight Setup invites you once and keeps a **Join our Discord** link at the bottom.
- **Full surnames in Play Now.** The tale of the tape and fight poster now read "JONES JR" and "DE LA HOYA" instead of "JR" and "HOYA".
- **A clearer message for the wrong file.** If you pick the app's own APK or the project's source ZIP as the disc, Fight Setup now says so.
- **Driver list.** Mesa Turnip 26.3.1 is no longer offered: its author has withdrawn that file.
- **Updating:** install over Alpha 84.7. No **Prepare game** if you already did it for 84.7; the game stays as it is.

## Alpha 84.7

- **Choose your own GPU driver (Adreno devices).** Fight Setup → **Advanced graphics** → **GPU driver** can now use a driver other than the one your device came with. Tap **Download a driver** for a list of 32 community Turnip builds, with the ones made for your Adreno chip first, or add your own with **Choose driver ZIP**. Each download comes from its author's own GitHub release and is checked before use.
- **It's optional.** If the game already runs well, keep the device driver: a custom one may be no faster. It's there for devices whose own driver has problems. If a custom driver can't start the game, the device's driver takes over and Fight Setup tells you why. Devices with Mali, Xclipse or other GPUs can't use these drivers and won't see the setting.
- **Updating:** install over Alpha 84.6, then tap **Prepare game** once. It takes seconds; the game itself isn't rebuilt.

<details>
<summary>Earlier releases</summary>

**Alpha 84.6:** reports and the anonymous player count go to the project's new server. Alpha 84.5 and older will stop sending reports once the old server is switched off.

**Alpha 84.5:** an optional short note with Report a problem; more useful game log lines in reports; a one-time request to rate the port on Recompa.

**Alpha 84.4:** game sound that stops for good is restarted; Report a problem after a game that ended without a crash; player count every 5 minutes with device maker and model.

**Alpha 84.3:** a fix for a crash after a fight (the sound engine could remove a sound's fade timers twice).

**Alpha 84.2:** a new Fight Setup with real install and prepare progress; launcher animations (Off, 30, 60 or Full); Français for Fight Setup, and for the game's text with a European disc (experimental); a turn-your-device card for tall windows; one look for every dialog; language and low-memory context in reports.

**Alpha 84.1:** a fix for a crash during fights, most often when a boxer is staggered (the controller driver's background work now takes turns with the game, as on the Xbox).

**Alpha 84:** Vulkan 1.1 and 1.2 phones use a compatibility path; automatic Software fallback; European (PAL) discs, experimental; the FPS counter stays up; plain version names and an hourly update offer.

**Alpha 83:** 7z archives import directly; a clearer message for European discs; an anonymous player count (Fight Setup → Privacy).

**Alpha 82:** Fight Record; Play Now lower screens (corner, tale of the tape, fight poster); your device's art in the game; an animation pass across every screen; a heavy-bag loading screen; a crash guard for a controller-report crash.

**Alpha 81:** button remapping (81.5); damage by region on the lower screen; handheld art on the Options page (81.4); a fix for stutter that built up during fights (81.4); the crowd drawn on the GPU for steadier 60 FPS (81.3); transitions mirrored on both screens; redesigned career, Achievements and Music screens; music keys on the lower screen; faster 60 FPS menus.

**Alpha 80:** lower-screen timekeeper; between-rounds report with corner tips; clearer disc import messages; graphics driver resets return to Fight Setup; experimental Pipelined frames.

</details>

## Getting started

You need **64-bit ARM Android 11 or newer**, a controller (built-in or connected), and your own US (or, experimentally, European) disc image. The **AYN Thor** is the tested dual-screen handheld; on a single-screen device, menu prompts stay on the main display.

1. Install the APK from the [latest release](https://github.com/Oxide-Shift/FightNight3OGX/releases/latest).
2. Open **Fight Setup** and choose a career backup folder you can find again after a reinstall.
3. Tap **Choose Xbox ISO** and select your disc image. Keep Fight Setup open while the game is extracted and compiled, and tap **Prepare game** if it appears. If your file provider streams the ISO, allow about **11 GB free** on top of the image.
4. Pick your picture settings and tap **Enter the ring**. Later launches start straight away; **Check for updates** brings new releases.

Press **Android Back** in a game to open Fight Setup, then **Resume bout** or **End session**.

### Supported game

| Field | Tested copy |
| --- | --- |
| Game | Fight Night Round 3 |
| Platform | Original Xbox (not Xbox 360 or PS2) |
| Region | USA / NTSC-U, disc `EA13402A`, title ID `45410086`. Experimental: Europe / PAL, disc `EA13401E` (English/French) |
| Formats | Full-size Xbox disc image (7.29 GiB) or compact XISO (2.24 GiB), or a ZIP or 7z holding one of them |

SHA-256 of `default.xbe` inside the image: `cfaf2d2c1c338a6e4e7135466c8dcb80fdf7da63682e71cfecdcba65b3682064` (USA), `349ba807b93bd4ddef251b0129ef7970b5da1840ef794b4a2fa735e90c58394a` (Europe)

<details>
<summary>Disc formats, hashes and conversion</summary>

| Your copy | What to do |
| --- | --- |
| Full disc or compact XISO | Select the uncompressed `.iso`, `.xiso` or `.xiso.iso` directly. |
| ZIP or 7z archive | An archive holding a single ISO or XISO works directly. A 7z is unpacked on the device, which takes a few minutes for a full-size disc and needs free space for the whole ISO while it installs. Extract it on a computer first if it's password-protected or packed with BCJ2, PPMd or BZip2; the app tells you if so. |
| RAR archive | Extract it first, then select the ISO or XISO inside. |
| Compressed (`.cci`, `.cso`, `.chd`, `.zar`) or Games on Demand | Convert to a single uncompressed XISO first. |
| Split image (`.1.iso`, `.2.iso`, …) | Join the set with an Xbox image tool, then select the XISO. |
| Extracted game folder | Rebuild an XISO from the folder containing `default.xbe`. |

See [xemu's disc image guide](https://xemu.app/docs/disc-images/) and [XISO Studio's format guide](https://purelogiccode.github.io/XISOStudio/Usage-Guide.html) for conversions.

A full-size US disc is 7,825,162,240 bytes: CRC-32 `8f7ab94f`, MD5 `6fddb483d3de2723d088896919a5bb14`, SHA-1 `14ee949b26a77d071fc4776959e503b02f64114d`. XISO repacks vary in size and hash but contain the same 901 game files (combined SHA-256 `7c8ad7ead9c2dfd88d8d69fd3e1c066c2b80b53032294b4e64b6416208bbcefd`). The European PAL release (`EA13401E`) has its own executable; the app prepares it with a separate build of the game (experimental, tested on a PC only). It draws 576-line frames, which the app shows in the same 4:3 picture, and runs at the same speed and frame pacing as the US release. [Redump hashes](https://github.com/libretro/libretro-database/blob/master/metadat/redump/Microsoft%20-%20Xbox.dat) · [Original Xbox title database](https://mobcat.zip/XboxIDs/)

Fight Setup can restore a renamed dashboard title, edited disc-access or region flags, and trimmed padding in its own copy of the US executable, or use a verified original stored as `default.xbe_orig` or `default.xbe.bak`.

</details>

<details>
<summary>Troubleshooting</summary>

| What you see | What to do |
| --- | --- |
| Android refuses to install the APK | Use the complete release APK on 64-bit ARM Android 11 (API 30) or later. Updates need the same signature; export your save before switching between differently signed builds. |
| The disc can't be read | Choose a single supported image with Android's file picker. If your provider can't keep it available, copy it to local storage first. |
| **Wrong platform**, **Different game**, **Unrecognized disc revision** or **Unsupported container** | Check the edition and the `default.xbe` hash above (a whole-image hash differs across valid repacks). Convert RAR, compressed or split images to one ISO/XISO. **European (PAL) edition** means a genuine European disc that isn't the supported `EA13401E` executable (modified or a different pressing); use an unmodified `EA13401E` or a USA/Canada copy. **Copy details** shows the detected revision. |
| Preparation stops or Fight Setup closes | Reopen it and tap **Prepare game**; it reuses the extracted disc. Free storage or close large apps if needed. |
| Black screen or back to Fight Setup | Review the crash preview, note the last screen you saw, try Low quality at 480p, and send or copy the report. |
| The lower screen is missing | Play on the main display. Dual-screen layouts are tested on the AYN Thor only. |

**Crash and import reports** are only sent when you tap **Send**, and you see exactly what's in them first: app version, device model, Android and GPU details, the launcher and game language, the game's last milestone (or, if Android closed the app, what it was doing) and recent log lines with paths and anything like an email address removed. Your disc, filenames and saves never leave the device. **Copy details** copies the same report and **Skip** dismisses it.

**Anonymous player count.** So the project knows roughly how many people play, the app checks in with the project server every 5 minutes while it's open. Each check-in carries a random install ID made on first launch (not linked to your device, Google account or you), the app version, your Android version, the device type the app already shows art for (Thor, RP Duo, RP6, Odin, phone or tablet), your device's maker and model name as Android reports it (for example "AYN" and "AYN Thor"; from Alpha 84.4), the number of screens, the launcher language (English or French), and whether the game is running. Nothing else is sent: no name, account, location, disc or save data, and the server doesn't store IP addresses. For each ID it keeps those details and when it was first seen, last seen and last playing, and forgets IDs not seen for 180 days. From the same check-ins it adds up daily totals for everyone together (installs, players, play time and how many were playing at once); those totals contain no IDs and are kept. Turn it off in Fight Setup → **Privacy**. Reinstalling or clearing app data makes a new ID.

</details>

<details>
<summary>Controls, picture settings and saves</summary>

**Controls.** The loading-screen guide shows the control configuration you picked in the game's **Options → Controller**: in configurations 1–4, R2 blocks; in 5–6, R2 punches and the right stick blocks. What the D-pad does depends on it too (movement in configuration 1; clinch, taunt and illegal blow in configuration 3). To move a control to another button, open Fight Setup → **Controller buttons**, pick the Xbox control and press the button you want; the two swap, and **Reset to default buttons** puts everything back.

<p align="center"><img src="docs/screenshots/thor-controls.jpg" width="760" alt="Configuration 3 in the Thor loading guide. The face buttons throw hooks and straights, the right stick uses Total Punch Control, and R2 blocks."></p>

**Picture settings.** 30, 45 or 60 FPS targets, VSync, widescreen or the original 4:3 picture (new installs start with the one that fits the screen), resolution up to 1080p, and Low/Medium/High quality (sharpening, filtering, MSAA). **Advanced graphics** adds edge smoothing, an FPS counter and experimental Pipelined frames (smoother averages, one frame of extra delay, can make commentary choppy; off by default). On Adreno devices it can also use another GPU driver: under GPU driver, download one of 31 community Turnip builds, or choose your own AdrenoTools-style driver ZIP. If that driver can't start the game, the device's own driver takes over. No driver is included: each download comes from its author's own GitHub release and is checked before use. The builds are by [StevenMXZ](https://github.com/StevenMXZ/Adreno-Tools-Drivers), [K11MCH1](https://github.com/K11MCH1/AdrenoToolsDrivers), [MrPurple666](https://github.com/MrPurple666/purple-turnip), [The412Banner](https://github.com/The412Banner/Banners-Turnip), [whitebelyash](https://github.com/whitebelyash/AdrenoToolsDrivers) and [Weab-chan](https://github.com/Weab-chan/freedreno_turnip-CI), from the [Mesa](https://mesa3d.org) project's Turnip driver. 60 FPS is the ceiling because the game's round timer counts frames: doubling the rate made a three-minute round last 90 seconds.

**Saves.** Export your Fight Night save from hakuX as a ZIP and import it under **Save & sound → Import Xbox save**; **Export save** writes a ZIP hakuX can read. Backups are timestamped per Xbox profile in your chosen folder, and selecting the same folder on a fresh install restores your newest career.

</details>

[Development notes, build instructions and tool credits](docs/DEVELOPMENT.md) · [Achievement bell credit and license](third-party/BoxingBell.txt) · [7z decoder: XZ for Java (0BSD)](third-party/xz-java/NOTICE.md) · [Custom driver loader: libadrenotools (BSD-2-Clause)](third-party/libadrenotools/NOTICE.md)
