"""Render the recorded random sample: original float64 JSON versus the production EBA2 reader."""
from pathlib import Path
import argparse
import hashlib
import json
import subprocess
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
FPS = 20


def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def arguments(path, values):
    path.write_text("\n".join('"' + str(v).replace("\\", "/").replace('"', '\\"') + '"' for v in values), encoding="utf-8")


def decorate(path, title, time):
    with Image.open(path) as source:
        canvas = Image.new("RGB", (1100, 620), "#10151d")
        canvas.paste(source, (0, 90))
    draw = ImageDraw.Draw(canvas)
    font = lambda n: ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", n)
    draw.text((24, 10), title + " · 动画存储优化对比", font=font(25), fill="#eee0bd")
    draw.text((24, 52), "优化前 · 64位原始数值", font=font(20), fill="#c5d4e5")
    draw.text((574, 52), "优化后 · 32位存储数值", font=font(20), fill="#e1c18b")
    draw.line((550, 44, 550, 570), fill="#3b4654", width=1)
    draw.text((24, 582), f"源动作1× · {FPS}fps · {time:.2f}s", font=font(17), fill="#c5ced8")
    draw.text((540, 582), "身体升降已显示；竞技场位移与战斗特效省略", font=font(16), fill="#97a5b7")
    return canvas


def encode(boss, clip, frames, output):
    title = ("拉塔恩" if boss == "radahn" else "女武神") + f" / {clip}"
    sample_indices = list(range(0, len(frames), max(1, len(frames) // 24)))
    swatch = Image.new("RGB", (220 * len(sample_indices), 124))
    for column, index in enumerate(sample_indices):
        row = frames[index]
        swatch.paste(decorate(row["path"], title, row["time"]).resize((220, 124)), (220 * column, 0))
    palette = swatch.quantize(colors=256, method=Image.Quantize.MEDIANCUT)
    images, posters = [], []
    changed, pixels = 0, 0
    for index, row in enumerate(frames):
        with Image.open(row["path"]) as source:
            raw = np.array(source.convert("RGB"))
        changed += int(np.any(raw[:, :550] != raw[:, 550:], axis=2).sum())
        pixels += raw.shape[0] * 550
        image = decorate(row["path"], title, row["time"])
        images.append(image.quantize(palette=palette, dither=Image.Dither.NONE))
        if index in {round((len(frames) - 1) * f) for f in (0, .2, .4, .6, .8, 1)}:
            posters.append(image.resize((550, 310)))
    target = output / f"{boss}-{clip}-before-after.gif"
    images[0].save(target, save_all=True, append_images=images[1:], duration=1000 // FPS,
                   loop=0, optimize=False, disposal=1)
    with Image.open(target) as gif:
        duration = sum(gif.seek(i) or gif.info["duration"] for i in range(gif.n_frames))
        stored_frames = gif.n_frames
    if stored_frames < 2 or duration != len(frames) * 50:
        raise AssertionError("GIF lost animation or playback time")
    sheet = Image.new("RGB", (1100, 310 * ((len(posters) + 1) // 2)), "#10151d")
    for i, image in enumerate(posters):
        sheet.paste(image, (i % 2 * 550, i // 2 * 310))
    sheet.save(output / f"{boss}-{clip}-sheet.png")
    report = dict(boss=boss, clip=clip, gif=str(target), frames_rendered=len(frames), gif_frames=stored_frames,
                  duration_ms=duration, size_bytes=target.stat().st_size,
                  changed_pixel_percent=100 * changed / pixels,
                  max_vertex_error_blocks=max(r["max_vertex_error_blocks"] for r in frames))
    print(json.dumps(report), flush=True)
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", required=True, type=Path)
    parser.add_argument("--classpath", type=Path, default=ROOT / "versions/1.20.1-forge/build/checks/runtime-classpath.txt")
    parser.add_argument("--selection", type=Path, default=ROOT / "artifacts/animation-storage-20261022/selection.json")
    parser.add_argument("--work", type=Path, default=ROOT / "build/animation-storage-20261022/render")
    parser.add_argument("--output", type=Path, default=ROOT / "artifacts/animation-storage-20261022")
    args = parser.parse_args()
    selection = json.loads(args.selection.read_text(encoding="utf-8"))
    for path, expected in selection["authored_source_sha256"].items():
        if hashlib.sha256((ROOT / path).read_bytes()).hexdigest() != expected:
            raise AssertionError("Authored animation was modified: " + path)
    libraries = [Path(p) for p in args.classpath.read_text().strip().split(";") if any(
        part in p.replace("\\", "/") for part in ("/com.google.code.gson/", "/org.joml/", "/org.lwjgl/lwjgl/", "/org.lwjgl/lwjgl-glfw/", "/org.lwjgl/lwjgl-opengl/"))]
    for path in list(libraries):
        if "/org.lwjgl/" in path.as_posix():
            libraries.extend(path.parent.parent.rglob("*natives-windows.jar"))
    classes = args.work / "classes"
    classes.mkdir(parents=True, exist_ok=True)
    cp = ";".join(map(str, dict.fromkeys(libraries)))
    argfile = args.work / "compile.args"
    arguments(argfile, ["-encoding", "UTF-8", "-cp", cp, "-d", classes,
                       ROOT / "src/main/java/com/tonywww/elder_bosses/animation/CompactAnimation.java",
                       ROOT / "tools/shared/memory/AnimationComparisonRenderer.java"])
    subprocess.run([args.java_home / "bin/javac.exe", "@" + str(argfile)], check=True, cwd=ROOT)
    reports = []
    for boss in ("radahn", "malenia"):
        rows = [r.copy() for r in selection["clips"] if r["boss"] == boss]
        for row in rows:
            if boss == "malenia" and row["id"] in (3037, 3038):
                row["geometry"] = "geo/malenia/malenia_phase_two.geo.json"
                row["texture"] = "textures/entity/malenia/malenia_phase_two.png"
        directory = args.work / boss
        directory.mkdir(parents=True, exist_ok=True)
        config = directory / "render.json"
        save(config, dict(boss="malenia" if boss == "malenia" else "consort", fps=FPS, frames=str(directory / "frames"), clips=rows))
        run_args = directory / "run.args"
        arguments(run_args, ["--enable-native-access=ALL-UNNAMED", "-Xmx2G",
                            "-Dorg.lwjgl.system.SharedLibraryExtractPath=" + str(directory / "lwjgl"),
                            "-cp", str(classes) + ";" + cp, "AnimationComparisonRenderer", config])
        subprocess.run([args.java_home / "bin/java.exe", "@" + str(run_args)], check=True, cwd=ROOT)
        frames = json.loads((directory / "frames/frames.json").read_text(encoding="utf-8"))
        for row in rows:
            selected = [dict(f, path=directory / "frames" / f["file"]) for f in frames if f["clip"] == row["id"]]
            reports.append(encode(boss, row["id"], selected, args.output))
    save(args.output / "render-comparison.json", dict(seed=selection["seed"], clips=reports,
         scope="Production geometry/UV and full TRS through Gecko axis conventions. Original float64 authoring data versus production EBA2 decoder. Fixed shared camera, body altitude restored; horizontal actor path and combat VFX omitted."))


if __name__ == "__main__":
    main()
