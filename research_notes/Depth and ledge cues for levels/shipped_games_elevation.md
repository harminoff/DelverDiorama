# Shipped games: how height levels, ledges, cliffs, pits and drops are made readable

Reading conventions used in every section below:

- **[DEV]** = statement by the game's developer or artist (primary). **[CRITIC]** = published review or article. **[PLAYER]** = forum or community post. **[CODE]** = read from shipped source code.
- **[read]** = I fetched and read the page. **[snippet]** = only the search-result summary was available (page returned 403/404 or was not fetched); treat wording as approximate.
- Statements are close paraphrases, not verbatim quotes, unless inside quotation marks. Exact wording is at the linked URL.
- Anything under "Inferences" is my own reasoning, not a sourced claim.
- Scope note: this round deliberately skips what the earlier notes already hold (Dwarf Fortress blue fog, 0fps voxel AO, Slynyrd, the Verdant "lit rim / shadowed face / cast shadow" cliff scheme, cartographic "higher is lighter", upper-left light, Diablo III/IV and Path of Exile clarity posts, Into the Breach UI).
- Correction to the earlier notes: the itch.io player post cited there as a CrossCode complaint (itch.io/post/10717666) is about a different game, a 2024 game-jam entry called Slime Stretch. See section 1.

---

## 1. CrossCode: what players and critics complained about, what Radical Fish said or changed, what fixes are proposed

### Takeaway
The complaint is consistent and narrow: in CrossCode's flat-shaded 2D top-down view two platforms on different levels can look identical, so players find out by jumping and failing, and the cost is a long re-walk. I found no evidence that Radical Fish shipped a visual fix; their one located statement accepts the problem as a general cost of 3D-in-2D. The fix players ask for most is exactly "tint by height, brighter is higher", followed by an on-demand level readout.

### Cited Findings
- **[PLAYER] [read]** Thread starter says it is usually impossible to tell the height of platforms relative to each other, and that you only find out by trying. A second player agrees that about half the time the height of a platform cannot be seen. — [Steam, "Horrible platforming"](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/)
- **[PLAYER] [read]** Proposed fixes in that thread, in order of appearance: (a) colour platforms by height, brighter for higher and darker for lower, or some other height indicator; (b) show each platform's level number (0, 1, 2, 3) in the game's inspect mode; (c) an optional accessibility "height flag"; (d) better "tells" for spots that can be jumped. — [Steam, "Horrible platforming"](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/)
- **[PLAYER] [read]** Work-arounds experienced players describe: throw a ball at the platform, and if it impacts the platform is too high; use the aim line to test for a lower platform; if you can see shadows on it, it is low enough to jump. In other words players already use a probe (the projectile and aim line) as a height meter because the picture does not tell them. — [Steam, "Horrible platforming"](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/)
- **[PLAYER] [read]** Counter-view in the same thread: several players had no problem, said it became natural, or blamed impatience. The thread starter's reply was that wasted time is the real punishment. No developer reply appears in the 15 of 28 comments I could see. — [Steam, "Horrible platforming"](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/)
- **[CRITIC] [read]** A Switch review calls platform height the reviewer's only real criticism: it can be hard to read, and at worst a misread sends you back through several zones. — [WayTooManyGames review](https://waytoomany.games/2020/07/03/review-crosscode-switch/)
- **[CRITIC] [read]** Another review: because the view is top-down it is very hard to tell which level of cliff you can jump to; you miss because you could not tell the destination was a different height, then restart the route. The same review blames the lack of a jump button (jumping is automatic at edges). — [Superstar Reviews](https://superstarreviews.tech/crosscode-review/)
- **[CRITIC] [snippet]** Niche Gamer's review reportedly ties the difficulty of judging height and distance to the 16-bit look plus top-down camera. — [Niche Gamer review](https://nichegamer.com/reviews/crosscode-review/) (403 on fetch)
- **[PLAYER] [snippet]** In the long-running puzzle feedback thread a player reportedly says some late-game puzzles felt close to buggy because of the height ambiguity. — [Steam, "CrossCode Puzzle Feedback"](https://steamcommunity.com/app/368340/discussions/0/365172547944503260/?ctp=19&l=english)
- **[DEV] [snippet]** Radical Fish's own post on why the game auto-jumps reportedly says that in a 3D-in-2D game it is often hard to see the actual position of entities, that jump height is kept fairly low, and that the game was made three-dimensional so the player can walk on layers of different heights. It frames height as a core design element, not as a flaw to fix. — [ModDB, "CrossQuestion: Why do we use auto jump in CrossCode?"](https://www.moddb.com/news/crossquestion-why-do-we-use-auto-jump-in-crosscode) (403 on two fetch attempts)
- **[DEV] [read]** An interview with the lead developer about feedback-driven changes lists balance tweaks and quality-of-life menus as what player feedback changed. Height readability is not mentioned. — [itch.io blog interview](https://itch.io/blog/53052/how-crosscode-modernizes-classic-design-an-interview-with-felix-of-radical-fish)
- **[PLAYER] [read]** Same complaint in a different top-down game (Slime Stretch): height is really hard to read, and objects look a level below a platform when they are actually above it. This is the post the earlier notes mis-attributed to CrossCode. — [itch.io post](https://itch.io/post/10717666)
- **[PLAYER/DEV, games not identified] [snippet]** Other itch.io threads surfaced by the same search show the same pattern in small top-down games: a player says flat solid colouring makes the ground level hard to discern; one developer says they tried a spotlight or markers, found them ugly and dropped them; another suggests darker variants of the same ground texture for lower levels; another plans a marker that highlights the blocks in front of the player. I could not confirm which post says which. — [itch.io post A](https://itch.io/post/2975924), [itch.io post B](https://itch.io/post/12326841), [itch.io post C](https://itch.io/post/3713893)

### Inferences
- The CrossCode failure is specifically "same texture, same value, different level, no visible face between them". Every fix players propose is a per-level value code or a level readout; nobody asks for better cliff art. For the mod this argues for extending the existing "blue dusk below the player" with a symmetric cue for ground ABOVE the player (a small warm/bright lift per level, capped), so that the three classes "below me / my level / above me" are separable by value alone even when no face or shadow is visible.
- The probe behaviour (ball impact, aim line) suggests a cheap, non-intrusive cue the mod could add: change the aim reticle or cursor marker when the tile under it is on a different level from the player (for example a small up or down tick, or a colour shift), instead of painting the whole scene.
- An on-demand overlay (hold a key to see level steps) is requested independently in CrossCode and in Warhammer 40,000: Gladius (section 6). It sidesteps the "markers are ugly" objection because it is off by default.
- Because CrossCode auto-jumps at edges, a misread is punished immediately. Delver has free jumping, so the equivalent risk is walking off a drop that cannot be climbed back; the mod's amber "can jump back up" rim already addresses the right question.

### Gaps
- I could not read the Radical Fish auto-jump post itself (403) so the developer wording is second-hand. I found no patch note, devlog or interview in which Radical Fish add or change a height cue.
- I found no dedicated analyst article or video essay on CrossCode's elevation problem with a worked-out fix; the proposals above are all from players.
- TV Tropes' "Depth Perplexion" page, which catalogues this problem across games, returned 403.

---

## 2. How the named shipped games show elevation (those with a describable technique)

### Takeaway
Developer-authored descriptions of elevation cues are rare; most of the named games have none that I could find. The useful primary material is: a two-light split (straight-down key for the ground plane, side light only for edges), isometric art's three-value limit, Brogue's dedicated "brink" tile in the pit's own colour, a blue-mix-plus-squared-dimming formula for lower layers, and two studios saying outright that changing the view (rotating, or switching to side view) is how they solve height.

### Cited Findings
**Brogue (chasms and holes)**
- **[CODE] [read]** Brogue CE defines the chasm glyph colour as `chasmForeColor = {7, 7, 15, 4, 4, 8, 0, false}` on a black background, and gives the walkable rim its own tile type, CHASM_EDGE, described in-game as the brink of a chasm: an ordinary floor glyph in white on a background `chasmEdgeBackColor`, a dynamic colour running from `{5, 5, 25, 2, 2, 2, 0, false}` to `{8, 8, 20, 2, 2, 2, 0, false}`. Holes made by collapsing floor use the same pair (HOLE, HOLE_EDGE). The rim tile carries a flavour line about cold wind rising from below. — [BrogueCE Globals.c](https://raw.githubusercontent.com/tmewett/BrogueCE/master/src/brogue/Globals.c) (first 100,000 characters read)
- **[PLAYER/wiki] [snippet]** Stepping into a visible chasm tile triggers a confirmation prompt first. — [Brogue wiki, Falling](https://brogue.fandom.com/wiki/Falling)

**Phylactery (isometric-style dungeon crawler where falling off a ledge kills)**
- **[DEV] [read]** Nearly all colour comes from lighting; environment materials are just different greys. One directional light points straight down to give strong silhouettes so the player can read the playable area and where they can stand. A second directional light runs along one horizontal axis only to show the edges of the geometry and add colour. Camera is very zoomed out with a narrow field of view, which the author says gives the flat, vertical look; depth of field adds to the sense of height. The author contrasts this with Diablo-style games where a nav-mesh makes ledges harmless. — [80.lv, "Verticality in Isometric Level Design"](https://80.lv/articles/verticality-in-isometric-level-design)

**Monument Valley**
- **[CRITIC + DEV] [read]** Isometric art is by nature built from a palette of only three colours (one per visible face direction); the lead artist says they deliberately removed tools from the artist's toolbox, which forced every polygon to be justified. — [Kill Screen](https://killscreen.com/monument-valley-elegance)

**Zelda: Echoes of Wisdom / Link's Awakening remake**
- **[DEV] [snippet]** The director says the question of how far something goes up and down is easier to check in side view, while how big it is reads better top-down; the game (like the Link's Awakening remake before it) therefore has both views, and for the top-down view water had to be built as a 3D cube rather than a flat surface. — [Nintendo, Ask the Developer: Echoes of Wisdom](https://nintendo.com/sg/interview/bdge/index.html)

**Triangle Strategy / Octopath Traveler (HD-2D)**
- **[DEV] [read]** Producers say Octopath had a fixed camera but a tactics game needs the map to rotate 360 degrees, and that making maps observable from all sides took a lot of resources. — [The Outer Haven, citing a 4Gamer interview](https://theouterhaven.net/2022/05/triangle-strategy-had-challenges-in-making-hd-2d-art-style-work)
- **[DEV] [snippet]** Octopath's developers reportedly said early builds did not have enough depth in the view and looked uninteresting; depth came from adding 3D elements and lighting to the pixel art. Tilt-shift and depth of field are named as defining post effects by a secondary source. — [Siliconera, developer Q&A](https://www.siliconera.com/project-octopath-traveler-developers-answer-project-started-troubles-developing-hd-2d/), [Wikipedia, HD-2D](https://en.wikipedia.org/wiki/HD-2D)

**Tunic**
- **[CRITIC] [snippet]** A review notes the fixed isometric angle sometimes hides the view and that it is not always clear whether certain platforms are at the same reachable height. — [Wireframe review](https://wireframe.raspberrypi.com/articles/tunic-review-sly-fox-adventure-is-more-than-just-a-zelda-bootleg)
- **[DEV] [snippet]** The developer uses that ambiguity on purpose: with an orthographic camera vertical lines always line up, which makes it easy to hide things. (Already in the earlier notes; the Unity blog page returned 404 again at both old and new URLs.) — [Unity blog on Tunic](https://blog.unity.com/games/smoke-mirrors-and-scrolling-textures-behind-the-scenes-of-tunic)

**BEACON (top-down sci-fi roguelike with tall terrain)**
- **[PLAYER + DEV] [read]** Player: lower terrain and enemies behind higher terrain are completely hidden, leading to walking off unseen ledges. Developer reply: camera rotation would need too much rework of existing areas; enemy silhouetting is planned; they will try to make such level layouts rare in generation. — [itch.io thread](https://itch.io/t/225127/issue-enemies-and-terrain-obscured-by-high-elevation-areas-in-the-foreground-no-ability-to-rotate-camera-to-compensate)

**Warhammer 40,000: Gladius (hex strategy with low cliffs)**
- **[DEV] [read]** A publisher/developer representative: this was an ongoing argument during development; part of the team wanted to remove hills because they are unclear; and "We've been struggling to make them clear visually and so far nothing has quite worked." — [Steam thread](https://steamcommunity.com/app/489630/discussions/0/2534848209921676046)

**Baldur's Gate 3**
- **[PLAYER] [snippet]** Complaints are about the camera on vertical maps, not about shading: when a unit is on an upper floor under a roof the roof blocks the view; from a low position it is hard to target enemies above. A later article says positioning and verticality are much easier to manage in the default top-down view than in a third-person mod. — [Steam thread 1](https://steamcommunity.com/app/1086940/discussions/0/3808408747684510668), [Steam thread 2](https://steamcommunity.com/app/1086940/discussions/0/3808408963762436751), [GFinity](https://www.gfinityesports.com/article/im-sorry-but-third-person-is-kind-of-a-masterstroke-in-baldurs-gate-3)

**Final Fantasy Tactics / tactics games**
- **[secondary guide] [snippet]** The recent FFT re-release's tactical view lets the camera rotate freely, described as making terrain easier to read and hidden enemies easier to spot. — [Game8](https://game8.co/games/Final-Fantasy-Tactics/archives/541793) (403 on fetch)

**XCOM 2**
- **[DEV] [snippet]** Firaxis environment artists reportedly say that because XCOM leans so heavily on the grid they must always weigh how a visual decision affects readability from the game camera, and that window, door and building sizes were standardised early. Nothing on the floor cutaway itself. — [80.lv, "Environment Storytelling in XCOM 2"](https://80.lv/articles/environment-storytelling-in-xcom-2/)

### Inferences
- Brogue's design is the most transferable single idea: the last walkable tile before a pit is a different tile class whose BACKGROUND takes the pit's colour family (dark saturated blue, roughly 5 to 8 percent red and green, 20 to 25 percent blue if, as I understand the engine, components are on a 0 to 100 scale), while the pit interior is nearly black with a faint blue pattern. The mod's "darkened band along the rim" could be hue-shifted toward the dusk blue in proportion to the depth of the drop, so the rim itself previews what is below instead of only being darker. The interpretation of the eight numbers as (R, G, B, three per-channel random ranges, a shared random range, a "dances" flag) on a 0 to 100 scale is my recollection of the engine, not something the fetched page stated.
- Phylactery's two-light split maps directly onto overlay passes: treat "tops" and "faces" as two separate value groups. All walkable tops stay inside one bright, narrow value band (the straight-down light); all faces are lit only by the side light. The mod already darkens faces by facing; the new part is to keep the tops' own variation small so that tops never overlap faces in value.
- Monument Valley's three-value limit suggests quantising face shading to a few fixed steps (top, lit side, shadow side) and not letting gradients, AO and dusk push a top into a face's value range.
- Three independent studios (Nintendo/Grezzo, Square Enix, the FFT re-release) solve height by changing the view rather than by shading. If the mod has more than one camera mode, a momentary tilt or rotate may be worth more than another shading layer for the hidden-face case.

### Gaps
- No developer or artist statement about elevation cues was found for: Hades, Bastion, Transistor, Death's Door (its Unity blog post returns 404), Hyper Light Drifter, Minecraft Dungeons, Diablo II, Divinity: Original Sin 2, Tactics Ogre, Sea of Stars (interviews cover lighting and platformer-style traversal but not height readability), Eastward, Don't Starve, Teleglitch, Cogmind, Caves of Qud. Searches returned only general art-direction commentary. Cogmind, Caves of Qud and Don't Starve have essentially flat play fields, which may be why.
- I could not find Firaxis describing the XCOM multi-storey cutaway, nor the original FFT's tile-height readout, in a citable source.
- The Echoes of Wisdom wording is from a search summary; the exact chapter of the interview was not fetched.

---

## 3. Value and colour grouping per height tier; fog in pits; darkened lower floors

### Takeaway
Where a concrete recipe exists, it is "mix toward a cool blue and dim non-linearly with depth"; the opposite direction (tint higher tiles darker) is also suggested in the wild, so the direction is a convention that must be held consistently, and darkening collides with any game where darkness already means "unlit". I found no art-director statement prescribing a fixed value step per tier.

### Cited Findings
- **[DEV, hobby project] [read]** A multi-layer top-down renderer draws lower z-levels as a cross-section with a fade. Its fragment shader takes a per-layer factor, computes `u = 1 - clamp(factor, 0, 1)`, blends the texel toward a fixed cyan-blue `vec4(0, 0.75, 1.0, 1.0)` with `mix(BLUE, color, u)`, then multiplies by `u * u * light * light`. So lower layers become both bluer (linear in depth) and darker (quadratic in depth); alpha is left untouched. Hidden layers are not drawn at all. — [rubenwardy blog](https://blog.rubenwardy.com/2019/04/24/rendering-multi-z-layer-topdown-map-using-SFML)
- **[CODE] [read]** Brogue's pit palette is the same idea in two fixed steps: brink = dark saturated blue background, pit = near black with faint blue. — [BrogueCE Globals.c](https://raw.githubusercontent.com/tmewett/BrogueCE/master/src/brogue/Globals.c)
- **[PLAYER] [read]** CrossCode players ask for brighter = higher, darker = lower. — [Steam, "Horrible platforming"](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/)
- **[PLAYER] [read]** In a Godot thread on identical tiles at different heights, the first answer suggests the opposite: make the higher tiles slightly darker than the lower ones. Other answers: a border shader; recolouring the tile texture so borders differ; an overlay material in multiply mode (or faint alpha) whose colour is a function of world height; and turning on ambient occlusion, with a warning that it needs tuning. No numbers are given. — [Godot forum](https://forum.godotengine.org/t/making-different-height-levels-in-gridmap-more-distinctive/137168)
- **[PLAYER] [snippet]** In Cataclysm: DDA's forum the suggested way to show lower z-levels is greying them out, but another thread notes the game already uses greying to mean low light. — [CDDA forum, above-ground z-levels](https://discourse.cataclysmdda.org/t/above-ground-z-levels-why-are-they-not-in-yet/1229?page=4), [CDDA forum, grayed-out tiles](https://discourse.cataclysmdda.org/t/grayed-out-tiles-havent-checked-c-dda-updates-for-a-while/1870)
- **[DEV] [snippet]** Project Zomboid's rule for which floors to hide: only the upper levels of the building you are inside or directly outside are hidden; other buildings' upper floors and roofs stay visible. — [Project Zomboid devblog](https://projectzomboid.com/blog/?p=3389)
- **[PLAYER] [read]** Going Medieval: slicing by level does not give a clean view because walls and furniture of the floor above still show; there are only two camera steps per level. No developer reply in the thread. — [Steam thread](https://steamcommunity.com/app/1029780/discussions/0/4361250086034818336)
- **[DEV] [read]** A procedural isometric game added four fixed elevation levels after finding that large areas looked plain and flat even though the height map had contours; each level is a base layer plus an overlay layer joined by sloping connector tiles. — [Macrocosm devlog, "Adding elevation"](https://kwgames.itch.io/macrocosm/devlog/557256/adding-elevation)

### Inferences
- The rubenwardy formula is a ready template for the mod's dusk: `colour = mix(duskBlue, scene, u) * u^2` with `u` falling per level below the player and clamped. The quadratic term means the first level down is only mildly dimmed (for `u = 0.85`, brightness about 0.72) while three or four levels down is strongly dimmed, which keeps a one-step drop readable as "walkable-ish" and a deep pit as "void". Since the mod draws translucent quads rather than re-shading, the equivalent is a quad of the dusk colour whose alpha rises linearly plus a black quad whose alpha rises faster; this is my translation, not from the source.
- Darkness in Delver already means "unlit dungeon". The CDDA conflict suggests keeping the below-player cue primarily a HUE shift (toward blue) and only secondarily a value drop, and keeping the above-player cue a hue shift the other way (warm), so that neither is confused with torchlight falloff.
- Four tiers is where one developer stopped; with a capped dusk the mod effectively has "0, 1, 2, 3+ levels down". Making those four steps visibly discrete (banded) rather than continuous would match how players in sections 1 and 6 ask for level NUMBERS, not smooth gradients.
- The Godot thread's contradictory "higher = darker" advice shows there is no innate direction once cast shadows are absent; the mod should make sure its direction agrees with its own cast shadows (shadow falls on lower ground, so lower = darker/cooler).

### Gaps
- No art-director source giving a specific value step per tier, a warm-high/cool-low palette rule, or a saturation-with-depth rule for a shipped top-down game was found beyond what the earlier notes already hold.
- Nothing citable on The Sims' or XCOM's treatment of lower floors, on RimWorld z-level mods (beyond the earlier notes), or on fog planes in pits in a named shipped game.

---

## 4. Cliff face and cliff lip treatment (gradient, material, vertical exaggeration, lip highlight)

### Takeaway
New material here is thin. What I found supports three points: commercial RPG tilesets fix the drawn face at a constant, exaggerated height so that "one level" always looks the same; the A Link to the Past look is an acknowledged cheat that tilts faces toward the camera more than the projection allows; and when faces are too low relative to the camera, art alone has been reported by a developer not to work.

### Cited Findings
- **[DEV/artist] [snippet]** A commercial tileset author's cliff mapping tutorial keeps cliff faces at a consistent three-tile height, shifts the cliff down one tile to keep that height when the plateau is one tile "deep", provides a dedicated tile that bridges cliff side to cliff foot, and states that player readability and navigation take priority over visual interest. — [Time Fantasy cliff walls tutorial](https://www.patreon.com/posts/tf-mapping-cliff-30783821) (403 on fetch)
- **[artist] [snippet]** An open cave tileset builds walls three tiles high: a ground-level section, a middle section, and a top section that fades to black. — [OpenGameArt, 3/4 view cave interior](https://opengameart.org/content/lpc-compatible-34-view-cave-interior) (403 on fetch)
- **[artist] [read]** A tileset maker who tried the A Link to the Past look for cliffs says many artists dislike it because it cheats a three-quarter view; in a true view the base of a cliff on both sides could only be seen from directly above. Their real problem was trying to support every cliff size and shape; they went back to a fixed step of one or two cliff heights on 24 px tiles, and noted that over-detailed cliff faces clashed with the rest of the set. — [Gumdrop Tiles devlog](https://robocelot.itch.io/gumdrop-tiles/devlog/434605/cliffs-will-haunt-me-until-the-day-i-die)
- **[PLAYER] [snippet]** Community analysis of A Link to the Past: walls are drawn top-down (splayed outward) while objects such as trees are a squashed three-quarter view. — [OpenGameArt, "Chapter 3: Perspectives"](https://opengameart.org/content/chapter-3-perspectives)
- **[DEV + PLAYER] [read]** Gladius: with low cliffs seen from a high strategy camera, the developer says nothing tried so far made them clear; players say the cliffs blend in when surrounding terrain (ruins) has a similar colour, and ask for a bigger height difference between low and high ground and for differently coloured rock. — [Steam thread](https://steamcommunity.com/app/489630/discussions/0/2534848209921676046)
- **[DEV] [read]** Phylactery uses a dedicated side light whose only job is to show geometry edges. — [80.lv](https://80.lv/articles/verticality-in-isometric-level-design)
- **[DEV, third-person game, principle only] [read]** Naughty Dog's lead designer describes quantising heights so that nothing sits in an ambiguous middle: the character can reach ledges up to 3.5 m, and the team banned climbable edges between 3.25 m and 4 m; low cover is 0.9 to 1.25 m and similar objects within 0.5 m either side of that range were barred. She also notes that even minor horizontal lines in rock textures confuse players about what is a ledge. — [80.lv, "Defining Environment Language for Video Games"](https://80.lv/articles/defining-environment-language-for-video-games/)

### Inferences
- Vertical exaggeration is used in practice as "one level = a fixed, generous face length on screen" (three tiles in two independent tilesets), not as true height. The mod cannot change the game's geometry, but in the steeper camera modes where a one-step face is only a few pixels tall it could draw the face-darkening quad LONGER than the projected face (spilling onto the low ground at the foot, merging with the contact shadow) with a floor on its screen length, so that every step has a minimum visible "face".
- The Naughty Dog dead-zone rule cannot be applied to existing levels, but its display equivalent can: make the reachable/unreachable distinction categorical. The amber rim should switch on or off at the exact jump threshold, with no intermediate tint for "almost".
- The remark about horizontal lines in rock textures supports the user's standing "shading, not lines" preference: line-like marks on faces are read as ledges.
- Material contrast matters as much as shading: the Gladius complaint is that cliff rock and nearby ruins share a colour. Where a Delver wall face and the adjacent floor share a texture, the facing-darkening has to carry the whole distinction and should be stronger there. Detecting "same texture on face and floor" may not be possible from the overlay; if it is not, a slightly stronger default face darkening is the fallback.

### Gaps
- No new shipped-game source on face gradients (darker at the foot), lip highlights, bevels or grass overhangs beyond the earlier notes. The Time Fantasy and OpenGameArt pages could not be read directly.
- No measured face-height-to-true-height ratio for A Link to the Past or any other shipped game was found.
- No Saint11, AdamCYounis, MortMort or Lospec material specific to cliffs turned up in searches.

---

## 5. Drops whose face points away from the camera (hidden-face problem)

### Takeaway
No shipped game I found solves this with shading alone. The documented answers are to change the view (rotate, side view), to cheat the projection so that back faces are drawn anyway, to mark what is hidden (silhouettes, outlines, transparency), or to avoid such layouts; Tunic exploits the ambiguity on purpose.

### Cited Findings
- **[PLAYER + DEV] [read]** BEACON: a player lists four fixes for terrain hidden behind higher terrain: rotate the camera, highlight hidden enemies the way the hidden player is highlighted, outline obscured terrain boundaries with a simple wireframe, or make the blocking foreground terrain semi-transparent. The developer chose silhouettes for enemies and reducing such layouts in level generation, and ruled out rotation as too much rework. — [itch.io thread](https://itch.io/t/225127/issue-enemies-and-terrain-obscured-by-high-elevation-areas-in-the-foreground-no-ability-to-rotate-camera-to-compensate)
- **[DEV] [read]** Triangle Strategy's producers treat 360-degree rotation as a requirement for a tactics game with height, at significant art cost. — [The Outer Haven](https://theouterhaven.net/2022/05/triangle-strategy-had-challenges-in-making-hd-2d-art-style-work)
- **[DEV] [snippet]** Echoes of Wisdom: vertical extent is easier to check from the side view, so the game provides one. — [Nintendo, Ask the Developer](https://nintendo.com/sg/interview/bdge/index.html)
- **[artist + PLAYER] [read/snippet]** The A Link to the Past approach draws faces that a true three-quarter view would hide (walls splayed outward on all sides); artists call it a cheat but it is the reason back-facing drops still show something. — [Gumdrop Tiles devlog](https://robocelot.itch.io/gumdrop-tiles/devlog/434605/cliffs-will-haunt-me-until-the-day-i-die), [OpenGameArt, "Chapter 3: Perspectives"](https://opengameart.org/content/chapter-3-perspectives)
- **[CODE] [read]** Brogue, being straight top-down, has no visible face at all and marks every drop by a rim tile class plus a pit colour, identically on all four sides. — [BrogueCE Globals.c](https://raw.githubusercontent.com/tmewett/BrogueCE/master/src/brogue/Globals.c)
- **[PLAYER] [read]** CrossCode players fall back on probing (projectile impact, aim line, presence of shadows) when the picture gives no answer. — [Steam, "Horrible platforming"](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/)
- **[CRITIC/DEV] [snippet]** Tunic's platforms are not always readable as same-height, and the developer relies on orthographic alignment to hide things. — [Wireframe review](https://wireframe.raspberrypi.com/articles/tunic-review-sly-fox-adventure-is-more-than-just-a-zelda-bootleg), [Unity blog on Tunic](https://blog.unity.com/games/smoke-mirrors-and-scrolling-textures-behind-the-scenes-of-tunic)

### Inferences
- For a hidden-face drop the only things on screen are the upper lip and the lower ground beyond it. The options available to an overlay, ranked by how much evidence supports them: (1) Brogue-style rim class on the HIGH side, coloured by what is below (works identically for all four directions, so hidden and visible drops share one vocabulary); (2) a level-difference tint on the LOW ground beyond the lip (section 3) so the two surfaces differ in hue even with no face; (3) an A Link to the Past-style fake face: a short quad drawn on the low side just beyond the hidden lip, shaded like a face in deep shadow, with length proportional to the drop and capped, i.e. deliberately drawing the face the projection hides. Option 3 is my own extrapolation of the "cheat" and is untested; its risk is the "reads as a trench or path" failure from the earlier notes, so it should be asymmetric (hard edge at the lip, soft fade away from it).
- The mod's existing "cast shadow thrown by higher ground onto lower ground behind it" already acts on hidden-face drops when the light is from the upper left; drops facing up-left get neither a visible face nor a cast shadow, so that is the direction where a rim class or fake face matters most.
- If entities (monsters, items) can stand in the hidden strip directly behind a tall block, the BEACON experience says silhouetting them is expected by players and was the fix the developer chose.

### Gaps
- No source describes a shipped game deliberately drawing a marker for back-facing drops other than by art cheat or camera change.
- Could not verify how Final Fantasy Tactics, Tactics Ogre or XCOM signal a hidden drop without rotating.

---

## 6. Tricks reported as failures or as confusing

### Takeaway
The recorded failures cluster into five kinds: identical surface on both levels with no cue; cues too small for the camera distance; cues whose colour collides with another meaning or with nearby materials; markers judged ugly and removed; and view-slicing or occlusion that hides or leaks the wrong floor.

### Cited Findings
- **Same texture and value on two levels, nothing else.** CrossCode [PLAYER/CRITIC, read]; Slime Stretch [PLAYER, read]; Godot GridMap user [PLAYER, read]. — [Steam](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/), [WayTooManyGames](https://waytoomany.games/2020/07/03/review-crosscode-switch/), [itch.io post](https://itch.io/post/10717666), [Godot forum](https://forum.godotengine.org/t/making-different-height-levels-in-gridmap-more-distinctive/137168)
- **Cliffs too subtle from a high camera; art fixes did not work.** Gladius developer says nothing tried had worked and part of the team wanted hills removed; players never notice a hill until units cannot shoot over it. Player-proposed fixes: colour hex borders by crossability (non-crossable red, ramp yellow; or passable sides green and blocked sides red), an elevation number in the tile tooltip, a hold-key overlay, a larger height difference, a distinct rock colour. The developer called border colouring an interesting idea. — [Steam thread](https://steamcommunity.com/app/489630/discussions/0/2534848209921676046) [DEV + PLAYER, read]
- **Cliff colour matching neighbouring materials.** Same thread: cliffs blend in among ruins of similar colour. — [Steam thread](https://steamcommunity.com/app/489630/discussions/0/2534848209921676046) [PLAYER, read]
- **Darkening that collides with lighting.** Greying out lower z-levels was proposed for Cataclysm: DDA while greying already signals low light. — [CDDA forum](https://discourse.cataclysmdda.org/t/above-ground-z-levels-why-are-they-not-in-yet/1229?page=4), [CDDA forum](https://discourse.cataclysmdda.org/t/grayed-out-tiles-havent-checked-c-dda-updates-for-a-while/1870) [PLAYER, snippet]
- **Markers and spotlights judged ugly.** A small-game developer reports trying a spotlight or markers to show ground level, disliking the look and leaving the problem unsolved. — [itch.io post A](https://itch.io/post/2975924), [itch.io post B](https://itch.io/post/12326841), [itch.io post C](https://itch.io/post/3713893) [DEV, snippet; exact post not confirmed]
- **Flat-looking terrain despite a height map.** A procedural isometric game looked plain and flat until discrete levels with sloped connectors were added. — [Macrocosm devlog](https://kwgames.itch.io/macrocosm/devlog/557256/adding-elevation) [DEV, read]
- **Level slicing that leaks the floor above.** Going Medieval players cannot get a clean view of one storey. — [Steam thread](https://steamcommunity.com/app/1029780/discussions/0/4361250086034818336) [PLAYER, read]
- **Roofs and upper floors hiding the unit; hard to target upward.** Baldur's Gate 3. — [Steam thread 1](https://steamcommunity.com/app/1086940/discussions/0/3808408747684510668), [Steam thread 2](https://steamcommunity.com/app/1086940/discussions/0/3808408963762436751) [PLAYER, snippet]
- **Tall terrain hiding lower terrain and ledges.** BEACON. — [itch.io thread](https://itch.io/t/225127/issue-enemies-and-terrain-obscured-by-high-elevation-areas-in-the-foreground-no-ability-to-rotate-camera-to-compensate) [PLAYER + DEV, read]
- **The A Link to the Past cliff "cheat" and over-general cliff sets.** An artist reports the look is disliked as a perspective cheat, and that trying to support every cliff shape produced a set nobody could use; over-detailed faces clashed with the rest. — [Gumdrop Tiles devlog](https://robocelot.itch.io/gumdrop-tiles/devlog/434605/cliffs-will-haunt-me-until-the-day-i-die) [artist, read]
- **Horizontal lines on rock read as ledges.** Naughty Dog (third-person, principle only). — [80.lv](https://80.lv/articles/defining-environment-language-for-video-games/) [DEV, read]
- **Contradictory tint direction.** One adviser says darken the higher tiles; CrossCode players ask for the reverse. — [Godot forum](https://forum.godotengine.org/t/making-different-height-levels-in-gridmap-more-distinctive/137168), [Steam](https://steamcommunity.com/app/368340/discussions/0/1742227264204415058/) [PLAYER, read]

### Inferences
- The Gladius thread is the closest analogue to the mod's steepest (most top-down) camera: when faces shrink to a few pixels, the developer's art-only attempts failed and the fixes the developer was open to were EDGE CODES (colour by crossability) and an optional readout. The mod already has one edge code (amber = can jump back up). Completing the set would mean a distinct code for "walk-off drop you cannot return from" and possibly "step up you cannot climb", applied as shading of the rim band (a hue, not a line) to respect the shading-not-lines preference.
- A cue has to survive adjacency with similar materials and with the game's own darkness; hue-coded cues (blue below, amber rim) are safer in a dark dungeon than further value drops.
- Because several developers rejected always-on markers on aesthetic grounds, anything beyond shading is best offered as a hold-key or toggle overlay.
- None of the failure reports concern too MANY cues; all are about too few or too weak. The risk of the mod's already long cue list is more likely value-range collision (tops drifting into face values) than clutter, which again argues for explicit value bands per surface class.

### Gaps
- No controlled comparison or playtest data was found for any of these cues; all failure evidence is anecdotal.
- I found no report of a cast-shadow or contact-shadow cue being called confusing in a shipped top-down game, and none of a blue depth tint being misread as water, although that is a plausible risk for the mod's dusk that I could not source either way.
