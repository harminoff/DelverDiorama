# Ledge Affordances, Dynamic Height Cues and Plane-Separation Fundamentals

Scope: how games and picture-making practice signal ledges (where ground drops, whether it can be walked off, jumped up or climbed, how high it is), with dynamic cues tied to characters and motion, and the value/colour fundamentals that push one plane in front of another. Target use: a dark, torch-lit grid dungeon seen from above with discrete height levels and billboard characters, using translucent or textured overlay quads only, with shading preferred over line art.

Provenance tags used on every finding:

- **[P]** primary: the developer's, author's or researcher's own text, which I opened and read.
- **[S]** secondary: journalism, wiki, or a third party's analysis, which I opened and read.
- **[C]** community: forum or comment discussion.
- **(snippet)** added to any tag: I saw only the search-result summary, not the page itself. Treat wording and detail as unverified.
- Everything under "Inferences" is my own reasoning, not a source's claim.

Source wording is paraphrased throughout; there is one short direct quotation (CrossCode, section 1).

Pages I could not open (HTTP 403/404, paywall or unreadable PDF): Bulbapedia "Ledge", Zelda Wiki "Jumping Down", the Ni/Braunstein/Andersen 2004 paper, the Kersten/Mamassian/Knill 1997 full text, Gurney's Substack post (paywalled), the Dota 2 Character Art Guide and Texture Guide. Findings from those are snippet-level only.

---

## 1. Ledge affordances in 2D / 2.5D games: "drop but not return" vs "impassable cliff" vs "walkable step"

### Takeaway
The documented convention is that the drawing of the edge itself, not a sign, carries the rule, and that a one-way edge has to look one-way from both sides: a visible, vertically shaded face on the side you land on, and nothing but a lip on the side you leave from. Developers who allowed free height (CrossCode) say it was hard to read and committed to colour-coding height levels; the safer designs restrict height to a few discrete levels and make transitions automatic.

### Cited Findings

**Pokemon-style one-way ledges**
- Ledges are one-way obstacles: the player hops over and lands on the far side and cannot climb back; they are used as shortcuts back to earlier areas and to keep later areas from being reached early. One exception is noted (a rideable mount in X/Y that crosses ledges both ways). **[S] (snippet)** — [Bulbapedia, Ledge](https://m.bulbapedia.bulbagarden.net/wiki/Ledge)
- In Pokemon Red the ledge hop is handled separately from normal tile collision (a flag plus a simulated direction input), which is why only the high-to-low direction is special-cased; the cliff tiles themselves are simply not in the walkable list. **[S] (snippet)** — [Pokemon Red collisions write-up](https://rniczh.github.io/blog/20260317-Pokemon-Red-Everything-about-Collisions/index.html)
- Level-design guidance from the disassembly community: place ledges so the player can always land safely, never onto an obstacle or NPC; misplaced ledges are described as a common beginner mistake. **[C] (snippet)** — [pret pokecrystal wiki](https://github.com/pret/pokecrystal/wiki/Disable-jumping-over-ledges-onto-obstacle-tiles-or-NPCs)
- A tile-level analysis of Pokemon Emerald's ledges (measurements by the blog's author from the game's tileset; I could not verify them independently, and I read only the first ~45% of a very long page, in its German edition):
  - Stated design rule (my translation): a one-way edge must look one-way from both sides, and the drawing carries the rule rather than a sign. **[S]** — [Pixel-Art Ledges, Stairs and Bridges in a Tile World](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
  - Luminance profile of the 15 south-facing ledge tiles (16 px tall): the top 8 pixel rows are ground surface with mean luminance about 130 to 205; the bottom 8 rows are a rock face that darkens to about 88 to 108 at rows 13 or 14 and then rises slightly on the last row. Row mean falls from about 169 (top half) to about 113 (bottom half). **[S]** — [same page](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
  - Side-facing ledge tiles lack that falloff: their top half ranges from 14 points darker to 22 points lighter than the bottom half, against 37 to 89 points lighter for south-facing tiles. **[S]** — [same page](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
  - The hop: the shadow stays on the ground while the sprite rises; the player shadow is 16 x 8 px; the sprite rises 12 px over 32 frames; landing dust is three 16 x 8 frames held 8 ticks each. **[S]** — [same page](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
  - Failure modes the page names: corner tiles that are drawn like ledges but are inert (77 diagonal corners drawn and blocked, never jumpable); a jump implementation that moves the shadow up with the sprite; a bridge deck over water nobody can reach reading as plain ground; a height rule that accidentally blocks every stair. **[S]** — [same page](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
  - Principle stated for stairs and terraces: height is drawn rather than simulated, so a blocked wall strip plus a visible stair cut through it carries the height cue. **[S]** — [same page](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)

**Zelda**
- A Link to the Past's manual describes the rule as: when you meet a ledge with nothing blocking it you can jump down; the wiki adds that the player then generally has to find another way back up, so ledges act as one-way routes. **[S] (snippet)** — [Zelda Wiki, Jumping Down](https://zeldawiki.wiki/wiki/Jumping_Down)
- A Link to the Past and Stardew Valley are described as "layer stacking": each height layer is drawn over the previous one shifted up the screen, which works in hand-authored worlds where the player is rarely hidden and fails in procedural worlds, where the player can vanish into a large unseeable area behind raised ground. **[C]** (single developer blog) — [How do 2D top-down games convey depth?](https://jayorten.github.io/blog/2026/02/10/3d-ascii)

**CrossCode**
- The developers say height is central to the game but jumping is not; they chose automatic jumping because jumps serve only three purposes (up to a platform, down from one, across a gap) and auto-jump fires at the last possible moment at a gap. **[P]** — [Radical Fish Games, CrossQuestion: why auto jump](https://www.radicalfishgames.com/?p=1168)
- They state that in pseudo-3D without perspective it is often hard to see the actual position of entities because distant things do not get smaller, and illustrate it with a "guess where these three balls are" image. They argue free jumping would add confusion in combat, and that with a fixed set of platform heights the player can at least be sure two entities on the same platform can hit each other. **[P]** — [same post](https://www.radicalfishgames.com/?p=1168)
- A reader complained that the number of height levels in a demo level was already too high, citing boxes of three different levels aligned on one vertical screen line, and suggested more distinct environment colours per height. The developer agreed the level pushed the 3D too far and replied: "For future environment we'll use different colors to mark the heights more explicitly." **[P]** (developer reply in comments) — [same post](https://www.radicalfishgames.com/?p=1168)

**Lethal ledges vs harmless ledges**
- An isometric action game's level designer contrasts two models: Dark Souls-style lethal falls, which make ledges and narrow bridges carry tension, and Diablo-style movement locked to a navigation mesh, where ledges are harmless. His readability tools are a directional light pointing straight down to give the playable area a strong silhouette and a second directional light along one horizontal axis to reveal geometry edges and add colour. **[P]** — [80.lv, Verticality in Isometric Level Design](https://80.lv/articles/verticality-in-isometric-level-design)

**Tileset practice**
- A cliff-wall mapping tutorial for a commercial RPG tileset stresses player readability and navigation over visual interest. **[S] (snippet)** — [Time Fantasy mapping tutorial: cliff walls](https://www.patreon.com/posts/tf-mapping-cliff-30783821)
- Forum critique of a cliff tileset singles out a black vertical edge line that does not run all the way to the ground as a fault. **[C] (snippet)** — [rpgmaker.net, cliff spriting help](https://rpgmaker.net/forums/topics/5007)
- In isometric projection, depth cannot be gauged on edges that do not face the player; a Dwarf Fortress-style layer view raises the question of how to convey a sheer wall at all. **[C]** — [How do 2D top-down games convey depth?](https://jayorten.github.io/blog/2026/02/10/3d-ascii)

**Hades**
- Coverage of Hades' level design describes Asphodel rooms as islands surrounded by lava, with enemies given their own ways of crossing magma; a reviewer (not the studio) reasons that a mostly flat-shaded game with a dimetric camera favours tile reuse. **[S] (snippet)** — [Kotaku, Hades level design](https://kotaku.com/hades-level-design-is-less-random-than-it-seems-1845254545); [review](https://antskilton.github.io/review/hades-game-review)

### Inferences
- **Three classes need three distinct drawings, and the difference must be visible from both sides.** In the Emerald data the "drop" side is told by a face whose value ramps from ground brightness down by roughly a third and bottoms out just above the foot; the side-facing variant has almost no ramp, so it relies on the lip alone. For this mod that maps to: (a) walkable step or slope: no rim band, at most a small value step; (b) one-way drop: dark rim band on the upper surface plus the visible face ramp or cast shadow below; (c) drop that can be jumped back up: the existing amber rim. The pret advice implies a fourth state worth marking differently or not at all: a drop whose landing cell is blocked or lethal (lava, pit) should not look like an inviting ledge.
- **Faces hidden from the camera are the hard case.** With a fixed yaw, drops facing the camera show their face and drops facing away show nothing. The game data agrees: side-facing ledges carry far less value information. For hidden faces the only available carriers are the band on the upper surface and the shadow or dusk on the lower surface, so those two should be strongest exactly where no face is visible and can be weaker where the face already shows.
- **"Drawn but inert" is the main player-error trap.** If an amber rim appears on an edge the player cannot actually use (blocked by an entity, ceiling too low, landing cell occupied), the cue teaches the wrong rule. The affordance test should be the game's real movement test, evaluated per edge.
- **Discrete tiers are a feature.** CrossCode's own conclusion is that few, clearly separated height levels are easier to read than continuous height. Where the dungeon has many slightly different floor heights, quantising the cue (for example: same level, one step, more than one step, pit) should read better than a continuous ramp. This also matches the earlier Dwarf Fortress finding that too small a fog step is unreadable.
- **Three boxes on one screen line** is the specific ambiguity CrossCode's reader named: in a parallel-ish projection a high block nearby and a low block farther up-screen can land on the same pixels. Any cue that depends only on screen position will fail there; a cue tied to the surface (tint, shadow contact) will not.

### Gaps
- I found no developer statement from Supergiant on why Hades avoids walkable elevation or falling. The Blocktober threads by its level designer are the likely primary source and were not retrieved.
- No primary or secondary source found describing how A Link to the Past, Minish Cap, Hyper Light Drifter, Tunic, Death's Door, Moonlighter, Eastward, Stardew Valley, Core Keeper or Don't Starve draw their ledges or distinguish jumpable from impassable edges. The Zelda source is a wiki page I could not open.
- No documented study or collected evidence of what players get wrong about ledges beyond the CrossCode comment and the earlier-session itch.io comments.
- Unsourced general knowledge (verify before relying on it): in A Link to the Past, cliffs that can be jumped down show a short face with a clean lip while tall cliff walls are impassable in both directions, and the hop works only away from the high side; Hyper Light Drifter and Death's Door prevent walking off most edges and use authored drop points; Minish Cap and Link's Awakening use the same hop-down convention with a ground shadow during the hop.

---

## 2. Blob / drop shadows under characters and projectiles as the height cue, and the perception research behind them

### Takeaway
A shadow pinned to the ground directly below the object is the best-supported height cue there is: perception research shows shadow position and especially shadow motion can override other information about where an object is, and that a shadow does not need to be physically correct (or even dark) to work. Games implement it as a soft radial-gradient quad that shrinks and/or fades with height; the known engineering failures are about which surface the blob lands on when there are several heights.

### Cited Findings

**Game practice**
- Super Mario 64: a flat quad with a radial gradient aligned to the floor, which gets smaller as Mario gets farther from the ground. Problems: on uneven ground the quad can cut into the surface before it re-aligns; the plane exists at only one height at a time, so it snaps between surfaces (for example floor versus ceiling, or below versus above a water surface). **[S]** (technical artist's analysis; he labels his findings as guesswork without profiler proof) — [Simon Schreibt, Infinity Nikki: Mysterious Shadow Drop](https://simonschreibt.de/?p=11272)
- Super Mario Odyssey: Mario's shadow is projected straight down, unlike NPC shadows which follow the sun direction. **[S]** — [same article](https://simonschreibt.de/?p=11272)
- Super Mario 3D World: a projected shadow can appear on a platform and on the floor beneath it at once; the lower one vanishes when the character is above the platform (the author guesses the projection distance is too short); projections can smear into very long shadows on vertical surfaces. **[S]** — [same article](https://simonschreibt.de/?p=11272)
- Yooka-Laylee: a decal projector sits slightly below the feet so the blob is always there and is revealed when the character leaves the ground. Decal projection depends on the depth buffer, so it fails on translucent water. **[S]** — [same article](https://simonschreibt.de/?p=11272)
- Infinity Nikki: the real shadow-map shadow fades out and a blob fades in while jumping or gliding, plus a ring on the surface below that serves as a landing guide and appears only while airborne. **[S]** — [same article](https://simonschreibt.de/?p=11272)
- Standard implementation advice: a plane just above the ground with a circular gradient texture and multiply blending, scaled by the character's height; described as cheap, predictable and the common approach. **[C] (snippet)** — [three.js forum](https://discourse.threejs.org/t/turn-spotlight-into-a-drop-shadow/90081)
- One engine's blob-shadow component exposes two height parameters: the distance from the ground at which the blob starts to fade, and the maximum distance at which it is shown at all. **[P] (snippet)** — [Meta MRUK blob shadow component reference](https://developers.meta.com/horizon/reference/unreal/v83/class_u_m_r_u_k_blob_shadow_component)
- A developer asked for a straight-down shadow for the player only, because angled scene lighting made precise landings hard to judge. **[C] (snippet)** — [Godot forum](https://forum.godotengine.org/t/shadow-only-for-the-player-in-godot-3/39791)
- Pokemon Emerald hop figures (shadow 16 x 8 px stays on the ground, sprite rises 12 px over 32 frames): see section 1. **[S]** — [Pixel-Art Ledges, Stairs and Bridges](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)

**Perception research**
- Kersten, Mamassian and Knill (1997, Perception 26(2):171-192): changing only the motion of a cast shadow is enough to produce very different perceived 3D trajectories of the object casting it. Shadow darkness acts as a constraint on reading a patch as a shadow, but under some conditions even physically impossible light-coloured "shadows" induce apparent motion in depth. When the shadow moves because the light moves, observers still attribute the motion to the object, i.e. the visual system assumes a stationary light source. **[P] (snippet; abstract only, full text not retrieved)** — [SAGE record](https://journals.sagepub.com/doi/10.1068/p260171); [Kersten lab shadow demos](https://kerstenlab.psych.umn.edu/demos/shadows)
- Mamassian, Knill and Kersten (1998, Trends in Cognitive Sciences 2(8):288-295) conclude that shadows matter most for judging spatial layout, particularly when they move. **[P] (snippet; bibliographic record only)** — [University of Minnesota record](https://experts.umn.edu/en/publications/the-perception-of-cast-shadows/)
- Kersten (1997, Phil. Trans. R. Soc. B 352:1155-1163), abstract: identifying what kind of thing an image region is (for example a shadow) helps determine relative depth; changes in edge blurriness may be characteristic of shadows caused by relative motion between two surfaces; correlated motion between an object and its shadow may be a reliable cue for recognising an object/shadow pair. **[P]** (abstract only) — [PMC1692009](https://pmc.ncbi.nlm.nih.gov/articles/PMC1692009)
- Ni, Braunstein and Andersen (2004, Perception 33:1305-1318) compared a cast shadow with a second object on the ground as information about where a floating object is. Search summaries report that a moving shadow had more influence on perceived layout than a second object did, and separately that in moving scenes variation in the floating object's height mattered with a second object but not with a shadow. These two summary statements are hard to reconcile without the paper. **[P] (snippet; could not open)** — [SAGE record](https://journals.sagepub.com/doi/10.1068/p5288)
- Ni, Braunstein and Andersen (2007): optical contact with the ground stays dominant in determining perceived layout for a single moving object, with motion parallax given more weight once a second object is present. **[P] (snippet)** — [Ni 2007, Visual Cognition](https://wichita.edu/academics/fairmount_las/psychology/documents/Ni_2007_Occlusion_VisCog.pdf)
- From the same result set: correct shadow information supports perceiving an object's place in 3D space, and incorrect or conflicting shadow information can impair it. **[P] (snippet; which paper this sentence belongs to was not verified)** — [Ni 2004 record](https://journals.sagepub.com/doi/10.1068/p5288)
- Hubona, Shirah and Jennings (2004, IEEE Trans. SMC-A): in computer-generated positioning and resizing tasks, objects that cast shadows raised positioning accuracy to roughly the level given by stereo viewing; more complex background scenes hurt performance. **[P] (snippet; abstract only)** — [reference list citing it](https://people.cs.uct.ac.za/~jgain/wp-content/papercite-data/pdf/odonovan2016.pdf)
- O'Donovan et al. (2016): interactive shadows in 3D modelling software were significantly better (p < 0.05) for tasks that required estimating distance. **[P] (snippet)** — [paper PDF](https://people.cs.uct.ac.za/~jgain/wp-content/papercite-data/pdf/odonovan2016.pdf)
- Drop shadows in monitor-based augmented reality (30 participants) improved estimation of an object's depth position but not its size; a separate AR study found a non-photorealistic shadow style gave more accurate depth judgements than a realistic one. **[P] (snippet)** — [Springer chapter](https://link.springer.com/chapter/10.1007/978-3-319-16940-8_5); [arXiv 2201.01889](https://www.arxiv.org/pdf/2201.01889)

### Inferences
- **The cue is the gap between the sprite's foot and its shadow, not the shadow by itself.** Optical contact dominates (Ni 2007): a billboard whose feet touch its blob is read as standing on whatever surface the blob lies on. So for an enemy on a ledge above or in a pit below, the blob tells the player "it stands on that surface"; the height of that surface has to come from the surface's own cues (tint, rim, cast shadow). The blob answers "is it airborne and by how much" only for flyers, jumpers and thrown items.
- **Keep the light fixed.** The stationary-light assumption means a shadow that moves is read as the object moving. The mod's cast shadows from high ground and its blobs should use one constant direction (blobs: straight down) and must not swing with the torch or the player. Any wobble will read as things rising and falling.
- **Shadows can be light-handed.** Since even "wrong" light shadows induced depth, and a stylised shadow beat a realistic one in AR, the blob needs to be recognisably a soft patch that moves with its owner, not a heavy black disc. In a dungeon that is already dark this matters: a modest multiply (inference, not a sourced number) may be all that survives without crushing the floor to black. The earlier notes' practitioner figure of 50 to 75% size at apex still applies as a floor on shrinking.
- **Soft edge is what makes it a shadow rather than a painted mark or an outline.** Kersten's abstract ties changing edge blur to shadows from separated surfaces. A reasonable mapping: sharp and dark when on the ground, larger-penumbra and fainter with height. This also fits the user's preference against lines: blur is the thing that keeps a dark band from reading as a drawn edge.
- **Multi-height landing is the engineering problem.** Every failure in the Schreibt article is about which surface receives the blob. For a grid with known floor heights the mod can simply pick the floor height of the cell under the entity and draw one quad there; at a ledge the blob should split or switch cells exactly at the edge, which is itself a strong moving cue that the entity crossed a height change.
- **A flyer over a pit** should have its blob on the pit floor, under the dusk tint, visibly smaller or fainter. A flyer over the player's level has its blob on the bright floor. The same enemy drifting across the rim makes the blob jump down and dim, which is the moving-shadow effect the research says is strongest.
- **Conflicting cues are worse than none.** If an enemy in a pit is drawn at full brightness while its blob and floor are dusk-tinted, the sprite's brightness says "near" and the blob says "below". Since billboards cannot be re-shaded, the cheap fix is to draw the same dusk overlay over the sprite's quad area (or accept the conflict and rely on occlusion by the rim).
- **Background complexity costs accuracy** (Hubona): a busy floor texture under the blob weakens it. The existing floor-brightening and the dusk haze both reduce local contrast under the blob, which should help.

### Gaps
- No measured size-versus-height or opacity-versus-height curves from any shipped game; the only numbers are the Emerald hop figures and the earlier forum rule of thumb.
- The full texts of Kersten et al. 1997, Mamassian et al. 1998 and Ni et al. 2004 were not retrieved, so effect sizes, the exact darkness/penumbra manipulations and the reconciliation of the two Ni 2004 summary statements are missing.
- No study found on shadows under billboard sprites in a top-down view specifically, or on entities standing on ledges above or in pits below an observer's reference plane.
- No source found on projectile shadows (arcing thrown items) beyond general blob-shadow practice.

---

## 3. Occlusion and silhouette cues: characters partly hidden by a lip or a higher block, feet clipping, x-ray

### Takeaway
Occlusion is the most reliable ordinal depth cue in the perception literature, but I found almost nothing written by game developers about using a ledge lip that hides a character's feet as a deliberate height cue. What is documented is the cost side: raised ground hides the player, and fade-to-transparent fixes break down for tall structures.

### Cited Findings
- Cutting and Vishton (1995) assess nine sources of depth information (occlusion, relative size, relative density, height in the visual field, aerial perspective, motion perspective, binocular disparity, convergence, accommodation) by usefulness at different distances and propose three zones: personal, action and vista space. **[P] (snippet; chapter abstract)** — [chapter PDF listing](https://typeset.io/pdf/perceiving-layout-and-knowing-distances-the-integration-1i3ri93gex.pdf)
- Papers citing that chapter summarise it as: occlusion gives ordinal depth order; height in the visual field is salient and effective distance information; occlusion and aerial perspective keep working at long range where metric cues fade. **[S] (snippet)** — [Springer, Attention Perception and Psychophysics](https://link.springer.com/article/10.3758/s13414-011-0172-0/fulltext.html); [University of Utah paper](https://psych.utah.edu/_resources/documents/human-factors/AzbillFinalPaper.pdf)
- Ground contact, occlusion and motion parallax jointly determine perceived layout; contact dominates for a single moving object. **[P] (snippet)** — [Ni, Braunstein and Andersen 2007](https://wichita.edu/academics/fairmount_las/psychology/documents/Ni_2007_Occlusion_VisCog.pdf)
- Layer-stacked top-down worlds (A Link to the Past, Stardew Valley) accept that raised layers hide things behind them; this is fine when hand-authored and a problem in procedural worlds where the player can disappear. Making occluding sprites transparent when the player is behind them is reported not to work well for tall structures. **[C]** — [How do 2D top-down games convey depth?](https://jayorten.github.io/blog/2026/02/10/3d-ascii)
- Pokemon Emerald bridges: the same deck can have a walker on top and a surfer beneath by switching sprite/background priority; a character under a bridge is drawn with a dark, single-colour reflection palette so it blends with the water; the walking sound plays only when on the deck; planks dip and spring back over 16 frames when stepped on. **[S]** — [Pixel-Art Ledges, Stairs and Bridges](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
- Valorant's character shading puts a fresnel (edge-glow) term on characters, red for enemies and neutral blue for allies, weighted to the upper body and limited so it does not become distracting; distant characters are brightened and get a larger fresnel, with clamps. **[P]** — [Riot Games, Valorant shaders and gameplay clarity](https://www.riotgames.com/en/news/valorant-shaders-and-gameplay-clarity)

### Inferences
- **Height in the visual field is a trap in this view.** In a tilted camera, "higher on screen" means both "farther along the floor" and "physically higher". Cutting and Vishton list it as a strong cue, which is exactly why CrossCode's three-boxes-on-one-line case confuses: the eye defaults to reading up-screen as farther on the same plane. Occlusion and contact shadows are the cues that can break the tie.
- **Feet clipping is a free, correct cue in a real 3D scene.** A billboard standing in a pit or on lower ground behind a lip is depth-tested against the lip, so its lower part is hidden. That is an ordinal cue ("this thing is behind and below that edge") the mod gets without drawing anything, provided it does not defeat it. Two things defeat it: x-ray silhouettes that redraw the hidden part, and sprite lean-back or lift that raises the feet over the lip.
- **X-ray and feet clipping pull in opposite directions.** If the mod reveals hidden enemies, the revealed part should look clearly different from the visible part (for example a flat, darker, desaturated fill, like the Emerald under-bridge palette) so the lip still reads as "in front". A full-brightness reveal erases the occlusion cue.
- **A character on higher ground occludes the face below it; a character on lower ground is occluded by the face above it.** With the camera looking from the south, this only helps for ledges whose face points toward the camera. For drops facing away from the camera the lower character is never clipped, so there the dusk tint and blob have to do the work.
- **State change by sound or small motion** (bridge planks, deck-only footsteps) is a documented way to tell "on the deck" from "under it". The mod has no control over sound, but a brief landing puff when an entity drops a level is the same idea.

### Gaps
- No developer or art source found that discusses partial occlusion by a ledge lip ("feet clipping") as an intended height cue, or how named games draw a character on lower ground behind a cliff face.
- X-ray silhouettes were covered in the earlier notes (camera and occlusion); nothing new was found here on how they interact with elevation.
- The Cutting and Vishton ranking was not read first-hand; only citing papers' summaries.

---

## 4. Colour and value conventions for planes at different depths, and which carry over when the "far" plane is a lower floor

### Takeaway
Both painters and competitive-game art teams separate planes primarily by value and contrast, with saturation and detail as secondary levers: far or unimportant planes get a compressed value range, lower saturation and less detail, while the gameplay plane and the characters keep the widest value range. Game sources add a strict attention hierarchy (UI, then effects, then characters, then environment). Numeric ranges were not found in any source I could open.

### Cited Findings

**Painting fundamentals**
- Gurney's advice on judging aerial perspective, as summarised in search results: overshoot, i.e. paint the distance cooler, lighter and less saturated than you think is right. His dedicated post on how value changes with distance is paywalled; only the reader's question (that things get lighter and bluer as they recede) was visible. **[P] (snippet; paywalled)** — [James Gurney, Atmospheric Value and Distance](https://jamesgurney.substack.com/p/atmospheric-value-and-distance)
- A reader's notes on Gurney's "Color and Light": atmospheric perspective occurs only when the air itself is illuminated; dust, moisture, haze or smog strengthen it; warm-advances / cool-recedes is given as a general guideline that can reverse, as in "reverse atmospheric perspective" where things get warmer with distance because lit dust or moisture hangs in the sunlight. **[S] (snippet; third-party notes on the book)** — [notes on chapters 10-11](https://mallorieedaviscolorandlight.blogspot.com/2018/11/color-and-light-atmospheric-effects.html); [second set of notes](https://elizascolorjournal.blogspot.com/2019/11/atmospheric-effects-part-1.html)
- A drawing course text lists the visual characteristics of atmospheric perspective as decreased contrast, a shift toward cooler colour and reduced detail and texture with distance. **[S] (snippet)** — [LibreTexts, Visual Characteristics of Atmospheric Perspective](https://human.libretexts.org/Courses/Coalinga_College/Drawing_Perspectives/05:_Atmospheric_Perspective/5.03:_Visual_Characteristics_of_Atmospheric_Perspective)

**Game-art guidance**
- Summoner's Rift update: the stated visibility order is UI first, then visual effects such as spells, then champions, minions and monsters, and the environment last. The map was muted by adjusting colour, saturation and level of detail so it never competes with what matters, and walls were given less visual clutter. No numeric limits are given. **[S]** (press report of Riot's statements) — [PCGamesN](https://www.pcgamesn.com/league-legends/here-are-many-changes-riot-have-planned-league-legends-summoners-rift)
- Riot's clarity principles: always preserve hierarchy (the most important thing at a given moment should draw the most attention, and attention drawn should match importance); keep noise minimal because visual noise adds up quickly; not everything gets turned up. No value or saturation numbers. **[P]** — [Riot, Clarity in League](https://www.leagueoflegends.com/en-us/news/dev/clarity-in-league/)
- Riot's VFX style guide treats value range as the main readability tool, sorts traits into primary elements (high value range, clear silhouette, strong shape) and secondary elements (lower value range, blurry silhouettes), and advises avoiding pure 0% and 100% values so effects are not confused with environment or UI. **[P] (snippet; PDF not opened)** — [League VFX style guide](https://nexus.leagueoflegends.com/wp-content/uploads/2017/10/VFX_Styleguide_final_public_hidpjqwx7lqyx0pjj3ss.pdf); [third-party summary](https://www.vfxapprentice.com/blog/10-league-of-legends-vfx-design-tips)
- Valorant: characters must always stand out from the environment; environments get plain baked diffuse lighting while characters get a styled light with gradient falloff; cast shadows in the playable space were left out for readability and competitive parity. **[P]** — [Riot, Valorant shaders and gameplay clarity](https://www.riotgames.com/en/news/valorant-shaders-and-gameplay-clarity)
- Value-plan advice with a worked example: desaturate a screenshot and check that it still reads. In Dota 2 the ground uses darker greys with small value differences and heroes sit brighter on top. In the worked indie example, background, enemies and walkable surfaces were all about the same grey; the fix was to darken the background, brighten the walkable surfaces and brighten the character, changing only lights and darks. The article warns that if everything has contrast nothing draws attention, and notes that the scheme can be inverted (Limbo: light background, very dark gameplay elements) as long as there is a plan. **[S]** — [Game Developer, How to reduce visual confusion in your game](https://gamedeveloper.com/design/how-to-reduce-visual-confusion-in-your-game)
- Dota 2's character art guide: default hero value gradients run from darkest at the feet and lower body to lightest at the upper body and head, to pull the eye to the important part of the character; exceptions are allowed if readability holds. **[P] (snippet; guide page did not render)** — [Steam Support, Dota 2 Character Art Guide](https://help.steampowered.com/faqs/view/0688-7692-4D5A-1935)
- Hollow Knight (third-party analyses): three layers, with the gameplay middle layer made to stand out from foreground and background; environments are dark overall with lighter values reserved for what must stand out; foreground detail is often plain black silhouette. **[S] (snippet)** — [Medium, The Art of Hollow Knight](https://medium.com/3d-environmental-art/the-art-of-hollow-knight-f4c05dda3882); [colour study](https://charles-moloney.github.io/colorstudy.html)
- An isometric level designer reports that nearly all colour in his environments comes from lighting and the materials are just different greys. **[P]** — [80.lv, Verticality in Isometric Level Design](https://80.lv/articles/verticality-in-isometric-level-design)
- CrossCode's developers resolved to mark heights with different colours. **[P]** — [Radical Fish Games](https://www.radicalfishgames.com/?p=1168)
- Two hobbyist data points: changing colour with greater depth adds to the layered-depth illusion; and a pit reads deeper simply by being darker toward the bottom, even when its floor is visible. **[C]** — [depth in 2D top-down blog](https://jayorten.github.io/blog/2026/02/10/3d-ascii); **[C] (snippet)** — [Roblox developer forum](https://devforum.roblox.com/t/what-is-the-best-way-to-make-a-drop-look-deeper/3908913)

### Inferences
- **What carries over when "far" means "lower":** contrast compression, desaturation and detail loss all carry over directly, because they are relative statements (this plane has less range than that one). "Lighter with distance" does not carry over: daytime aerial perspective lightens because lit air is added between viewer and object, and the Gurney notes say the effect needs illuminated air. In an unlit dungeon the intervening "air" is dark, so lower planes should converge on a dark, slightly cool fog colour, not a pale one. The mod's blue-ish dusk is the correct direction.
- **A translucent quad does both jobs at once.** Alpha-blending a haze colour H at opacity a gives result = (1 - a) x scene + a x H. Local contrast is multiplied by (1 - a) and every value is pulled toward H. So a single dusk quad compresses the value range (painter's rule), shifts temperature (toward H's hue) and lowers saturation (if H is greyer than the scene). Choosing H slightly lighter than the darkest floor values lifts the blacks as well as dimming the lights, which is true value compression; choosing H as pure black only darkens and keeps relative contrast, which reads as "unlit" rather than "farther".
- **Overshoot, then quantise.** Gurney's overshoot advice plus the CrossCode and Dwarf Fortress complaints point the same way: the step between the player's level and the next level down must be unmistakable. A big first step and smaller further steps (so deep pits do not go fully black too early) is the natural shape. No source gives a number; this needs tuning in the game.
- **The player's level should own the widest value range, not the highest ground.** Riot's hierarchy puts environment last and the worked example brightens the walkable surface. If higher ground is made brightest because it is nearest the camera, it competes with the play plane. A defensible scheme: play plane = full range and neutral-warm; lower planes = compressed, cool, dark; higher planes = slightly compressed and neutral (not cool, so they are not mistaken for "below"), told apart by their visible faces, rims and the shadow they cast.
- **Greyscale test.** Every tier distinction the mod draws should survive desaturating a screenshot. Amber versus dark rim survives (different values); blue dusk versus black shadow may not, which is acceptable only if their shapes differ (dusk fills a whole region; cast shadow has a direction and a soft far edge).
- **Dota's dark-feet-to-bright-head gradient** is a top-down-camera trick for sprites that the mod cannot apply to billboards directly, but the contact shadow at the foot produces a similar effect on the ground: dark at the base, sprite brighter above.
- **Warm light / cool shadow** fits the setting for free: torchlight is warm, so cool, desaturated tints read as "out of the light" and therefore lower or farther. This is a lighting-consistency argument, not a depth-perception one (see section 5).

### Gaps
- No numeric value or saturation ranges per layer were found in any source I could open (Riot's VFX guide PDF and the Dota guides were not readable). Reports that such limits exist for Summoner's Rift layers came only from a search summary.
- Gurney's own text on value versus distance is paywalled; Scott Robertson, Loomis, Marco Bucci, Ctrl+Paint and Sycra were not retrieved at all.
- No Supergiant, Blizzard, Ori or Team Cherry primary source on gameplay-plane value separation was found; the Hollow Knight material is third-party analysis.
- Nothing found that tests these conventions specifically on stacked floor levels seen from above.

---

## 5. Chromostereopsis and warm-advance / cool-recede: evidence, and pitfalls when blue already means something

### Takeaway
Chromostereopsis is real but too weak and too variable to carry height tiers: it needs two eyes, a minority of viewers see it reversed or not at all, it can flip with background brightness and it weakens when the pupil dilates in dim conditions. I found no evidence that it has been shown to work for height tiers on a screen. Warm/cool should be treated as a learned lighting and painting convention layered on top of value, never as the main encoding.

### Cited Findings
- Definition: a depth impression from flat colour images, usually red-blue or red-green. Most people see red floating in front of blue; a minority see the reverse and some see no depth. **[S]** — [Wikipedia, Chromostereopsis](https://en.wikipedia.org/wiki/Chromostereopsis)
- A vision researcher's demonstration pages put it at roughly half or more of observers seeing red in front on a black background and about 20% seeing blue in front. **[P] (snippet)** — [Kitaoka, Chromostereopsis demonstrations](https://www.psy.ritsumei.ac.jp/akitaoka/scolor7e.html)
- Background dependence: on a dark surround red usually appears in front; on a white background the effect has been reported to reverse (Verhoeff 1928, later confirmed with varied backgrounds), and changes in border contrast may explain the flip. **[S]** — [Wikipedia](https://en.wikipedia.org/wiki/Chromostereopsis)
- Optics: the direction depends on pupil position relative to the eye's axis (centred pupil gives red-in-front, a markedly off-centre pupil can give blue-in-front); lower illumination dilates the pupil and reduces the red-in-front effect. **[S]** — [Wikipedia](https://en.wikipedia.org/wiki/Chromostereopsis); corroborated in summary by **[P] (snippet)** [Kitaoka 2015 encyclopedia entry](https://www.psy.ritsumei.ac.jp/akitaoka/Kitaoka2015_ReferenceWorkEntry_Chromostereopsis.pdf)
- It is a binocular effect and is not seen with one eye; its strength can change markedly with corrective lenses. **[S]** — [Wikipedia](https://en.wikipedia.org/wiki/Chromostereopsis)
- In painting, warm-advances / cool-recedes is presented as a general guideline with known reversals. **[S] (snippet)** — [notes on Gurney, Color and Light](https://mallorieedaviscolorandlight.blogspot.com/2018/11/color-and-light-atmospheric-effects.html)
- Reds commonly look darker to colour-deficient players, so a red/blue scheme also shifts in value for them. **[P]** — [Game Accessibility Guidelines](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)
- Pokemon Emerald draws characters under bridges and reflections in a solid dark blue so they merge with water: in that convention dark blue already means "under, in water". **[S]** — [Pixel-Art Ledges, Stairs and Bridges](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)

### Inferences
- **Do not rely on it.** A dark dungeon viewed in a dim room is close to the worst case: dilated pupils reduce the effect, a meaningful share of players see it reversed, and saturated red-versus-blue areas large enough to trigger it would wreck the value plan. Any benefit from the amber rim "coming forward" against blue dusk should be counted as a bonus for some viewers.
- **Warm/cool still earns its place as a consistency cue.** Torchlit means warm; out of the torchlight means cool. Players learn "cool and dim = not on my level" quickly, the same way they learn any palette convention, and CrossCode's team concluded colour-per-height was the fix they needed. The encoding should still be recoverable from value alone.
- **Blue collisions.** If the game has water, or if fog-of-war or unexplored memory is already drawn blue or blue-grey, a blue dusk for "below my level" creates three meanings for one hue. Ways to separate them without lines: (a) keep the dusk low-saturation and dark, water saturated and lighter; (b) water animates, dusk does not; (c) fog-of-war uses neutral grey desaturation with no blue; (d) the dusk is always bounded by a rim band and cast shadow, water is not. If lava channels exist, warm emissive glow means "hazard", so the amber "can climb back" rim should stay clearly less saturated and less bright than lava glow, or it will read as danger.

### Gaps
- No study found testing chromostereopsis or warm/cool coding for discrete height tiers on a display, in games or cartography. The search returned nothing on hypsometric (elevation) tint research.
- The primary literature (for example Faubert 1994) was not opened; prevalence figures come from a demonstration page via search summary.

---

## 6. Edge treatments without lines: catch-lights, core shadow under the lip, bounce at the foot, contact-shadow falloff, AO skirts, gradients on faces

### Takeaway
The best-documented edge treatment is a vertical value ramp on the visible face: ground value at the top, falling by roughly a third, darkest just above the foot, then a slight lift on the last row. Stylised-environment practice adds a top-lit gradient that darkens toward the base plus an occlusion layer, with a warning not to let the base go too dark. I found no source that gives a highlight width as a fraction of a tile, and the sources that mention rim light say outright that it reads like an outline.

### Cited Findings
- Measured face profile on Pokemon Emerald's south-facing ledges: top half mean about 169, bottom half about 113 (a fall of about one third), darkest rows (13 to 14 of 16) at about 88 to 108, with a slight rise on the final row. **[S]** — [Pixel-Art Ledges, Stairs and Bridges](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
- The same page describes the game's ledge as a grass lip with a light top edge and a dark shadow line beneath it. (The page presents this as the specific drawing not to copy while the mechanic may be borrowed; I read that as an originality caution, not a readability criticism.) **[S]** — [same page](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
- Hand-painted 3D practice: most hand-painted models carry a top-down gradient, light source assumed above, which can be generated from a position-based gradient. **[P] (snippet)** — [80.lv, crafting a WoW-style diorama](https://80.lv/articles/002mrs-crafting-a-wow-diorama-textures-painting-lighting)
- A semi-stylised environment breakdown darkens the bottom of elements with a linear gradient layer of darker grey and then adds ambient-occlusion layers on top. **[P] (snippet)** — [Adobe Substance 3D magazine](https://adobe.com/products/substance3d/magazine/hanging-gardens-creating-a-semi-stylized-environment.html)
- Polycount critique threads: use at least two or three shadow layers (deepest dark, then an in-between gradient to the base colour); a common fault is a surface that gets too dark toward the bottom; smooth gradients can band, which a little noise hides. **[C] (snippet)** — [Polycount](https://polycount.com/discussion/comment/2314244); [Polycount](https://polycount.com/discussion/comment/2144279/)
- A pixel-art rendering tool draws edge bevels one pixel wide, with one control that darkens edges below its midpoint value and lightens them above it. **[P] (snippet)** — [ProPixelizer docs, Edges and Outlines](https://propixelizer.github.io/docs/usage/outlines)
- A painting course describes rim light as looking almost like a bright outline. **[S] (snippet)** — [Tuts+, rim light lesson](https://design.tutsplus.com/courses/digital-painting-with-ambient-occlusion/lessons/rim-light)
- Pixel-art forum advice: in top-down views, light from above hits every surface that faces the sky, so the logic differs from side views. **[C] (snippet)** — [PixelJoint forum](https://pixeljoint.com/forum/printer_friendly_posts.asp?TID=26189)
- A pixel-art devlog recommends a second, shadowless light from the opposite side to lift dark edges and keep forms readable. **[C] (snippet)** — [itch.io devlog, light and depth in a pixel art game](https://pixel-beef.itch.io/xdasher/devlog/192949/4-things-we-did-to-add-light-and-depth-to-our-pixel-art-game)
- An isometric level designer uses a straight-down directional light for silhouette and a second light along one horizontal axis specifically to reveal geometry edges. **[P]** — [80.lv, Verticality in Isometric Level Design](https://80.lv/articles/verticality-in-isometric-level-design)
- Changes in edge blur are associated perceptually with shadows produced by separated surfaces. **[P]** (abstract) — [Kersten 1997](https://pmc.ncbi.nlm.nih.gov/articles/PMC1692009)
- A hard black edge line that stops short of the ground is called out as a fault in a cliff tileset critique. **[C] (snippet)** — [rpgmaker.net](https://rpgmaker.net/forums/topics/5007)

### Inferences
- **Recipe for a face the camera can see** (derived from the Emerald profile plus the hand-painted gradient practice): a gradient quad on the face, untouched at the top, falling smoothly to roughly two-thirds brightness, darkest at about 80 to 90% of the way down, then easing back slightly in the last tenth. That final lift is what a painter would call reflected or bounce light from the lower floor; it separates the foot of the face from the contact shadow on the ground so the two do not merge into one black band. The mod's existing facing-based wall darkening supplies the base tone; this adds the vertical ramp.
- **The dark band belongs under the lip, the light belongs on top.** The lip treatment that reads as "edge" without a line is a value step: upper surface slightly lighter approaching the edge, face immediately darker below it. If both sides of the edge are darkened (rim band on top plus core shadow on the face) the step disappears and a dark stripe, i.e. a line, appears instead. Where the face is visible, consider making the mod's rim band lighter or absent and letting the face ramp do the work; keep the dark rim band for edges whose face is hidden.
- **How to keep a catch-light from reading as an outline** (no source gives widths; this is reasoning from the rim-light-looks-like-outline warning and the shadow-blur finding): make it a gradient with one soft side, wide relative to a line (a noticeable fraction of the tile, not a pixel or two), low contrast, strongest at the edge and fading to nothing inward; apply it only on edges facing the assumed light direction; break it up along its length (vary with the texture, or skip it on corners) so it is not a continuous stroke; never put a light band and a dark band of equal width side by side on the same surface. A uniform, thin, high-contrast, continuous band on all edges is the definition of an outline.
- **Light direction for catch-lights should match the cast shadows** already in the mod (lit rim north/west, shadow south per the earlier notes). Catch-lights on the wrong side contradict the stationary-light assumption.
- **AO skirt versus contact shadow.** Hand-painted practice layers a broad soft gradient and a tight dark occlusion layer. On the grid: a wide, faint skirt on the lower floor at the foot of a face (ambient occlusion, all directions) and the directional cast shadow (one direction only). Keep the tightest, darkest part narrow and the broad part faint; the Polycount warning about bases going too dark is the failure mode in an already-dark dungeon.
- **Lava bounce glow up a pit wall** is the same face gradient inverted and coloured: warm, brightest at the foot, fading upward. It doubles as a hazard cue and a depth cue (the wall is visibly lit from below).
- **Banding.** Translucent gradient quads over dark textures band easily; a noise or dither pattern in the gradient texture is the documented cure.

### Gaps
- No source found giving highlight or shadow-band widths relative to tile size, or contrast amounts, for top-down cliff tiles. The only hard numbers are the Emerald luminance profile.
- Saint11 (Pedro Medeiros), AdamCYounis, Lospec, Pixel Logic and the Polycount wiki were not retrieved; the pixel-art findings here are from search summaries of forums and tools.
- No source found on "bounce light at the foot of a cliff" as a named game-art technique; the reading of the last-row lift in the Emerald data as bounce light is my interpretation.

---

## 7. Height-dependent sprite treatment and "can I hit that?" indicators

### Takeaway
I found no documented case of a game scaling or dimming characters by height tier. The documented practices go the other way: characters are kept bright and separable everywhere (Valorant even brightens distant ones), and height relationships are shown by a compact, non-colour UI element (a number, pips, a guide marker) or by restricting the game to a few heights.

### Cited Findings
- Valorant brightens distant characters and enlarges their enemy-coloured fresnel so they stay readable, with the adjustments clamped. **[P]** — [Riot, Valorant shaders and gameplay clarity](https://www.riotgames.com/en/news/valorant-shaders-and-gameplay-clarity)
- Characters must always stand out from the environment; environment is last in the attention order. **[P]** — [Riot, Valorant](https://www.riotgames.com/en/news/valorant-shaders-and-gameplay-clarity); **[S]** — [PCGamesN on Summoner's Rift](https://www.pcgamesn.com/league-legends/here-are-many-changes-riot-have-planned-league-legends-summoners-rift)
- Tenderfoot Tactics shows each tile's height as a number in a corner ribbon of the UI and marks height changes on the terrain with horizontal lines, one per point of height difference; height strongly affects movement and sometimes melee range. **[S]** (fan wiki) — [Tenderfoot Tactics wiki, Height](https://tenderfoot.miraheze.org/wiki/Height)
- XCOM 2's default height advantage is reported as +20 Aim with no defence bonus, and the shot UI's numbers are said to be accurate for it. No dedicated elevation icon was documented in what I found. **[C] (snippet; Steam Workshop comments)** — [Steam Workshop](https://steamcommunity.com/sharedfiles/filedetails/comments/2077638717); [XCOM wiki, Bonuses and Penalties](https://xcom.fandom.com/wiki/Bonuses_and_Penalties)
- A player complaint about a tactics game: hovering over terrain does not say whether it is a hill or high ground, and a clearer visual cue is requested. **[C] (snippet)** — [Steam discussion](https://steamcommunity.com/app/489630/discussions/0/2534848209921676046)
- CrossCode limits walkable heights so players can trust that two entities on the same platform can hit each other, and illustrates how hard it is to judge projectile position by eye otherwise. **[P]** — [Radical Fish Games](https://www.radicalfishgames.com/?p=1168)
- Infinity Nikki shows a ring on the surface below only while the character is airborne, as a landing guide. **[S]** — [Simon Schreibt](https://simonschreibt.de/?p=11272)
- Dota 2 hero value gradient (dark feet, light head) keeps the eye on the upper body from a high camera. **[P] (snippet)** — [Dota 2 Character Art Guide](https://help.steampowered.com/faqs/view/0688-7692-4D5A-1935)

### Inferences
- **Do not dim enemies much.** Dimming a pit enemy to match its floor agrees with the depth cues but fights the readability rule that characters stay the most visible thing. A compromise consistent with Valorant's clamping: tint the sprite partway toward the dusk colour (enough to belong to its floor) with a hard floor on brightness, and let the blob, the occluding rim and the existing arrowhead carry the rest.
- **Do not scale.** With a perspective camera, sprites on higher ground are already drawn slightly larger and lower ones smaller; extra scaling would be confounded with monster size, which is gameplay information. (No source; reasoning.)
- **The arrowhead is the right kind of cue** because it is shape-based and tied to the one relationship the player needs (above or below me). Two refinements suggested by the tactics examples: (a) quantity as repetition, one mark for one tier and two for more, mirroring Tenderfoot's one-line-per-height-point idea; (b) show it only when it changes the answer to "can I hit or reach that?", which follows Riot's rule that attention drawn should match importance and Nikki's show-only-when-relevant ring.
- **Reachability is the real question.** XCOM and CrossCode both reduce height to a yes/no or a modifier at the moment of attacking. If the mod has an aim or target marker, changing that marker's shading when the target is on a different tier (or unreachable by melee) answers the question at the point of decision without permanent clutter.
- **Restricting displayed tiers** to the three that matter relative to the player (above, level, below) keeps every sprite-level cue binary and avoids a legend.

### Gaps
- No primary source found for Final Fantasy Tactics' or Fire Emblem's height display, XCOM's elevation UI, or Into the Breach's terrain readability; all were search dead ends.
- No source found on target lines that bend over ledges, or on tint/brightness/scale of sprites by height tier in any shipped game.
- Unsourced general knowledge (verify): Final Fantasy Tactics shows the hovered tile's height as a number with an "h" suffix in the tile info panel; XCOM 2 lists "Height Advantage" as a line item in the shot breakdown; Divinity: Original Sin 2 and Baldur's Gate 3 show high-ground modifiers in the attack tooltip.

---

## 8. Texture density and detail gradient: lower or farther planes with less contrast and detail, and cheap ways to fake it

### Takeaway
Reduced detail and contrast on receding planes is standard in both drawing instruction and game art direction (Riot mutes the map by colour, saturation and level of detail; secondary elements get lower value range and blurrier silhouettes). A translucent haze quad already delivers the contrast half of this for free; real blur or detail removal is not available to an overlay-only mod.

### Cited Findings
- Atmospheric perspective is characterised by decreased contrast, cooler colour and a reduction in detail and texture as things recede. **[S] (snippet)** — [LibreTexts](https://human.libretexts.org/Courses/Coalinga_College/Drawing_Perspectives/05:_Atmospheric_Perspective/5.03:_Visual_Characteristics_of_Atmospheric_Perspective)
- Relative density and aerial perspective are two of the nine depth-information sources assessed by Cutting and Vishton. **[P] (snippet)** — [chapter listing](https://typeset.io/pdf/perceiving-layout-and-knowing-distances-the-integration-1i3ri93gex.pdf)
- Summoner's Rift was muted through colour, saturation and level of detail, with less clutter on walls. **[S]** — [PCGamesN](https://www.pcgamesn.com/league-legends/here-are-many-changes-riot-have-planned-league-legends-summoners-rift)
- Riot's VFX guide classes lower value range and blurry silhouettes as traits of secondary (less important) elements. **[P] (snippet)** — [third-party summary of the guide](https://www.vfxapprentice.com/blog/10-league-of-legends-vfx-design-tips)
- Walkable surfaces should have moderate detail and a small light-dark range so they do not pull attention; Dota 2's ground has small value differences. **[S]** — [Game Developer](https://gamedeveloper.com/design/how-to-reduce-visual-confusion-in-your-game)
- More complex background scenes reduced accuracy in a 3D positioning task. **[P] (snippet)** — [Hubona et al. 2004, via citing paper](https://people.cs.uct.ac.za/~jgain/wp-content/papercite-data/pdf/odonovan2016.pdf)
- Depth of field is credited with adding to the sense of verticality and scale in an isometric game. **[P]** — [80.lv, Verticality in Isometric Level Design](https://80.lv/articles/verticality-in-isometric-level-design)
- Pits read deeper when darker, and one suggestion is fog within the darkness to say "this is deep". **[C] (snippet)** — [Roblox developer forum](https://devforum.roblox.com/t/what-is-the-best-way-to-make-a-drop-look-deeper/3908913); [Reddit r/IndieDev thread (mirror)](https://cal1.lr.ggtyler.dev/r/IndieDev/comments/1hxzste/how_would_you_make_this_giant_cliff_feel_more)

### Inferences
- **Haze quads lower texture contrast in proportion to their opacity** (see the blend arithmetic in section 4). A lower floor under a 40% haze shows its stone texture at 60% of its original contrast. That is a detail gradient without touching the art. Stacking one haze layer per tier below the player gives progressively flatter, quieter floors with depth, and a deep pit converges on the flat haze colour, which is the "fade to fog" look.
- **Pure-black darkening does not flatten texture relative to its own brightness**; it scales everything down together. To make a lower floor look less detailed, not only dimmer, the haze colour needs to be above black.
- **A low-frequency texture in the haze quad** (soft mottling, larger than the floor texture's grain) partly masks fine floor detail and substitutes coarser detail, which is the closest an overlay can get to blur. (No source; reasoning.)
- **Quieting the play plane matters as much as fading the lower one.** The Dota/Riot advice is that walkable ground has a narrow value range so characters and shadows read on it. The mod's floor brightening should avoid raising floor texture contrast; a brightening quad with some opacity (rather than a pure additive or multiply-up) both lifts and slightly flattens.
- **Mip bias and real blur** would need shader or sampler access and are out of scope; depth of field likewise.

### Gaps
- No game source found that documents a detail or texture-density falloff specifically by floor height.
- No quantified guidance (how much contrast reduction per tier is distinguishable) was found; needs in-game tuning.

---

## 9. Animated cues: what is documented to help and what is noise

### Takeaway
The strongest evidence is for motion that belongs to an object and its shadow: moving shadows are the single most effective shadow cue for layout. For ambient animation (motes in pits, pulsing rims, falling particles) I found no evidence of benefit, only art-direction statements that layered particles "add depth" and firm guidance from competitive-game teams that visual noise accumulates and should be spent only where importance justifies it.

### Cited Findings
- Shadows matter most for spatial layout when they move; adjusting only shadow motion changes the perceived 3D path of the object. **[P] (snippet)** — [Mamassian, Knill and Kersten 1998 record](https://experts.umn.edu/en/publications/the-perception-of-cast-shadows/); [Kersten, Mamassian and Knill 1997](https://journals.sagepub.com/doi/10.1068/p260171)
- Correlated motion of an object and its shadow may be a reliable cue for treating them as a pair. **[P]** (abstract) — [Kersten 1997](https://pmc.ncbi.nlm.nih.gov/articles/PMC1692009)
- A moving shadow influenced perceived layout more than a second reference object did. **[P] (snippet)** — [Ni, Braunstein and Andersen 2004](https://journals.sagepub.com/doi/10.1068/p5288)
- Motion parallax gains weight as a layout cue when more than one object is present. **[P] (snippet)** — [Ni, Braunstein and Andersen 2007](https://wichita.edu/academics/fairmount_las/psychology/documents/Ni_2007_Occlusion_VisCog.pdf)
- Riot: noise should be kept minimal, visual noise adds up quickly and makes it hard to react, and the attention something grabs should match its importance; big gameplay effects may be noisy to a degree. **[P]** — [Riot, Clarity in League](https://www.leagueoflegends.com/en-us/news/dev/clarity-in-league/)
- An isometric level designer layers dust, sparks and glows to add depth, and has them move with the player; torches that light as the player approaches act as breadcrumbs. **[P]** — [80.lv, Verticality in Isometric Level Design](https://80.lv/articles/verticality-in-isometric-level-design)
- Hollow Knight scenes are described as combining parallaxed layers, foreground occluders, particles and subtle lighting changes. **[S] (snippet)** — [PC Gamer](https://www.pcgamer.com/au/hollow-knights-charming-art-sets-the-bar-for-hand-drawn-games)
- Event-tied micro-animation in Pokemon Emerald: three-frame landing dust after a ledge hop; bridge planks that dip and spring back over 16 frames. **[S]** — [Pixel-Art Ledges, Stairs and Bridges](https://blakecrosley.com/de/blog/pixel-art-elevation-ledges-bridges)
- A landing-guide ring that exists only while the character is airborne. **[S]** — [Simon Schreibt](https://simonschreibt.de/?p=11272)
- Suggestion that fog inside a dark pit signals depth. **[C] (snippet)** — [Reddit r/IndieDev thread (mirror)](https://cal1.lr.ggtyler.dev/r/IndieDev/comments/1hxzste/how_would_you_make_this_giant_cliff_feel_more)

### Inferences
- **Ranked by evidence:**
  1. Object-tied shadow motion (blob sliding with its owner, stepping down at a rim, shrinking for a flyer): supported by perception research. Highest value.
  2. Event-tied one-shots (landing puff when something drops a level, a brief rim flash when the player first reaches a jumpable edge): supported by game practice and by the "attention matches importance" rule, since they fire only at the moment of relevance.
  3. Hazard-tied persistent animation (lava glow flicker up pit walls): defensible because the hazard is high importance and the game's lava presumably already animates; the glow should follow the lava's own rhythm, not add a new one.
  4. Ambient motes or drifting haze in pits: art-direction claim only. If used, keep them slow, sparse, low-contrast and confined to the lower tier, so that under a perspective camera they also give a small parallax difference between tiers as the camera moves. Treat as optional polish.
  5. Persistent pulsing on drop rims: no support found, and it conflicts with the noise guidance because every edge on screen would pulse. If any pulse is wanted, restrict it to the single edge the player is about to step off.
- **Never animate shadow direction or the light** (stationary-light assumption, section 2).
- **Motion parallax is free in a perspective 3D scene**: lower floors slide less than higher ones as the camera follows the player. A small camera lead or sway makes tiers separate; a true orthographic camera gives none. (Consistent with the earlier notes' Tunic finding.)

### Gaps
- No study or developer postmortem found that tests pit motes, pulsing drop warnings, falling particles at cliff edges or waterfall strips for their effect on height reading. Their value is undocumented either way.
- No source found on lava bounce glow as a depth cue specifically.

---

## 10. Accessibility: encoding height by hue versus by value

### Takeaway
Accessibility guidance is unambiguous that hue must never be the only carrier: pair it with shape, pattern, symbol or text, and check the result in a colour-blindness simulator at full severity. Value differences are not listed as a formal alternative but appear as the recommended reinforcement (for example light blue against dark orange).

### Cited Findings
- Guideline (Vision, Basic): no essential information should be conveyed by a fixed colour alone; use colour as a back-up to another means; reduce colour reliance with additional signifiers before offering palette options. **[P]** — [Game Accessibility Guidelines](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)
- Alternatives named: text labels, symbols or icons, patterns, distinct shapes. **[P]** — [same page](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)
- Red-green difficulty affects around 8 to 10% of males; total absence of colour vision is very rare. **[P]** — [same page](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)
- Check foreground/background contrast with a simulator because some colours, most commonly red, appear darker to colour-deficient players; designing for full severity also covers milder cases. **[P]** — [same page](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)
- Where only two categories need colour, orange versus blue works for the three most common types, and adding a brightness difference (light blue versus dark orange) covers some edge cases. Whole-palette filters are called a blunt instrument and a last resort. **[P]** — [same page](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)
- Simulator tool named: Color Oracle (desktop). **[P]** — [same page](https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone/)
- Xbox Accessibility Guidelines define contrast as a luminance ratio between foreground and background, advise against colour-only cues, recommend pairing colour with shape or text, and warn that red with green commonly fails. **[P] (snippet)** — [XAG 102: Contrast](https://learn.microsoft.com/en-us/gaming/accessibility/xbox-accessibility-guidelines/102); [XAG 103](https://devdocs.xbox.com/gaming/accessibility/xbox-accessibility-guidelines/103)
- Commonly cited contrast ratios for text: 4.5:1 standard, 3:1 large, 7:1 or more for a high-contrast mode. **[S] (snippet)** — [Unity, accessibility basics](https://unity.com/blog/video-game-accessibility-basics)

### Inferences
- **The mod's amber-versus-blue pairing is the recommended orange/blue axis**, which is the safest hue pair across common deficiencies. To follow the guideline fully, the two states the player must tell apart (can climb back / cannot) should also differ in value by a clear margin: amber rim light, no-return rim dark. Then the distinction survives both colour blindness and the greyscale test from section 4.
- **Height tier should be recoverable from value and shape alone.** Tiers: brighter and higher-contrast = my level; darker and flatter = below. Shape reinforcement already present: the arrowhead (symbol), the cast shadow's direction, the blob's position. A user-facing strength slider for the dusk and rim tints is the accessible form of "customisation" for an overlay mod.
- **Avoid red for "dangerous drop".** Red darkens for protan viewers and would merge with the dark rim; in a dungeon with lava it also collides with the hazard glow.
- **Text-contrast ratios do not transfer directly** to soft shading cues, but the underlying idea does: the tier step needs a luminance difference large enough to see, and in a very dark scene a fixed absolute step is a large ratio, so cues tuned in a bright test room may be invisible in a dark dungeon and vice versa. Tune in the darkest level.

### Gaps
- No accessibility source addresses height or depth encoding in games specifically.
- No colour-blind-specific luminance threshold for non-text game cues was found.
- The Xbox guideline pages were not opened; their content here is from search summaries.
