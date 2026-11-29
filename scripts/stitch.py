#!/usr/bin/env python3
"""Captions each scene clip (from DemoVideo) and joins them into one MP4.
usage: stitch.py <clips dir with NN.mp4 + scenes.txt> <out.mp4>"""
import os, subprocess, sys, tempfile

src, out = sys.argv[1], sys.argv[2]
font = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
fontopt = f"fontfile={font}:" if os.path.exists(font) else ""
scenes = [l.split("|", 1) for l in open(os.path.join(src, "scenes.txt")).read().splitlines() if "|" in l]
tmp = tempfile.mkdtemp()
parts = []
for i, (name, title) in enumerate(scenes, 1):
    clip = os.path.join(src, f"{name}.mp4")
    if not os.path.exists(clip) or os.path.getsize(clip) < 10000:
        print("skip", clip); continue
    tf = os.path.join(tmp, f"{name}.txt")
    open(tf, "w").write(f"{i}. {title}")
    vf = (
        "scale=720:-2,"
        "drawbox=x=0:y=ih-110:w=iw:h=110:color=0x1F2A25@0.82:t=fill,"
        f"drawtext={fontopt}textfile={tf}:fontcolor=white:fontsize=28:x=(w-text_w)/2:y=h-72"
    )
    part = os.path.join(tmp, f"p{name}.mp4")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", clip, "-vf", vf, "-r", "30", "-an",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "27", "-pix_fmt", "yuv420p", part], check=True)
    parts.append(part)
lst = os.path.join(tmp, "list.txt")
open(lst, "w").write("".join(f"file '{p}'\n" for p in parts))
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", lst, "-c", "copy",
                "-movflags", "+faststart", out], check=True)
print("wrote", out, os.path.getsize(out) // 1024, "KB from", len(parts), "scenes")
