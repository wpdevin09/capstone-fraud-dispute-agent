#!/usr/bin/env python3
"""Approximate PNG preview of a PPTX (shapes, text, pictures) and a text-overflow check, for machines without PowerPoint/Impress.
Usage: python3 preview_deck.py deck.pptx outdir
Uses a wider font than Calibri, so an 'OVERFLOW' warning is conservative."""
import glob
import io
import os
import sys

from PIL import Image, ImageDraw, ImageFont
from pptx import Presentation
from pptx.enum.shapes import MSO_SHAPE_TYPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN

PPI = 100
FONTS = [f for pat in ("**/Carlito-*.ttf", "**/LiberationSans-*.ttf", "**/DejaVuSans*.ttf") for f in glob.glob("/usr/share/fonts/" + pat, recursive=True)]


def font(size_pt, bold):
    want = "Bold" if bold else "Regular"
    for pref in ("Carlito", "LiberationSans", "DejaVuSans"):
        for f in FONTS:
            b = os.path.basename(f)
            if b.startswith(pref) and (("Bold" in b and "Oblique" not in b and "Italic" not in b) if bold else ("Bold" not in b and "Oblique" not in b and "Italic" not in b)):
                return ImageFont.truetype(f, max(8, int(size_pt * PPI / 72)))
    return ImageFont.load_default()


def rgb(fill):
    try:
        if fill.type == 1:
            c = fill.fore_color.rgb
            return (c[0], c[1], c[2])
    except Exception:
        pass
    return None


def layout_text(shape, w_px):
    """returns list of (line_text, font, color, align, height) and total height"""
    tf = shape.text_frame
    ml = int((tf.margin_left or 91440) / 914400 * PPI)
    mr = int((tf.margin_right or 91440) / 914400 * PPI)
    avail = w_px - ml - mr
    lines, total = [], 0
    for p in tf.paragraphs:
        runs = [(r.text, r.font) for r in p.runs]
        if not runs:
            continue
        size = max((r[1].size.pt if r[1].size else 18) for r in runs)
        bold = any(r[1].bold for r in runs)
        color = (0, 0, 0)
        for _, f in runs:
            try:
                color = tuple(f.color.rgb)
            except Exception:
                pass
        fnt = font(size, bold)
        text = "".join(t for t, _ in runs)
        words, cur, wrapped = text.split(" "), "", []
        for wd in words:
            test = (cur + " " + wd).strip()
            if fnt.getlength(test) <= avail or not cur:
                cur = test
            else:
                wrapped.append(cur)
                cur = wd
        wrapped.append(cur)
        ls = (p.line_spacing or 1.0)
        lh = int(size * PPI / 72 * 1.2 * (ls if isinstance(ls, float) else 1.0))
        sa = int((p.space_after.pt if p.space_after else 0) * PPI / 72)
        for i, ln in enumerate(wrapped):
            lines.append((ln, fnt, color, p.alignment, lh + (sa if i == len(wrapped) - 1 else 0)))
            total += lh + (sa if i == len(wrapped) - 1 else 0)
    return lines, total, ml


def render(pptx_path, outdir):
    prs = Presentation(pptx_path)
    os.makedirs(outdir, exist_ok=True)
    W, H = int(prs.slide_width / 914400 * PPI), int(prs.slide_height / 914400 * PPI)
    problems = []
    for si, slide in enumerate(prs.slides, 1):
        bg = rgb(slide.background.fill) or (255, 255, 255)
        img = Image.new("RGB", (W, H), bg)
        d = ImageDraw.Draw(img)
        for sh in slide.shapes:
            x, y = int(sh.left / 914400 * PPI), int(sh.top / 914400 * PPI)
            w, h = int(sh.width / 914400 * PPI), int(sh.height / 914400 * PPI)
            if sh.shape_type == MSO_SHAPE_TYPE.PICTURE:
                im = Image.open(io.BytesIO(sh.image.blob)).convert("RGB").resize((max(1, w), max(1, h)), Image.LANCZOS)
                img.paste(im, (x, y))
                continue
            if sh.shape_type == MSO_SHAPE_TYPE.AUTO_SHAPE:
                fill = rgb(sh.fill)
                line = None
                try:
                    if sh.line.fill.type == 1:
                        line = tuple(sh.line.color.rgb)
                except Exception:
                    pass
                kind = str(sh.auto_shape_type)
                box = [x, y, x + w, y + h]
                if "OVAL" in kind:
                    d.ellipse(box, fill=fill, outline=line)
                elif "ROUNDED" in kind:
                    try:
                        r = int(min(w, h) * sh.adjustments[0])
                    except Exception:
                        r = 12
                    d.rounded_rectangle(box, radius=r, fill=fill, outline=line)
                elif "PENTAGON" in kind:
                    pts = [(x, y), (x + w - int(h / 2), y), (x + w, y + h // 2), (x + w - int(h / 2), y + h), (x, y + h)]
                    d.polygon(pts, fill=fill, outline=line)
                else:
                    d.rectangle(box, fill=fill, outline=line)
            if sh.has_text_frame and sh.text_frame.text.strip():
                lines, total, ml = layout_text(sh, w)
                anchor = sh.text_frame.vertical_anchor
                ty = y + 4
                if anchor == MSO_ANCHOR.MIDDLE:
                    ty = y + (h - total) // 2
                if total > h + 6:
                    problems.append(f"slide {si}: OVERFLOW {total - h}px in '{sh.text_frame.text[:50]!r}' (box {h}px, needs {total}px)")
                for ln, fnt, color, align, lh in lines:
                    tw = fnt.getlength(ln)
                    tx = x + ml
                    if align == PP_ALIGN.CENTER:
                        tx = x + (w - tw) / 2
                    elif align == PP_ALIGN.RIGHT:
                        tx = x + w - tw - ml
                    d.text((tx, ty), ln, font=fnt, fill=color)
                    ty += lh
        img.save(os.path.join(outdir, f"slide{si:02d}.png"))
    return problems


if __name__ == "__main__":
    probs = render(sys.argv[1], sys.argv[2])
    print("\n".join(probs) if probs else "no text overflow detected")
