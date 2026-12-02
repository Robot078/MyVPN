#!/usr/bin/env python3
"""从 design/icon/app-icon.svg 生成 Android / desktop 双端图标资源。

  <g id="bg">  -> androidApp/src/main/res/drawable/ic_launcher_background.xml
  <g id="fg">  -> androidApp/src/main/res/drawable/ic_launcher_fg.xml
  整图          -> desktopApp/icons/app-icon.png / .icns / .ico
                   shared/src/commonMain/composeResources/drawable/ycr_app_icon.png
                   （shared 用 PNG 而不是矢量 XML：Compose Resources 不在 Android res/ 下，
                   矢量渐变需要 aapt 命名空间，IDE 会报 URI is not registered）

依赖：resvg（brew install resvg）、Xcode 自带 iconutil、python3 + Pillow。
用法：python3 design/icon/gen-icons.py
"""

import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(__file__).resolve().parent / "app-icon.svg"

BG_OUT = ROOT / "androidApp/src/main/res/drawable/ic_launcher_background.xml"
FG_OUT = ROOT / "androidApp/src/main/res/drawable/ic_launcher_fg.xml"
SHARED_PNG = ROOT / "shared/src/commonMain/composeResources/drawable/ycr_app_icon.png"
ICON_DIR = ROOT / "desktopApp/icons"

SVG_NS = "{http://www.w3.org/2000/svg}"
NS_DECL = ('xmlns:android="http://schemas.android.com/apk/res/android"\n'
           '    xmlns:aapt="http://schemas.android.com/aapt"')
HEADER = ("<!-- 由 design/icon/gen-icons.py 从 design/icon/app-icon.svg 生成，请勿手改。 -->\n")


def local(tag: str) -> str:
    return tag.split("}")[-1]


def num(value: float) -> str:
    text = f"{value:.4f}".rstrip("0").rstrip(".")
    return "0" if text in ("", "-0") else text


def color_with_alpha(hex_color: str, opacity: float) -> str:
    """#rrggbb + opacity -> #AARRGGBB（用于渐变停止点，Android 渐变不支持单独 alpha）。"""
    rgb = hex_color.lstrip("#")
    a = round(max(0.0, min(1.0, opacity)) * 255)
    return f"#{a:02X}{rgb.upper()}"


def find_group(root: ET.Element, group_id: str) -> ET.Element:
    for el in root.iter(f"{SVG_NS}g"):
        if el.get("id") == group_id:
            return el
    raise SystemExit(f"app-icon.svg 缺少 <g id=\"{group_id}\">")


class Converter:
    def __init__(self, root: ET.Element):
        self.gradients = {
            el.get("id"): el
            for el in root.iter()
            if local(el.tag) in ("radialGradient", "linearGradient")
        }
        self.lines: list[str] = []

    def path_data(self, el: ET.Element) -> str:
        tag = local(el.tag)
        if tag == "path":
            return el.get("d", "")
        if tag == "rect":
            x, y = float(el.get("x", 0)), float(el.get("y", 0))
            w, h = float(el.get("width")), float(el.get("height"))
            return f"M{num(x)},{num(y)} h{num(w)} v{num(h)} h{num(-w)} z"
        if tag == "circle":
            cx, cy, r = float(el.get("cx")), float(el.get("cy")), float(el.get("r"))
            return (f"M{num(cx - r)},{num(cy)} a{num(r)},{num(r)} 0 1,0 {num(2 * r)},0 "
                    f"a{num(r)},{num(r)} 0 1,0 {num(-2 * r)},0 z")
        raise SystemExit(f"不支持的 SVG 元素：{tag}")

    def emit_gradient(self, gradient: ET.Element, indent: str) -> None:
        kind = local(gradient.tag)[: -len("Gradient")]  # radial / linear
        geom = {"radial": [("centerX", "cx"), ("centerY", "cy"), ("gradientRadius", "r")],
                "linear": [("startX", "x1"), ("startY", "y1"), ("endX", "x2"), ("endY", "y2")]}[kind]
        attrs = "".join(f' android:{a}="{num(float(gradient.get(svg)))}"'
                        for a, svg in geom if gradient.get(svg) is not None)
        self.lines.append(f'{indent}<aapt:attr name="android:fillColor">')
        self.lines.append(f'{indent}    <gradient android:type="{kind}"{attrs}>')
        for stop in gradient:
            if local(stop.tag) != "stop":
                continue
            color = color_with_alpha(stop.get("stop-color"), float(stop.get("stop-opacity", 1)))
            self.lines.append(f'{indent}        <item android:offset="{num(float(stop.get("offset")))}" '
                              f'android:color="{color}"/>')
        self.lines.append(f"{indent}    </gradient>")
        self.lines.append(f"{indent}</aapt:attr>")

    def emit_path(self, el: ET.Element, indent: str) -> None:
        fill = el.get("fill", "#000000")
        stroke = el.get("stroke")
        path_attr = f'android:pathData="{self.path_data(el)}"'
        if fill.startswith("url(#"):
            self.lines.append(f"{indent}<path {path_attr}>")
            self.emit_gradient(self.gradients[fill[5:-1]], indent + "    ")
            self.lines.append(f"{indent}</path>")
            return
        attrs = [path_attr]
        if fill == "none":
            attrs.append('android:fillColor="#00000000"')
        else:
            attrs.append(f'android:fillColor="{fill.upper()}"')
            if el.get("fill-opacity"):
                attrs.append(f'android:fillAlpha="{num(float(el.get("fill-opacity")))}"')
        if stroke:
            attrs.append(f'android:strokeColor="{stroke.upper()}"')
            if el.get("stroke-opacity"):
                attrs.append(f'android:strokeAlpha="{num(float(el.get("stroke-opacity")))}"')
            attrs.append(f'android:strokeWidth="{num(float(el.get("stroke-width", 1)))}"')
        self.lines.append(f"{indent}<path " + " ".join(attrs) + "/>")

    def emit_node(self, el: ET.Element, depth: int) -> None:
        indent = "    " * depth
        tag = local(el.tag)
        if tag == "g":
            transform = el.get("transform", "")
            tx = ty = 0.0
            sx = sy = 1.0
            m = re.search(r"translate\(\s*([-\d.]+)[ ,\s]*([-\d.]+)?\s*\)", transform)
            if m:
                tx = float(m.group(1))
                ty = float(m.group(2) or 0)
            m = re.search(r"scale\(\s*([-\d.]+)[ ,\s]*([-\d.]+)?\s*\)", transform)
            if m:
                sx = float(m.group(1))
                sy = float(m.group(2) or m.group(1))
            attrs = []
            if tx:
                attrs.append(f'android:translateX="{num(tx)}"')
            if ty:
                attrs.append(f'android:translateY="{num(ty)}"')
            if sx != 1:
                attrs.append(f'android:scaleX="{num(sx)}"')
            if sy != 1:
                attrs.append(f'android:scaleY="{num(sy)}"')
            self.lines.append(f"{indent}<group " + " ".join(attrs) + ">" if attrs
                              else f"{indent}<group>")
            for child in el:
                self.emit_node(child, depth + 1)
            self.lines.append(f"{indent}</group>")
            return
        if tag in ("rect", "circle", "path"):
            self.emit_path(el, indent)
            return
        raise SystemExit(f"不支持的 SVG 元素：{tag}")


def render_vector(groups: list[ET.Element], root: ET.Element, target: Path) -> None:
    converter = Converter(root)
    for group in groups:
        for child in group:
            converter.emit_node(child, 1)
    body = "\n".join(converter.lines)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(
        f"{HEADER}<vector {NS_DECL}\n"
        f'    android:width="108dp"\n'
        f'    android:height="108dp"\n'
        f'    android:viewportWidth="108"\n'
        f'    android:viewportHeight="108">\n'
        f"{body}\n</vector>\n"
    )
    print(f"  {target.relative_to(ROOT)}")


def rasterize() -> None:
    if not shutil.which("resvg"):
        raise SystemExit("缺少 resvg，请先 brew install resvg")
    from PIL import Image  # 延迟导入，只做矢量 XML 时不需要

    ICON_DIR.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        base = Path(tmp) / "app-icon-1024.png"
        subprocess.run(["resvg", "--width", "1024", "--height", "1024",
                        str(SOURCE), str(base)], check=True)
        image = Image.open(base).convert("RGBA")

        png = ICON_DIR / "app-icon.png"
        image.save(png)
        print(f"  {png.relative_to(ROOT)}")

        image.resize((512, 512), Image.LANCZOS).save(SHARED_PNG)
        print(f"  {SHARED_PNG.relative_to(ROOT)}")

        iconset = Path(tmp) / "AppIcon.iconset"
        iconset.mkdir()
        for name, size in (("icon_16x16.png", 16), ("icon_16x16@2x.png", 32),
                           ("icon_32x32.png", 32), ("icon_32x32@2x.png", 64),
                           ("icon_128x128.png", 128), ("icon_128x128@2x.png", 256),
                           ("icon_256x256.png", 256), ("icon_256x256@2x.png", 512),
                           ("icon_512x512.png", 512), ("icon_512x512@2x.png", 1024)):
            image.resize((size, size), Image.LANCZOS).save(iconset / name)
        icns = ICON_DIR / "app-icon.icns"
        subprocess.run(["iconutil", "-c", "icns", str(iconset), "-o", str(icns)], check=True)
        print(f"  {icns.relative_to(ROOT)}")

        ico = ICON_DIR / "app-icon.ico"
        image.save(ico, sizes=[(16, 16), (24, 24), (32, 32), (48, 48),
                               (64, 64), (128, 128), (256, 256)])
        print(f"  {ico.relative_to(ROOT)}")


def main() -> None:
    root = ET.parse(SOURCE).getroot()
    bg = find_group(root, "bg")
    fg = find_group(root, "fg")
    print("生成矢量资源：")
    render_vector([bg], root, BG_OUT)
    render_vector([fg], root, FG_OUT)
    print("生成桌面端 / shared 图标：")
    rasterize()


if __name__ == "__main__":
    sys.exit(main())
