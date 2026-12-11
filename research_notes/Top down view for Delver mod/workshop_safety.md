# What "Steam Workshop safe" means for a Delver code mod (research notes, 2026-12-07)

Conventions used in these notes

- **[Sourced]** items carry a link (web) or a path (local repo / downloaded engine source). Web pages were read on 2026-12-07.
- **[GK]** = my general knowledge, not verified against a source in this session. Treat as a lead, not a citation.
- **[Code reading]** = my own reading of the mod's source in the local repo (`java-src/delver2d/*.java`) or of the open-source engine. These are inferences about behaviour, not test results. Nothing was run.
- Correction to the brief: `github.com/Interrupt/delver` does not exist (HTTP 404 from the GitHub API). The source release is **`github.com/Interrupt/delverengine`** ("Delver game engine and editor", zlib, default branch `master`, last push 2026-11-16). All engine citations below are to that repository's `master`, which is **newer than the Steam 1.08 build** (it has since moved to JDK 17 + libGDX 1.13.1), so field names and call order in the shipped `delver.jar` may differ.

---

## 1. Delver modding: what a mod may contain, how mods load and merge, how the Workshop delivers them, and whether stock Delver runs mod code

### Takeaway
Officially, a Delver mod is a folder of data and assets that the engine merges over the base game in list order; the Workshop simply adds more such folders, enabled by default, toggled in "Manage Mods". Running Java from a mod is **not** an officially working feature: the open-source engine contains a sandboxed script loader for a mod's `java/` folder, but it is switched off in code, so a code mod works only for players who have installed a third-party loader that modifies `delver.jar`. **Both Workshop items that distribute that loader (Delver HD, id 3848328436, and Doom Delver, id 3845461548) currently display Steam's "removed from the community because it violates Steam Community & Content Guidelines" banner.**

### Cited Findings

Mod discovery, enabling, order

- Mods are found in three places, in this order: the built-in data (`"."`), every sub-directory of `mods/` (in `FileHandle.list()` order), then "any mods subscribed in Steam Workshop" via `SteamApi.api.getWorkshopFolders()`. — [ModManager.java `findMods()`](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)
- A mod is enabled unless the player has explicitly disabled it: `checkIfModIsEnabled` returns `enabled == null || enabled`. So a freshly subscribed Workshop item is **on by default**. The enabled map is stored in `modslist.dat` in the options directory, keyed by the mod's path string. — [ModManager.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)
- The in-game screen is headed "Manage Mods": one checkbox per mod, which calls `setEnabled` + `refresh()`, and the list is saved when Back is pressed. — [ModsOverlay.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/overlays/ModsOverlay.java)
- Later entries win. `findFile` returns "the last found version of this file handle in the list of mod folders"; data tables are merged with `merge(...)`/`putAll(...)` in list order (items, monsters, entities, tiles, shaders, animations, strings, HUD, game data, generator themes); texture atlases are keyed by name so a same-named atlas from a later mod replaces an earlier one. Because Workshop folders are appended after `mods/`, a Workshop mod overrides a local `mods/` mod on conflict. — [ModManager.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)
- A mod whose `data/game.dat` sets `overrideBaseGame` is moved to position 0 and becomes the base instead of the packaged data. A mod can also ship `data/excludes.dat` listing file paths to suppress. — [ModManager.java `refresh()`, `getBaseAssetPath()`, `loadExcludesList()`](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)
- Errors in one mod's data file are caught per file and logged ("Error loading mod file: ..."), so a bad data file does not by itself stop loading. — [ModManager.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)

What a mod folder holds

- Files the engine reads from each enabled mod: `data/*.dat` (items, monsters, entities, `tiles.dat`, `shaders.dat`, `animations.dat`, `strings.dat`, `hud.dat`, `game.dat`, `excludes.dat`), generator themes (`generator/<Theme>/info.dat`, `section.dat`), and any other asset looked up through `findFile`. The in-repo example mod "TechDelver" contains `data/`, `generator/`, `levels/*.bin`, `meshes/*.obj`, `textures/`, `splash/`. — [ModManager.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java); [repository tree, `mods/TechDelver`](https://github.com/Interrupt/delverengine/tree/master/mods/TechDelver)
- `modInfo.json` in the mod root deserialises to `WorkshopModData { long workshopId; String title; String image; }`. The engine uses `title` as the name shown in Manage Mods (falling back to the folder name). — [WorkshopModData.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/api/steam/workshop/WorkshopModData.java); [ModManager.java `getModName`](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)
- The Workshop upload entry point takes exactly an id, an image path, a title and a folder: `uploadToWorkshop(Long workshopId, String modImagePath, String modTitle, String modFolderPath)`. Description, tags, visibility and screenshots are therefore set on the Steam item page afterwards, not by the editor. — [SteamApiInterface.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/api/steam/SteamApiInterface.java)
- The open-source tree ships only a `NullSteamApi`; the real Steam implementation (and therefore the exact order `getWorkshopFolders()` returns) is not in the source release. — [SteamApi.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/api/steam/SteamApi.java)
- The Delver Workshop has 153 items; its categories are Textures and Models, Dungeons, Audio, Music, Worlds, Monsters, Gameplay, Misc, Translations. There is no "code"/"script" category. — [Delver Workshop browse page](https://steamcommunity.com/workshop/browse/?appid=249630&browsesort=trend&section=readytouseitems)
- Steam installs a Workshop item as a folder; the game gets its path from `GetItemInstallInfo` ("absolute path to the folder containing the content"). Downloads "happen automatically"; "Any existing installed workshop items are updated if needed"; "Subscribed files will be downloaded to the client in the order they were subscribed in." — [ISteamUGC](https://partner.steamgames.com/doc/api/ISteamUGC); [Workshop implementation guide](https://partner.steamgames.com/doc/features/workshop/implementation)
- On disk a Delver Workshop item lives at `<SteamLibrary>\steamapps\workshop\content\249630\<itemid>\`, in the same Steam library as the game. — [Delver HD Workshop description](https://steamcommunity.com/sharedfiles/filedetails/?id=3848328436) (author-written; consistent with Steam's standard layout [GK])
- "Start a new game after subscribing, after importing maps, and after switching mods: Delver reads its mod list only as it starts." — [Doom Delver Workshop description](https://steamcommunity.com/sharedfiles/filedetails/?id=3845461548) (author-written, not an engine statement)

Does stock Delver run Java from a mod?

- The engine has a `ScriptLoader` that looks in each enabled mod's `java` folder: it compiles `*.java` with the system `JavaCompiler` if one exists, collects `*.class`, and adds the folder to the system class loader by reflectively calling `URLClassLoader.addURL`. — [ScriptLoader.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/scripting/ScriptLoader.java)
- That loader was designed with a sandbox: it installs a `SecurityManager` that restricts mod classes to read-only file access, property reads and reflection. The code comment reads "Make sandbox permissions, only gets read access to files and no network access". — [ScriptLoader.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/scripting/ScriptLoader.java)
- It is disabled: `ModManager` holds `private static ScriptingApi scriptingApi = null;` under the comment "Disabling custom scripting for now. Additional info can be found: https://github.com/Interrupt/delverengine/issues/267", and scripts load only "if(scriptingApi != null)". — [ModManager.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)
- Issue #267 "Fix or Remove Custom Java Scripting" (opened 2021-10-21, still open, labelled bug) gives a technical reason, not a security one: scripting "requires the `JavaCompiler` class" (JDK only, not in the bundled JRE); the maintainer "temporarily disabled custom scripting because it currently does not work." — [delverengine issue #267](https://github.com/Interrupt/delverengine/issues/267)
- The official scripting model was class extension, not hooks: the test mod is `java/mod_classes/JumpingMonster.java`, a `Monster` subclass referenced from `data/monsters.dat`. There is no entry-point file such as `main.txt` in the engine's design. — [test_mods/scripting_test](https://github.com/Interrupt/delverengine/tree/master/test_mods/scripting_test)
- The community loader, as described by its own author: "Delver only runs a mod's code with a 'code mod loader': two small files added to Delver's delver.jar ... keeps the untouched game as delver.jar.original. With the loader in, any mod you switch on that has a 'java' folder can run code on your PC. A game update or Steam's 'verify integrity of game files' takes it out again". — [Doom Delver Workshop description](https://steamcommunity.com/sharedfiles/filedetails/?id=3845461548)
- Same loader, second description: "None of the game's own code is changed. With it in, any mod you switch on that has a 'java' folder runs code with the same access to your PC as the game, so switch on only mods you trust." It is installed by pasting a Steam launch option that runs `DelverHD.jar` from the Workshop folder with the game's bundled `javaw.exe`; uninstall is "Setup > Remove the loader, and take the line out of Delver's launch options." — [Delver HD Workshop description](https://steamcommunity.com/sharedfiles/filedetails/?id=3848328436)
- **Both of those item pages, fetched anonymously on 2026-12-07, show:** "This item has been removed from the community because it violates Steam Community & Content Guidelines. It is only visible to you. If you believe your item has been removed by mistake, please contact Steam Support." followed by "This item is incompatible with Delver." Delver HD: posted Nov 29, updated Dec 4, 2.407 MB. Doom Delver: posted Nov 24, updated Dec 4, 2.045 MB. — [Delver HD item page](https://steamcommunity.com/sharedfiles/filedetails/?id=3848328436); [Doom Delver item page](https://steamcommunity.com/sharedfiles/filedetails/?id=3845461548)
- This mod's own loader contract: `java/main.txt` lists "Classes a code mod loader starts when the game loads this mod, one a line" and names `delver2d.Main`; the shipped folder is `java/` (compiled `.class` files plus `main.txt`) and `modPreview.png`, with `modInfo.json` written by DelvEdit on first upload. — local repo: `mod/Delver2D/java/main.txt`, `tools/package-workshop.ps1`, `workshop/UPLOAD.md`

Licensing

- Source: zlib licence, "Copyright (c) <2020> <Priority Interrupt LLC>". Conditions: do not misrepresent the origin; "Altered source versions must be plainly marked as such"; "This notice may not be removed or altered from any source distribution." — [LICENSE.txt](https://github.com/Interrupt/delverengine/blob/master/LICENSE.txt)
- Assets: "This source release does not contain or cover the game data from Delver, the game data remains subject to the original copyright and applicable law." — [README.md](https://github.com/Interrupt/delverengine/blob/master/README.md)
- Steam's general rule on the game itself: without Valve's consent a subscriber may not copy, modify or distribute the Content and Services nor "reverse engineer, derive source code from, modify, disassemble, decompile, create derivative works based on" them, subject to exceptions in the agreement, subscription terms or law. — [Steam Subscriber Agreement §2.G](https://store.steampowered.com/subscriber_agreement/)

Existing Workshop mods that touch rendering, camera or controls

- By title only (contents not inspected): "Ascii Filter Bright", "Monochromacy mod", "Water Glow", "Snow Machine", "Jumping!". The engine merges `data/shaders.dat` from mods, so shader/post-filter mods are ordinary data mods. — [Delver Workshop browse page](https://steamcommunity.com/workshop/browse/?appid=249630&browsesort=trend&section=readytouseitems); [ModManager.java `loadShaderManager`](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java)
- A text search of the Delver Workshop for "HD" returned seven items; the only ones describing Java code were Delver HD (3848328436) and Doom Delver (3845461548). — [Workshop search](https://steamcommunity.com/workshop/browse/?appid=249630&searchtext=HD&browsesort=textsearch)

### Inferences

- "Officially supported" in Delver means data and assets. A mod whose only payload is `.class` files sits outside what the game, its editor's uploader and its Workshop categories were built for. That is not itself a rule violation, but it means there is no developer-side review, permission prompt or sandbox standing between the code and the player.
- The engine authors' own design for mod code denied writes and network access. The community loader explicitly gives mods "the same access to your PC as the game". A code mod that wants to be defensible should behave as if the original sandbox were still on: read-only, no network, no process spawning.
- A Workshop subscriber who has no loader gets an inert folder (the engine never looks in `java/` while `scriptingApi` is null). So for most subscribers the item "does nothing", which is safe but is also the commonest source of "doesn't work" comments.
- The loader's lifetime is fragile by its author's own account: a game update or "verify integrity" removes it. Players will meet a silently first-person game after either.
- The dependency chain is now the largest risk: the mod's description sends players to two items that Steam has taken down. I cannot tell from the pages **why** they were removed. Plausible triggers, none confirmed: bundled executables (`.jar`, `.bat`), instructions to change launch options and modify `delver.jar`, a report, or an automated sweep after the 2026 Workshop malware incidents (section 2). Whatever the cause, a new item that says "needs the loader from Delver HD / Doom Delver" inherits the question.
- The zlib licence lets the mod link against, copy from and re-implement engine code (for example re-deriving `Player.tick` movement) provided altered source is marked and the notice kept in source distributions. It gives no rights to Delver's textures, sounds, levels or the shipped `delver.jar`. A mod should reference the game's atlases at run time (as this one does) and never bundle them or a patched jar.
- `modInfo.json` carries the Workshop id; shipping a copy of the same mod in `mods/` and via the Workshop gives two enabled entries with different path keys, so both would load. This mod already guards against that with a system property (`delver2d.started`).

### Gaps

- I did not inspect the shipped 1.08 `delver.jar`, so "stock 1.08 ignores `java/`" rests on the engine source (newer than 1.08) plus the loader author's descriptions. Checking whether `ScriptLoader` exists and is wired up in the 1.08 jar would settle it.
- The reason for the removal of items 3848328436 and 3845461548 is unknown, as is whether existing subscribers still receive their files. Only the owner (via the Steam notification or Steam Support) can find out.
- The order in which the real Steam build returns Workshop folders, and whether the item's content root or a sub-folder is treated as the mod root, is not in the open source. The repo's own `UPLOAD.md` records that loading code from a real subscription is untested.
- No official Delver modding documentation was reachable (the Fandom wiki returned HTTP 402; the official Discord is not readable). No statement from Priority Interrupt on code mods in the Workshop was found.
- I found no Workshop item that changes the camera or controls; the Workshop search pages could not be parsed beyond the two listings above, so this is not an exhaustive negative.

---

## 2. Steam's rules for Workshop content and practical page guidance

### Takeaway
Steam's written rules do not ban code in Workshop items; they ban malware, content you lack rights to, and cheating, and they let Valve remove any item "for any reason". In practice 2026 has been a bad year for code-bearing Workshop items (repeated malware outbreaks, Workshops switched off), so an item containing executable code is judged on trust signals: honest description, nothing that touches the player's system, no bundled third-party material.

### Cited Findings

Agreement and conduct rules

- The Steam Subscriber Agreement was "last updated on September 10, 2026". — [Steam Subscriber Agreement](https://store.steampowered.com/subscriber_agreement/)
- Licence you grant: on upload "you grant Valve and its affiliates the worldwide, non-exclusive right to use, reproduce, modify" (and distribute, display, make derivative works of) the content, free of charge, for the duration of the IP rights. — [SSA §6.A](https://store.steampowered.com/subscriber_agreement/)
- Removal: Valve "is not obligated to use, distribute, or continue to distribute copies of any Workshop Contribution" and "reserves the right, but not the obligation, to restrict or remove Workshop Contributions for any reason." — [SSA §6.B](https://store.steampowered.com/subscriber_agreement/)
- "Workshop Contributions are in principle made available to Subscribers for free." "Specific Workshop-Enabled Apps or Workshop web pages may contain special terms". The contributor may remove their own item at any time. — [SSA §6.B](https://store.steampowered.com/subscriber_agreement/)
- Warranties: "You represent and warrant to us that you have sufficient rights in all User Generated Content"; for the Workshop, "that the Workshop Contribution was originally created by you" (or that you act for all co-creators); and that the content and its submission violate no contract, law or regulation. — [SSA §6.D](https://store.steampowered.com/subscriber_agreement/)
- Cheating: "You agree that you will not create Cheats or assist third parties in any way to create or use Cheats." and "You agree that you will not tamper with the execution of Steam". Enforcement: "Valve may restrict or terminate your Account(s) or a particular Subscription for any conduct". — [SSA §4](https://store.steampowered.com/subscriber_agreement/)
- Online Conduct rule 6, "Disrupt or damage other users' computers": "uploading or linking to malicious software such as a virus or Trojan horse". Rule 8, IP: "uploading materials that you do not own the rights to; using another's trademark or copyrighted material". Rule 9: "harvesting or otherwise collecting information about others". Rule 10: "posting advertisements ... selling content ... and begging." Rule 5: "artificially manipulating Steam reviews or other content". — [Steam Online Conduct](https://store.steampowered.com/online_conduct/)
- New items are "hidden by default until the contributor agrees to the Steam Workshop Legal Agreement"; the Workshop legal agreement page now simply points to the Subscriber Agreement. — [Workshop implementation guide](https://partner.steamgames.com/doc/features/workshop/implementation); [Workshop legal agreement page](https://steamcommunity.com/sharedfiles/workshoplegalagreement/?appid=249630)
- A "ready-to-use" Workshop is one where "Anyone can upload content and players can download content without any curation." Steamworks asks developers of such Workshops to think about making it "harder for bad actors to ship malicious or unsafe content". Steamworks' Workshop pages contain no rule for or against executable code in items. — [Steam Workshop overview](https://partner.steamgames.com/doc/features/workshop)
- Third-party summary of enforcement: moderators review reported content against the guidelines; repeat violations can bring a cooldown or loss of community features. — [Steam Support, Rules and Guidelines (page body not machine-readable; summary via search)](https://help.steampowered.com/en/faqs/view/6862-8119-C23E-EA7B)
- A game community's stricter reading, for comparison: Garry's Mod's Workshop rules say "All addons containing any sort of exploits or backdoors will be removed" and treat code that stops players using an addon as "Malicious Code". — [Facepunch wiki, Steam Workshop Rules](https://wiki.facepunch.com/gmod/Steam_Workshop_Rules)

The 2026 climate for code in Workshop items

- People Playground, February 2026: a Workshop mod "FPS++" was "a worm malware" that voted for itself, re-uploaded itself through the victim's account and deleted configs and saves; the developer disabled the Workshop on 1 February, shipped a security update, and re-enabled it on 6 February. — [GamingOnLinux, 2026-02-09](https://www.gamingonlinux.com/2026/02/steam-game-people-playground-hit-by-malware-via-the-steam-workshop)
- People Playground, September 2026: the Workshop was turned off on 22 September ("This one is especially bad."); the studio shipped a build that stops mods running at all and said mod support returns only once mods are fundamentally safe, which "might never happen"; an earlier developer post said "It's technically impossible to properly sandbox mods in their current state." — [Dexerto, 2026-09-24](https://www.dexerto.com/gaming/steam-game-shuts-off-mods-after-malware-hijacks-accounts-and-sends-slurs-to-players-friends-3412254/); headline corroboration: [PC Gamer](https://www.pcgamer.com/games/sim/steam-game-disables-mods-after-facing-its-second-workshop-malware-outbreak-this-year/)
- Headline-level only (article bodies not retrievable): "People Playground Developer Says Valve Deleted Every C# Workshop Mod After Malware Spread"; "Malicious Mod Discovered, [Content Warning] Steam Workshop Temporarily Suspended"; "Steam Workshop abused to spread malware via Wallpaper Engine app"; Meccha Chameleon Workshop maps infected. — [Digital Citizen](https://www.digitalcitizen.life/people-playground-valve-deleted-c-sharp-workshop-mods-malware/); [GameMeca](https://www.gamemeca.com/en/view.php?gid=1782137); [BleepingComputer](https://bleepingcomputer.com/news/security/steam-workshop-abused-to-spread-malware-via-wallpaper-engine-app); [Kotaku](https://kotaku.com/multiple-meccha-chameleon-steam-workshop-maps-got-infected-with-malware-and-its-discord-server-was-hacked-2000719315)
- Earlier precedents listed by the same report: Cities: Skylines mod removals (2022), a Cities: Skylines II mod DLL hijack (2024), and the December 2023 Downfall (Slay the Spire mod) breach after a developer account hijack. — [GamingOnLinux](https://www.gamingonlinux.com/2026/02/steam-game-people-playground-hit-by-malware-via-the-steam-workshop)
- Not every removal is a judgement of malice: dozens of Sega-game mods were pulled without explanation and later reinstated after the publisher worked with Valve. — [PC Gamer](https://pcgamer.com/dozens-of-sega-mods-have-been-pulled-from-steam-without-explanation)

Item page mechanics

- Preview image: "Suggested formats include JPG, PNG and GIF"; error text "The preview image is too large, it must be less than 1 Megabyte." Additional preview files "must be under 1MB." — [ISteamUGC](https://partner.steamgames.com/doc/api/ISteamUGC)
- Tags: "Each tag must be limited to 255 characters." "Tag names can only include printable characters, excluding ','." Developer metadata limit `k_cchDeveloperMetadataMax` = 5000. — [ISteamUGC](https://partner.steamgames.com/doc/api/ISteamUGC)
- Change note on update: `pchChangeNote`, "A brief description of the changes made. (Optional, set to NULL for no change note)". — [ISteamUGC](https://partner.steamgames.com/doc/api/ISteamUGC)
- Dependencies shown on the page are soft: `AddDependency` "Adds a workshop item as a dependency to the specified item"; app dependencies are "a soft-dependency that is displayed on the web." — [ISteamUGC](https://partner.steamgames.com/doc/api/ISteamUGC)
- "Authors of these items will be able to update their content any time", and Steam pushes updates to subscribers automatically. — [Steam Workshop overview](https://partner.steamgames.com/doc/features/workshop); [Workshop implementation guide](https://partner.steamgames.com/doc/features/workshop/implementation)
- This mod's preview is 317,392 bytes PNG, under the 1 MB limit. — local repo: `dist/Delver2D/modPreview.png` (directory listing)

### Inferences

- "Workshop safe" under Steam's text reduces to four tests: (1) the item does nothing that could be called malicious or damaging to a user's computer; (2) everything in it was made by the uploader or is licensed to them; (3) it is not a cheat in a competitive sense (Delver is single-player, so this is low risk); (4) the page does not mislead. Because Valve can remove "for any reason", meeting the text is necessary, not sufficient.
- Automatic updates cut both ways: every subscriber runs whatever the author uploads next, with no review. That is exactly the property the 2026 worms abused, and it is why a code mod author's account security (Steam Guard, no shared credentials) is part of the mod's safety [GK].
- Given the incidents above, the things most likely to draw a report or an automated flag on a Workshop item are [GK, reasoned from the incidents]: executables or scripts that run outside the game (`.exe`, `.bat`, `.jar` launched from launch options), anything that edits the game's own files, network code, file deletion or writes outside the game's save folder, and obfuscated code. A small set of readable `.class` files with public source that only call the game's and libGDX's APIs is at the benign end, but it is still code.
- Change notes matter more for code mods than data mods: because updates are silent, a per-version note of what changed (and source link/tag) is the only audit trail a subscriber has [GK].
- Soft dependencies cannot point at a removed item in any useful way; the "Required items" panel would show an unavailable entry [GK].

### Gaps

- The body of Steam's "Rules and Guidelines For Steam: Discussions, Reviews, and User Generated Content" page is rendered client-side and could not be read; its exact wording on malware/executables is not quoted here. Read it in a browser before publishing.
- Exact title/description length limits were not captured from the docs. [GK]: title about 128 characters, description about 8000 characters, change note about 8000; visibility values Public, Friends-only, Hidden (private) and Unlisted. Verify on the item's edit page.
- Whether Valve currently scans Workshop uploads for executable file types, or acted on People Playground's C# mods as the headline claims, is unconfirmed.
- No Delver-specific Workshop terms ("App-Specific Terms") were found.

---

## 3. Technical safety practice in other code-mod communities

### Takeaway
Across ModTheSpire (libGDX, the closest analogue), Harmony-based communities (RimWorld, Stardew/SMAPI, Caves of Qud) the consistent advice is: load without altering game files, prefer additive hooks that run after the original over replacements, make hooks optional so a missing target disables the feature instead of crashing, and treat any patch as liable to break on the next game update.

### Cited Findings

- ModTheSpire describes itself as "a tool to load external mods for Slay the Spire without modifying the base game files." The player launches through the loader, picks mods, presses Play. It also "automatically sets the Settings.isModded flag to true". — [ModTheSpire README](https://github.com/kiooeht/ModTheSpire)
- ModTheSpire patch types are Prefix, Postfix, Insert, Instrument, Replace and Raw. "DO NOT use a Replace patch unless absolutely necessary." "Replace patching a method will override any Insert or Instrument patches on the same method." — [ModTheSpire wiki, SpirePatch](https://github.com/kiooeht/ModTheSpire/wiki/SpirePatch)
- Optional hooks: with `optional`, if the target class or method does not exist "the patch will be ignored" without an error; `requiredModId` patches apply only when another mod is present. — [ModTheSpire wiki, SpirePatch](https://github.com/kiooeht/ModTheSpire/wiki/SpirePatch)
- Fragility across versions: "Slay The Spire is on a weekly update schedule, line numbers are subject to a lot of change", so relative locations and logic-based Locators are preferred to absolute line numbers. — [ModTheSpire wiki, SpirePatch](https://github.com/kiooeht/ModTheSpire/wiki/SpirePatch)
- Ordering between mods is defined, not accidental: "Patches are applied first in order of type, then in order of mod." — [ModTheSpire wiki, SpirePatch](https://github.com/kiooeht/ModTheSpire/wiki/SpirePatch)
- Stardew/SMAPI guidance (official wording as reproduced on the modding wiki): "Harmony should be a last resort." "It's very easy to cause crashes, errors, or subtle bugs, including difficult-to-diagnose memory corruption errors." "SMAPI often can't detect incompatible Harmony code." "Patches may conflict with other Harmony mods, sometimes in ways that are difficult to troubleshoot." "Patches may have unpredictable effects on other mods that aren't using Harmony." "Crossplatform compatibility isn't guaranteed." — [Stardew modding wiki, Harmony](https://stardewmodding.wiki.gg/wiki/User:Pepoluan/Harmony)
- Preferred patch kind: postfix, which "provides maximum compatibility and smallest possibility of breakage", then prefix, then transpiler. — [Stardew modding wiki, Harmony](https://stardewmodding.wiki.gg/wiki/User:Pepoluan/Harmony)
- Caves of Qud: "Postfix patches tend to be the most compatibility friendly, followed by non-blocking Prefix patches."; prefixes that skip the original and transpilers are for when nothing else works; patches are "a last resort" after the game's own event hooks, and are more likely to break on updates. — [Caves of Qud wiki, Modding:Harmony](https://wiki.cavesofqud.com/wiki/Modding:Harmony)
- RimWorld wiki: transpilers are a last resort; prefix/postfix can usually handle arguments, return values and cancellation. — [RimWorld wiki, HarmonyTranspiler](https://rimworldwiki.com/wiki/Modding_Tutorials/HarmonyTranspiler)
- Silent failure is a real mode: for inlined methods "Harmony cannot patch these methods and your patches will simply be non-functional."; patching too early can throw; static constructors and generics have their own traps. — [Harmony docs, edge cases](https://harmony.pardeike.net/articles/patching-edgecases.html)
- Delver saves levels with Kryo (`KryoSerializer.saveLevel(file, level)`) and the player as JSON; `Tile.seen` is an ordinary serialised field (`public boolean seen = false;`), while `Level.dirtyMapTiles` is `transient`. — [Game.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/Game.java); [Tile.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/tiles/Tile.java); [Level.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/Level.java)

### Inferences

Mapping those practices onto a Delver code mod (all [GK] reasoning unless a source is named above):

- **Do not modify game files on disk.** ModTheSpire's whole pitch is that it does not. A Delver mod folder should be self-contained; anything that edits `delver.jar` belongs to a separately installed, separately disclosed tool, never to the Workshop item's own code path.
- **Keep saves loadable without the mod.** With Kryo (class-and-field based), the dangerous act is putting an instance of a mod-defined class into anything that gets saved (`level.entities`, a tile, the player's inventory, a field of `Game`). A save containing such an object cannot be read once the mod is gone. Mod objects should live only in non-saved places (renderer fields, static fields, the UI stage) and vanilla serialised fields should only ever hold vanilla-typed values in vanilla ranges.
- **Avoid changes that persist into saves by accident.** Temporarily altering a serialised field (a level's ambient colour or fog values, the player's stats, key bindings in the options object) is a persistence risk if a save or options write happens while it is altered. Prefer transient/static render state, or restore before the game's tick and save paths can run.
- **Fail safe when a hook is missing.** Resolve every reflective target up front; if any is absent, do not half-install, log one clear line and leave the game untouched (ModTheSpire's `optional`). After a run-time failure, restore what was replaced and stop, rather than retrying every frame.
- **Reflection versus bytecode patching.** Reflection on named private fields (this mod's approach) breaks loudly with `NoSuchFieldException` when a name changes, which is the better failure. Its weak point is semantic drift: the field still exists but is used differently, or a call the mod relies on as a hook is reordered. Bytecode patching can express "after this call" precisely but conflicts between patchers and silently-not-applied patches are the classic problems (Harmony edge cases above).
- **Do not mutate shared global state**, or if unavoidable, own a strict set/restore protocol with more than one restore point (see section 4).
- **Compatibility with texture packs and data mods** comes from asking the game for assets by name at run time (atlases, regions) and never caching pixel data or assuming atlas layout beyond what the data files state.
- **Performance budget:** a view mod runs every frame; the usual expectation is no per-frame allocation, bounded work independent of level size, and a stated FPS impact. None of the communities' docs read here gives a number.
- **No network, no data collection, no process spawning, no writes outside the game's own save/options folder.** This matches both Steam's conduct rules (section 2) and the engine's original sandbox (section 1).
- **Disclose requirements up front** (loader needed, platforms, input devices), list known incompatibilities by mod name, and provide toggles/config so a player can turn off any feature and rebind any key the mod claims.
- **Accessibility:** rebindable keys, no information carried by colour alone (this mod's cursor and ledge lines are colour-coded), adjustable zoom, and an option to reduce animation (the "blocks rise into place" reveal) are the common asks [GK].

### Gaps

- Minecraft Forge/Fabric, Barony and RimWorld save-removal guidance were not researched from primary sources in this session; statements about them above are general knowledge only. In particular I have no citation for the widely repeated "safe to add mid-save / not safe to remove" labelling convention.
- The official SMAPI page (stardewvalleywiki.com) returned HTTP 403; quotes are from a wiki.gg page that reproduces it and may lag the original.
- No source was found for a numeric performance budget for render-path mods.
- How Slay the Spire's Workshop delivers ModTheSpire itself (a loader distributed as a Workshop item, launched through a developer-provided "Play with Mods" option) is [GK] and was not verified; it is the obvious contrast with Delver, where the developer provides no such launch path.

---

## 4. libGDX-specific hazards for mods that replace the camera, wrap input, draw after the world, or change shared constants

### Takeaway
libGDX keeps almost nothing private: colour constants are mutable objects shared by every piece of code in the process, GL state is one global machine that libGDX and Delver both cache assumptions about, and there is one input processor slot. A mod must put back every piece of shared state it touches, on every exit path including exceptions.

### Cited Findings

- libGDX declares `public static final Color BLACK = new Color(0, 0, 0, 1);` (and WHITE, CLEAR, etc.). `Color` has public non-final `r, g, b, a` and its `set`/`mul`/`add`/`lerp` methods mutate in place and return `this`; the source carries no warning on the constants. — [libGDX Color.java](https://github.com/libgdx/libgdx/blob/master/gdx/src/com/badlogic/gdx/graphics/Color.java)
- This is a known pitfall: assigning `Color.WHITE` to a field and later mutating that field mutates the shared constant; the advice is to copy (`new Color(Color.WHITE)`). A libGDX issue proposing an immutable Color notes hundreds of direct references to the public constants in libGDX itself. — [Stack Overflow thread (mirror)](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/questions/14890280/set-spritebatch-color-for-tinting-affects-all-drawing); [libGDX issue "Support immutable Color" (mirror)](https://lightrun.com/answers/libgdx-libgdx-support-immutable-color)
- In Delver's renderer `Color.BLACK` is read in many places: as the fallback light colour (`GetLightmapAt` returns `Color.BLACK` when a tile has no light), as the ambient colour in `renderEntitiesForPicking` and `renderSelectedEntities`, for the pit-darkening `drawFlashOverlay(Color.BLACK)`, for text shadows (`drawText(..., Color.BLACK)`, `font.setColor(Color.BLACK)`), in `tempColor2.set(Color.BLACK)`, and when drawing the map (`map.setColor(Color.BLACK)`, `cc.set(Color.BLACK)`). — [GlRenderer.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/gfx/GlRenderer.java)
- Delver keeps its own texture-binding cache: `protected static Texture boundTexture`, `bindTexture(t)` binds only "if(t == null || t != boundTexture)", and `clearBoundTexture()` resets it. Code that binds a texture behind the renderer's back must call `clearBoundTexture()`. — [GlRenderer.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/gfx/GlRenderer.java)
- Delver sets face culling explicitly per pass (enable + `glCullFace(GL_BACK)` at the start of world rendering, disabled/enabled around several passes), and resets the decal pool at a fixed point: `clearDecals()` is commented "IMPORTANT! Call at the end of every frame" and calls `decalPool.freeAll(usedDecals)`. In this source it runs after transparent entities and before the pit overlay, flash overlay, `endFrame()` and `drawUI()`. — [GlRenderer.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/gfx/GlRenderer.java)
- The renderer's camera is a public field (`public PerspectiveCamera camera;`) created once in `setSize` if null; `setSize` also builds `lightSorter = new DynamicLightSorter(camera)` and sets `Game.camera = camera`. Each frame the renderer writes `camera.fieldOfView` and `camera.near` and calls `camera.update()` (including a second update for the held-item pass). Fog distances are public statics (`GlRenderer.fogStart`, `fogEnd`) reloaded from the level on level load. — [GlRenderer.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/gfx/GlRenderer.java)
- SpriteBatch: "Blending is enabled by default."; "`SpriteBatch` assumes the active texture unit is 0."; a different texture forces a flush ("binds the last texture, submits the collected geometry"); many `renderCalls` (more than about 15 to 20) indicates excessive texture binds; "blending should always be disabled unless it is needed." — [libGDX wiki, SpriteBatch](https://libgdx.com/wiki/graphics/2d/spritebatch-textureregions-and-sprites)

### Inferences

All [GK] plus [Code reading]:

- **Mutable colour constants.** Anything that reads `Color.BLACK` while it is altered sees the altered value: the game's own text shadows and overlays, scene2d skins and label styles that hold a reference to the constant, other mods' shaders and clears. Anything that *copies* it during the window (`x.set(Color.BLACK)`) keeps the altered value after it is restored. The set/restore pair is only as reliable as the call that performs the restore.
- **GL state is global and partly cached.** Minimum set to restore after custom drawing: depth test, depth func, depth mask, colour mask, blend enable and blend func, cull face enable and mode, active texture unit (0), bound shader program, bound VBO/IBO, scissor/viewport if touched. Two are destructive if leaked: `glDepthMask(false)` makes the next frame's depth clear a no-op, and `glColorMask(false,...)` blanks all later drawing. Restoration belongs in a `finally` block.
- **Caches to respect:** Delver's `boundTexture` (above); libGDX `SpriteBatch` tracks its own blending flag and last texture rather than querying GL, so raw GL calls between a batch's `begin`/`end` desynchronise it; libGDX's 3D `RenderContext`/`DefaultTextureBinder` cache depth/blend/cull/texture state when used. Drawing custom geometry is safest strictly outside any open batch.
- **Camera replacement.** The camera object is shared by the renderer, the light sorter, culling, sprite billboarding, picking and (through `Game.camera`) game rules. Swapping it for a subclass that reinterprets `position`, `direction`, `up` and scales `combined` changes the meaning of those fields for every other reader, including other mods (a shadow or reflection pass that derives a view ray from `camera.position` will be wrong). Hazards: the renderer overwriting `fieldOfView`/`near` each frame, resize paths recreating dependents, a second `update()` per frame for the held-item pass, cutscene cameras, the editor.
- **Input.** `Gdx.input.setInputProcessor` is a single slot. A wrapper that only installs itself when the slot holds the game's own processor will not install when another mod wrapped first, and a wrapper that replaces the slot unconditionally evicts the other mod. The robust pattern is to wrap whatever is there and delegate everything not consumed, and to re-check each frame because screens reset the slot. Polling (`isKeyJustPressed`) bypasses the processor chain, so polled hotkeys fire even when a text field or another mod's menu has focus, and cannot be consumed.
- **Hook by side effect.** Using an overridden `Pool.freeAll` as an "after world" callback depends on the renderer calling it exactly once per frame at that point. If another mod replaces the same field, or a version changes the call order, the callback silently stops or fires at the wrong time.
- **Threading.** GL and game state may only be touched on the render thread; background threads must marshal with `Gdx.app.postRunnable`. Daemon threads avoid blocking exit.
- **Resource lifetime.** Meshes, shaders and textures a mod creates are lost on context loss/dispose and must be disposed; textures created from Pixmaps need `clearBoundTexture()` afterwards in Delver.

### Gaps

- libGDX has no official page on "mixing custom GL with SpriteBatch/DecalBatch state"; the restore list above is general knowledge, not a citation.
- The call order in the 1.08 renderer (where `decalPool.freeAll` sits relative to overlays and UI) was read from the newer open-source `master`, not from the shipped jar.
- I did not verify which scene2d styles in Delver's skin hold `Color.BLACK` by reference.

---

## 5. What players and reviewers complain about in Workshop code mods, and how good mods document compatibility

### Takeaway
The recurring complaints are "it does nothing / how do I install it", crashes at load, saves that break when the mod is removed, conflicts with another popular mod, and silent updates that change behaviour. Good items answer each on the page before it is asked. Evidence specific to Delver is thin: its Workshop has almost no code mods and little comment traffic.

### Cited Findings

- Delver's Workshop is small (153 items) and the two code-bearing items found had 0 and 1 comments; the one comment was a feature request, not a bug report. — [Delver Workshop browse page](https://steamcommunity.com/workshop/browse/?appid=249630&browsesort=trend&section=readytouseitems); [Doom Delver item page](https://steamcommunity.com/sharedfiles/filedetails/?id=3845461548)
- What a thorough Delver code-mod page already looks like: sections "What the setup does", "To undo it", "Notes" (platform, other mods, duplicate copy in `mods/`, performance presets, where the log is: `save\hd-launch.txt`). — [Delver HD Workshop description](https://steamcommunity.com/sharedfiles/filedetails/?id=3848328436)
- Doom Delver's page documents state requirements ("Start a new game after subscribing ... and after switching mods"), what is replaced ("It replaces Delver's own dungeon while it is switched on. Switch it off in Manage Mods to play the normal game."), required items, tested platform ("Windows is the tested system"), credits and trademark disclaimer. — [Doom Delver Workshop description](https://steamcommunity.com/sharedfiles/filedetails/?id=3845461548)
- Doom Delver claims **F6 (save), F9 (load) and F1 (menu)** for its code features. — [Doom Delver Workshop description](https://steamcommunity.com/sharedfiles/filedetails/?id=3845461548)
- Modding frameworks warn authors that conflicts are hard for users to diagnose: "Patches may conflict with other Harmony mods, sometimes in ways that are difficult to troubleshoot." — [Stardew modding wiki, Harmony](https://stardewmodding.wiki.gg/wiki/User:Pepoluan/Harmony)
- Players cannot tell a dangerous mod from a safe one: "these types of things are quite difficult for normal users to spot until it's too late." — [GamingOnLinux](https://www.gamingonlinux.com/2026/02/steam-game-people-playground-hit-by-malware-via-the-steam-workshop)

### Inferences

[GK] from long observation of Workshop comment sections (RimWorld, Slay the Spire, Cities: Skylines, Project Zomboid); not sourced in this session:

- Commonest comments on code mods: "doesn't work" (a missing prerequisite or wrong load order), "crashes on start" after a game update, "broke my save", "conflicts with X", "what does this actually change", and "is this safe?" whenever an item contains executables.
- Pages that pre-empt these have, near the top: a one-line statement of what the mod is; **requirements** in bold with exact steps; **how to tell it is working** (this mod's greeting message is a good example); **how to turn it off** and what happens to saves; a **compatibility list** naming mods tested with, known not to work with, and untested; game version tested against; controls; known issues; where the log is and what to paste in a bug report; a source link; and a changelog per update.
- For a code mod in late 2026 a short plain "what this code does and does not do" paragraph (no files written, no network, no changes to game files, source available) is worth more than feature bullets, because that is the question the 2026 incidents taught players to ask.
- This mod and Doom Delver both bind **F6**. If a player has both, one key press toggles the view and saves the game. That is exactly the kind of conflict reviewers report.

### Gaps

- No Delver-specific body of complaints exists to cite; the pattern above is general knowledge from other games' Workshops.
- I could not read review/comment threads for Slay the Spire, RimWorld or Stardew mods in this session to quote typical complaints verbatim.

---

## 6. This mod's current behaviours: which carry risk, and how each could be made safer

### Takeaway
The mod's in-game conduct is mostly conservative (nothing written to disk, vanilla save fields only, self-disabling on error), but five things stand out: its dependence on a loader distributed by two now-removed items, the dev server classes being shipped to players, the mutation of `Color.BLACK` with a single fragile restore point, GL state not restored on exceptions, and unconfigurable hot-keys that collide with a sister mod.

### Cited Findings

(All from the local repository unless a link is given; line references are to the files as read on 2026-12-07.)

- The mod runs only with a third-party loader; without one "the game ignores the mod's code and plays in first person as always." Entry class `delver2d.Main` is named in `java/main.txt`. — local: `README.md`, `mod/Delver2D/java/main.txt`
- The Workshop description says "Nothing in the game's files is changed" and "It needs a code mod loader in your game ... The Delver HD app and the Doom Delver importer each install one." — local: `workshop/description.txt`
- The loader those items install adds two files to `delver.jar` and both items currently show Steam's removal banner. — [Delver HD item page](https://steamcommunity.com/sharedfiles/filedetails/?id=3848328436); [Doom Delver item page](https://steamcommunity.com/sharedfiles/filedetails/?id=3845461548)
- `Dev.java` is an HTTP server bound to the loopback address on port 47833 (or `DELVER2D_DEV_PORT`), started only if `DELVER2D_DEV=1`. Its endpoints include writing a PNG to any path given in the query (`/shot?file=`), teleport, god mode, removing monsters, injecting key presses and rebinding ATTACK in `Actions.keyBindings`. There is no token or origin check. `Main.run()` calls `Dev.start(this)` outside any try/catch. — local: `java-src/delver2d/Dev.java`, `java-src/delver2d/Main.java`
- The compiled `Dev*.class` files are in the folder that gets uploaded (`mod/Delver2D/java/delver2d/` is copied whole to `dist/Delver2D`). — local: `tools/package-workshop.ps1`; directory listing of `dist/Delver2D/java/delver2d/`
- `TopCamera.baseLight(true)` sets `Color.BLACK` to (0.085, 0.095, 0.14); it is called from the camera's main `update()` each frame while active and undone in `Main.afterWorld()` (first line) and in `update()` when inactive. — local: `java-src/delver2d/TopCamera.java`, `java-src/delver2d/Main.java`
- `afterWorld()` is reached only through a `Pool<DDecal>` subclass that the mod writes into the renderer's private `decalPool` field by reflection; `hook()` returns early once the camera is a `TopCamera` and the renderer is the one already hooked, so the pool is not re-checked. — local: `java-src/delver2d/Main.java`
- Reflection targets by name on `GlRenderer`: `lightSorter`, `decalPool`, `opaqueSpriteBatches`, `transparentSpriteBatches`; `hook()` replaces the camera first and then sets these one by one. Three failures of `frame()` or drawing switch the mod off until restart. — local: `java-src/delver2d/Main.java`
- `World.draw` changes cull face, blend, blend func, depth test, depth func, depth mask and colour mask, and at the end restores depth func, depth mask and blend-off and calls `GlRenderer.clearBoundTexture()`. It does not re-enable `GL_CULL_FACE`, and the sequence is not wrapped in try/finally; the caller catches `Throwable` and counts a failure without resetting GL state. — local: `java-src/delver2d/World.java` (lines 118 to 160), `java-src/delver2d/Main.java` (`afterWorld`)
- Input: `Controls` is installed only when `Gdx.input.getInputProcessor() == app.input`; it withholds key-down for the eight walk/turn/look bindings and forwards everything else. Hot-keys F6, F7, MINUS, EQUALS/PLUS are hard-coded and polled; F6/F7 are polled whenever a game is in progress, including under overlays. — local: `java-src/delver2d/Controls.java`, `java-src/delver2d/Main.java`
- Movement re-implements the game's walk push with literal constants (`walkVel = 0.05f`, friction factor 1.4, ladder 0.5) and writes `player.xa/ya`, `player.rot`, `player.yrot` every frame. — local: `java-src/delver2d/Controls.java`
- `Sight.remember` sets `tile.seen = true` and adds to `level.dirtyMapTiles` for every open tile within its own line-of-sight model (radius 13, all directions). `seen` is serialised with the level; the vanilla game sets the same field from its own `canSee` test. — local: `java-src/delver2d/Sight.java`; [Tile.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/tiles/Tile.java); [Level.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/Level.java)
- Static renderer state: `GlRenderer.fogStart/fogEnd` are overwritten every frame and given back from the level's own values when the view is switched off. `Game.camera` is pointed at the mod's `LogicCamera` each frame and returned to `renderer.camera` on off. — local: `java-src/delver2d/TopCamera.java`, `java-src/delver2d/Main.java`
- Duplicate-start guard via `System.setProperty("delver2d.started", "yes")`; a daemon thread waits for `Gdx.app` then posts a per-frame runnable. — local: `java-src/delver2d/Main.java`
- Stated limits: keyboard and mouse only; "Not yet tried together with Delver HD's renderer changes or from a real Workshop subscription." — local: `README.md`, `workshop/UPLOAD.md`

### Inferences

Risk register. Severity is my judgement; every "safer" column is a suggestion, untested.

| # | Behaviour | Why it is a risk under sections 1 to 5 | Severity | How to make it safer |
|---|---|---|---|---|
| 1 | Needs a loader that patches `delver.jar`, obtainable only from two items Steam has removed | Subscribers cannot follow the instructions; the item points at guideline-violating items; the mod is inert for nearly everyone; the loader gives all code mods full access | High (publishing risk, not player-harm risk) | Do not publish until the removal reason is known from Steam. Do not link to or name removed items as the install route. If a loader is ever distributed, do it outside the Workshop with source, and say so plainly. Consider asking the engine maintainers about re-enabling official scripting (issue #267) so that no jar patching is needed |
| 2 | Description says "Nothing in the game's files is changed" | True of this mod, false of the setup a player must perform (loader adds files to `delver.jar`) | Medium (accuracy/trust) | Reword: this mod changes no files; the loader it needs does add two files to `delver.jar` and is removed by a game update or "verify integrity". Also say that disabling in Manage Mods takes effect at next game start, F6 at once |
| 3 | `Dev` HTTP server classes shipped in the Workshop build | Network listener, arbitrary-path file write and cheat-like endpoints inside a Workshop item, even though dormant; exactly what a reviewer or scanner flags. If the env var is set, any local process, or a web page making requests to 127.0.0.1, can drive it (no token). `Dev.start` is not guarded, so a JRE without `jdk.httpserver` could throw a linkage error into the loader | High (perception) / Low (actual, since off by default) | Exclude `Dev*.class` from the packaged folder (build-time flag or a separate dev-only source set) and call it reflectively only if present, inside try/catch. For dev use add a random token and restrict `/shot` to a fixed directory |
| 4 | `Color.BLACK` lifted during the world pass | Process-wide constant; every reader during the window is affected (text shadows drawn in the world pass, other mods' render code, anything that copies it). Single effective restore point is a hook that another mod or version can displace, after which black stays lifted for UI and everything else while the view is active | High | Best: stop mutating it. Draw the ambient lift as the mod's own pass (additive or multiply quad over lit geometry), or supply ambient through the mod's own shader uniforms. If kept: restore at the start of `frame()` every frame, in `off()`, in `failed()`, and assert it is (0,0,0,1) before lifting; detect "afterWorld did not run last frame" and disable the lift; make it a toggle that defaults off when another code mod is detected |
| 5 | After-world drawing hooked by replacing the private `decalPool` | Depends on call order in one engine version; last writer wins if another mod replaces the field; not re-verified after first hook | Medium | Wrap the existing pool (delegate `obtain`/`free`/`freeAll` to the previous instance) instead of replacing it; verify each frame that the field still holds the mod's wrapper; if not, switch off cleanly. Keep the original objects and put them back on disable |
| 6 | Reflection on four private renderer fields, applied one at a time after the camera swap | A missing name on another game version leaves a half-installed state for up to three frames; old DecalBatches are disposed before success is known | Medium | Look up all four `Field`s first; only if all resolve, swap camera and set fields. Record the game version tested and refuse (one log line, one on-screen message) on a mismatch. Never dispose engine objects until the swap has succeeded |
| 7 | GL state not restored on exception, cull face left disabled | A throw between `glColorMask(false...)` and its restore blanks the screen; a leaked `glDepthMask(false)` breaks the next depth clear; the open-source engine re-enables culling each frame but 1.08 or another mod's pass may assume it | Medium | Put the whole draw in try/finally that sets colour mask, depth mask, depth func, depth test, blend, cull face and active texture back to the values found on entry (or the engine's known defaults), ends the shader, then `clearBoundTexture()` |
| 8 | Camera object replaced by a subclass that repurposes `position`, `direction`, `up` and scales `combined` | Other code mods reading `renderer.camera` (shadows, reflections, picking) get values that no longer mean "eye". Untested with Delver HD by the repo's own admission | Medium | Document the incompatibility by name; detect known renderer mods and start in first person with a message; expose the real eye and matrices through public accessors so other mods can cooperate; restore the original camera object on disable rather than leaving an inactive subclass in place |
| 9 | Input wrapper installs only when the slot holds the game's own processor; fixed F6/F7/-/= polled globally | Does not chain with other mods' wrappers (walking keys then act in first-person terms under a top-down view). F6 collides with Doom Delver's save key. No rebinding, no gamepad. Polled keys fire during overlays | Medium | Wrap whatever processor is present and delegate; read hot-keys from a small config file kept in the game's options/save folder (never in the Workshop folder, which Steam overwrites); pick defaults not used by the game or known mods; ignore hot-keys while an overlay has input; show the bindings in the greeting |
| 10 | Marks `Tile.seen` | Persisted in saves. Saves stay loadable without the mod (vanilla field, vanilla type), but the automap permanently reflects the mod's wider sight rule. Benign, yet it is a lasting change to a save | Low | Disclose it. Optionally mirror the vanilla rule exactly, or keep the mod's own memory in a non-saved array and leave `seen` to the game |
| 11 | Movement duplicated from `Player.tick` with literal constants; `rot`/`yrot` overwritten each frame | Diverges from the game if a data or code mod changes walk speed or the engine version differs: a silent balance change. Vanilla fields only, so no save risk | Low to Medium | Derive from the player's own fields where possible; state the engine version the sums were copied from; add a regression check comparing top-down and first-person speed |
| 12 | Static renderer state (`fogStart/fogEnd`, `Game.camera`) rewritten each frame | Restored on off, so low risk alone; conflicts with any mod that animates fog or swaps `Game.camera`. Not serialised | Low | Save the values found rather than re-reading the level's on restore; yield if another writer is detected |
| 13 | Failure policy: three strikes then off, log to stdout | Good practice. Gaps: GL state (row 7), colour constant (row 4), and no on-screen message telling the player why the view went away | Low | Show one `Game.ShowMessage` on self-disable; include the mod version and game version in the log line |
| 14 | Per-frame work (45 x 45 tile measure, entity scans for cursor targeting, sight rays every 8 frames) | No measured budget; low-end machines and large modded levels unknown | Low | Measure and publish a figure; cap work by view extent; offer a "simple" mode without the block-rise animation and overlays |
| 15 | Colour-only cues (red/yellow cursor, amber/pale ledge lines), animated reveal | Accessibility | Low | Add shape or thickness differences; option to disable the reveal animation |

Things the mod already does that match the practices found: no files written and no network in the player path; no mod-defined objects placed in saved structures; assets taken from the game's atlases at run time rather than bundled; an instant in-game off switch (F6); automatic stand-down in the editor, in menus and during cutscenes; a guard against being loaded twice; a visible "it is working" message; stated limits in the README.

### Gaps

- None of the risks above was reproduced by running the game; they come from reading the source. Rows 4, 5 and 7 in particular should be confirmed with a test (for example, force an exception in `World.draw`, or load alongside another code mod that replaces `decalPool`).
- Whether the 1.08 renderer calls `decalPool.freeAll` before or after the overlays that read `Color.BLACK` is unverified (order taken from the newer open-source `master`).
- Whether the bundled Delver JRE contains `com.sun.net.httpserver` is unknown.
- Interaction with Delver HD's renderer and with a real Workshop subscription is untested (stated by the repo itself).

---

## 7. Checklist: do's and don'ts for a Workshop-safe Delver code mod

### Takeaway
Safe means: additive, reversible, self-contained, honest. The checklist below is a synthesis; each line is tagged with where it comes from.

### Cited Findings

- Basis for the "Steam" lines: Valve may remove "for any reason"; prohibited conduct includes "uploading or linking to malicious software", "uploading materials that you do not own the rights to", "harvesting or otherwise collecting information about others", "posting advertisements ... and begging"; contributors warrant the work "was originally created by you". — [SSA §6](https://store.steampowered.com/subscriber_agreement/); [Steam Online Conduct](https://store.steampowered.com/online_conduct/)
- Basis for the "Delver" lines: data merge order, default-enabled mods, disabled scripting, zlib source versus copyrighted game data. — [ModManager.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/game/ModManager.java); [README.md](https://github.com/Interrupt/delverengine/blob/master/README.md); [LICENSE.txt](https://github.com/Interrupt/delverengine/blob/master/LICENSE.txt)
- Basis for the "patching" lines: "DO NOT use a Replace patch unless absolutely necessary."; optional patches "will be ignored"; "Harmony should be a last resort."; "Postfix patches tend to be the most compatibility friendly". — [ModTheSpire wiki](https://github.com/kiooeht/ModTheSpire/wiki/SpirePatch); [Stardew modding wiki](https://stardewmodding.wiki.gg/wiki/User:Pepoluan/Harmony); [Caves of Qud wiki](https://wiki.cavesofqud.com/wiki/Modding:Harmony)
- Basis for the "libGDX" lines: mutable `Color` constants; SpriteBatch state assumptions; Delver's bound-texture cache. — [Color.java](https://github.com/libgdx/libgdx/blob/master/gdx/src/com/badlogic/gdx/graphics/Color.java); [libGDX wiki, SpriteBatch](https://libgdx.com/wiki/graphics/2d/spritebatch-textureregions-and-sprites); [GlRenderer.java](https://github.com/Interrupt/delverengine/blob/master/core/src/main/java/com/interrupt/dungeoneer/gfx/GlRenderer.java)
- Basis for the "page" lines: preview under 1 MB in JPG/PNG/GIF; tags printable, no commas, 255 characters; optional change note per update. — [ISteamUGC](https://partner.steamgames.com/doc/api/ISteamUGC)

### Inferences

**Do** (S = follows from Steam rules, D = from Delver's engine, C = from other modding communities, L = libGDX, GK = general practice)

Content and packaging
- Ship only files you made: your compiled classes, `main.txt`, your own preview image, `modInfo.json`. (S, D)
- Publish the source and say where; keep the classes un-obfuscated and built from that source. (GK, S)
- Keep the uploaded folder minimal; strip developer tooling from the release build. (GK)
- Reference game art by atlas/region name at run time so texture packs keep working. (D)

Behaviour in the game
- Touch nothing on disk; if settings are needed, write one small file in the game's own options/save folder and document it. (D sandbox intent, S)
- Keep every mod-defined object out of anything the game saves; write only vanilla-typed values into vanilla fields. (D: Kryo saves)
- Resolve all hooks before installing any; on any miss, install nothing and say so once. (C)
- Prefer additive hooks that run after the game's own code; wrap and delegate rather than replace. (C)
- Restore every shared thing you change (GL state, static fields, input processor, colour constants) on every exit path, with try/finally and a second restore point at the start of the next frame. (L)
- Stand down automatically in the editor, menus, cutscenes and when another mod has taken the same hook. (GK)
- After repeated failure, switch off, restore the game's own objects, and tell the player on screen. (C)
- Give every feature a toggle and every key a rebind; offer a reduced-effects mode. (GK)
- Measure frame cost and state it. (GK)

The Workshop page
- Lead with what it is, then in bold what it requires, how to check it is working, how to turn it off, and what happens to saves. (GK)
- State plainly what the code does and does not do: no network, no file writes, no game files changed by this mod; and, separately and honestly, what the required loader does. (S, GK)
- List compatibility in three groups: tested with, known conflicts (by name), untested. Give the game version tested. (GK)
- Upload as Hidden or Friends-only first; test from a real subscription with the local copy removed; then make it public. (repo `UPLOAD.md`, GK)
- Write a change note for every update; tag a source revision to match. (S: change notes are optional but are the only audit trail)
- Use the Workshop's existing categories honestly (Gameplay or Misc); preview under 1 MB PNG/JPG. (S)
- Protect the publishing account (Steam Guard); updates reach every subscriber automatically. (GK, 2026 incidents)

**Don't**

- Don't modify, replace or redistribute `delver.jar`, or bundle any Delver texture, sound, level or other game data. (D licence, S §2.G)
- Don't bundle anything that runs outside the game (`.exe`, `.bat`, standalone `.jar`, installers) or ask players to paste launch options that execute files from the Workshop folder. (S conduct rule 6 risk; GK from 2026 incidents; and note the status of the two items that do this)
- Don't open sockets or ports, make web requests, collect or transmit any information, spawn processes, or read outside the game folder, even behind a switch, in the shipped build. (S, D sandbox intent)
- Don't include third-party copyrighted assets, other mods' files, or trademarks you have no right to; credit and link instead. (S §6.D, conduct rule 8)
- Don't mutate libGDX or engine shared constants (`Color.BLACK`, `Color.WHITE`, static colours in `GlRenderer`). (L)
- Don't leave GL state changed, a texture bound behind the engine's cache, or a batch open. (L)
- Don't put mod classes into `level.entities`, tiles, inventory or any other saved structure; don't leave a temporarily altered saved field (level ambient/fog, player stats, key bindings) in place across a tick. (D)
- Don't replace a whole engine object or method when wrapping will do; don't dispose engine resources you did not create until your replacement is confirmed working. (C)
- Don't retry a failing hook every frame, and don't fail silently. (C)
- Don't hard-code hot-keys, especially ones used by the game or by mods likely to be installed together (F6 is taken by Doom Delver). (GK, section 5)
- Don't claim compatibility you have not tested, and don't say "changes nothing" if the required setup changes something. (S: misleading content; GK)
- Don't ask for ratings, favourites or donations on the page in a way that reads as begging or manipulation. (S conduct rules 5 and 10)
- Don't point players at removed or unavailable items as an install path. (section 1 finding)

### Gaps

- This checklist is a synthesis; Steam publishes no official "code mod" checklist, and Priority Interrupt publishes no Workshop policy for code. Lines tagged GK have no citation.
- The single most important open question for this mod is outside what research can answer: why Steam removed the two loader-carrying items, and whether an item containing only `.class` files and no out-of-game executables would be treated differently. Only the item owner can ask Steam Support.
