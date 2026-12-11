# Overlay rendering techniques for scene readability (post-hoc pass, OpenGL ES 2.0 / libGDX, desktop GL 2.x)

Conventions used below: `S` = colour output by the mod's fragment shader, `D` = colour already in the framebuffer, `A` = alpha. The default blend equation is `S*sfactor + D*dfactor`, clamped to [0,1]. "Cited Findings" are things read in a source during this session. "Inferences" are recipes derived by me from those cited semantics (blend arithmetic, stencil/depth rules); they are not field-tested and should be treated as designs to prototype, not as verified facts. Sources that could not be opened are flagged where they occur.

---

## 1. Darkening and tinting with blending only (multiply, alpha-black, additive, "overlay" contrast, desaturation without a framebuffer read)

### Takeaway
Every useful darken/brighten/tint operator is one `glBlendFunc` pair away and all are exposed by libGDX's `GL20`; true desaturation is not achievable with blend state alone because blending is strictly per-channel, so the choice is either "blend toward a grey/blue-grey constant" (which is fog: it lowers contrast as well as saturation) or a cheap colour-buffer copy plus a luminance shader.

### Cited Findings
- Desktop GL 2.1 blend equations: `GL_FUNC_ADD` = `S*sf + D*df`; `GL_FUNC_SUBTRACT` = `S*sf - D*df`; `GL_FUNC_REVERSE_SUBTRACT` = `D*df - S*sf`; `GL_MIN` = `min(S, D)`; `GL_MAX` = `max(S, D)`. Results are clamped to [0,1]. `GL_MIN`/`GL_MAX` "do not use the source or destination factors, only the source and destination colors." — [glBlendEquation, GL 2.1 refpage](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glBlendEquation.xml)
- OpenGL ES 2.0 `glBlendEquation` accepts only `GL_FUNC_ADD`, `GL_FUNC_SUBTRACT`, `GL_FUNC_REVERSE_SUBTRACT`; anything else is `GL_INVALID_ENUM`. — [glBlendEquation, ES 2.0 refpage](https://registry.khronos.org/OpenGL-Refpages/es2.0/xhtml/glBlendEquation.xml)
- GL 2.1 `glBlendFunc` accepts ZERO, ONE, SRC_COLOR, ONE_MINUS_SRC_COLOR, DST_COLOR, ONE_MINUS_DST_COLOR, SRC_ALPHA, ONE_MINUS_SRC_ALPHA, DST_ALPHA, ONE_MINUS_DST_ALPHA, CONSTANT_COLOR/ALPHA (and their one-minus forms) for both factors, plus SRC_ALPHA_SATURATE for the source only. `GL_SRC_COLOR` as a source factor and `GL_DST_COLOR` as a destination factor need GL 1.4 or later. Blending is initially disabled with (ONE, ZERO). — [glBlendFunc, GL 2.1 refpage](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glBlendFunc.xml)
- Standard transparency is `(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)` and "does not require alpha bitplanes in the frame buffer"; source alpha is "correctly thought of as a material opacity". — [glBlendFunc, GL 2.1 refpage](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glBlendFunc.xml)
- Quake III's shader manual names the three classic pairs: `add` = `GL_ONE GL_ONE` ("Effects like fire and energy are additive"); `filter` = `GL_DST_COLOR GL_ZERO` or equivalently `GL_ZERO GL_SRC_COLOR` ("A filter will always result in darker pixels than what is behind it, but it can also remove color selectively"; lightmaps are filters); `blend` = `GL_SRC_ALPHA GL_ONE_MINUS_SRC_ALPHA`. — [Q3A Shader Manual, blend functions](https://icculus.org/gtkradiant/documentation/Q3AShader_Manual/ch05/pg5_1.htm)
- The same manual requires `GL_DST_COLOR GL_SRC_COLOR` for detail-texture stages ("Any other BlendFunc will cause mismatches in brightness between detail and non-detail views"), and notes even a Riva 128 supported (ONE, ONE), (DST_COLOR, ZERO), (ZERO, SRC_COLOR) and (SRC_ALPHA, ONE_MINUS_SRC_ALPHA). — [Q3A Shader Manual, blend functions](https://icculus.org/gtkradiant/documentation/Q3AShader_Manual/ch05/pg5_1.htm)
- libGDX's `GL20` interface exposes `glBlendFunc`, `glBlendFuncSeparate`, `glBlendEquation`, `glBlendEquationSeparate`, `glBlendColor`, `glColorMask`. — [libGDX GL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/GL20.java)
- Desaturation by blending: search results (pages not opened, treat as weak) report a Stack Overflow asker who "couldn't find a glBlendFunc() that achieved something remotely resembling" greyscale, with the answer being a render-to-texture plus fragment shader; a Khronos forum reply suggests the legacy `ARB_imaging` colour matrix as a theoretical non-shader route. — [Stack Overflow mirror: grayscale rendering in OpenGL](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/questions/867653/how-to-implement-grayscale-rendering-in-opengl); [Khronos forum: Grayscale rendering](https://community.khronos.org/t/grayscale-rendering/46828)

### Inferences
Operator table (derived directly from the cited blend equation; all GL 1.4+/ES 2.0 unless noted):

| Effect | Blend state | Result | Notes |
|---|---|---|---|
| Multiply / tint | `(GL_DST_COLOR, GL_ZERO)` or `(GL_ZERO, GL_SRC_COLOR)` | `S*D` | White = no-op. Commutative, so overlapping multiply layers need no sorting. Fragment alpha is ignored: for soft edges output `mix(vec3(1.0), tint, a)`. |
| Alpha-black | `(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)`, `S.rgb = 0` | `D*(1-a)` | Identical to multiply by grey `(1-a)`. Works with plain vertex alpha, so it is SpriteBatch/vertex-colour friendly. |
| Fade to colour (fog) | same, `S.rgb = c` | `D*(1-a) + c*a` | Lowers contrast and saturation together. Layers of the same colour commute: n layers give `D*(1-a)^n + c*(1-(1-a)^n)`. |
| Additive | `(GL_ONE, GL_ONE)` or `(GL_SRC_ALPHA, GL_ONE)` | `D + S` | Lifts black to flat colour; channels clip at 1 and shift hue. |
| 2x modulate | `(GL_DST_COLOR, GL_SRC_COLOR)` | `2*S*D` | 0.5 grey = neutral; above brightens up to 2x, below darkens. One quad can both darken and brighten. |
| Proportional brighten | `(GL_DST_COLOR, GL_ONE)` | `D*(1+S)` | 1x-2x gain; preserves hue and texture contrast until a channel clips; cannot lift pure black. Repeat n times for `(1+S)^n`. |
| Screen | `(GL_ONE, GL_ONE_MINUS_SRC_COLOR)` or `(GL_ONE_MINUS_DST_COLOR, GL_ONE)` | `S + D - S*D` | Lifts darks more than lights, never clips; lowers contrast and pulls toward the source colour. |
| Subtract | `glBlendEquation(GL_FUNC_REVERSE_SUBTRACT)` + `(GL_ONE, GL_ONE)` | `D - S` | Constant darkening; crushes shadows to black. Reset the equation to `GL_FUNC_ADD` afterwards. |
| Square (gamma 2) | `(GL_ZERO, GL_DST_COLOR)` | `D*D` | Source colour unused. Darkens mid-tones; needs GL 1.4+ for DST_COLOR as dfactor. |
| Invert | `(GL_ONE_MINUS_DST_COLOR, GL_ZERO)`, `S = 1` | `1 - D` | Rarely useful; listed for completeness. |

- "Overlay"/contrast boost: Photoshop-style overlay needs a per-pixel branch on `D`, which a single blend cannot express. A linear contrast curve around a pivot `p` with gain `g` can be done in two passes: (1) 2x modulate with `S = g/2` giving `D*g`; (2) reverse-subtract `p*(g-1)`. Pitfalls: pass 1 clips everything above `1/g` before pass 2 runs, and 8-bit quantisation of a dark scene becomes visible banding when multiplied.
- To leave destination alpha untouched during any of these, use `glColorMask(true,true,true,false)` or `glBlendFuncSeparate(..., GL_ZERO, GL_ONE)`.
- Why desaturation is impossible with blending alone: every factor is either a constant, the same channel of S or D, or an alpha value; no term mixes R, G and B of the destination, and luminance is a cross-channel weighted sum. Any per-channel affine chain that restores luminance contrast after a lerp-to-grey also restores the chroma exactly, so "lerp to grey then re-expand" does not work either.
- Practical approximations: (a) lerp toward mid/dark grey or blue-grey at 30-60% for "out of focus / unseen / remembered" tiles (reads as haze); (b) multiply by a cool tint such as (0.55, 0.65, 0.9), which shifts hue and dims but keeps texture detail; (c) combine both. These read convincingly as "inactive" in a warm torch-lit scene because the remaining warm colours are concentrated where no tint is applied.
- Real desaturation at low cost: `glCopyTexSubImage2D` the colour buffer into a texture, then redraw the affected screen region (masked by stencil or by depth-tested tile quads using projective screen-space UVs) with a shader that outputs `mix(vec3(dot(c, vec3(0.299,0.587,0.114))), c, k)`. One copy plus one textured pass; no FBO required.

### Gaps
- The Khronos wiki "Blending" page returned HTTP 403 and could not be read; the registry reference pages were used instead.
- The Stack Overflow and Khronos forum desaturation threads were seen only as search excerpts, not opened.
- The GL 2.1 `glBlendFunc` page is internally inconsistent about `GL_SRC_COLOR` as dfactor (it appears in the dfactor list, with a version note mentioning sfactor); on any GL 1.4+ driver both orders work, but this was not tested on the target hardware.
- No primary source was found describing a blend-state-only "overlay" mode; the two-pass contrast recipe above is my own derivation.

---

## 2. Height-based fog / depth cueing drawn as geometry (fog sheets, per-tile quads, gradient skirts; sprites and water)

### Takeaway
Depth-tested translucent geometry is a legitimate way to get height fog without touching scene shaders: horizontal sheets fog everything below them (sprites included) at the cost of fullscreen overdraw and hard intersection bands, while per-tile floor quads plus wall "skirts" cost one layer of overdraw but do not tint sprites; no source describing the exact depth-tested layered-sheet variant was found, so the recipes are derived.

### Cited Findings
- Unreal's legacy height-fog documentation states local fog can be faked with "sheets of unlit translucency" (search excerpt only; page not opened). — [UDK Height Fog](https://docs.unrealengine.com/udk/Three/HeightFog.html)
- An Unreal forum poster reported fog sheets were the only thing that looked right in caves but took the frame rate "from 45fps to 4fps by using these massive fog sheets" (single anecdote, search excerpt only). — [Unreal forums: Creating atmosphere without fog volumes?](https://forums.unrealengine.com/t/creating-atmosphere-without-fog-volumes/25942)
- A Khronos forum thread on Quake-style fog volumes notes that transparent objects in front of or inside the fog do not combine well with fog layers drawn after everything else (search excerpt only). — [Khronos forum: volumetric fog](https://community.khronos.org/t/volumetric-fog/45125)
- The depth buffer is non-linear: "enormous precision when z is small and much less precision when z is far away"; z-fighting happens when "the depth buffer does not have enough precision to figure out which one of the two shapes is in front"; fixes are a small offset, pushing the near plane out, or a higher-precision buffer. Depth writes can be disabled with `glDepthMask(GL_FALSE)`. — [LearnOpenGL: Depth testing](https://learnopengl.com/Advanced-OpenGL/Depth-testing)
- `glPolygonOffset`: offset = `factor * DZ + r * units`, "added before the depth test is performed and before the value is written into the depth buffer"; intended for decals, hidden-line images and solids with highlighted edges; enabled per polygon mode (`GL_POLYGON_OFFSET_FILL` etc.). — [glPolygonOffset, GL 2.1 refpage](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glPolygonOffset.xml)
- libGDX `GL20` exposes `glPolygonOffset`, `glDepthFunc`, `glDepthMask`. — [libGDX GL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/GL20.java)

### Inferences
Technique A - stacked fog sheets:
- Geometry: K horizontal quads covering the visible tile area at heights `y_k` descending from just below the reference level (the player's floor height). State: depth test on (`GL_LEQUAL`), `glDepthMask(false)`, blend `(SRC_ALPHA, ONE_MINUS_SRC_ALPHA)` with a fog colour, or multiply for pure darkening. A scene pixel lying below n sheets ends with transmittance `(1-a)^n`, i.e. stepped exponential fog in "depth below reference". Same-colour layers commute, so draw order between sheets does not matter.
- Why it suits this camera: with an overhead, narrow-FOV view each view ray crosses each sheet once and nearly vertically, so "number of sheets in front of the surface" is almost exactly "height below reference".
- Pitfalls: (1) hard horizontal lines where sheets cut walls and slopes; these double as contour lines, which may be a readability feature rather than a defect; soften with more, fainter layers. (2) Overdraw is K fullscreen blended quads; cut it by emitting each sheet only over tiles whose floor is below that sheet, which the mod can do because it knows heights. (3) Sheets also fog the background void. (4) Sprites: a billboard that wrote depth is fogged consistently with its depth, but an upright sprite spanning a sheet height gets a visible horizontal line across it; keep sheets out of the band [floor, floor + sprite height] of the reference level. Billboards that write depth across their transparent texels will show rectangular fog cut-outs. (5) Water or other blended surfaces that do not write depth are fogged as if the pixel were at the bed below; treat water tiles as "floor = water surface" and do not place sheets between surface and bed there.

Technique B - per-tile floor quads:
- One quad per visible tile whose floor is below the reference, placed on the floor, alpha (or multiply grey) = `f(h_ref - h_floor)`. Needs `glPolygonOffset(-1, -1)` with `GL_POLYGON_OFFSET_FILL`, or a vertex-shader bias such as `gl_Position.z -= bias * gl_Position.w`, because the mod's shader will not produce bit-identical depth to the host's and coplanar quads will z-fight.
- One layer of overdraw, no banding, values shared per corner give smooth ramps. Sprites standing on the tile are not tinted (they are in front of the quad), so creatures in pits stay bright: good for threat visibility, inconsistent as "fog".

Technique C - gradient skirts on vertical faces:
- For every tile edge with a height step, a wall-aligned quad with per-vertex alpha: top = `f(h_ref - h_top)`, bottom = `f(h_ref - h_bottom)`. Linear interpolation gives a continuous gradient that meets Technique B's floor value at the foot. Same polygon-offset requirement. This is what makes cliffs read as tall from above.

Technique D - per-tile "lids":
- A quad at the rim height over each sunken tile, tinting everything seen through it (floor, pit walls, sprites, water) with one layer. No skirts needed. Pitfalls: parallax (the lid is offset from the floor on screen with a tilted camera), no gradient on pit walls, tall sprites poke through the lid with a hard line.

Cross-cutting:
- Where lids, skirts and sheets overlap they multiply. To tint each pixel at most once, use the stencil "first write wins" test or the destination-alpha accumulate-then-apply trick described in section 5.
- The precision warning matters here: an overhead camera far from the scene sits in the low-precision part of the depth range, so offsets must be tuned at the real camera distance, and if the mod controls the top-down camera it should push the near plane as far out as it can.
- If depth can be read back (section 6), a single fullscreen pass that reconstructs world height per pixel replaces all of A-D and handles sprites consistently.

### Gaps
- No source was found that documents the depth-tested layered-sheet technique itself; the two Unreal references and the Khronos thread were seen only as search excerpts. Layer counts, alpha values and performance on integrated GPUs are unmeasured.
- How the host draws water and sprites (depth write on or off, alpha test or blend, pass order) decides which pitfalls apply; that must be read from the host's renderer and was outside this research.

---

## 3. Per-vertex ambient occlusion on a tile grid (side1/side2/corner rule, quad flip, extension to height differences)

### Takeaway
The Minecraft-style corner rule is three lookups per vertex, is view-independent, and is cheap enough to recompute on tile change; drawn as dark-cornered alpha quads over floors it works unmodified as an overlay, provided the quad diagonal is flipped per the published rule and the binary "solid" test is replaced by a height-difference weight.

### Cited Findings
- The rule, verbatim: `function vertexAO(side1, side2, corner) { if(side1 && side2) { return 0 } return 3 - (side1 + side2 + corner) }`, where side1/side2 are 0/1 for the two edge-adjacent voxels and corner is the diagonal voxel; this yields four levels 0..3. — [0fps: Ambient occlusion for Minecraft-like worlds](https://0fps.net/2013/07/03/ambient-occlusion-for-minecraft-like-worlds/)
- Anisotropy: splitting the quad into two triangles makes the interpolation of the four corner values depend on which diagonal is used; the fix is `if(a00 + a11 > a01 + a10) { /* flipped quad */ } else { /* normal quad */ }`. — [0fps: Ambient occlusion for Minecraft-like worlds](https://0fps.net/2013/07/03/ambient-occlusion-for-minecraft-like-worlds/)
- Cost: only a modest increase in mesh construction time; the result is view-independent and cheaper than screen-space AO. With greedy meshing, faces may merge only when their per-vertex AO values match. — [0fps: Ambient occlusion for Minecraft-like worlds](https://0fps.net/2013/07/03/ambient-occlusion-for-minecraft-like-worlds/)
- A commenter on that article tested brightness remap curves for the four levels and preferred `(0.0, 0.6, 0.8, 1.0)` over linear `(0.0, 0.25, 0.5, 0.75)` to reduce banding (reader comment, not the author). — [0fps: Ambient occlusion for Minecraft-like worlds](https://0fps.net/2013/07/03/ambient-occlusion-for-minecraft-like-worlds/)
- In the comments, the author of the original Minecraft AO mod says smooth lighting came from averaging light levels at vertices, with AO as a side effect; another commenter notes the corner rule assumes full cubes and does not hold for partial-height blocks. — [0fps: Ambient occlusion for Minecraft-like worlds](https://0fps.net/2013/07/03/ambient-occlusion-for-minecraft-like-worlds/)

### Inferences
- Overlay form: for each visible floor tile emit one quad at floor height (polygon offset as in section 2) with per-vertex colour black and alpha = `1 - brightness(ao)`, blended `(SRC_ALPHA, ONE_MINUS_SRC_ALPHA)`; or multiply blending with grey vertex colours. Depth test on, depth write off. Apply the flip rule when choosing the index order. Skip quads whose four corners are all unoccluded.
- Height-aware generalisation (my derivation, reproduces the published rule exactly for 0/1 inputs): for neighbour n of a tile at floor height h, `s_n = clamp((top_n - h) / H, 0, 1)` where `top_n` is the neighbour's floor height (or "very high" if solid) and H is the height at which occlusion saturates (about one wall height). Then `occlusion = (s1 + s2 + max(corner, s1*s2)) / 3` and `brightness = 1 - k*occlusion`. With binary inputs, both sides set gives 3/3 (the "return 0" case), otherwise it reduces to `s1 + s2 + corner`.
- Because a tile's corner value is computed from the same four tiles regardless of which tile owns the quad only when all four have equal height, corners between tiles at different heights get different values per tile; that is correct (the lower tile is occluded, the upper is not) and is exactly the cue wanted.
- Limitation: with one quad per tile the gradient spans a whole tile, which looks soft and can be faint in a dark scene. Tighter alternatives: (a) edge strips of width w < 1 tile along each occluding edge, alpha from dark at the edge to 0, with corner pieces; (b) one textured quad per tile from a small atlas indexed by the 4 side bits + 4 corner bits (autotile-style), which allows non-linear falloff; (c) subdivide each tile 2x2 and evaluate the rule at 9 points.
- Apply the same idea to walls: a dark-to-clear gradient band at the foot of each vertical face (crease darkening) pairs with the floor band to mark every wall/floor junction.
- Since the scene is already dark, AO by multiplication has little visible effect where the host lighting is near black; consider applying AO only inside the player-light radius (section 7) or pairing it with a light rim on the upper edge (section 4).

### Gaps
- No official technical write-up of Minecraft's smooth lighting was fetched; the statement about averaging light levels is from a blog comment.
- The height-weighted formula and the strip/atlas variants are my own constructions and unverified visually.

---

## 4. Cross-section capping with the stencil buffer, flat caps, and outlines of height discontinuities (lines vs thin quads vs shaded bands)

### Takeaway
Classic stencil capping needs to re-render closed solids and clears depth, which an add-on pass cannot do with host geometry; on a tile grid it is unnecessary anyway because the cross-section at any cut height is just the set of solid tiles and can be drawn directly as flat quads. For height-step outlines, world-space thin quads or gradient bands are more robust than `GL_LINES`, whose width above 1 pixel is not guaranteed and which polygon offset does not cover.

### Cited Findings
- SIGGRAPH course procedure "Capping Clipped Solids with the Stencil Buffer": clear stencil/colour/depth; disable colour writes; render the capping polygon (in the clip plane) to depth; disable depth writes; increment stencil where depth passes drawing the model with back faces culled; decrement where depth passes with front faces culled; stencil is now 1 where the clip plane lies inside the solid; clear depth, re-enable colour; draw the cap with stencil `GL_EQUAL` 1; then draw the clipped object normally. — [SIGGRAPH '99 Advanced OpenGL notes, 3.6](https://ii.uni.wroc.pl/~anl/cgfiles/Sig99AdvOpenGLnotes/node21.html)
- Its limits: solids must be closed with consistently outward-facing polygons; depth complexity must stay below the stencil maximum; concave/shelled solids need care. — [SIGGRAPH '99 Advanced OpenGL notes, 3.6](https://ii.uni.wroc.pl/~anl/cgfiles/Sig99AdvOpenGLnotes/node21.html)
- libGDX `GL20` has no `glClipPlane` / `GL_CLIP_PLANE0`; it does expose `glStencilFunc`, `glStencilOp`, `glStencilFuncSeparate`, `glStencilOpSeparate`, `glStencilMask`, `glStencilMaskSeparate` and `GL_INCR_WRAP`, `GL_DECR_WRAP`, `GL_INVERT`, `GL_KEEP`, `GL_REPLACE`. — [libGDX GL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/GL20.java)
- Stencil semantics: `glStencilOp(sfail, dpfail, dppass)`; `glStencilMask(0x00)` blocks writes; the default (KEEP, KEEP, KEEP) never writes. Outline recipe: write 1s while drawing the object (`glStencilFunc(GL_ALWAYS, 1, 0xFF)`, op (KEEP, KEEP, REPLACE)); then draw a slightly scaled-up copy in a flat colour with `glStencilFunc(GL_NOTEQUAL, 1, 0xFF)`, stencil writes off and depth test disabled. Noted pitfall: outlines of adjacent objects merge. — [LearnOpenGL: Stencil testing](https://learnopengl.com/Advanced-OpenGL/Stencil-testing)
- SIGGRAPH silhouette method: draw the object four times shifted by one pixel (+y, -y, +x, -x) with colour/depth writes off and stencil increment; perimeter pixels end at 2 or 3, interior at 4, exterior at 0 or 1; then fill where stencil is 2 or 3. Its stated drawback is the number of passes. A two-pass alternative draws an offset depth image, then the polygons in line mode with stencil invert. — [SIGGRAPH '99 Advanced OpenGL notes, 7.4 Silhouette Edges](https://ii.uni.wroc.pl/~anl/cgfiles/Sig99AdvOpenGLnotes/node108.html)
- Line width: the supplied width is rounded to an integer; "Only width 1 is guaranteed to be supported; others depend on the implementation"; query `GL_ALIASED_LINE_WIDTH_RANGE`. — [glLineWidth, ES 2.0 refpage](https://registry.khronos.org/OpenGL-Refpages/es2.0/xhtml/glLineWidth.xml)
- `glPolygonOffset` is defined for the polygon modes `GL_POLYGON_OFFSET_FILL/LINE/POINT`; the page does not list line primitives. — [glPolygonOffset, GL 2.1 refpage](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glPolygonOffset.xml)
- Depth functions available: ALWAYS, NEVER, LESS, EQUAL, LEQUAL, GREATER, NOTEQUAL, GEQUAL; default LESS. — [LearnOpenGL: Depth testing](https://learnopengl.com/Advanced-OpenGL/Depth-testing)

### Inferences
- Caps on a tile grid: if the view "cuts" the dungeon at height Hc (hiding ceilings and upper walls), the cap is one flat-colour quad at Hc for every tile that is solid at that height. No stencil is needed; adjacent caps can be merged into rectangles. This only helps if something actually removes the host geometry above Hc (a host-side hook that skips ceilings, or a camera near plane); an overlay cannot un-draw host pixels, though a cap drawn with depth test off, or at a height above the remaining geometry, will cover them.
- If stencil capping is still wanted for mod-drawn closed proxy boxes: the course's procedure clears depth, which would destroy the host's depth buffer. A depth-preserving variant is parity counting: depth test off, colour writes off, draw the proxy solids with fragments above the cut discarded in the mod's own fragment shader, `glStencilOp(KEEP, KEEP, INVERT)` (or separate INCR_WRAP/DECR_WRAP per face); then draw the cap plane where stencil is non-zero. Fragment-shader `discard` on world height replaces the missing clip plane.
- Outline options for height discontinuities (edges where `|h_a - h_b|` exceeds a threshold, or floor meets solid):
  - `GL_LINES` along the upper edge. Cheap (2 vertices per edge) but 1 pixel wide in the guaranteed case, aliased, and sitting exactly on a geometric edge, so it z-fights; polygon offset does not help, so bias in the vertex shader (`gl_Position.z -= bias * gl_Position.w`) or lift the vertices slightly up and toward the open side.
  - Thin quads (ribbons) lying on the upper surface along the edge, width in world units. Resolution-independent, can be antialiased via a 1D alpha texture or vertex alpha, respond to polygon offset. With a narrow FOV the screen width is nearly constant across the view. 4 vertices per edge; mitre or overlap at corners.
  - Shaded bands: the same ribbon with an alpha gradient across its width. A light band (additive or `(DST_COLOR, ONE)`) on the top edge plus a dark band (multiply) on the lower floor at the foot gives a bevel/drop cue that encodes which side is higher, which a plain line cannot. This merges naturally with the AO strips in section 3.
  - Line thickness or band width proportional to the height difference adds a magnitude cue at no extra cost.
- Hidden-edge ("x-ray") variant: draw the same outline or a player marker a second time with `glDepthFunc(GL_GREATER)` and low alpha so it appears only where occluded; restore the depth function afterwards.
- The LearnOpenGL scaled-copy outline and the four-shift stencil silhouette both require re-drawing the object being outlined, so they apply only to geometry the mod draws itself (proxy boxes, markers), not to host sprites. A screen-space depth edge pass (section 6) is the way to outline host-drawn things.

### Gaps
- No source specific to "capping without clearing depth" was fetched; the parity variant is my derivation (it mirrors a commonly used clipping-cap approach, but that was not verified here).
- Whether antialiased/wide lines are usable on the target drivers was not tested; the desktop compatibility profile usually supports wider lines than ES guarantees, but the queried range must be checked at runtime.

---

## 5. Cheap shadows for a tile grid without shadow maps (planar, blob, stencil volumes, sheared quads; capping length; avoiding double darkening)

### Takeaway
For box-shaped tiles under one fixed directional light, either CPU-generated sheared shadow quads on the floor or z-pass stencil shadow volumes are practical in GL 2.x; volumes darken each pixel exactly once by construction and the overhead camera removes their main failure case, while quad-based shadows need a stencil "first write wins" test or a max-blend accumulation to avoid double darkening.

### Cited Findings
- Projection shadows: render the scene, then re-render the caster flattened onto the ground plane by a shadow matrix (built from the plane equation and a homogeneous light position, w = 0 for directional) in the shadow colour; depth aliasing with the ground must be handled, and "The best approach is probably depth buffering with polygon offset"; a shear after the flattening changes the light direction. — [SIGGRAPH '99 Advanced OpenGL notes, 11.4.1 Projection Shadows](https://ii.uni.wroc.pl/~anl/cgfiles/Sig99AdvOpenGLnotes/node192.html)
- Projection shadow trade-offs: "it is very difficult to use to shadow onto anything other than flat surfaces"; projecting onto a polygon requires clipping to its boundaries, though depth buffering can sometimes do the clipping; shadow colour control is limited and correct lighting of the shadow is impossible. — [SIGGRAPH '99 Advanced OpenGL notes, 11.4.1.1](https://ii.uni.wroc.pl/~anl/cgfiles/Sig99AdvOpenGLnotes/node193.html)
- Stencil for planar shadows: draw the receiving plane with the stencil recording which pixels it covers, then allow shadow drawing only where the plane was drawn "and erase the corresponding portion of the stencil buffer so no further writes are allowed to those locations". — [Gordon College CS course slide, "The Stencil Buffer"](https://www.math-cs.gordon.edu/courses/cs373/notes/31-shadows/slide17.html)
- The widely taught numeric form of that recipe (search excerpt from course slides derived from an NVIDIA stencil tutorial; the PDFs could not be parsed here): clear stencil to 0; draw the floor with stencil 1; draw the shadow only where stencil is 1 and set it to 2 on pass, hence no double blending; z-fighting still needs polygon offset. — [Duke CS344 stencil slides](https://courses.cs.duke.edu/spring15/compsci344/classwork/14_buffers/stencil.pdf); [Utah CS5610 shadows lecture](https://my.eng.utah.edu/~cs5610/lectures/Shadows%202016%20Lecture%201.pdf)
- Shadow volumes, z-pass, per the course notes: after drawing the scene, disable colour and depth writes (depth test on), stencil function always; increment on depth pass drawing volume front faces (cull back); decrement on depth pass drawing back faces (cull front); pixels with stencil 0 are lit. If the eye is inside a volume the count is off by one, handled by initialising the stencil to 1. Stencil "will not wrap past zero" with plain INCR/DECR, so draw all incrementing faces first. The volume "can be cut off beyond any object it might shadow". Build volumes from silhouette edges only. — [SIGGRAPH '99 Advanced OpenGL notes, 11.4.2 Shadow Volumes](https://ii.uni.wroc.pl/~anl/cgfiles/Sig99AdvOpenGLnotes/node194.html)
- Depth-fail (z-fail): cull front faces and increment on depth fail, cull back faces and decrement on depth fail; it handles the eye-in-shadow case but "the rear end of the shadow volume must be capped, or shadows will end up missing". An XOR variant needs one pass and a 1-bit stencil but "does not deal properly with intersecting shadow volumes". Shadow volumes "tend to cover large portions of the visible scene" (fill-rate cost); the scissor test can bound it. The depth-fail patent is stated to have expired in October 2019. — [Wikipedia: Shadow volume](https://en.wikipedia.org/wiki/Shadow_volume)
- `GL_MIN`/`GL_MAX` are valid blend equations on desktop GL 2.1 but not in ES 2.0 core; `EXT_blend_minmax` defines `MIN_EXT = 0x8007`, `MAX_EXT = 0x8008` and is available for ES 2.0 as an extension. — [glBlendEquation GL 2.1](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glBlendEquation.xml); [glBlendEquation ES 2.0](https://registry.khronos.org/OpenGL-Refpages/es2.0/xhtml/glBlendEquation.xml); [EXT_blend_minmax](https://registry.khronos.org/OpenGL/extensions/EXT/EXT_blend_minmax.txt)
- Min/max blending entered OpenGL as an extension to 1.1 and as part of the 1.2 imaging subset. — [SIGGRAPH '99 Advanced OpenGL notes, 8.2 Advanced Blending](https://ii.uni.wroc.pl/~anl/cgfiles/Sig99AdvOpenGLnotes/node113.html)

### Inferences
Sheared "fake directional" shadow quads:
- For a box of top height H next to a floor at height h, with a light of horizontal direction `(lx, lz)` and elevation e, the shadow on that floor is the box footprint swept by the offset `d = (H - h) / tan(e) * (lx, lz)`. Emit, for each top edge that faces away from the light, a parallelogram on the lower floor from the edge to the edge + d, plus the two corner triangles. Blend: multiply or alpha-black; depth test on, depth write off, polygon offset.
- Length cap: clamp `(H - h)` or `|d|` (one tile or less is a good default). Short shadows also hide the method's flat-receiver limitation, since the shadow rarely reaches terrain at another height. Where it does run into a higher tile, the depth test clips it for free; where it runs over a pit, the quad floats at the wrong height, so split the quad per receiving tile and recompute d from that tile's own floor height, or simply stop the shadow at the tile boundary.
- Soft end: vertex alpha fading to 0 at the far edge gives a penumbra-like falloff for free.

Heightfield shadow marching (CPU, drawn like AO):
- For each floor vertex, step along the light's horizontal direction and test whether any tile top rises above `h + distance * tan(e)`; store 0/1 (or a fraction of several jittered samples) as vertex darkness and draw with the AO quads from section 3. It is correct for receivers at any height, has no overlap problem at all because each pixel is covered by exactly one quad, and only needs recomputing when tiles change. Resolution is per-vertex, so shadow edges are blurry unless tiles are subdivided.

Blob shadows:
- A radial-gradient quad on the floor under each entity, at the floor height of the tile below it (the mod knows this), multiply or alpha-black, depth-tested with offset. From overhead this is the main cue for jumping/flying height and exact foot position. A blob overhanging a ledge floats over the drop; clip per tile if it matters.

Stencil shadow volumes for box tiles:
- Volume = each occluding top edge extruded along the light direction down to a truncation depth (the cited "cut off" allowance), giving sheared prisms. Because the camera is above all geometry and volumes extend downward and away from it, the camera is never inside a volume, so z-pass is safe and no caps are needed.
- One pass with two-sided stencil: colour and depth writes off, depth test on, culling off, `glStencilOpSeparate(GL_FRONT, KEEP, KEEP, GL_INCR_WRAP)`, `glStencilOpSeparate(GL_BACK, KEEP, KEEP, GL_DECR_WRAP)` (wrap ops remove the ordering constraint in the course notes). Then one fullscreen multiply quad with `glStencilFunc(GL_NOTEQUAL, 0, 0xFF)`. Each shadowed pixel is darkened exactly once regardless of how many volumes overlap, and the shadow lands correctly on steps, pits and any sprite that wrote depth.
- Pitfalls: volume faces coplanar with host wall faces z-fight in the stencil count (inset the volume slightly or start it a little below the top edge); fill rate (volume faces cover many pixels, though with no colour writes); the stencil must be cleared first and the host must not be using it; transparent surfaces without depth receive the shadow of whatever is behind them.

Avoiding double darkening with quads:
- Stencil "first write wins": clear stencil to 0, `glStencilFunc(GL_EQUAL, 0, 0xFF)`, `glStencilOp(KEEP, KEEP, GL_INCR)`, draw all shadow quads. Good for uniform-darkness shadows. For gradient shadows it is order-dependent (the first fragment's alpha wins even if a later one is darker).
- Destination-alpha accumulate, then apply once (handles gradients): (1) `glColorMask(false,false,false,true)` and clear alpha to 0; (2) draw all shadow/fog/AO geometry depth-tested, writing darkness into alpha with `glBlendEquation(GL_MAX)`; (3) `glBlendEquation(GL_FUNC_ADD)`, `glColorMask(true,true,true,false)`, draw one fullscreen quad with `glBlendFunc(GL_ZERO, GL_ONE_MINUS_DST_ALPHA)` giving `D * (1 - A)`. Use `(GL_DST_ALPHA, GL_ONE_MINUS_DST_ALPHA)` with a constant source colour to fade toward a shadow tint instead. Requirements: the window framebuffer must have alpha bits, `GL_MAX` (desktop only without an extension), and the host must not rely on framebuffer alpha afterwards (rewrite it to 1 if unsure). Without `GL_MAX`, additive accumulation in alpha (`(ONE, ONE)`) saturates at 1 and still bounds the darkening.
- `GL_MIN` applied directly to colour (`min(S, D)`) is a clamp-to-ceiling, not a shadow; min/max are useful on a mask channel, not on the scene colour.

### Gaps
- The original NVIDIA stencil tutorial PDF was downloaded but could not be text-extracted in this environment, so the exact `glStencilFunc`/`glStencilOp` values of the "1 then 2" recipe are quoted from a search excerpt of derivative course slides rather than read directly.
- No source for blob shadows or for sheared-quad tile shadows was fetched; both are standard practice as far as I know, but the write-ups here are my own.
- Whether the host's window framebuffer has alpha bits and a usable 8-bit stencil must be checked at runtime (`GL_ALPHA_BITS`, `GL_STENCIL_BITS`); I did not verify that `GL20` exposes those two query constants.
- The statement that `glClear` honours `glColorMask` (needed to clear only alpha) is from memory of the GL specification and was not re-verified.

---

## 6. Using the depth buffer for screen-space effects (depth copy, SSAO-like edge darkening, depth outlines; cost and compatibility; libGDX FrameBuffer when the host does not render into one)

### Takeaway
On desktop GL the depth buffer of the default framebuffer can be copied into a depth texture with `glCopyTexImage2D`/`glCopyTexSubImage2D` (core since GL 1.4, exposed by libGDX `GL20`, no FBO or blit needed), after which one fullscreen pass can do depth-edge outlines, edge darkening or exact per-pixel height fog; libGDX's own `FrameBuffer` helpers are of little use here because depth-texture attachments and blits are gated behind GL30.

### Cited Findings
- `glCopyTexImage2D` accepts `GL_DEPTH_COMPONENT`, `GL_DEPTH_COMPONENT16/24/32` as internal formats on GL 1.4 or later; it copies from the current `GL_READ_BUFFER`; `GL_INVALID_OPERATION` if a depth format is requested and there is no depth buffer; `GL_INVALID_VALUE` for non-power-of-two sizes when NPOT textures are unsupported. — [glCopyTexImage2D, GL 2.1 refpage](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glCopyTexImage2D.xml)
- libGDX `GL20` exposes `glCopyTexImage2D`, `glCopyTexSubImage2D`, `glReadPixels` and the constants `GL_DEPTH_COMPONENT` (0x1902), `GL_DEPTH_COMPONENT16` (0x81A5), `GL_STENCIL_INDEX8`; it has no `glBlitFramebuffer` and no packed depth-stencil constant. — [libGDX GL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/GL20.java)
- `glBlitFramebuffer`, `GL_DEPTH_COMPONENT24` (0x81A6), `GL_DEPTH24_STENCIL8`, `GL_READ_FRAMEBUFFER`/`GL_DRAW_FRAMEBUFFER` live in libGDX's `GL30` interface. — [libGDX GL30.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/GL30.java)
- Both desktop backends forward these calls unvalidated: `glCopyTexImage2D` calls `GL11.glCopyTexImage2D(...)`; framebuffer calls go to `EXTFramebufferObject` (`glBindFramebufferEXT` etc.); no enum whitelisting. — [LwjglGL20.java (LWJGL 2 backend)](https://raw.githubusercontent.com/libgdx/libgdx/master/backends/gdx-backend-lwjgl/src/com/badlogic/gdx/backends/lwjgl/LwjglGL20.java); [Lwjgl3GL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/backends/gdx-backend-lwjgl3/src/com/badlogic/gdx/backends/lwjgl3/Lwjgl3GL20.java)
- libGDX `GLFrameBuffer`: `begin()` binds the FBO and sets the viewport to its size; `end()` binds `defaultFramebufferHandle` (0 on non-iOS platforms) and sets the viewport to the back-buffer size. When not running GL30, the builder throws for depth texture attachments ("Depth texture FrameBuffer Attachment not available on GLES 2.0"), for multiple colour attachments, and requires `GL_OES_packed_depth_stencil`/`GL_EXT_packed_depth_stencil` for packed depth-stencil; `transfer()` uses `Gdx.gl30.glBlitFramebuffer`. — [libGDX GLFrameBuffer.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/glutils/GLFrameBuffer.java)
- libGDX wiki: `new FrameBuffer(Format.RGBA8888, w, h, false)`; FBO textures are "generally upside-down" (flip the region); default framebuffers "cannot be nested" because `end()` always binds the back buffer; on HDPI displays size with `HdpiUtils.toBackBufferX/Y`. — [libGDX wiki: Frame buffer objects](https://libgdx.com/wiki/graphics/opengl-utils/frame-buffer-objects)
- Linearising depth: `float z = depth * 2.0 - 1.0; return (2.0 * near * far) / (far + near - z * (far - near));` — [LearnOpenGL: Depth testing](https://learnopengl.com/Advanced-OpenGL/Depth-testing)
- Depth-edge outline: sample the four diagonal neighbours, take the two diagonal differences, combine as a Roberts cross `sqrt(d0^2 + d1^2)`, threshold; scale the threshold by the sampled depth because depth is non-linear; use point filtering at exact texel offsets. Depth alone misses small steps (the article adds a normals buffer for those) and produces false edges on surfaces at grazing angles (fixed there by raising the threshold with view angle). Cost: four texture samples per pixel per buffer. — [Roystan: Outline Shader](https://roystan.net/articles/outline-shader/)
- A forum report (search excerpt only) that disabling the depth buffer gained about 33% when screen-filling blended smoke was drawn illustrates that such passes are fill-rate-bound on old hardware. — [jvm-gaming: 3D smoke artifacts](https://jvm-gaming.org/t/3d-smoke-artifacts-fixed/18063)

### Inferences
- Minimal depth-read recipe after the host world pass: create one texture once (`glTexImage2D` with `GL_DEPTH_COMPONENT`, back-buffer size, `GL_NEAREST`, `GL_CLAMP_TO_EDGE`); each frame bind it and call `glCopyTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h)`; draw a fullscreen quad with the mod's shader sampling it as a `sampler2D` (depth arrives in `.r`), depth test off, blended with multiply. Recreate on resize. If the host is itself rendering into an FBO at that moment, the copy reads that FBO's depth attachment instead, which is what is wanted.
- What this buys in this setting:
  - Depth-discontinuity outlines: with a near-orthographic overhead camera, linear depth differences are almost exactly height differences, so a Roberts-cross threshold is effectively a "height step > x" detector that also outlines every depth-writing sprite. The grazing-angle false positives cited above mostly disappear for floors (seen nearly head-on) but will fire on steep wall faces; that is acceptable or even desirable (walls read as dark bands).
  - One-sided edge darkening (SSAO-like): darken a pixel only when neighbours are nearer to the camera than it (i.e. higher terrain), with a radius of a few pixels. This puts the dark halo on the lower side of each step, a contact-shadow cue, for about 4-8 samples per pixel.
  - Exact height fog: reconstruct world position from depth with the inverse view-projection matrix and fog by `h_ref - worldY` in one pass. This replaces the sheets/skirts of section 2 and treats sprites, water and walls uniformly according to the depth they wrote.
- Things that do not write depth (blended particles, glows, possibly water) are invisible to all of these; they inherit the effect of whatever is behind them.
- libGDX `FrameBuffer` is not needed for the above. It would be needed only to redirect the host's whole frame into a texture, which requires hooks around the host's render and a host that never binds framebuffer 0 itself; given `end()` unconditionally rebinding the default framebuffer, mixing it with a host that uses its own FBOs needs manual save/restore of `GL_FRAMEBUFFER_BINDING` and the viewport. With `Gdx.gl30 == null` the builder refuses depth textures even though the desktop driver supports them, so raw `Gdx.gl` calls (or direct LWJGL calls) are the practical route.
- Colour-buffer copies (`glCopyTexSubImage2D` with an RGB texture) enable real desaturation (section 1) and blur-based effects by the same mechanism.

### Gaps
- No measurements or authoritative statements were found on the cost of copying depth from the default framebuffer on old integrated GPUs; anecdotally some old drivers handle depth copies slowly, but that is unverified. Prototype and time it, and keep a geometry-only fallback.
- Not verified: behaviour when the window framebuffer is multisampled (a depth copy from an MSAA default framebuffer may be slow, resolved unpredictably, or rejected); that NPOT textures are guaranteed (they are core in GL 2.0 as far as I know, the fetched page only gives the error condition); and that strict ES 2.0 rejects depth formats in `glCopyTexImage2D` (irrelevant on desktop, relevant if portability matters).
- A depth-buffer "unsharp mask" approach to depth cueing exists in the academic literature as far as I recall, but no source for it was fetched; treat the one-sided darkening recipe as my own.
- The libGDX wiki page does not document `hasDepth`/`hasStencil` constructor arguments or the builder API; those details come from the source file only.

---

## 7. A player-centred light and a vignette; brightening dark pixels with blending without washing out colour

### Takeaway
To brighten a dark, torch-lit scene without greying it, use a multiplicative gain blend (`(GL_DST_COLOR, GL_ONE)` for up to 2x per pass, or `(GL_DST_COLOR, GL_SRC_COLOR)` for a combined brighten/darken) rather than additive; additive or screen blending is only needed for a small "floor" so pure-black areas show something. A vignette is one fullscreen multiply quad.

### Cited Findings
- Additive is `(GL_ONE, GL_ONE)`; filter/multiply always darkens; `(GL_DST_COLOR, GL_SRC_COLOR)` is the detail-texture pair in which mid-grey leaves brightness unchanged between detail and non-detail views. — [Q3A Shader Manual, blend functions](https://icculus.org/gtkradiant/documentation/Q3AShader_Manual/ch05/pg5_1.htm)
- Blend results are clamped to [0,1]; factor lists include DST_COLOR/SRC_COLOR in both positions on GL 1.4+. — [glBlendEquation GL 2.1](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glBlendEquation.xml); [glBlendFunc GL 2.1](https://registry.khronos.org/OpenGL-Refpages/gl2.1/xhtml/glBlendFunc.xml)
- SpriteBatch can be given any blend pair with `setBlendFunction(src, dst)` / `setBlendFunctionSeparate(...)`; the change flushes the batch and is applied at the next flush via `glBlendFuncSeparate`. — [libGDX SpriteBatch.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/g2d/SpriteBatch.java)

### Inferences
Brightening operators compared (arithmetic from section 1):
- Additive `D + S`: adds the same amount to black and to lit pixels; dark texture detail is not amplified, only offset, so the area turns into a flat tinted haze. Fine as a faint coloured glow, poor as "light".
- Gain `D * (1 + S)` via `(GL_DST_COLOR, GL_ONE)`: scales what is there, so hue, saturation and local contrast survive; it behaves like a real light on an albedo that is already in the framebuffer. Limits: at most 2x per pass (draw the quad n times for `(1+S)^n`), pure black stays black, and amplifying an 8-bit dark image exposes banding and dithering noise (a value of 3/255 times 4 moves in steps of 4).
- 2x modulate `2*S*D`: S above 0.5 brightens, below darkens, so one radial texture going from 1.0 at the player to roughly 0.35 at the rim gives light and vignette in a single quad.
- Screen `S + D - S*D`: never clips and lifts shadows most, at the cost of contrast; a low-strength screen pass after a gain pass supplies the "floor" for truly black regions.
- Recommended stack near the player: one or two gain passes with a warm-neutral radial falloff, then an optional weak additive/screen pass (a few percent, cool tint) so silhouettes are visible in black areas.

Where to draw the light:
- Screen-space disc (no depth test) centred on the player's projected position: simplest; lights floor, walls and sprites alike; ignores occlusion by walls.
- On the geometry: per-tile floor and wall quads (the same meshes used for AO/fog) with the falloff computed in the mod's fragment shader from a world-position varying, e.g. `a = 1.0 - smoothstep(r0, r1, distance(vWorldPos, uPlayerPos))`. The light then follows height steps, and tiles can be included or excluded by a CPU line-of-sight/FOV test on the grid so walls block it. Sprites are not lit by floor quads (they are in front of them); add a small screen-space gain disc or a lid-style quad over lit tiles if creatures should brighten too.
- One large horizontal quad at the player's floor height with depth test: lights only what is at or below that height; higher ledges stay dark, which itself is a height cue.

Vignette:
- Fullscreen quad, depth test off, blend `(GL_ZERO, GL_SRC_COLOR)` (or `(GL_DST_COLOR, GL_ZERO)`), fragment output `vec4(vec3(1.0 - k * smoothstep(r0, r1, length(uv - centre))), 1.0)`. With SpriteBatch: stretch a radial texture whose RGB already encodes the multiplier and set the batch blend function accordingly. Centre it on the player rather than the screen centre to double as a focus cue.
- Draw it before the host's HUD pass if a hook exists there; otherwise it darkens the HUD.

### Gaps
- No source dealing specifically with brightening an already-rendered dark frame via blending was found; the comparison is derived from the blend arithmetic and the Quake-era usage of the same pairs.
- Whether the host's lighting leaves usable detail in dark areas (rather than values quantised to 0-2/255) determines how well gain passes work; this needs a captured frame to check.

---

## 8. libGDX specifics (SpriteBatch / ShaderProgram / Mesh for overlay passes, state the batch changes, restoring state for a host renderer, GL20 limits, FrameBuffer)

### Takeaway
libGDX's `GL20` interface exposes everything these techniques need except the `GL_MIN`/`GL_MAX` constants, clip planes and framebuffer blits; because the desktop backends pass enum integers straight to LWJGL, `Gdx.gl.glBlendEquation(0x8007 /*MIN*/ or 0x8008 /*MAX*/)` works on a desktop GL context even through the GL20 interface. SpriteBatch leaves depth writes on, blending off and its own shader/texture bound, so an add-on pass must explicitly put back whatever the host expects.

### Cited Findings
- `GL20` has `glBlendEquation`, `glBlendEquationSeparate`, `glBlendFuncSeparate`, `glBlendColor`; constants `GL_FUNC_ADD` (0x8006), `GL_FUNC_SUBTRACT` (0x800A), `GL_FUNC_REVERSE_SUBTRACT` (0x800B); no `GL_MIN`/`GL_MAX`. It has the full stencil API including the `Separate` variants and wrap ops, plus `glCopyTexImage2D`, `glCopyTexSubImage2D`, `glReadPixels`, `glPolygonOffset`, `glDepthFunc`, `glDepthMask`, `glColorMask`, `glLineWidth`, `glScissor`, `glGetIntegerv`, `glGetBooleanv`, `glIsEnabled`. Absent: `glBlitFramebuffer`, `glClipPlane`, `GL_CLIP_PLANE0`, `GL_DEPTH_CLAMP`. — [libGDX GL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/GL20.java)
- `GL30` defines `GL_MIN = 0x8007`, `GL_MAX = 0x8008` and declares `glBlitFramebuffer`. — [libGDX GL30.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/GL30.java)
- LWJGL 2 backend: `glBlendEquation` is `GL14.glBlendEquation(mode)`, `glBlendFuncSeparate` is `GL14.glBlendFuncSeparate(...)`, `glStencilOpSeparate` is `GL20.glStencilOpSeparate(...)`, framebuffer calls use `EXTFramebufferObject`; no enum validation and no state tracking. `LwjglGL20` is package-private, and nothing in it prevents mod code calling `org.lwjgl.opengl.GL11`/`GL14` statics directly. — [LwjglGL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/backends/gdx-backend-lwjgl/src/com/badlogic/gdx/backends/lwjgl/LwjglGL20.java)
- LWJGL 3 backend behaves the same way (straight pass-through to `GL11`/`GL14`/`GL20`/`EXTFramebufferObject`). — [Lwjgl3GL20.java](https://raw.githubusercontent.com/libgdx/libgdx/master/backends/gdx-backend-lwjgl3/src/com/badlogic/gdx/backends/lwjgl3/Lwjgl3GL20.java)
- SpriteBatch GL state: `begin()` calls `glDepthMask(false)` and binds its shader (setting `u_projTrans` and `u_texture = 0`); `flush()` binds the texture, then either `glDisable(GL_BLEND)` or `glEnable(GL_BLEND)` + `glBlendFuncSeparate(...)`, then `mesh.render(shader, GL_TRIANGLES, 0, count)`; `end()` calls `glDepthMask(true)` and, if blending was enabled, `glDisable(GL_BLEND)`. Defaults: `(SRC_ALPHA, ONE_MINUS_SRC_ALPHA)` for colour and alpha, blending on. It never touches depth test, cull face, stencil or `glActiveTexture`. Default 1000 sprites per batch, hard maximum 8191. It uses a VAO-backed mesh when `Gdx.gl30 != null`, otherwise a VBO. — [libGDX SpriteBatch.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/g2d/SpriteBatch.java)
- `FrameBuffer`: constructor `(Format, width, height, hasDepth)`; `begin()`/`end()` bind and set viewports; `end()` binds the default framebuffer; no nesting; textures upside-down; HDPI sizing via `HdpiUtils`. Depth-texture attachments, MRT and blit need GL30. — [libGDX wiki: Frame buffer objects](https://libgdx.com/wiki/graphics/opengl-utils/frame-buffer-objects); [libGDX GLFrameBuffer.java](https://raw.githubusercontent.com/libgdx/libgdx/master/gdx/src/com/badlogic/gdx/graphics/glutils/GLFrameBuffer.java)
- Not all window setups create a stencil buffer by default; it must be requested and cleared each frame. — [LearnOpenGL: Stencil testing](https://learnopengl.com/Advanced-OpenGL/Stencil-testing)

### Inferences
- MIN/MAX on desktop through GL20: since the desktop GL 2.1 refpage accepts `GL_MIN`/`GL_MAX` and the backend forwards the integer unchanged, `Gdx.gl.glBlendEquation(0x8008)` is valid on the desktop even though the constant is missing from `GL20`. Define the two constants locally rather than referencing `GL30` fields if the host bundles an old libGDX. It would raise `GL_INVALID_ENUM` on a real ES 2.0 device without `EXT_blend_minmax`. Always set the equation back to `GL_FUNC_ADD`, since neither SpriteBatch nor (probably) the host ever sets it.
- Clip planes: none in GL20, so any "cut at height" logic for mod-drawn geometry goes in the mod's fragment shader as `if (vWorldY > uCut) discard;`.
- Choice of drawing API for the overlay:
  - 3D overlay geometry (floor quads, skirts, ribbons, volumes): a `Mesh` with position + packed colour (+ UV) attributes and a small custom `ShaderProgram`, rebuilt only when tiles or visibility change, one draw call per layer/blend mode. This keeps depth test, polygon offset and stencil under the mod's direct control.
  - Screen-space passes (vignette, radial light, fullscreen multiply, depth-edge composite): either a 4-vertex `Mesh`, or `SpriteBatch` with an identity/ortho projection and `setBlendFunction`. SpriteBatch cannot do depth-tested 3D work conveniently and forces `glDepthMask(true)` in `end()`.
- State that an overlay pass should set explicitly on entry (do not assume the host's leftovers): shader program, `GL_BLEND` + blend func + blend equation, `GL_DEPTH_TEST` + depth func, `glDepthMask(false)`, `GL_CULL_FACE` (the mod's quad winding may not match the host's), `GL_STENCIL_TEST` + func/op/mask, `glColorMask`, `GL_POLYGON_OFFSET_FILL`, `GL_SCISSOR_TEST`, active texture unit 0 and its binding, viewport.
- Restoring for the host, two workable strategies:
  1. Read the host's renderer (decompiled) to learn what state it assumes at the hook point and set exactly that on exit. No queries, no stalls, but brittle against host updates.
  2. Save/restore by query using the exposed getters: `glIsEnabled` for BLEND, DEPTH_TEST, CULL_FACE, STENCIL_TEST, SCISSOR_TEST, POLYGON_OFFSET_FILL; `glGetIntegerv` for blend src/dst RGB/alpha, blend equation, depth func, current program, active texture, texture binding, array and element buffer bindings, framebuffer binding, viewport, stencil func/ref/masks/ops; `glGetBooleanv` for the depth and colour write masks. A dozen queries per frame is cheap on desktop drivers, but they are synchronous, so do them once per frame, not per draw.
  - On an LWJGL 2 compatibility context, `org.lwjgl.opengl.GL11.glPushAttrib/glPopAttrib` called directly would save most fixed state in two calls; it is not part of `GL20` and does not cover program or buffer bindings.
- Hidden caches to respect: the backend tracks no state, but the host's own renderer may remember its last-bound texture or shader. After the overlay, either rebind what the host last bound or invalidate the host's cache if reachable; otherwise the host will skip a bind it believes is redundant and draw with the mod's texture/shader.
- After any SpriteBatch use inside the overlay, remember that the depth mask is now true and blending is disabled regardless of what they were before.
- Stencil hygiene: confirm `GL_STENCIL_BITS` is 8 at startup, set `glStencilMask(0xFF)` before `glClear(GL_STENCIL_BUFFER_BIT)` (clears honour the mask), and leave the stencil test disabled with the mask restored on exit.
- Order of the overlay relative to host passes matters more than any single technique: ideally after opaque world geometry and depth-writing sprites, before blended particles/water (so they are not tinted by floor-level effects incorrectly) and before the HUD. If only one hook after the whole world pass exists, expect the transparent-surface pitfalls listed in section 2.

### Gaps
- The Context7 documentation service returned an API-key error, so `Mesh`/`ShaderProgram` method-level details (e.g. `bind()` versus the older `begin()`/`end()`, whether `Mesh.render` unbinds its buffers and attribute arrays) were not checked against current docs; verify against the libGDX version the host actually bundles, which may be much older than the `master` sources cited here.
- Not verified: that `GL20` declares `GL_ALPHA_BITS`, `GL_STENCIL_BITS`, `GL_DEPTH_WRITEMASK`, `GL_COLOR_WRITEMASK`, `GL_BLEND_SRC_RGB` and similar query constants (they are standard ES 2.0 enums, so they should be present, and raw integers can be passed regardless).
- The default stencil/alpha bit depths requested by the host's application configuration were not checked; the brief states an 8-bit stencil is available.
- The host's actual pass order, sprite/water depth behaviour and any internal state caching are specific to the host renderer and were out of scope here.
