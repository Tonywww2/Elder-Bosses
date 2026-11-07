"""Render exact backed-up/current animation curves to two synchronized GIFs.

Uses cached LWJGL/Gson/JOML and Pillow. Original inputs are extracted from the
immutable archive and verified; runtime files and user game data stay untouched.
"""
from pathlib import Path
import argparse
import hashlib
import json
import subprocess
from zipfile import ZipFile
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
BACKUP = ROOT / "backups/animations/20261011T220631.692767Z"
WORK = ROOT / "build/animation-comparison"
OUTPUT = ROOT / "artifacts/animation-comparison"
JAVA = Path("C:/Program Files/Java/graalvm-jdk-21.0.5+9.1/bin")
FPS = 20
SETS = {
    "radahn": {"title": "拉塔恩", "clips": [(3010, "翻身双剑下砸"), (3015, "重力旋转突进")],
               "folder": "entity/promised_consort", "digits": 6,
               "geometry": "geo/entity/promised_consort.geo.json",
               "texture": "textures/entity/promised_consort/promised_consort.png"},
    "malenia": {"title": "玛莲妮亚", "clips": [(3010, "水鸟乱舞"), (3016, "突刺")],
                "folder": "malenia/source", "digits": 7,
                "geometry": "geo/malenia/malenia.geo.json",
                "texture": "textures/entity/malenia/malenia.png"},
}


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def argfile(path, args):
    path.write_text("\n".join('"' + str(a).replace("\\", "/").replace('"', '\\"') + '"' for a in args), encoding="utf-8")


def setup():
    WORK.mkdir(parents=True, exist_ok=True)
    OUTPUT.mkdir(parents=True, exist_ok=True)
    cp = (ROOT / "versions/1.21.1-neoforge/build/checks/runtime-classpath.txt").read_text().strip().split(";")
    libraries = [Path(p) for p in cp if any(s in p.replace("\\", "/") for s in (
        "/com.google.code.gson/", "/org.joml/", "/org.lwjgl/lwjgl/", "/org.lwjgl/lwjgl-glfw/", "/org.lwjgl/lwjgl-opengl/"))]
    for lib in list(libraries):
        if "/org.lwjgl/" in lib.as_posix():
            libraries.extend(lib.parent.parent.rglob("*natives-windows.jar"))
    classes = WORK / "classes"
    classes.mkdir(exist_ok=True)
    classpath = ";".join(str(p) for p in dict.fromkeys(libraries))
    args = WORK / "compile.args"
    argfile(args, ["-cp", classpath, "-d", classes, ROOT / "src/main/java/com/tonywww/elder_bosses/animation/CompactAnimation.java", ROOT / "tools/shared/memory/AnimationComparisonRenderer.java"])
    subprocess.run([JAVA / "javac.exe", "@" + str(args)], check=True, cwd=ROOT)
    return str(classes) + ";" + classpath


def prepare(name):
    spec = SETS[name]
    report = json.loads((BACKUP / "compression-report.json").read_text())
    rows = {r["path"]: r for r in report["files"]}
    archive = BACKUP / "animations-original.zip"
    if hashlib.sha256(archive.read_bytes()).hexdigest() != (BACKUP / "animations-original.zip.sha256").read_text().split()[0]:
        raise ValueError("Backup archive checksum differs")
    config = {"boss": "malenia" if name == "malenia" else "consort", "fps": FPS,
              "frames": str(WORK / name / "frames"), "clips": []}
    with ZipFile(archive) as z:
        for clip, title in spec["clips"]:
            asset = f"src/main/resources/assets/elder_bosses/animations/{spec['folder']}/source_{clip:0{spec['digits']}d}.animation.json"
            row = rows[asset]
            raw = z.read(asset)
            if hashlib.sha256(raw).hexdigest() != row["original_sha256"]:
                raise ValueError("Original animation checksum differs")
            current = ROOT / asset
            if hashlib.sha256(current.read_bytes()).hexdigest() != row["sha256"]:
                raise ValueError("Current animation differs from compression report")
            original = WORK / name / "originals" / current.name
            original.parent.mkdir(parents=True, exist_ok=True)
            original.write_bytes(raw)
            config["clips"].append({"id": clip, "title": title, "geometry": spec["geometry"], "texture": spec["texture"],
                                    "before": str(original), "after": str(current), "compression": row})
    path = WORK / name / "render.json"
    save(path, config)
    return path


def encode(name):
    config = json.loads((WORK / name / "render.json").read_text(encoding="utf-8"))
    directory = Path(config["frames"])
    manifest = json.loads((directory / "frames.json").read_text())
    titles = {c["id"]: c["title"] for c in config["clips"]}
    font = lambda n: ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", n)
    f_title, f_label, f_small = font(25), font(20), font(16)
    frames = []
    for idx, row in enumerate(manifest):
        image = Image.new("RGB", (1100, 620), "#10151d")
        image.paste(Image.open(directory / row["file"]), (0, 90))
        d = ImageDraw.Draw(image)
        d.text((26, 12), SETS[name]["title"] + "  ·  动画压缩效果对比", font=f_title, fill="#f0e5c7")
        d.text((26, 54), "压缩前 · 原始备份", font=f_label, fill="#bac9da")
        d.text((576, 54), "压缩后 · 保守减帧 + 32 位数值", font=f_label, fill="#e3c78e")
        d.line((550, 45, 550, 570), fill="#36404f", width=1)
        d.text((26, 584), f"{titles[row['clip']]}   {row['time']:.2f} s", font=f_small, fill="#d1d8e2")
        d.text((600, 584), "同步 · 原速 1× · 20 fps · 模型动作（不含战斗特效）", font=f_small, fill="#939fb0")
        fraction = (idx + 1) / len(manifest)
        d.rectangle((0, 616, int(1100 * fraction), 619), fill="#b9a070")
        frames.append(image)
    # One shared palette avoids independent quantization differences between A/B.
    samples = frames[::max(1, len(frames) // 36)]
    swatch = Image.new("RGB", (220 * len(samples), 124))
    for i, image in enumerate(samples):
        swatch.paste(image.resize((220, 124)), (i * 220, 0))
    palette = swatch.quantize(colors=256, method=Image.Quantize.MEDIANCUT)
    quantized = [f.quantize(palette=palette, dither=Image.Dither.NONE) for f in frames]
    destination = OUTPUT / f"{name}-before-after.gif"
    quantized[0].save(destination, save_all=True, append_images=quantized[1:], duration=1000 // FPS,
                      loop=0, optimize=False, disposal=1)
    # Representative stills make visual verification independent of GIF autoplay.
    sheet = Image.new("RGB", (1100, 620 * 4))
    for i, fraction in enumerate((.15, .35, .6, .85)):
        sheet.paste(frames[min(len(frames) - 1, int(len(frames) * fraction))], (0, i * 620))
    sheet.save(WORK / name / "contact-sheet.png")
    frames[0].save(OUTPUT / f"{name}-poster.png")
    with Image.open(destination) as gif:
        duration = sum(gif.seek(i) or gif.info["duration"] for i in range(gif.n_frames))
        count = gif.n_frames
    if count <= 1 or duration != len(frames) * 50:
        raise ValueError("GIF lost animation or timing")
    result = {"gif": str(destination), "frames": count, "duration_ms": duration, "size_bytes": destination.stat().st_size,
              "clips": [{"id": c["id"], "title": c["title"], "before": c["compression"]["original_sha256"],
                         "after": c["compression"]["sha256"]} for c in config["clips"]],
              "scope": "Exact backed-up/current numeric model channels; common production geometry, texture, axis/pivot conventions and normalized actor Master. Shared fixed camera per clip, no gameplay VFX or extracted actor path."}
    save(OUTPUT / f"{name}-manifest.json", result)
    print(json.dumps(result, ensure_ascii=False), flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--encode-only", action="store_true")
    parser.add_argument("--boss", choices=["radahn", "malenia", "all"], default="all")
    args = parser.parse_args()
    names = list(SETS) if args.boss == "all" else [args.boss]
    cp = None if args.encode_only else setup()
    for name in names:
        if not args.encode_only:
            config = prepare(name)
            argpath = WORK / name / "run.args"
            argfile(argpath, ["--enable-native-access=ALL-UNNAMED", "-cp", cp, "AnimationComparisonRenderer", config])
            subprocess.run([JAVA / "java.exe", "@" + str(argpath)], check=True, cwd=ROOT)
        encode(name)


if __name__ == "__main__":
    main()
