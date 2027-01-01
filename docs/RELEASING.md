# How a version is made

## Branches

| Branch | What it holds | Who changes it |
| --- | --- | --- |
| `main` | Exactly what players have. Every version has a tag, such as `v85.0.0`. | Only a finished release or hotfix is merged in. |
| `develop` | The next version, being put together. | Finished, tested pieces are merged in. |
| `feat/<name>`, `fix/<name>` | One piece of work each. | Whoever is working on it. Deleted after the merge. |
| `release/<version>` | The next version during its last days. | Fixes only, nothing new. |
| `hotfix/<version>` | An emergency fix, started from `main`. | Merged into `main` and `develop`. |

The public repository shows `main`. We keep `develop` and the branches for single pieces on our side until a version is finished, so please start pull requests from `main`. These rules start after Alpha 84.9.

## Before a piece is merged into `develop`

1. It does one thing, and its description says what a player will notice.
2. It builds, and the checks for the part it touches pass.
3. If it touches the game, sound, picture or controls, it has run on a real device, and the description names it. If it has not, the description says so.
4. It has a line under **Unreleased** in `CHANGELOG.md`.

## Version numbers

`MAJOR.MINOR.0`, shown to players as "Alpha 85" or "Alpha 85.1".

- **New features** get the next whole number: Alpha 84 to Alpha 85. About one a month at most, when it is ready.
- **Fixes only** raise the second number: Alpha 85 to Alpha 85.1. Fixes are collected; no near-daily updates.

Every build players receive has its own number, its own release on GitHub and its matching source. No two builds share a number.

## What justifies a hotfix

- The app or the game does not start for many players.
- Saves are lost or damaged.
- A crash that many players hit.
- A security or privacy problem.

Everything else waits for the next planned version.

## Making a release

1. **Freeze.** Start `release/<version>` from `develop`, a day ahead. From here only fixes go in.
2. **Test the exact file that will ship:** the test suite, the driver list, the check that no game files are inside, and an update from the previous version with saves compared before and after. If the game's runtime changed: Prepare game, a training session and a fight on a device.
3. **Play it.** The maintainer gets the final build to play before it goes out, sees the finished notes with the picture of the Discord post, and gives the go for exactly that build and those words.
4. **Write it down.** Move the **Unreleased** lines in `CHANGELOG.md` under the new version and date. Say what was not tested.
5. **Merge into `main` and tag it.** Merge back into `develop` too.
6. **Publish.** Check that the public source holds everything the build was made from, *before* the release and its tag are created. Then compare the public download with the tested file.
7. **Announce.** The Discord bot reads the release notes about 10 minutes after publishing and posts them by itself, so nobody posts by hand. Check that the post is there and right.
8. **Watch** reports for two days before starting anything big.

## Release notes

Three places use the same words: GitHub, the Discord post and the update message in Fight Setup. Start from the [template](RELEASE_NOTES_TEMPLATE.md) and keep its form:

- `##` and the headline first, 60 characters at most. Nothing stands above it.
- Then `### New`, `### Improved`, `### Fixed`: at least one of them, up to 6 bullets each, 160 characters a bullet. Leave out what is empty.
- `### Install` is always needed, 200 characters at most. Say whether **Prepare game** is needed.
- `### Known issues` if there are any, 250 characters at most. Say what was not tested.
- Then a line with `---`. Everything below it stays on GitHub.
- Above that line: no links, tables, pictures, em dashes or other headings.
- Start each bullet with **bold words that say the change by themselves**. Fight Setup shows only those, about the first ten. Bullets below the line do not start bold, or they would show up there too.

Every line is a change a player can notice, in plain words. Results name the device they were seen on.
