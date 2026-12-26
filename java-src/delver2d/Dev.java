package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.BufferUtils;
import com.interrupt.dungeoneer.GameApplication;
import com.interrupt.dungeoneer.GameInput;
import com.interrupt.dungeoneer.entities.Door;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Item;
import com.interrupt.dungeoneer.entities.Monster;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.entities.Stairs;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.input.Actions;
import com.interrupt.dungeoneer.screens.GameScreen;
import com.interrupt.dungeoneer.screens.LoadingScreen;
import com.interrupt.dungeoneer.tiles.Tile;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Tools for working on the mod: a tiny web server on this computer only, off unless the game is started
 * with DELVER2D_DEV=1 in its environment. Players never have it. It loads a save, takes pictures, and
 * stands in for the keyboard and mouse so the mod can be tried without anyone at the game.
 */
final class Dev {
    private static volatile Main main;
    private static volatile int holdKey = -1;
    private static volatile long holdUntil;

    private static volatile int hoist;

    static void start(Main owner) {
        if (!"1".equals(System.getenv("DELVER2D_DEV"))) return;
        main = owner;
        World.devShots = true;
        try {
            int port = 47833;
            String wanted = System.getenv("DELVER2D_DEV_PORT");
            if (wanted != null) port = Integer.parseInt(wanted.trim());
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
            server.createContext("/", new HttpHandler() {
                @Override
                public void handle(HttpExchange exchange) {
                    answer(exchange);
                }
            });
            server.setExecutor(null);
            server.start();
            System.out.println("[Delver Diorama] dev tools on port " + port);
        } catch (Throwable error) {
            System.out.println("[Delver Diorama] dev tools did not start: " + error);
        }
    }

    private static void answer(HttpExchange exchange) {
        String body;
        try {
            final String path = exchange.getRequestURI().getPath();
            final Map<String, String> ask = new HashMap<String, String>();
            String query = exchange.getRequestURI().getRawQuery();
            if (query != null) {
                for (String part : query.split("&")) {
                    int eq = part.indexOf('=');
                    if (eq > 0) ask.put(part.substring(0, eq), URLDecoder.decode(part.substring(eq + 1), "UTF-8"));
                }
            }
            final String[] result = {"{\"error\":\"timed out\"}"};
            final CountDownLatch done = new CountDownLatch(1);
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    try {
                        result[0] = Dev.handle(path, ask);
                    } catch (Throwable error) {
                        result[0] = "{\"error\":\"" + String.valueOf(error).replace('"', '\'') + "\"}";
                    }
                    done.countDown();
                }
            });
            done.await(20, TimeUnit.SECONDS);
            body = result[0];
        } catch (Throwable error) {
            body = "{\"error\":\"" + String.valueOf(error).replace('"', '\'') + "\"}";
        }
        try {
            byte[] bytes = body.getBytes("UTF-8");
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            OutputStream out = exchange.getResponseBody();
            out.write(bytes);
            out.close();
        } catch (Throwable ignored) {
            // The asker went away.
        }
    }

    private static float number(Map<String, String> ask, String name, float otherwise) {
        String value = ask.get(name);
        return value == null ? otherwise : Float.parseFloat(value);
    }

    /** On the game's own thread. */
    private static String handle(String path, Map<String, String> ask) throws Exception {
        Main m = main;
        GameApplication app = GameApplication.instance;
        Game game = Game.instance;
        boolean playing = app != null && app.getScreen() instanceof GameScreen && game != null && game.player != null && game.level != null;

        if (path.equals("/continue")) {
            if (playing) return "{\"loaded\":false,\"why\":\"a game is being played\"}";
            int slot = (int) number(ask, "slot", 0);
            GameApplication.SetScreen(new LoadingScreen("Loading", slot));
            return "{\"loading\":" + slot + "}";
        }
        if (path.equals("/menu")) {
            // Out of the game to the main menu, as its own menu does it.
            GameApplication.ShowMainMenuScreen();
            return "{\"menu\":true,\"base\":" + TopCamera.baseLight(0) + "}";
        }
        if (path.equals("/ray")) return line(m, game, ask);
        if (path.equals("/warp")) {
            // Into a level by its file, such as one of another mod's: /warp?to=levels/some.bin
            if (!playing || ask.get("to") == null) return "{\"error\":\"in a game, with to\"}";
            com.interrupt.dungeoneer.entities.triggers.TriggeredWarp warp = new com.interrupt.dungeoneer.entities.triggers.TriggeredWarp();
            warp.levelToLoad = ask.get("to");
            warp.levelName = ask.get("to");
            // The game keeps the levels it has been to by this.
            warp.travelPath = ask.get("to").replaceAll("[^A-Za-z0-9]", "");
            warp.x = game.player.x;
            warp.y = game.player.y;
            warp.z = game.player.z;
            GameApplication.ShowLevelChangeScreen(warp);
            return "{\"warping\":true}";
        }
        if (path.equals("/shot")) {
            String file = ask.get("file");
            if (file == null) return "{\"error\":\"file?\"}";
            int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
            // The picture last shown: this runs before the next one is drawn.
            org.lwjgl.opengl.GL11.glReadBuffer(org.lwjgl.opengl.GL11.GL_FRONT);
            ByteBuffer pixels = BufferUtils.newByteBuffer(w * h * 4);
            Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL20.GL_PACK_ALIGNMENT, 1);
            Gdx.gl.glReadPixels(0, 0, w, h, com.badlogic.gdx.graphics.GL20.GL_RGBA, com.badlogic.gdx.graphics.GL20.GL_UNSIGNED_BYTE, pixels);
            org.lwjgl.opengl.GL11.glReadBuffer(org.lwjgl.opengl.GL11.GL_BACK);
            Pixmap shot = new Pixmap(w, h, Pixmap.Format.RGBA8888);
            ByteBuffer into = shot.getPixels();
            byte[] row = new byte[w * 4];
            for (int y = 0; y < h; y++) {
                pixels.position((h - 1 - y) * w * 4);
                pixels.get(row);
                into.position(y * w * 4);
                into.put(row);
            }
            into.position(0);
            for (int i = 3; i < w * h * 4; i += 4) into.put(i, (byte) 255);
            PixmapIO.writePNG(new FileHandle(new File(file)), shot);
            shot.dispose();
            return "{\"shot\":\"" + file.replace('\\', '/') + "\",\"w\":" + w + ",\"h\":" + h + "}";
        }
        if (path.equals("/state")) {
            StringBuilder s = new StringBuilder("{\"playing\":" + playing + ",\"on\":" + m.on + ",\"wanted\":" + m.wanted
                    + ",\"problem\":\"" + m.problem.replace('"', '\'') + "\"");
            if (playing) {
                Player p = game.player;
                s.append(",\"x\":").append(p.x).append(",\"y\":").append(p.y).append(",\"z\":").append(p.z)
                        .append(",\"rot\":").append(p.rot).append(",\"yrot\":").append(p.yrot)
                        .append(",\"hp\":").append(p.hp).append(",\"maxHp\":").append(p.getMaxHp())
                        .append(",\"level\":\"").append(String.valueOf(game.level.levelName).replace('"', '\'')).append('"')
                        .append(",\"size\":[").append(game.level.width).append(',').append(game.level.height).append(']')
                        .append(",\"fliers\":").append(m.world.fliersDrawn).append(",\"darkBoxes\":").append(m.world.darkBoxes).append(",\"stencil\":").append(m.world.stencilBits)
                        .append(",\"facing\":").append(m.world.facing()).append(",\"shot\":").append(m.world.shot).append(",\"shotNow\":").append(m.world.shotNow()).append(",\"armed\":").append(m.world.armed())
                        .append(",\"heldAt\":").append(p.GetHeldItem() == null ? "null" : "[" + (p.GetHeldItem().x - p.x) + "," + (p.GetHeldItem().y - p.y) + "," + (p.GetHeldItem().z - p.z) + "]")
                        .append(",\"cursor\":[").append(m.controls.cursorX).append(',').append(m.controls.cursorY).append(']')
                        .append(",\"cursorLevel\":[").append(m.controls.levelX).append(',').append(m.controls.levelY).append(']')
                        .append(",\"target\":\"").append(m.controls.target == null ? "" : m.controls.target.getClass().getSimpleName()).append('"')
                        .append(",\"visibleTiles\":").append(m.sight.visibleCount)
                        .append(",\"arrows\":").append(m.hud.arrowsLast).append(",\"veiled\":").append(m.veil.lastCount).append(",\"cleared\":").append(m.veil.lastCleared).append(",\"lids\":").append(m.veil.lids.size).append(",\"stood\":").append(m.world.stoodWalls).append(",\"standers\":").append(m.world.drawnStanders).append(",\"faceless\":").append(m.world.drawnFaceless).append(",\"shapeMs\":").append(m.veil.shape.lastMillis).append(",\"shapeBuilt\":").append(m.veil.shape.builds).append(",\"standersTold\":[").append(m.world.told).append("]").append(",\"decks\":").append(m.world.drawnDecks).append(",\"lowest\":\"").append(m.veil.lowest).append("\",\"cut\":").append(m.top.cutHeight).append(",\"veilBroken\":").append(m.veil.broken).append(",\"locked\":").append(m.controls.locked).append(",\"walls\":").append(m.world.drawnWalls).append(",\"dark\":").append(m.world.drawnDark)
                        .append(",\"tilesHigh\":").append(m.top == null ? 0f : m.top.tilesHigh)
                        .append(",\"use\":\"").append(Game.useMessage.toString(" | ")).append('"')
                        .append(",\"ladder\":\"").append(m.controls.ladderDebug(p)).append('"')
                        .append(",\"held\":\"").append(p.GetHeldItem() == null ? "" : p.GetHeldItem().GetName().replace('"', '\'')).append('"')
                        .append(",\"fps\":").append(Gdx.graphics.getFramesPerSecond());
            }
            return s.append('}').toString();
        }
        if (path.equals("/window")) {
            Gdx.graphics.setWindowedMode((int) number(ask, "w", 1280f), (int) number(ask, "h", 720f));
            return "{\"window\":true}";
        }
        // In the main menu too: its windows are gone through with a controller as well.
        if (path.equals("/pad")) return pad(m, game, ask);
        if (!playing) return "{\"error\":\"not in a game\"}";
        final Player p = game.player;

        if (path.equals("/give")) {
            // A thing of the game's by its name, into the pack and the hand: /give?name=longsword. With no name, their names.
            com.interrupt.managers.ItemManager things = Game.GetItemManager();
            java.util.HashMap<String, Item> all = new HashMap<String, Item>();
            if (things.itemsByName != null) all.putAll(things.itemsByName);
            java.util.List<Iterable<? extends Item>> lists = new java.util.ArrayList<Iterable<? extends Item>>();
            lists.add(things.unique);
            lists.add(things.wands);
            lists.add(things.potions);
            lists.add(things.food);
            lists.add(things.scrolls);
            lists.add(things.decorations);
            lists.add(things.junk);
            if (things.melee != null) lists.addAll(things.melee.values());
            if (things.ranged != null) lists.addAll(things.ranged.values());
            if (things.armor != null) lists.addAll(things.armor.values());
            for (Iterable<? extends Item> list : lists) {
                if (list == null) continue;
                for (Item one : list) if (one != null && one.name != null && !all.containsKey(one.name)) all.put(one.name, one);
            }
            String wanted = ask.get("name");
            if (wanted == null) {
                StringBuilder s = new StringBuilder("[");
                for (Map.Entry<String, Item> one : all.entrySet()) {
                    s.append(s.length() > 1 ? "," : "").append('"').append(one.getKey().replace('"', '\'')).append(" (")
                            .append(one.getValue().getClass().getSimpleName()).append(")\"");
                }
                return s.append(']').toString();
            }
            Item found = null;
            for (Map.Entry<String, Item> one : all.entrySet()) {
                if (one.getKey().equalsIgnoreCase(wanted)) found = one.getValue();
            }
            if (found == null) return "{\"error\":\"no such thing\"}";
            Item made = com.interrupt.managers.ItemManager.Copy(found.getClass(), found);
            // The pack is not let run over: what was held makes room.
            Item was = p.GetHeldItem();
            if (was != null && !p.hasFreeInventorySpace()) p.removeFromInventory(was);
            if (!p.addToInventory(made)) return "{\"error\":\"no room\"}";
            p.equip(made);
            return "{\"held\":\"" + (p.GetHeldItem() == null ? "" : p.GetHeldItem().GetName().replace('"', '\''))
                    + "\",\"off\":\"" + (p.GetHeldOffhandItem() == null ? "" : p.GetHeldOffhandItem().GetName().replace('"', '\'')) + "\"}";
        }
        if (path.equals("/pose")) {
            // One of the player's pictures held still, to see what is in their hands in it: /pose?f=54, and /pose to let go.
            World.devPose = (int) number(ask, "f", -1f);
            return "{\"pose\":" + World.devPose + "}";
        }
        if (path.equals("/descend")) {
            if (game.level.down == null) return "{\"error\":\"no way down\"}";
            game.level.down.changeLevel(game.level);
            return "{\"descending\":true}";
        }
        if (path.equals("/crisp")) {
            // /crisp?on=false: the level's textures are read as they are again, to compare with the crisp read.
            if (ask.get("on") != null) Quads.crisp = Boolean.parseBoolean(ask.get("on"));
            return "{\"crisp\":" + Quads.crisp + "}";
        }
        if (path.equals("/option")) {
            // One of the game's own options, read or set while it runs: /option?name=fxaaEnabled&value=false.
            // The game looks at them each frame; nothing is written to its options file by this.
            Object options = com.interrupt.dungeoneer.game.Options.instance;
            java.lang.reflect.Field field = options.getClass().getField(ask.get("name"));
            String value = ask.get("value");
            if (value != null) {
                Class<?> kind = field.getType();
                if (kind == boolean.class) field.setBoolean(options, Boolean.parseBoolean(value));
                else if (kind == int.class) field.setInt(options, Integer.parseInt(value));
                else if (kind == float.class) field.setFloat(options, Float.parseFloat(value));
                else if (kind == String.class) field.set(options, value);
                else return "{\"error\":\"not a kind this sets: " + kind.getSimpleName() + "\"}";
            }
            return "{\"" + field.getName() + "\":\"" + field.get(options) + "\"}";
        }
        if (path.equals("/tex")) {
            // Every picture the game has on the graphics card: its size, how it is made smaller and larger on
            // screen, and the file it is from. With ?min= and ?mag= (Nearest, Linear, MipMapLinearLinear...) and
            // ?of= part of a file's name, those are set so, to see what a filter does to the picture.
            com.badlogic.gdx.utils.Array<?> textures = alive(com.badlogic.gdx.graphics.Texture.class, "managedTextures");
            final String of = ask.get("of"), min = ask.get("min"), mag = ask.get("mag");
            final java.util.List<com.badlogic.gdx.graphics.Texture> set = new java.util.ArrayList<com.badlogic.gdx.graphics.Texture>();
            StringBuilder s = new StringBuilder("[");
            for (int i = 0; textures != null && i < textures.size; i++) {
                com.badlogic.gdx.graphics.Texture texture = (com.badlogic.gdx.graphics.Texture) textures.get(i);
                com.badlogic.gdx.graphics.TextureData data = texture.getTextureData();
                String file = data instanceof com.badlogic.gdx.graphics.glutils.FileTextureData
                        ? ((com.badlogic.gdx.graphics.glutils.FileTextureData) data).getFileHandle().path().replace('\\', '/') : "";
                if (of != null && file.contains(of) && (min != null || mag != null)) set.add(texture);
                if (s.length() > 1) s.append(",");
                s.append("\n{\"file\":\"").append(file).append("\",\"w\":").append(texture.getWidth()).append(",\"h\":").append(texture.getHeight())
                        .append(",\"min\":\"").append(texture.getMinFilter()).append("\",\"mag\":\"").append(texture.getMagFilter())
                        .append("\",\"mips\":").append(data != null && data.useMipMaps()).append("}");
            }
            // The game's own sheets of walls, floors and sprites are not in that list: it makes them from pixels.
            for (int which = 0; which < 2; which++) {
                com.badlogic.gdx.utils.Array<com.interrupt.dungeoneer.gfx.TextureAtlas> sheets = which == 0
                        ? com.interrupt.dungeoneer.gfx.TextureAtlas.getAllRepeatingAtlases() : com.interrupt.dungeoneer.gfx.TextureAtlas.getAllSpriteAtlases();
                for (int i = 0; sheets != null && i < sheets.size; i++) {
                    com.interrupt.dungeoneer.gfx.TextureAtlas sheet = sheets.get(i);
                    if (sheet == null || sheet.texture == null) continue;
                    String file = String.valueOf(sheet.filename);
                    if (of != null && file.contains(of) && (min != null || mag != null)) set.add(sheet.texture);
                    if (s.length() > 1) s.append(",");
                    s.append("\n{\"sheet\":\"").append(sheet.name).append("\",\"file\":\"").append(file).append("\",\"tile\":").append(sheet.spriteSize)
                            .append(",\"w\":").append(sheet.texture.getWidth()).append(",\"h\":").append(sheet.texture.getHeight())
                            .append(",\"min\":\"").append(sheet.texture.getMinFilter()).append("\",\"mag\":\"").append(sheet.texture.getMagFilter())
                            .append("\",\"filter\":").append(sheet.filter).append(",\"repeating\":").append(which == 0).append("}");
                }
            }
            if (!set.isEmpty()) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        for (com.badlogic.gdx.graphics.Texture texture : set) {
                            texture.setFilter(min == null ? texture.getMinFilter() : com.badlogic.gdx.graphics.Texture.TextureFilter.valueOf(min),
                                    mag == null ? texture.getMagFilter() : com.badlogic.gdx.graphics.Texture.TextureFilter.valueOf(mag));
                        }
                    }
                });
            }
            return s.append("]").toString();
        }
        if (path.equals("/gl")) {
            // What the game has on the graphics card and has not let go of: shapes, pictures, shaders. With
            // ?mark=1 those there now are remembered, and from then on the ones made since are told, by kind:
            // whatever grows with each level or each game begun is never let go of by whoever made it.
            com.badlogic.gdx.utils.Array<?> meshes = alive(com.badlogic.gdx.graphics.Mesh.class, "meshes");
            com.badlogic.gdx.utils.Array<?> textures = alive(com.badlogic.gdx.graphics.Texture.class, "managedTextures");
            com.badlogic.gdx.utils.Array<?> shaders = alive(com.badlogic.gdx.graphics.glutils.ShaderProgram.class, "shaders");
            java.util.TreeMap<String, Integer> kinds = new java.util.TreeMap<String, Integer>();
            int fresh = 0;
            if (glMarked != null && !ask.containsKey("mark")) {
                for (int i = 0; meshes != null && i < meshes.size; i++) {
                    com.badlogic.gdx.graphics.Mesh mesh = (com.badlogic.gdx.graphics.Mesh) meshes.get(i);
                    if (glMarked.containsKey(mesh)) continue;
                    fresh++;
                    count(kinds, "mesh " + mesh.getMaxVertices() + " corners " + mesh.getMaxIndices() + " indices " + mesh.getVertexAttributes().size() + " parts");
                }
                for (int i = 0; textures != null && i < textures.size; i++) {
                    com.badlogic.gdx.graphics.Texture texture = (com.badlogic.gdx.graphics.Texture) textures.get(i);
                    if (glMarked.containsKey(texture)) continue;
                    fresh++;
                    com.badlogic.gdx.graphics.TextureData data = texture.getTextureData();
                    String of = data instanceof com.badlogic.gdx.graphics.glutils.FileTextureData
                            ? " " + ((com.badlogic.gdx.graphics.glutils.FileTextureData) data).getFileHandle().path().replace('\\', '/') : "";
                    count(kinds, "picture " + texture.getWidth() + "x" + texture.getHeight() + " " + (data == null ? "?" : data.getClass().getSimpleName()) + of);
                }
                for (int i = 0; shaders != null && i < shaders.size; i++) {
                    com.badlogic.gdx.graphics.glutils.ShaderProgram shader = (com.badlogic.gdx.graphics.glutils.ShaderProgram) shaders.get(i);
                    if (glMarked.containsKey(shader)) continue;
                    fresh++;
                    String source = String.valueOf(shader.getFragmentShaderSource());
                    count(kinds, "shader " + source.length() + " long " + Integer.toHexString(source.hashCode()));
                }
            }
            if (ask.containsKey("mark")) {
                glMarked = new java.util.IdentityHashMap<Object, Boolean>();
                for (int i = 0; meshes != null && i < meshes.size; i++) glMarked.put(meshes.get(i), Boolean.TRUE);
                for (int i = 0; textures != null && i < textures.size; i++) glMarked.put(textures.get(i), Boolean.TRUE);
                for (int i = 0; shaders != null && i < shaders.size; i++) glMarked.put(shaders.get(i), Boolean.TRUE);
            }
            StringBuilder s = new StringBuilder("{\"meshes\":").append(meshes == null ? 0 : meshes.size)
                    .append(",\"pictures\":").append(textures == null ? 0 : textures.size)
                    .append(",\"shaders\":").append(shaders == null ? 0 : shaders.size).append(",\"new\":").append(fresh).append(",\"kinds\":{");
            int told = 0;
            for (java.util.Map.Entry<String, Integer> kind : kinds.entrySet()) {
                if (told++ > 0) s.append(",");
                s.append("\n\"").append(kind.getKey().replace("\"", "'")).append("\":").append(kind.getValue());
            }
            return s.append("}}").toString();
        }
        if (path.equals("/tris")) {
            // The game's table of what collides with the level: its lists, what is in them, and how much of that
            // a list has twice. "sum" is the same for two tables that hold the same triangles, however often.
            Object table = com.interrupt.dungeoneer.gfx.GlRenderer.triangleSpatialHash;
            java.lang.reflect.Field hash = table.getClass().getDeclaredField("hash");
            hash.setAccessible(true);
            int lists = 0, entries = 0, twice = 0, longest = 0;
            long sum = 0;
            synchronized (table) {
                com.badlogic.gdx.utils.IntMap<?> all = (com.badlogic.gdx.utils.IntMap<?>) hash.get(table);
                for (com.badlogic.gdx.utils.IntMap.Entry<?> one : all.entries()) {
                    if (one.value == null) continue;
                    com.badlogic.gdx.utils.Array<?> list = (com.badlogic.gdx.utils.Array<?>) one.value;
                    lists++;
                    entries += list.size;
                    longest = Math.max(longest, list.size);
                    for (int i = 0; i < list.size; i++) {
                        boolean again = false;
                        for (int j = 0; j < i && !again; j++) again = Lintels.same(list.items[i], list.items[j]);
                        if (again) {
                            twice++;
                            continue;
                        }
                        com.interrupt.dungeoneer.collision.CollisionTriangle t = (com.interrupt.dungeoneer.collision.CollisionTriangle) list.items[i];
                        sum += (one.key * 31L + t.v1.hashCode()) * 7L + t.v2.hashCode() * 13L + t.v3.hashCode() * 17L + (t.collisionType == null ? 0 : t.collisionType.ordinal());
                    }
                }
            }
            return "{\"lists\":" + lists + ",\"entries\":" + entries + ",\"twice\":" + twice + ",\"longest\":" + longest + ",\"sum\":" + sum
                    + ",\"builds\":" + m.veil.shape.builds + ",\"tookOut\":" + m.veil.shape.tookOut + "}";
        }
        if (path.equals("/bake")) {
            // How much of the fixed models is built into the piece of the level the player is in.
            com.interrupt.dungeoneer.gfx.WorldChunk piece = com.interrupt.dungeoneer.GameManager.renderer.GetWorldChunkAt((int) Math.floor(Game.instance.player.x), (int) Math.floor(Game.instance.player.y));
            int corners = 0;
            if (piece != null && piece.staticMeshBatch != null) {
                for (com.badlogic.gdx.utils.Array<com.badlogic.gdx.graphics.Mesh> list : piece.staticMeshBatch.values()) {
                    for (com.badlogic.gdx.graphics.Mesh mesh : list) corners += mesh.getNumVertices();
                }
            }
            return "{\"built\":" + (piece != null && piece.hasBuilt) + ",\"corners\":" + corners
                    + ",\"open\":" + m.veil.shape.active + ",\"failed\":" + m.veil.shape.failed
                    + ",\"pieces\":" + m.veil.shape.lastBuilt + ",\"ms\":" + m.veil.shape.lastMillis
                    + ",\"builds\":" + m.veil.shape.builds + ",\"tookOut\":" + m.veil.shape.tookOut + "}";
        }
        if (path.equals("/toggle")) {
            m.wanted = !m.wanted;
            return "{\"wanted\":" + m.wanted + "}";
        }
        if (path.equals("/ground")) {
            // How fast tiles come and go, and how near they stay: to see a fall frame by frame.
            Ground.pace = number(ask, "pace", Ground.pace);
            m.settings.keepBehind = number(ask, "keep", m.settings.keepBehind);
            m.settings.buildAnimation = number(ask, "moves", m.settings.buildAnimation ? 1f : 0f) > 0f;
            return "{\"pace\":" + Ground.pace + ",\"keep\":" + m.settings.keepBehind + ",\"out\":" + m.world.cutOuts + ",\"moving\":" + m.world.onTheirWay + "}";
        }
        if (path.equals("/feel")) {
            m.settings.lookAhead = number(ask, "lead", m.settings.lookAhead);
            m.settings.screenShake = number(ask, "shake", m.settings.screenShake);
            m.settings.hitFlash = number(ask, "flash", m.settings.hitFlash ? 1f : 0f) > 0f;
            m.settings.playerBar = number(ask, "bar", m.settings.playerBar ? 1f : 0f) > 0f;
            m.settings.heightTints = number(ask, "tints", m.settings.heightTints ? 1f : 0f) > 0f;
            m.settings.figureLight = number(ask, "light", m.settings.figureLight ? 1f : 0f) > 0f;
            Feel.pace = number(ask, "pace", Feel.pace);
            // A blow on the player, or on the nearest monster; a game's own shake.
            if (ask.containsKey("hurt")) p.hp -= (int) number(ask, "hurt", 1f);
            if (ask.containsKey("quake")) p.shake(number(ask, "quake", 4f));
            if (ask.containsKey("still")) {
                // Every monster stunned for so many ticks, for the same picture twice.
                for (int i = 0; i < game.level.entities.size; i++) {
                    com.interrupt.dungeoneer.entities.Entity e = game.level.entities.get(i);
                    if (e instanceof com.interrupt.dungeoneer.entities.Monster) ((com.interrupt.dungeoneer.entities.Monster) e).stun(number(ask, "still", 600f));
                }
            }
            if (ask.containsKey("hit")) {
                com.interrupt.dungeoneer.entities.Monster near = null;
                for (int i = 0; i < game.level.entities.size; i++) {
                    com.interrupt.dungeoneer.entities.Entity e = game.level.entities.get(i);
                    if (!(e instanceof com.interrupt.dungeoneer.entities.Monster) || !e.isActive) continue;
                    if (near == null || Math.hypot(e.x - p.x, e.y - p.y) < Math.hypot(near.x - p.x, near.y - p.y)) near = (com.interrupt.dungeoneer.entities.Monster) e;
                }
                if (near != null) near.hp -= (int) number(ask, "hit", 1f);
            }
            if (ask.containsKey("put")) {
                // So many monsters on the list, skipped; the next one stands at x, y from now on.
                int skip = (int) number(ask, "put", 0f);
                for (int i = 0; i < game.level.entities.size; i++) {
                    com.interrupt.dungeoneer.entities.Entity e = game.level.entities.get(i);
                    if (!(e instanceof com.interrupt.dungeoneer.entities.Monster) || !e.isActive || skip-- > 0) continue;
                    e.x = number(ask, "x", p.x);
                    e.y = number(ask, "y", p.y);
                    e.z = game.level.getTile((int) e.x, (int) e.y).getFloorHeight(e.x, e.y) + 0.5f;
                    break;
                }
            }
            return "{\"lead\":[" + m.top.leadX + "," + m.top.leadY + "],\"jolt\":[" + m.top.joltX + "," + m.top.joltY + "],\"flash\":" + m.feel.flash() + ",\"width\":" + p.collision.x + "}";
        }
        if (path.equals("/pin")) {
            // A spell and an arrow held in the air for some seconds, to see their shadows: they fly too fast to.
            final float x = number(ask, "x", p.x), y = number(ask, "y", p.y), z = p.z + number(ask, "dz", 0f);
            final long until = System.currentTimeMillis() + (long) (number(ask, "s", 3f) * 1000f);
            final Entity[] held = {
                new com.interrupt.dungeoneer.entities.projectiles.MagicMissileProjectile(x, y, z, 0f, 0f, 0,
                        com.interrupt.dungeoneer.entities.items.Weapon.DamageType.FIRE, com.badlogic.gdx.graphics.Color.ORANGE, p),
                new com.interrupt.dungeoneer.entities.projectiles.Missile(new com.badlogic.gdx.math.Vector3(x + 1f, y, z), new com.badlogic.gdx.math.Vector3(0.1f, 0f, 0f), 0, p)};
            for (Entity e : held) game.level.entities.add(e);
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    boolean done = System.currentTimeMillis() > until;
                    for (int i = 0; i < held.length; i++) {
                        if (done) held[i].isActive = false;
                        held[i].x = x + i;
                        held[i].y = y;
                        held[i].z = z;
                        held[i].xa = i * 0.01f;
                        held[i].ya = held[i].za = 0f;
                    }
                    if (!done) Gdx.app.postRunnable(this);
                }
            });
            return "{\"pin\":[" + x + "," + y + "," + z + "]}";
        }
        if (path.equals("/zoom")) {
            m.top.tilesHigh = number(ask, "tiles", 12f);
            return "{\"tilesHigh\":" + m.top.tilesHigh + "}";
        }
        if (path.equals("/pick")) {
            // What the game itself finds in the middle of its own view, as its use key would.
            try {
                java.lang.reflect.Method pick = Player.class.getDeclaredMethod("pickEntity", com.interrupt.dungeoneer.game.Level.class, int.class, int.class, float.class);
                pick.setAccessible(true);
                Object found = pick.invoke(game.player, game.level, Gdx.graphics.getWidth() / 2, Gdx.graphics.getHeight() / 2, 0.7f);
                com.badlogic.gdx.math.collision.Ray ray = Game.camera.getPickRay(Gdx.graphics.getWidth() / 2, Gdx.graphics.getHeight() / 2);
                com.badlogic.gdx.math.Vector3 hit = new com.badlogic.gdx.math.Vector3();
                boolean wall = com.interrupt.dungeoneer.collision.Collidor.intersectRayTriangles(ray, com.interrupt.dungeoneer.GameManager.renderer.GetCollisionTrianglesAlong(ray, 0.7f), hit, null);
                StringBuilder near = new StringBuilder();
                com.badlogic.gdx.utils.Array<com.interrupt.dungeoneer.entities.Entity> round = game.level.spatialhash.getEntitiesAt(game.player.x, game.player.y, 0.7f);
                for (int i = 0; i < round.size; i++) near.append(round.get(i).getClass().getSimpleName()).append(' ');
                return "{\"found\":\"" + (found == null ? "none" : found.getClass().getSimpleName()) + "\",\"from\":\"" + ray.origin + "\",\"dir\":\"" + ray.direction
                        + "\",\"wall\":" + wall + ",\"wallAt\":\"" + hit + "\",\"round\":\"" + near + "\"}";
            } catch (Throwable t) {
                return "{\"error\":\"" + t + "\"}";
            }
        }
        if (path.equals("/walk")) {
            m.controls.devWalkX = number(ask, "x", 0f);
            m.controls.devWalkY = number(ask, "y", 0f);
            m.controls.devWalkUntil = System.currentTimeMillis() + (long) number(ask, "ms", 500f);
            return "{\"walking\":true}";
        }
        if (path.equals("/cursor")) {
            if (ask.containsKey("off")) {
                m.controls.devCursor = false;
                return "{\"devCursor\":false}";
            }
            m.controls.devCursor = true;
            int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
            if (ask.containsKey("lx")) {
                com.badlogic.gdx.math.Vector3 at = new com.badlogic.gdx.math.Vector3();
                m.top.screen(number(ask, "lx", p.x), number(ask, "lh", p.z - 0.15f), number(ask, "ly", p.y), w, h, at);
                m.controls.cursorX = at.x;
                m.controls.cursorY = at.y;
            } else {
                m.controls.cursorX = number(ask, "x", w / 2f);
                m.controls.cursorY = number(ask, "y", h / 2f);
            }
            return "{\"cursor\":[" + m.controls.cursorX + "," + m.controls.cursorY + "]}";
        }
        if (path.equals("/hide")) {
            World.hide = (int) number(ask, "mask", 0f);
            return "{\"hide\":" + World.hide + "}";
        }
        if (path.equals("/tilt")) {
            m.settings.tiltShift = number(ask, "on", m.settings.tiltShift ? 1f : 0f) > 0.5f;
            TiltShift.strength = number(ask, "strength", TiltShift.strength);
            TiltShift.band = number(ask, "band", TiltShift.band);
            TiltShift.reach = number(ask, "reach", TiltShift.reach);
            return "{\"tilt\":" + m.settings.tiltShift + ",\"strength\":" + TiltShift.strength + ",\"band\":" + TiltShift.band + ",\"reach\":" + TiltShift.reach + "}";
        }
        if (path.equals("/looks")) {
            World.unevenMost = number(ask, "most", World.unevenMost);
            return m.world.looksTold();
        }
        if (path.equals("/look")) {
            // How dark the tops of walls are, and the foot of each step of a stair.
            World.topShade = number(ask, "top", World.topShade);
            World.stairShade = number(ask, "stair", World.stairShade);
            World.REMEMBERED = number(ask, "mem", World.REMEMBERED);
            return "{\"top\":" + World.topShade + ",\"stair\":" + World.stairShade + "}";
        }
        if (path.equals("/lens")) {
            // The camera's angles, to try others.
            TopCamera.yawDegrees = number(ask, "yaw", TopCamera.yawDegrees);
            TopCamera.pitchDegrees = number(ask, "pitch", TopCamera.pitchDegrees);
            TopCamera.fieldDegrees = number(ask, "fov", TopCamera.fieldDegrees);
            TopCamera.leanDegrees = number(ask, "lean", TopCamera.leanDegrees);
            return "{\"yaw\":" + TopCamera.yawDegrees + ",\"pitch\":" + TopCamera.pitchDegrees
                    + ",\"fov\":" + TopCamera.fieldDegrees + ",\"lean\":" + TopCamera.leanDegrees + "}";
        }
        if (path.equals("/turn")) {
            // The view a quarter round, as the turning keys do it: by=1 to the left, by=-1 to the right.
            TopCamera.turn((int) number(ask, "by", 1f));
            return "{\"yaw\":" + TopCamera.yawDegrees + "}";
        }
        if (path.equals("/upper")) {
            Veil.upper = number(ask, "on", 1f) > 0f;
            return "{\"upper\":" + Veil.upper + "}";
        }
        if (path.equals("/ledge")) {
            World.ledgeShadows = number(ask, "on", 1f) > 0f;
            return "{\"ledgeShadows\":" + World.ledgeShadows + "}";
        }
        if (path.equals("/click")) {
            // A click of the mouse at a place in the window, for what the game puts up over the play (cards to pick).
            final int cx = (int) number(ask, "x", 0f), cy = (int) number(ask, "y", 0f);
            Gdx.app.postRunnable(new Runnable() {
                int frames;

                @Override
                public void run() {
                    com.badlogic.gdx.InputProcessor to = Gdx.input.getInputProcessor();
                    if (to == null) return;
                    if (frames == 0) {
                        to.mouseMoved(cx, cy);
                        to.touchDown(cx, cy, 0, 0);
                    }
                    if (frames++ < 3) Gdx.app.postRunnable(this);
                    else to.touchUp(cx, cy, 0, 0);
                }
            });
            return "{\"click\":true}";
        }
        if (path.equals("/key")) {
            // A key of the game's, held for a while: attack (the default), use, jump, inventory, or a key code.
            String name = ask.containsKey("name") ? ask.get("name").toUpperCase() : "ATTACK";
            // Attack is on the mouse for most players; here it gets a key (Z) for as long as this game runs.
            Integer attack = Actions.keyBindings.get(Actions.Action.ATTACK);
            if (attack == null || attack <= 0) Actions.keyBindings.put(Actions.Action.ATTACK, 54);
            int code = ask.containsKey("code") ? (int) number(ask, "code", 0f) : Actions.keyBindings.get(Actions.Action.valueOf(name));
            GameInput input = app.input;
            // By way of this mod, as a real key comes.
            // An action named is asked for with the key a player would press for it: from above that may be another.
            if (Gdx.input.getInputProcessor() != null) Gdx.input.getInputProcessor().keyDown(ask.containsKey("code") ? code : m.controls.playerKey(code));
            else input.keyDown(code);
            holdKey = code;
            holdUntil = System.currentTimeMillis() + (long) number(ask, "ms", 120f);
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    if (System.currentTimeMillis() < holdUntil) {
                        Gdx.app.postRunnable(this);
                        return;
                    }
                    GameApplication.instance.input.keyUp(holdKey);
                }
            });
            return "{\"key\":" + code + ",\"line\":" + line(m, game, ask) + "}";
        }
        if (path.equals("/tp")) {
            p.x = number(ask, "x", p.x);
            p.y = number(ask, "y", p.y);
            Tile t = game.level.getTileOrNull((int) Math.floor(p.x), (int) Math.floor(p.y));
            if (t != null) p.z = t.getFloorHeight(p.x, p.y) + 0.5f;
            p.z = number(ask, "z", p.z);
            p.xa = p.ya = p.za = 0f;
            return "{\"x\":" + p.x + ",\"y\":" + p.y + ",\"z\":" + p.z + "}";
        }
        if (path.equals("/hoist")) {
            // Holds the nearest monster in the air, to see how things above the cut are drawn. dz=0 lets go.
            final float by = number(ask, "dz", 3f);
            hoist++;
            final int mine = hoist;
            Monster nearest = null;
            float best = 1e9f;
            for (int i = 0; i < game.level.entities.size; i++) {
                Entity e = game.level.entities.get(i);
                if (!(e instanceof Monster) || ((Monster) e).speed <= 0f) continue;
                float far = (e.x - p.x) * (e.x - p.x) + (e.y - p.y) * (e.y - p.y);
                if (far < best) {
                    best = far;
                    nearest = (Monster) e;
                }
            }
            if (nearest == null || by == 0f) return "{\"hoist\":null}";
            final Monster held = nearest;
            final float at = held.z + by;
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    if (hoist != mine || !held.isActive) return;
                    held.floating = true;
                    held.z = at;
                    held.za = 0f;
                    Gdx.app.postRunnable(this);
                }
            });
            return "{\"hoist\":\"" + held.name + "\",\"x\":" + held.x + ",\"y\":" + held.y + ",\"z\":" + at + "}";
        }
        if (path.equals("/god")) {
            if (ask.containsKey("off")) {
                // The game's own switch is kept in the save: it is put back before the game is left to a player.
                p.godMode = false;
                return "{\"god\":false}";
            }
            p.godMode = true;
            p.hp = p.getMaxHp();
            // Asked for once already: one of these goes round for as long as the game runs, and each more would too.
            if (keptWhole) return "{\"hp\":" + p.hp + "}";
            keptWhole = true;
            // The test character is kept whole from now on: a picture takes longer to set up than a rat takes to bite.
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    Game now = Game.instance;
                    if (now != null && now.player != null && now.player.hp > 0) now.player.hp = now.player.getMaxHp();
                    Gdx.app.postRunnable(this);
                }
            });
            p.hp = p.getMaxHp();
            return "{\"hp\":" + p.hp + "}";
        }
        if (path.equals("/decks")) {
            // The bridges and platforms the mod knows of, and how the game stands with each.
            StringBuilder s = new StringBuilder("[");
            for (int i = 0; i < m.veil.lids.size; i++) {
                Entity e = m.veil.lids.get(i);
                com.interrupt.dungeoneer.gfx.drawables.DrawableMesh d = (com.interrupt.dungeoneer.gfx.drawables.DrawableMesh) e.drawable;
                com.interrupt.dungeoneer.gfx.WorldChunk piece = com.interrupt.dungeoneer.GameManager.renderer.GetWorldChunkAt((int) Math.floor(e.x), (int) Math.floor(e.y));
                boolean inPiece = false, seen = false;
                try {
                    java.lang.reflect.Field f = com.interrupt.dungeoneer.gfx.WorldChunk.class.getDeclaredField("entities");
                    f.setAccessible(true);
                    inPiece = piece != null && ((Array) f.get(piece)).contains(e, true);
                    seen = d.isInFrustrum(com.interrupt.dungeoneer.GameManager.renderer.camera);
                } catch (Exception no) {
                    s.append("\"").append(no).append("\",");
                }
                if (i > 0) s.append(",\n");
                s.append("{\"x\":").append(e.x).append(",\"y\":").append(e.y).append(",\"z\":").append(e.z).append(",\"hidden\":").append(e.hidden)
                        .append(",\"static\":").append(d.isStaticMesh).append(",\"baked\":").append(d.bakeLighting).append(",\"inPiece\":").append(inPiece)
                        .append(",\"pieceBuilt\":").append(piece != null && piece.hasBuilt).append(",\"pieceVisible\":").append(piece != null && piece.visible)
                        .append(",\"inView\":").append(seen).append(",\"mesh\":").append(d.loadedMesh != null).append(",\"camera\":\"").append(com.interrupt.dungeoneer.GameManager.renderer.camera.getClass().getSimpleName())
                        .append("\",").append(m.veil.told(e)).append('}');
            }
            return s.append(']').toString();
        }
        if (path.equals("/near")) {
            float radius = number(ask, "r", 8f);
            String kind = ask.get("kind");
            StringBuilder s = new StringBuilder("[");
            Array<Entity> list = game.level.entities;
            for (int i = 0; i < list.size; i++) {
                Entity e = list.get(i);
                if (e == null || e == p || !e.isActive) continue;
                if (Math.hypot(e.x - p.x, e.y - p.y) > radius) continue;
                String type = e instanceof Monster ? "monster" : e instanceof Item ? "item" : e instanceof Door ? "door" : e instanceof Stairs ? "stairs" : "other";
                if (kind != null && !kind.equals(type)) continue;
                if (kind == null && type.equals("other")) continue;
                if (s.length() > 1) s.append(',');
                s.append("{\"type\":\"").append(type).append("\",\"class\":\"").append(e.getClass().getSimpleName())
                        .append("\",\"x\":").append(e.x).append(",\"y\":").append(e.y).append(",\"z\":").append(e.z);
                if (e instanceof Monster) s.append(",\"hp\":").append(((Monster) e).hp);
                if (e instanceof Monster) s.append(",\"name\":\"").append(((Monster) e).name).append("\",\"hostile\":").append(((Monster) e).hostile)
                        .append(",\"invisible\":").append(((Monster) e).invisible).append(",\"hidden\":").append(e.hidden)
                        .append(",\"art\":\"").append(e.artType).append("\",\"tex\":").append(e.tex).append(",\"alerted\":").append(((Monster) e).alerted).append(",\"speed\":").append(((Monster) e).speed).append(",\"chase\":").append(((Monster) e).chasetarget);
                if (e instanceof Item) s.append(",\"name\":\"").append(String.valueOf(((Item) e).GetName()).replace('"', '\'')).append('"');
                if (e instanceof Door) s.append(",\"state\":\"").append(((Door) e).doorState).append('"');
                s.append('}');
            }
            return s.append(']').toString();
        }
        if (path.equals("/ents") || path.equals("/census")) {
            // Everything near the player, whatever it is: /ents lists it, /census counts it by kind.
            boolean count = path.equals("/census");
            float radius = number(ask, "r", count ? 200f : 6f);
            String want = ask.get("class");
            java.util.TreeMap<String, Integer> counts = new java.util.TreeMap<String, Integer>();
            StringBuilder s = new StringBuilder("[");
            Array[] lists = {game.level.entities, game.level.non_collidable_entities, game.level.static_entities};
            for (int l = 0; l < lists.length; l++) {
                Array list = lists[l];
                if (list == null) continue;
                for (int i = 0; i < list.size; i++) {
                    Entity e = (Entity) list.get(i);
                    if (e == null || e == p) continue;
                    if (Math.hypot(e.x - p.x, e.y - p.y) > radius) continue;
                    String cls = e.getClass().getSimpleName();
                    if (want != null && !cls.equalsIgnoreCase(want)) continue;
                    String draw = e.drawable == null ? "none" : e.drawable.getClass().getSimpleName();
                    String mesh = e.drawable instanceof com.interrupt.dungeoneer.gfx.drawables.DrawableMesh
                            ? String.valueOf(((com.interrupt.dungeoneer.gfx.drawables.DrawableMesh) e.drawable).meshFile) : "";
                    if (count) {
                        String key = l + " " + cls + " " + draw + " " + mesh + (e.drawable == null ? "" : " art " + e.artType + " atlas " + e.spriteAtlas);
                        Integer had = counts.get(key);
                        counts.put(key, had == null ? 1 : had + 1);
                        continue;
                    }
                    Tile t = game.level.getTileOrNull((int) Math.floor(e.x), (int) Math.floor(e.y));
                    if (s.length() > 1) s.append(',').append('\n');
                    s.append("{\"list\":").append(l).append(",\"class\":\"").append(cls).append("\",\"draw\":\"").append(draw)
                            .append("\",\"mesh\":\"").append(mesh).append("\",\"x\":").append(e.x).append(",\"y\":").append(e.y).append(",\"z\":").append(e.z)
                            .append(",\"floor\":").append(t == null ? "null" : String.valueOf(t.getFloorHeight(e.x, e.y)))
                            .append(",\"ceil\":").append(t == null ? "null" : String.valueOf(t.ceilHeight))
                            .append(",\"hp\":").append(e instanceof com.interrupt.dungeoneer.entities.Actor ? ((com.interrupt.dungeoneer.entities.Actor) e).hp : 0)
                            .append(",\"col\":[").append(e.collision.x).append(',').append(e.collision.y).append(',').append(e.collision.z).append(']')
                            .append(e instanceof com.interrupt.dungeoneer.entities.triggers.Trigger ? ",\"trigger\":\"" + ((com.interrupt.dungeoneer.entities.triggers.Trigger) e).triggerType + " " + ((com.interrupt.dungeoneer.entities.triggers.Trigger) e).getTriggerStatus() + " to " + ((com.interrupt.dungeoneer.entities.triggers.Trigger) e).triggersId + " resets " + ((com.interrupt.dungeoneer.entities.triggers.Trigger) e).triggerResets + "\"" : "")
                            .append(e instanceof com.interrupt.dungeoneer.entities.triggers.ButtonDecal ? ",\"button\":\"" + ((com.interrupt.dungeoneer.entities.triggers.ButtonDecal) e).buttonState + "/" + ((com.interrupt.dungeoneer.entities.triggers.ButtonDecal) e).stateCount + "\"" : "")
                            .append(",\"id\":\"").append(e.id).append('"')
                            .append(e instanceof com.interrupt.dungeoneer.entities.Door ? ",\"door\":\"" + ((com.interrupt.dungeoneer.entities.Door) e).doorState + "\"" : "")
                            .append(",\"solid\":").append(e.isSolid).append(",\"hidden\":").append(e.hidden).append(",\"active\":").append(e.isActive)
                            .append(",\"art\":\"").append(e.artType).append("\",\"atlas\":\"").append(e.spriteAtlas).append("\",\"tex\":").append(e.tex)
                            .append(",\"far\":\"").append(e.drawDistance).append("\",\"tooFar\":").append(e.outOfDrawDistance)
                            .append(",\"yOff\":").append(e.yOffset).append(",\"scale\":").append(e.scale).append('}');
                }
            }
            if (count) {
                for (java.util.Map.Entry<String, Integer> c : counts.entrySet()) s.append('\n').append(c.getValue()).append(" x ").append(c.getKey());
            }
            return s.append(']').toString();
        }
        if (path.equals("/uniform")) {
            // What a shader of the game's was last given: for seeing what another mod's filter works from.
            com.interrupt.dungeoneer.gfx.shaders.ShaderInfo info = com.interrupt.managers.ShaderManager.getShaderManager().getCompiledShader(ask.get("shader"));
            if (info == null || info.shader == null) return "{}";
            java.lang.reflect.Field f = com.badlogic.gdx.graphics.glutils.ShaderProgram.class.getDeclaredField("program");
            f.setAccessible(true);
            int program = f.getInt(info.shader);
            StringBuilder s = new StringBuilder("{");
            for (String name : ask.get("names").split(",")) {
                int at = org.lwjgl.opengl.GL20.glGetUniformLocation(program, name);
                java.nio.FloatBuffer got = com.badlogic.gdx.utils.BufferUtils.newFloatBuffer(16);
                if (at >= 0) org.lwjgl.opengl.GL20.glGetUniform(program, at, got);
                s.append(s.length() > 1 ? "," : "").append('"').append(name).append("\":[");
                for (int i = 0; at >= 0 && i < 9; i++) s.append(i > 0 ? "," : "").append(got.get(i));
                s.append(']');
            }
            return s.append('}').toString();
        }
        if (path.equals("/tell")) {
            TopCamera.tellOn = number(ask, "on", 1f) > 0.5f;
            TrueDepth.on = number(ask, "depth", 1f) > 0.5f;
            TrueDepth.probe = number(ask, "probe", 0f) > 0.5f;
            return "{\"tell\":" + TopCamera.tellOn + ",\"depth\":\"" + m.trueDepth.debug + "\"}";
        }
        if (path.equals("/cut")) {
            TopCamera.cutOn = number(ask, "on", 1f) > 0.5f;
            return "{\"cut\":" + TopCamera.cutOn + ",\"debug\":\"" + m.top.debug() + "\"}";
        }
        if (path.equals("/clear")) {
            // Takes the monsters near the player out of the level, for a picture in peace.
            float radius = number(ask, "r", 12f);
            int gone = 0;
            Array<Entity> list = game.level.entities;
            for (int i = 0; i < list.size; i++) {
                Entity e = list.get(i);
                if (e instanceof Monster && Math.hypot(e.x - p.x, e.y - p.y) <= radius) {
                    e.isActive = false;
                    gone++;
                }
            }
            return "{\"gone\":" + gone + "}";
        }
        if (path.equals("/tile")) {
            StringBuilder s = new StringBuilder("[");
            int tx = (int) number(ask, "x", p.x), ty = (int) number(ask, "y", p.y), r = (int) number(ask, "r", 0f);
            for (int y = ty - r; y <= ty + r; y++) {
                for (int x = tx - r; x <= tx + r; x++) {
                    Tile t = game.level.getTileOrNull(x, y);
                    if (s.length() > 1) s.append(',');
                    if (t == null) {
                        s.append("null");
                        continue;
                    }
                    s.append("{\"x\":").append(x).append(",\"y\":").append(y).append(",\"floor\":").append(t.floorHeight)
                            .append(",\"ceil\":").append(t.ceilHeight).append(",\"space\":\"").append(t.tileSpaceType)
                            .append("\",\"block\":").append(t.blockMotion).append(",\"renderSolid\":").append(t.renderSolid)
                            .append(",\"solid\":").append(t.IsSolid()).append(",\"floorTex\":").append(t.floorTex).append(",\"wallTex\":").append(t.wallTex)
                            .append(",\"sides\":\"").append(t.northTex).append(' ').append(t.southTex).append(' ').append(t.eastTex).append(' ').append(t.westTex).append('\"')
                            .append(",\"slopes\":\"").append(t.slopeNW).append(' ').append(t.slopeNE).append(' ').append(t.slopeSE).append(' ').append(t.slopeSW).append('\"').append(",\"water\":").append(t.data != null && t.data.isWater).append('}');
                }
            }
            return s.append(']').toString();
        }
        if (path.equals("/told")) {
            // What the tiles round a place were drawn as.
            int r = (int) number(ask, "r", 3f), cx = (int) number(ask, "x", (float) Math.floor(p.x)), cy = (int) number(ask, "y", (float) Math.floor(p.y));
            StringBuilder s = new StringBuilder("[");
            for (int y = cy - r; y <= cy + r; y++) {
                for (int x = cx - r; x <= cx + r; x++) s.append(s.length() > 1 ? "," : "").append(m.world.told(x, y));
            }
            return s.append("]").toString();
        }
        if (path.equals("/tiles")) {
            // A map of the level round the player: # rock, . floor, ~ liquid, @ the player; capitals are in sight.
            int r = (int) number(ask, "r", 12f);
            int px = (int) Math.floor(p.x), py = (int) Math.floor(p.y);
            StringBuilder s = new StringBuilder();
            for (int y = py - r; y <= py + r; y++) {
                for (int x = px - r; x <= px + r; x++) {
                    Tile t = game.level.getTileOrNull(x, y);
                    char c = t == null || t.IsSolid() ? '#' : t.data != null && t.data.isWater ? '~' : '.';
                    if (x == px && y == py) c = '@';
                    else if (c == '.' && m.sight.visible(x, y)) c = ',';
                    else if (c == '#' && m.sight.visible(x, y)) c = 'H';
                    s.append(c);
                }
                s.append("\\n");
            }
            return "{\"map\":\"" + s + "\"}";
        }
        return "{\"error\":\"unknown: " + path + "\"}";
    }

    /** A controller that is not there, told to all who listen to one: button=0&down=1, axis=1&v=-1, pov=north. */
    private static String pad(Main m, Game game, Map<String, String> ask) throws Exception {
        if (Game.gamepadManager == null) return "{\"error\":\"no gamepad manager\"}";
        if (ask.containsKey("found")) {
            // As if one had been switched on and found: all but Windows' part in it.
            final java.util.ArrayList<com.badlogic.gdx.controllers.desktop.ois.OisJoystick> sticks = new java.util.ArrayList<com.badlogic.gdx.controllers.desktop.ois.OisJoystick>();
            // Made without its constructor, which asks the library for a device that is not there.
            Class<?> type = com.badlogic.gdx.controllers.desktop.ois.OisJoystick.class;
            java.lang.reflect.Field unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
            unsafe.setAccessible(true);
            Object stick = unsafe.getType().getMethod("allocateInstance", Class.class).invoke(unsafe.get(null), type);
            java.lang.reflect.Field name = type.getDeclaredField("name");
            name.setAccessible(true);
            name.set(stick, ask.get("found"));
            sticks.add((com.badlogic.gdx.controllers.desktop.ois.OisJoystick) stick);
            m.pad.found = new com.badlogic.gdx.controllers.desktop.ois.Ois(com.badlogic.gdx.controllers.desktop.OisControllers.getWindowHandle()) {
                @Override
                public java.util.ArrayList<com.badlogic.gdx.controllers.desktop.ois.OisJoystick> getJoysticks() {
                    return sticks == null ? super.getJoysticks() : sticks;
                }

                @Override
                public void update() {
                }
            };
            return "{\"found\":true}";
        }
        if (!com.badlogic.gdx.controllers.Controllers.getListeners().contains(Game.gamepadManager, true)) {
            com.badlogic.gdx.controllers.Controllers.clearListeners();
            com.badlogic.gdx.controllers.Controllers.addListener(Game.gamepadManager);
            com.badlogic.gdx.controllers.Controllers.addListener(m.pad);
        }
        if (Actions.gamepadBindings.isEmpty()) {
            com.interrupt.dungeoneer.game.Options.SetGamepadBindings(new com.interrupt.dungeoneer.input.GamepadDefinition(new com.interrupt.dungeoneer.input.Xbox360Pad()));
        }
        Array<com.badlogic.gdx.controllers.ControllerListener> all = new Array<com.badlogic.gdx.controllers.ControllerListener>(com.badlogic.gdx.controllers.Controllers.getListeners());
        for (int i = 0; i < all.size; i++) {
            com.badlogic.gdx.controllers.ControllerListener one = all.get(i);
            if (ask.containsKey("button")) {
                int button = (int) number(ask, "button", 0f);
                if (number(ask, "down", 1f) > 0f) one.buttonDown(null, button);
                else one.buttonUp(null, button);
            }
            // A stick moves both its ways at once: a0= to a5=.
            for (int axis = 0; axis < 6; axis++) if (ask.containsKey("a" + axis)) one.axisMoved(null, axis, number(ask, "a" + axis, 0f));
            if (ask.containsKey("axis")) one.axisMoved(null, (int) number(ask, "axis", 0f), number(ask, "v", 0f));
            if (ask.containsKey("pov")) one.povMoved(null, 0, com.badlogic.gdx.controllers.PovDirection.valueOf(ask.get("pov")));
        }
        com.interrupt.dungeoneer.overlays.OverlayManager overlays = com.interrupt.dungeoneer.overlays.OverlayManager.instance;
        Object over = overlays == null ? null : overlays.current();
        com.badlogic.gdx.utils.Array<com.badlogic.gdx.controllers.Controller> found = com.badlogic.gdx.controllers.Controllers.getControllers();
        return "{\"active\":" + m.pad.active + ",\"move\":\"" + m.pad.move + "\",\"look\":\"" + m.pad.look + "\",\"found\":" + found.size
                + ",\"name\":\"" + (found.size == 0 ? "" : found.first().getName()) + "\",\"reader\":" + (Pad.reader() != null) + ",\"search\":" + m.pad.searchCost + ",\"listeners\":" + all.size
                + ",\"attack\":" + Pad.attackHeld() + ",\"pointing\":" + (game != null && Pad.pointing(game)) + ",\"face\":[" + m.controls.faceX + "," + m.controls.faceY
                + "],\"over\":\"" + (over == null ? "" : over.getClass().getSimpleName()) + "\",\"menu\":\"" + (game == null ? "" : game.menuMode) + "\"}";
    }

    /** What a gun fired now would meet, and what is left to fire. */
    private static String line(Main m, Game game, Map<String, String> ask) {
        // What a gun fired now would meet, in the game's own way: the level, and every solid thing on the line.
        com.badlogic.gdx.math.collision.Ray ray = Game.camera.getPickRay(Gdx.graphics.getWidth() / 2f, Gdx.graphics.getHeight() / 2f);
        // Or a line from the player's eye to a place: x, y and the height h.
        if (ask.containsKey("h")) {
            com.interrupt.dungeoneer.entities.Player p = game.player;
            ray.origin.set(p.x, p.z + p.getStepUpValue() + p.eyeHeight, p.y);
            ray.direction.set(number(ask, "x", p.x) - p.x, number(ask, "h", 0f) - ray.origin.y, number(ask, "y", p.y) - p.y).nor();
        }
        com.badlogic.gdx.math.Vector3 at = new com.badlogic.gdx.math.Vector3();
        boolean wall = com.interrupt.dungeoneer.collision.Collidor.intersectRayTriangles(ray, com.interrupt.dungeoneer.GameManager.renderer.GetCollisionTrianglesAlong(ray, 20f), at, null);
        // What is left to shoot with, and whether a screen has stopped the game. No experience: a new level stops it too.
        int rounds = 0;
        for (int i = 0; i < game.player.inventory.size; i++) {
            Object one = game.player.inventory.get(i);
            if (one instanceof com.interrupt.dungeoneer.entities.items.ItemStack) rounds += ((com.interrupt.dungeoneer.entities.items.ItemStack) one).count;
        }
        if (ask.containsKey("novice")) game.player.exp = 0;
        boolean stopped = !Controls.playing(game);
        StringBuilder s = new StringBuilder("{\"camera\":\"" + Game.camera.getClass().getSimpleName() + "\",\"from\":\"" + ray.origin + "\",\"towards\":\"" + ray.direction
                + "\",\"rounds\":" + rounds + ",\"stopped\":" + stopped + ",\"cost\":" + m.controls.shotCost + ",\"met\":\"" + at + "\",\"level\":" + (wall ? ray.origin.dst(at) : -1f) + ",\"things\":[");
        boolean first = true;
        for (int i = 0; i < game.level.entities.size; i++) {
            Entity e = game.level.entities.get(i);
            if (!e.isSolid || !com.badlogic.gdx.math.Intersector.intersectRayBounds(ray, com.interrupt.dungeoneer.game.CachePools.getAABB(e), at)) continue;
            if (!first) s.append(',');
            first = false;
            s.append("[\"").append(e.getClass().getSimpleName()).append("\",").append(ray.origin.dst(at)).append(',').append(e.x).append(',').append(e.y).append(']');
        }
        return s.append("]}").toString();
    }
    /** Whether the test character is being kept whole already: see /god. */
    private static boolean keptWhole;
    /** What was on the graphics card when /gl was last told to remember it. */
    private static java.util.IdentityHashMap<Object, Boolean> glMarked;

    /** libGDX's own list of what it has made on the graphics card and not let go of, of one kind. */
    private static com.badlogic.gdx.utils.Array<?> alive(Class<?> kind, String list) throws Exception {
        java.lang.reflect.Field field = kind.getDeclaredField(list);
        field.setAccessible(true);
        Object all = field.get(null);
        Object mine = all instanceof java.util.Map ? ((java.util.Map<?, ?>) all).get(Gdx.app)
                : ((com.badlogic.gdx.utils.ObjectMap<Object, Object>) all).get(Gdx.app);
        return (com.badlogic.gdx.utils.Array<?>) mine;
    }

    private static void count(java.util.Map<String, Integer> kinds, String kind) {
        Integer so = kinds.get(kind);
        kinds.put(kind, so == null ? 1 : so + 1);
    }
}
