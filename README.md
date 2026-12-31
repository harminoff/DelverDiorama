# Delver Diorama

[Delver](https://store.steampowered.com/app/249630/Delver/) 1.08 as a top-down roguelike in 2.5D: the same game, dungeon, monsters and
saves, seen from above and from one corner, with the roof cut away. You walk with the keys along the screen and aim with a cursor, or
play with a controller. [On the Steam Workshop](https://steamcommunity.com/sharedfiles/filedetails/?id=3854631296).

![A pillared hall seen from above](workshop/screenshots/pillared-hall.png)

It changes none of the game's files or saves, and writes one small settings file of its own (`save/delver2d.txt`).

## Playing it

1. Subscribe to [Delver Diorama](https://steamcommunity.com/sharedfiles/filedetails/?id=3854631296) and to
   [Harminoff's Mod Loader](https://steamcommunity.com/sharedfiles/filedetails/?id=3863781492) on the Steam Workshop.
2. Once, on Windows: in Steam, right-click Delver > Manage > Browse local files. Click `steamapps` in the address bar, open
   `workshop > content > 249630 > 3863781492` and double-click `Install.cmd`.
   Once, on a Steam Deck (made for it, not tried on one yet): the steps are on the loader's page.
3. Press Play in Steam. No launch options are needed.

| Key | What it does |
|---|---|
| Walking keys | move up, down, left and right on the screen |
| Mouse | moves the cursor; you attack and shoot towards it |
| Q and E | turn the view a quarter round (**use is then F and drop is G**) |
| - and = | zoom |
| F6, F9 | top-down or first person, tilt-shift (F7 and F11 beside Doom Delver) |

The settings are on the main menu, under **Mod Tools > Diorama settings**. [docs/HOW-IT-WORKS.md](docs/HOW-IT-WORKS.md) has the
controller's buttons, every setting and the known limits.

## Building it

You need Windows, Delver 1.08 and a JDK of 9 or later on the path (22 or later to upload). Scripts look for Delver in `C:\Program Files (x86)\Steam\steamapps\common\Delver`, and take `-GameDir` for anywhere else.

```powershell
.\tools\build-java.ps1                        # compiles java-src into mod\DelverDiorama\java
.\tools\devgame.ps1 -Dir <folder> -Setup      # a private copy of the game for trying things in
.\tools\package-workshop.ps1                  # the Workshop folder, checked, in dist
```

To play your own build, link or copy `mod\DelverDiorama` into `<Delver>\mods\` and switch it on in Manage Mods.

## Where to read on

| | |
|---|---|
| [AGENTS.md](AGENTS.md) | For whoever changes this code, person or AI agent: the parts, how to test, the rules |
| [docs/HOW-IT-WORKS.md](docs/HOW-IT-WORKS.md) | Playing in full, every setting, how each class does its part, known limits |
| [workshop/UPLOAD.md](workshop/UPLOAD.md) | Putting a new version on the Workshop |

## The other Delver mods

| Repository | What it is |
|---|---|
| [delver-mod-loader](https://github.com/harminoff/delver-mod-loader) | Runs code mods, and puts their tools in the game. All the others need it. |
| [delver-texture-mods](https://github.com/harminoff/delver-texture-mods) | Delver HD: light, water, lava and solid things; Minecraft packs made into Delver ones. |
| [delver-multiplayer](https://github.com/harminoff/delver-multiplayer) | Co-op. |
| [doom-delver](https://github.com/harminoff/doom-delver) | Doom maps, converted and played in Delver. |
| [delver-floors](https://github.com/harminoff/delver-floors) | Delver: Expeditions: an outdoor adventure, and dungeons of stacked floors. |

## Licence

[MIT](LICENSE): use it, change it and share it, and keep the notice.

The licence covers what was made for this mod, not what is other people's:

- Delver, its art and its data are Priority Interrupt's, also where they show in pictures.

This is an unofficial fan mod, and needs your own copy of the game. No game code is in here.
