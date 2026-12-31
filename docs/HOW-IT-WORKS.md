# Delver Diorama in full

A code mod for [Delver](https://store.steampowered.com/app/249630/Delver/) (v1.08) that turns it into a top-down
roguelike in 2.5D: the same game, seen from above and from one corner, as in an isometric game, with the roof cut
away, walked with the keys along the screen and aimed with a cursor.

It changes none of the game's files or saves and writes one small settings file of its own. It needs Harminoff's Mod
Loader; without a code mod loader the game ignores the mod's code and plays in first person as always.

## Setting up

Once, for all of Harminoff's mods. Anybody whose game already runs them (with the loader the Delver HD app, the Doom
Delver importer or the Multiplayer setup put in `delver.jar`) need do nothing for this mod to run. Its settings window
comes with Harminoff's Mod Loader, so they subscribe to that as well to have it.

1. Subscribe to the mod and to Harminoff's Mod Loader (Workshop item `{LOADER_ID}`: the number is in
   `workshop\loader-id.txt`) and let Steam download them.
2. On Windows: in Steam, right-click Delver > Manage > Browse local files, click `steamapps` in the address bar, open
   `workshop > content > 249630 > {LOADER_ID}` and double-click `Install.cmd`.
3. Press Play in Steam.

On a Steam Deck, for step 2: in Delver's Properties > Compatibility, force the current stable Proton. Then, in Desktop
Mode, paste in Konsole:

```
bash ~/.local/share/Steam/steamapps/workshop/content/249630/{LOADER_ID}/install.sh
```

It is made to run there through Proton, but has not been tried on a Deck yet.

An old launch line of Delver's that names one of Harminoff's mods has to be taken out before unsubscribing from that mod.

## Playing

| | |
|---|---|
| Walking keys | move up, down, left, right on the screen |
| Mouse | moves the cursor; you attack and shoot towards it. You are drawn facing the way you last walked, until you fight or move the cursor: then you are drawn facing it |
| Use | works on what the cursor is on, else on what you stand next to |
| Ladders | walk into a ladder to climb it, away from it to go down; a line under you says so when you stand by one. A ladder is drawn whole, on up past where the walls are cut off |
| F6 (F7 beside Doom Delver) | top-down / first person |
| F9 (F11 beside Doom Delver) | tilt-shift: soften the top and bottom of the picture, as in a photograph of a small model |
| - and = | zoom out / in |
| Q and E | turn the view a quarter round, to the left and to the right, to see a place from its other sides |

Q and E are the game's own keys to drop and to use. While the view from above is on they turn the view, and the
game's two actions move to keys nobody has: with the game's usual keys **F is use and G is drop**. The mod says
which keys as a game starts, and the game's own lines (`F: OPEN`) name the new one. In first person the game's
keys are as they always were. To keep E and Q for the game, give the turning other keys in the settings,
or none.

Everything else (attack, inventory, hotbar, map, menus) is the game's own.

### With a controller

The game can be played with one alone, from the main menu on; only its list of mods needs the mouse. Pick it up and
play; touch the mouse or a key to go back. The buttons are the game's own, as set in its options (those below are its
usual ones for an Xbox controller), and the ones it leaves without a use do the rest:

| | |
|---|---|
| Left stick | walk along the screen, slower when pushed less |
| Right stick | aim; let go, you face the way you walk |
| Right trigger | attack the monster marked: the one nearest the way you aim or face, or, standing still, one close by on any side |
| Left trigger | drop what you hold |
| A | use what you stand next to |
| X, Y, LB and RB, Start | inventory, map, hotbar, pause. In the inventory the left stick moves the pointer and A takes hold |
| B | jump; back, in menus. The game can jump but has no button for it, and forgets one set in its options when it is next started |
| Back | top-down / first person |
| D-pad up and down | zoom in / out |
| D-pad left and right | turn the view a quarter round (not beside Doom Delver, which saves and loads with them) |
| Right stick pressed | tilt-shift |
| Beside Doom Delver | B its menu, left stick pressed jumps, D-pad left saves, D-pad right held loads, D-pad up and down zoom its map while that is open |

A controller switched on after the game was started is found when you next pause; it can take some ten seconds.

On screen: four corners round the monster that will be hit (red under the cursor, amber when the mod picked it
for you), your own health bar over your head, in a pale frame (green while you are poisoned; with the inventory or
a menu open the game's own is in its corner, with the numbers), a health bar over a monster that has been hurt, a `!` over one at the moment it notices you, an arrow at
the screen's edge towards a monster in sight but off the screen, a square round the cursor on a thing to pick up
and a diamond on a thing to use, a small arrowhead beside a monster that stands higher (pale blue, pointing up) or
lower (orange, pointing down) than you, and a gem by your health bar that grows and turns gold the better lit (and
so the easier to notice) you are.

Whatever is in the air has a shadow on the ground straight under it, smaller and fainter the higher it is: you in
a jump, monsters that fly, arrows, spells and things thrown.

What would be between the camera and you is taken out of the way: vines and the like that hang from ceilings are
not shown (those on walls at the back of the picture stay), and under a bridge the world is cut off below the bridge. The bridge itself
stays, in its own wood, over whoever is under it, with a window in its boards round you. The walls on your side
of a room stand as high as they are, in the same way: see-through in a round window about you, and about each
monster you can see, where the floor behind them shows through them. So do a pillar, the corner of a
doorway and a thin wall between two rooms, when you are behind them, and the rock that lies behind such a wall,
up to three tiles deep. What is built to stand like a wall (an arch, a beam, a stack of blocks, a shelf) has the
same window in it while it stands before you or beside you.

## Settings

On the main menu, **Mod Tools > Diorama settings**, with the mouse, the keys or a controller. Every setting is there, on five
pages: the picture, walls and ground, fighting and marks, keys, controller. Each change counts at once. To change a key,
choose it and press the new one, or pick it from the list; if another of the mod's keys has that one, the two swap. Buttons
are picked from a list, and pressing one says which it is. **Defaults** puts everything back.

The Mod Tools button comes with Harminoff's Mod Loader. Without that item the mod plays the same and has no window.

The settings are kept in `save/delver2d.txt` in the game's folder, the only file the mod writes. Nobody needs to open it.
These are its lines:

| | |
|---|---|
| `toggleKey`, `tiltShiftKey`, `zoomOutKey`, `zoomInKey` | the four keys, by name (`F6`, `Tab`, `-`, ...) |
| `turnLeftKey`, `turnRightKey` | the keys that turn the view, by name (`Q`, `E`), or `None`. A key the game has for something else is the mod's while the view from above is on, and that action moves to the first of F, G, R, X, C, V, Z, T that nothing has |
| `padViewButton`, `padTiltShiftButton`, `padMenuButton`, `padJumpButton` | the controller's buttons for the view, the tilt-shift, going back and jumping, by the numbers the game's options show; -1 for none. One you give to something in the game's options keeps to that |
| `tiltShift`, `zoom` | the tilt-shift and zoom you last used (kept for you) |
| `baseLight` | light on unlit places: 0 as dark as the game, 1 usual, up to 2 |
| `autoAim` | with nothing under the cursor, aim at the nearest monster ahead |
| `hideUnseen` | do not show monsters you could not see from where you stand |
| `buildAnimation` | tiles drop into place as you first see them, and fall away once you have left them behind; off, everything you have seen is simply there |
| `keepBehind` | how near you, in tiles, ground you cannot see any more stays (high ground drawn as rock too, such as the land round a sunken room): 6 usual, 3 or more, or 0 so that none ever falls away |
| `standingWalls` | the walls on your side of a room stand as high as they are, with a round window in them, and in the arches, beams and the like that stand before you, about you and about each monster you can see; `false`: they lie flat, and hide no floor |
| `playerBar` | your health bar over your head; off, it is the game's, in the corner of the screen |
| `healthBars`, `alertMarks`, `arrows`, `lightMeter`, `levelMarks` | the on-screen aids, each on its own switch |
| `clearOverhead` | do not show what hangs overhead (vines, pipes), nor pictures on walls that are cut down, nor the rock over low doorways and galleries, and cut the world off under a bridge you are under |
| `terrainShading` | shade walls by the way they face and darker towards their foot, lift the floor you can walk to from where you stand a little, dim ground below your level (and the walls of a pit with it), light the brink of a drop that faces away from the camera, and tell the steps of a flight of stairs apart: each a shade of its own, the higher the lighter, with a shadow at its foot, and a ramp shaded as steps |
| `heightTints` | tint ground by its height against yours, in plain steps: cooler and darker below you (three steps), warmer and lighter above (two); off, lower ground only goes darker by degrees. Needs `terrainShading` |
| `figureLight` | light you and the monsters to go with the floor you stand on, lighter at the head and darker at the feet, with soft shadows in place of the game's purple ones; off, as the game lights them |
| `lookAhead` | how far the picture moves towards the cursor: 0 not at all, 1 usual, up to 2 |
| `screenShake` | how much the picture shakes when you hit, are hit, or something blows up: 0 not at all, 1 usual, up to 2 |
| `hitFlash` | whoever is hit flashes white for a moment |

## How it works

Once a frame, before the game's own turn (`java-src/delver2d/Main.java`):

- **TopCamera** sits where the renderer keeps its camera and looks down on the player at a slant from the
  south-east, or from another corner once the player has turned it (a quarter round at a time, eased over a
  moment), through a wide lens from near by (what stands higher is a little larger and
  the levels slide over one another as it moves), so the game draws its own world, lights, sprites and particles
  in 2.5D. Ceilings and walls facing away disappear
  by back-face culling, everything a little over the player's head is cut off (an oblique near plane), and the
  first-person weapon pass is clipped away.
- **LogicCamera** is given to the game's rules (`Game.camera`), still looking out of the player's eyes at whatever
  the cursor is on, so melee, bows, wands, use and pick-up work unchanged.
- **Controls** keeps the walking keys from the game and pushes the player along the screen with the game's own
  sums; it owns the cursor and turns the player to face it. It keeps the two keys that turn the view from the
  game as well, and hands the game's own key for an action that had to move when the player presses its new one.
- **Pad** reads a controller's sticks through the game and keeps them from its first-person walking and turning;
  **Controls** walks and aims by them. It gives the buttons the game has no use for theirs, and looks, on a thread
  of its own, for a controller switched on late. **Doom** is all this mod knows of Doom Delver.
- **Sight** works out what the player can see (walls and shut doors block) and remembers it in the game's own
  `seen` marks, so the game's map fills in to match and memory survives saving.
- **World** draws, after the game's world: rock as blocks with tops (the game only draws wall faces; a top wears
  the stone of the walls round it, at half its light: of the looks of the walls within two tiles, the one most of
  them have, the plainer counting for more, and none that is a picture and not a stone, a furnace, a niche, a
  door, shelves, which is told by drawing each look very small, reading it back and comparing its middle with
  its rim and its parts with one another, so it holds for texture packs and other mods' walls too, a look that is
  see-through or as good as black counting for nothing; land over the cut drawn as rock (high ground out of
  doors) wears its own ground, and so does the rock beside it with no stone of its own round about (the edge of
  a level out of doors, whose walls show the sky, wears the floor beside it), and all of
  that land the player knows has its light, not only its rim; high ground they can walk to, drawn as glass, has
  that same ground under the glass; sloping floor that rises through the cut has its ground laid where the cut
  took it away, not a hole; where there are only pictures the top is plain, in its wall's (or its
  ground's) colour; a place whose ceiling lies far under the cut is
  roofed in one flat dark colour, since the game draws no ceilings from above and its walls would stand loose;
  rock beside floor the player can see now is shown in full, a wall one tile thick round the place they are in,
  the walls of places they have left at half that, dim as those places are, and rock with no known floor beside
  it is black; rock with known floor behind it is laid flat on that floor, so that it hides none of it: its top
  and outer side go darker away from the room, into the black of the rock, so that it is not taken for more
  floor (the block at the corner where two such walls meet is laid flat with them; over where it lies
such a wall is then drawn again as high as it stands, last of all but a bridge overhead, farthest first, in its
own stone, growing from the floor when it first appears, and see-through in a round window about the player and
about each of the nearest monsters in their sight, so that there the floor behind it shows through it; rock
with known floor before it as well as behind, a pillar, the corner of a doorway or a thin wall between two
rooms, is laid flat and drawn standing in the same way; the faces the game itself drew of it cannot be made
clear, so while a window is on such a wall that stands before whoever the window is about, the game is had to
build that piece of the level without them, and its sides are drawn here in their place, in the light the game
had on them; rock behind a wall that is laid flat, up
to three tiles of it towards the camera, is laid flat with that wall and drawn standing with it; a fixed
model that stands a tile high or more before the player or beside them, a tree apart, is taken out of the
game's own drawing for as long and drawn here in the same window, in the light of the open place by it); other rock with open floor before it, known or not yet
  seen (and with `standingWalls` off, the pillars and thin walls too), stands as a block as high as the game has drawn its faces, and those faces show, also the ones into a place not yet
  seen; where a block's side goes on above the game's own face it wears that face's stone laid by height in
  the world, as the game lays it, so the courses run on), flat black
  over the floor of every place not yet seen, land
  above the cut as glass, a bridge or a deck above the cut in its own shape and wood (what the cut took off it
  is drawn last of all, over the picture and whoever stands under it, hiding them as a bridge does, but clearer
  in a round window about the player; who stands on it is drawn again over it), trees whole (the cut would
  leave a hollow cross of boards: what it took off is drawn over the picture from the cut up, farthest first, and
  a tree within a few steps of the player lets them be seen through it), the brink of a ledge that
  can be jumped up warmer and lighter (laid on as light, no line), shadows at the foot of walls and their rims a shade darker, the shadow of higher ground
  on lower ground or water behind it (a drop turned away from the camera shows no cliff, and without the shadow
  the two floors look like one; on water it is laid just over the waves the game draws), monsters whose heads are above
  the cut (as flat pictures, whatever the game or another mod draws them with), and the player with what they
  hold. In the stencil, whatever the game drew inside a place not yet seen (its walls,
  pillars and furniture are built into the level's mesh and cannot be switched off) is painted black.
- **Ground** times how the world comes and goes: floor drops into place and rock comes up in a wave out from the
  player as they first see it, and ground they have left behind and cannot see shakes loose and falls, the
  farthest first. Come back while it falls and it comes back up from where it has got to. Only the picture
  changes: the level, the player's memory of it and the map stay as they were. World draws every tile in its
  place as ever, takes a copy of the finished picture, cuts out the tiles that do not stand (counted in the
  stencil, like the places not yet seen) and puts those on their way back in as pieces of that copy, moved. So a
  falling tile has its own light, grass and shade on it, and nothing changes as it lands.
- **Props** keeps things whole through that. The game's pillars stand on the corners where tiles meet, and its
  flat pictures lean over the tile behind: each goes or stays with the ground, or the wall, it stands on.
- **Backs** makes the pictures of the player from behind, which the game has none of: it paints over the head,
  waistcoat and belt of the front pictures in their own colours when first needed, so no pictures ship with the
  mod and a pack that recolours the game's people gets backs to match. Like the fronts they go to the right, the
  head turned a little that way, and are mirrored for the left. If a mod puts somebody else in the
  player's place on the sheet, they are drawn from the front only.
- **Hands** puts what you hold in your hands. The game's pictures of the player have a dagger painted into the
  fist whatever you carry, so Backs takes it out of every one (Hands knows which dots it is, and where the fist
  is in each picture) and World draws the game's own picture of the thing you do hold there instead, with the
  fist over it: a blade follows the fist through a blow, a bow or a wand points at the cursor while you fight
  and the bow is seen drawn back, a potion or a loaf is held upright, and a shield or lantern is on the other
  arm. Seen from behind, what you hold is beyond you and you are drawn over it. Where a mod has put somebody
  else on the sheet nothing is taken out, and a sword is left to whatever is painted there.
  A shot leaves what you are seen to hold: an arrow the middle of the bow, a spell the end of the wand. The game
  starts shots from where the hand is in first person, which from above is the middle of you, so before each of
  the game's turns World puts the bow, wand or gun where it is drawn, and turns the shot that comes of it to
  pass through what you aim at. Where the end of the wand is in a wall the shot starts from you, as before. How
  steeply it flies is set as well, since from above there is no looking up or down: at the middle of the monster
  it is meant for, or of the first one standing in its way, or to pass at body height over the ground under the
  cursor. A shot that the game pulls down, an arrow, is sent a little higher for the fall on the way.
- **The light on you and the monsters** is worked out in World, by one rule for all of them: the light of the
  level at their feet, the moving lights, the lift of the floor you can walk to and the tint of its height, never
  all dark and never so bright that a pale monster by a torch is a white patch. The monsters are still drawn by the game: it remembers
  the light each was last drawn in, and that is what is set. The game's own shadows under them and under you are
  kept back while it draws, since they stain the pictures purple as well and run down the wall of a drop.
- **Quads** draws the walls, tops and sides this view adds, from the level's own sheets of textures. Delver HD
  has those sheets read smoothly and keeps each texture pixel crisp in its own shaders; read plainly here, the
  walls came out blurred beside the game's own floor. So the read here does the same: inside a texture pixel it
  is that pixel's colour, and only within a screen pixel of the line to the next does it blend the two, kept
  inside the texture's own place on the sheet. A sheet the game itself has smooth (a texture mod's choice), the
  sprites and the pictures made here are read as they were. Without Delver HD nothing changes.
- **TrueDepth** is for other mods that work on the finished picture, as Delver HD's filter does: they find
  where in the world each pixel is from the camera's place, direction and lens and from the picture's depth,
  and this view leaves none of those as they expect (the camera's fields say what the game needs for sprites
  and sounds, and the cut leaves depths that count from the cut, not from the eye). So once the world is
  drawn, and only where the picture's depth is kept where a mod can read it (the game's own is not), every
  pixel's depth is written again as a camera with a plain near and far side would have left it, and the
  camera's fields are set to the real eye, far overhead, with its real lens, until the next frame's own work
  is done; the game's eyes go on getting used to the light where the player stands. The game's sounds and
  rules run with the fields as they were.
- **Veil** marks monsters out of the player's sight, decoration hanging overhead, and pictures on walls that
  are drawn cut down, as hidden for the stretch of the frame in which the game decides what to draw, and unmarks
  them before the frame is over; the game's rules and saves never see it. Pipes and the like fixed high on walls
  are built into the level's mesh: for that same stretch they bear the game's mark for a thing drawn one by one,
  and the pieces of the level are built again in it, so the mesh is built without them (and with them again
  when the mod is switched off). Bridges and platforms are left in the mesh: the game does not draw at all
  what is taken out of it (it marks a model as built in again each time it comes to draw it), and a bridge
  would be gone from under the player's feet. It also tells the camera when the player is under a bridge, and
  the camera cuts the world off lower, under the beams the bridge's boards lie on.
- **Lintels** has the game build the pieces of the level's mesh again, just before it draws the world, without
  the rock over low ways through (the face the game draws from a low ceiling up to a higher one beside it, which
  from above hangs in the air over the floor). For as long as that building takes, each open tile's ceiling is
  made to meet its neighbours' at the corners, and no ceilings are built; the tiles are put back before it
  returns, so the game's rules, its collision data and its saves only ever see the level as it is. Building a
  piece puts the triangles of the fixed models in it into the game's collision table once more each time; those
  are taken out again after each building, or the table would grow with every step the player takes. Lower
  storeys keep their rock. Switched off, the game is told to build its pieces again itself.
- **Feel** watches who has lost health since the last frame, and from that has World fill their outline with white
  for a moment and TopCamera throw the picture a little: a short push the way the player strikes, a shake when
  they are hurt, and the game's own shake, which turns only the eyes of the first person. Neither that nor the way
  the picture goes towards the cursor moves the camera's place as the game knows it, and a shake does not move
  the player's aim.
- **Hud** draws the cursor and the on-screen aids over the game's own interface. Where it draws the player's health
  bar, the pictures of the game's own are swapped for empty ones while the game draws its interface. **Settings** reads and writes
  the settings file.
- **SettingsWindow** is the window in Mod Tools, named by `mod\DelverDiorama\tools\modtools.json`. It is the only class that
  names Mod Tools' classes, and only Mod Tools makes one, so the mod runs without them.

`Dev.java` is a small local test server (127.0.0.1 only). It starts only when the environment variable
`DELVER2D_DEV=1` is set, which `tools/devgame.ps1` does, and `tools/package-workshop.ps1` leaves it out of the
Workshop package altogether.

## Building

Needs a JDK (9 or newer) on the path and Delver installed.

```powershell
.\tools\build-java.ps1
```

compiles `java-src\` to Java 8 classes in `mod\DelverDiorama\java\`. To play it, link or copy `mod\DelverDiorama` into
`<Delver>\mods\` and switch it on in Manage Mods.

`lib\modtools.jar` holds the classes of Mod Tools, to compile against only: the loader's Workshop item brings them, and the
package script refuses to ship them. A newer one is made in the loader's repository with
`tools\build.ps1 -ApiTo "<this repository>\lib\modtools.jar"`.

`tools\devgame.ps1 -Dir <folder> -Setup` makes a private copy of the game for testing without touching the
installed game or its saves. `tools\package-workshop.ps1` and `workshop\UPLOAD.md` are for the Steam Workshop.

## Known limits

- The game tells controllers apart by name: one with "Sony" in its name, and all others as an Xbox one. Another
  kind may have its buttons and sticks mixed up until they are set in the game's options.
- A sprite that reaches more than a third of a tile into a place not yet seen is painted out there.
- Tiles at the very edge of the screen do not fall or drop in, they only go or appear: there is no picture of what is off the screen to move.
- The walls on the camera's side hide the floor behind them, a tile deep or more, and what lies on it, except in the windows about you and about the monsters you can see. Switching off See-through walls (`standingWalls`) lays them flat, and they hide nothing.
- Under a bridge the whole level above turns to glass. The bridge does not: it stays wood, with a window round you.
- Land above the cut is glass only where the player can walk to it from where they stand, within fourteen tiles, through places they know (down any drop, up a jump, up ladders, over bridges). The rest is drawn as rock and what stands on it is hidden. A lift or a teleporter does not count as a way up.
- Monsters that never move (traps, slimers) are not auto-aimed at and get no health bar until they notice you.
- Tested with Delver HD's code mod running alongside (its monsters are models, not sprites): its shade, its
  light and its finish on the picture work from above. What Delver HD only does within some tiles of the eye
  (the haze and shadows of torches, its drawn flames and sparks, mist) needs a Delver HD built on or after
  10 December 2026, which measures from where this mod's camera looks (it reads `TopCamera`'s `active`, `fx`,
  `fy` and `fh`: keep those names). With an older one they only show close to the middle of the picture. Not
  yet tried from a real Workshop subscription.
- Tested with Doom Delver and Delver HD together, with Doom's first maps imported: the gallery, the status bar,
  the automap, guns, the dagger, saving and loading. Doom Delver saves with F6 and loads with F9, so while its
  code runs this mod's F6 and F9 are F7 and F11; keys changed in the settings stay as they were set. While
  its automap is open this mod draws no marks, and - and = zoom only the map. No map has been played through.
