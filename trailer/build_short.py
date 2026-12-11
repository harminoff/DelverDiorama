"""Build the vertical hype short from one gameplay capture and a music track.

Usage: python build_short.py <capture.mp4> <music> <beats.json> <work_dir> <out.mp4>

<beats.json> is the output of the music-reels-cut skill's beats.mjs for <music>. Every cut
lands on a detected beat, rounded to a whole frame at 60 fps. Every shot is unmodified
gameplay from the capture, cropped to the centre 9:16 and lightly brightened.

The music used for the published cut is audio/music/chase_ruins.mp3 from Delver's own
delver.jar. It belongs to the game's makers and is not kept in this folder.
"""

import json
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

SRC, MUSIC, BEATS_JSON, WORK, OUT = sys.argv[1], sys.argv[2], sys.argv[3], Path(sys.argv[4]), sys.argv[5]
WORK.mkdir(parents=True, exist_ok=True)

TITLE = ("DELVER", "DIORAMA")  # EDIT: the name on the end card
SUB = ["Top-down 2.5D mod for Delver", "", "Unofficial fan mod", "Requires Delver", "", "Music from Delver"]
FPS = 60  # the capture is 60 fps; keep all of it
FP_TO_TOP = 110.517  # capture time where the view flips from first person to top-down
TOP_TO_FP = 121.517  # ... and from top-down back to first person

BEATS = json.loads(Path(BEATS_JSON).read_text())["beats"]


def t(beat):
    """Music time of a beat index; past the last detected beat, carry on at the last interval."""
    if beat < len(BEATS):
        return BEATS[beat]
    return BEATS[-1] + (beat - len(BEATS) + 1) * (BEATS[-1] - BEATS[-2])


def frame_at(beat):
    return 0 if beat == 0 else round(t(beat) * FPS)


# (length in beats, capture start in seconds or None, note). The track kicks in on beat 14.
SHOTS = [
    # intro, beats 0-14: the game as it has always looked
    (6, 4.0, "first person: campfire"),
    (4, 13.6, "first person: walking to the dungeon door"),
    (4, None, "first person, ending on the flip"),
    # the music kicks in, beats 14-40: the same game from above
    (4, FP_TO_TOP, "flip to top-down"),
    (2, 22.5, "torch room"),
    (2, 27.5, "torch room, crates"),
    (2, 29.5, "torch room"),
    (2, 42.5, "corridor"),
    (2, 55.0, "store room"),
    (2, 61.9, "monster notices the player"),
    (2, 72.5, "lava"),
    (2, 75.0, "lava"),
    (2, 82.5, "lava field"),
    (4, 139.7, "level up"),
    # peak, beats 40-56
    (1, 117.5, "lava"), (1, 142.5, "ice wand"), (1, 147.5, "arch"), (1, 155.0, "lava"),
    (1, 85.0, "lava"), (1, 137.3, "hit"), (1, 57.5, "store room"), (1, 157.0, "corridor"),
    (4, None, "flip back to first person, mid-phrase"),
    (2, 150.0, "brick hall"),
    (2, 152.5, "lava hall"),
    # outro, beats 56-62: title
    (6, 33.0, "torch room under the title"),
]
LEAD_IN, DROP_SHOT, FLIP_BACK, OUTRO_SHOT = 2, 3, 22, len(SHOTS) - 1

# (start beat, length in beats, lines). Cards pop on and off with the beat.
CARDS = [
    (1, 5, ["YOU KNOW", "DELVER"]),
    (7, 6, ["IN FIRST", "PERSON"]),
    (14, 4, ["NOW", "LOOK DOWN"]),
    (22, 4, ["SAME GAME"]),
    (30, 4, ["NEW ANGLE"]),
    (48, 4, ["FLIP IT", "ANY TIME"]),
]
TOTAL_BEATS = sum(s[0] for s in SHOTS)


def run(cmd):
    r = subprocess.run(cmd, capture_output=True)
    if r.returncode:
        sys.stderr.write(r.stderr.decode(errors="replace")[-3000:])
        raise SystemExit(r.returncode)


# ---- text cards: drawn small without anti-aliasing, then scaled up for a chunky pixel look
def card(lines, path, px=8, size=20, y=330, sub=None):
    small = Image.new("RGBA", (1080 // px, 1920 // px), (0, 0, 0, 0))
    d = ImageDraw.Draw(small)
    d.fontmode = "1"
    font = ImageFont.truetype("C:/Windows/Fonts/consolab.ttf", size)
    yy = y // px
    for line in lines:
        w = d.textlength(line, font=font)
        x = (small.width - w) // 2
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1, 2):
                d.text((x + dx, yy + dy), line, font=font, fill=(10, 6, 16, 255))
        d.text((x, yy), line, font=font, fill=(255, 226, 138, 255))
        yy += size + 3
    big = small.resize((1080, 1920), Image.NEAREST)
    if sub:
        d2 = ImageDraw.Draw(big)
        f2 = ImageFont.truetype("C:/Windows/Fonts/consolab.ttf", 54)
        y2 = yy * px + 40
        for line in sub:
            w = d2.textlength(line, font=f2)
            d2.text(((1080 - w) // 2, y2), line, font=f2, fill=(236, 232, 244, 255),
                    stroke_width=4, stroke_fill=(10, 6, 16, 255))
            y2 += 74 if line else 30
    big.save(path)


card_inputs = []
for i, (b0, nb, lines) in enumerate(CARDS):
    p = WORK / f"card{i}.png"
    card(lines, p)
    card_inputs.append((p, frame_at(b0) / FPS, frame_at(b0 + nb) / FPS))
title_png = WORK / "title.png"
card(list(TITLE), title_png, px=10, size=24, y=560, sub=SUB)
t_end = frame_at(TOTAL_BEATS) / FPS
card_inputs.append((title_png, frame_at(TOTAL_BEATS - SHOTS[-1][0]) / FPS + 0.2, t_end))

# ---- one clip per shot: centre 9:16 crop, upscale, light grade, exact frame count
GRADE = "eq=gamma=1.12:saturation=1.12:contrast=1.04"
listing, beat = [], 0
for i, (nb, start, _note) in enumerate(SHOTS):
    frames = frame_at(beat + nb) - frame_at(beat)
    if i == LEAD_IN:  # end exactly on the capture's flip
        start = FP_TO_TOP - frames / FPS
    if i == FLIP_BACK:  # put the capture's flip on the middle beat of the shot
        start = TOP_TO_FP - (frame_at(beat + 2) - frame_at(beat)) / FPS
    beat += nb
    vf = f"fps={FPS},crop=608:1080,scale=1080:1920:flags=lanczos,{GRADE}"
    if i == DROP_SHOT:
        vf += ",fade=t=in:st=0:d=0.2:color=white"  # the one flash in the piece
    if i == OUTRO_SHOT:
        dur = frames / FPS
        vf += f",gblur=sigma=6,eq=brightness=-0.22,fade=t=out:st={dur - 0.7:.3f}:d=0.7"
    seg = WORK / f"seg{i:02d}.mp4"
    run(["ffmpeg", "-v", "error", "-y", "-ss", f"{start:.3f}", "-i", SRC, "-an", "-vf", vf,
         "-frames:v", str(frames), "-c:v", "libx264", "-preset", "fast", "-crf", "8",
         "-pix_fmt", "yuv420p", str(seg)])
    listing.append(f"file '{seg.as_posix()}'\n")
(WORK / "list.txt").write_text("".join(listing))

# ---- final pass: join, overlay cards, add music
cmd = ["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", str(WORK / "list.txt"), "-i", MUSIC]
graph, last = [], "0:v"
for k, (p, t0, t1) in enumerate(card_inputs):
    cmd += ["-i", str(p)]
    graph.append(f"[{last}][{k + 2}:v]overlay=enable='between(t,{t0:.3f},{t1 - 0.001:.3f})'[v{k}]")
    last = f"v{k}"
graph.append(f"[1:a]afade=t=out:st={t_end - 1.5:.3f}:d=1.5[a]")
cmd += ["-filter_complex", ";".join(graph), "-map", f"[{last}]", "-map", "[a]", "-t", f"{t_end:.3f}",
        "-c:v", "libx264", "-preset", "slow", "-crf", "15", "-pix_fmt", "yuv420p", "-r", str(FPS),
        "-c:a", "aac", "-b:a", "256k", "-ar", "48000", "-movflags", "+faststart", OUT]
run(cmd)
print(f"done: {OUT}  {t_end:.2f}s, {len(SHOTS)} shots, {TOTAL_BEATS} beats")
