# Delver Diorama: notes for whoever works on it

A code mod for **Delver 1.08** (Java 8, libGDX 1.9.9, Steam app 249630) that shows the game from above. Workshop item 3854631296, public.
Read `README.md` first, and the part of `docs/HOW-IT-WORKS.md` ("How it works") about a class before changing that class.

## The parts

| | |
|---|---|
| `java-src/delver2d/` | The source. `Main` runs once a frame, before the game's own turn, and calls the rest; `World` (the largest) draws what the view adds. |
| `java-src/delver2d/Dev.java` | A test server on 127.0.0.1, only with `DELVER2D_DEV=1`. Its requests are listed at its top. Never shipped. |
| `mod/DelverDiorama/` | The mod as the game loads it. **Its `java/` folder is build output that is committed**: build after a change to the source, and commit both. |
| `lib/modtools.jar` | The Mod Tools classes `SettingsWindow` is compiled against, from `delver-mod-loader` (`tools\build.ps1 -ApiTo`). Never shipped. |
| `tools/`, `workshop/` | Build, test copy, package and upload; the Workshop page. |

## Working on it

```powershell
.\tools\build-java.ps1
.\tools\devgame.ps1 -Dir <folder> -Setup      # makes a private copy of the game; the top of the script has the rest
.\tools\package-workshop.ps1
```

There are no unit tests. Run the private copy, and look at pictures of what you changed, from more than one corner and in more than one kind
of level.

## Rules

- Compile for Java 8 (`--release 8`): the game runs on its own Java 8.
- No game class is replaced, and the game's rules, collision data and saves must only ever see the level as it is. Whatever is hidden or
  moved for drawing is put back before the frame is over.
- Only `SettingsWindow` may name Mod Tools' classes: without the loader's Workshop item they are not there, and the mod must still run.
- Delver HD reads `TopCamera`'s `active`, `fx`, `fy` and `fh` by name: keep those names.
- Never change a player's real game, its saves or the Workshop folders. No `steam_appid.txt` in a copy. Stop only games you started.
- No game code or art in the repository. `doom-delver`'s `tools\setup-reference.ps1` makes a decompiled copy of the game to read, on your
  own PC.
- Upload to the Workshop only when the maintainer asks (`-Check` sends nothing).
- Pictures show no folder, user or account name.
- Plain words and British spelling, in what players read and in comments.
