#!/usr/bin/env python3
"""Builds the screenshot-led walkthrough deck (PPTX): one idea per slide, with what the user does and what to point out.

Usage: python3 e2e/tools/build_deck_walkthrough.py [--out PATH]
Run e2e/run-evidence.sh and the diagram specs first so the screenshots exist. No credentials are used.
"""
import argparse
import io
import os

from PIL import Image
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.util import Inches, Pt

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
EVID = os.path.join(ROOT, "doc", "evidence")

BRAND = RGBColor(0x0B, 0x4F, 0x8A)
BRAND_DARK = RGBColor(0x08, 0x36, 0x61)
LIGHT = RGBColor(0xEA, 0xF1, 0xF8)
INK = RGBColor(0x1D, 0x27, 0x33)
GREY = RGBColor(0x5D, 0x6B, 0x7A)
GREEN = RGBColor(0x1A, 0x7F, 0x37)
AMBER = RGBColor(0xB0, 0x74, 0x00)
RED = RGBColor(0xB3, 0x26, 0x1E)
WHITE = RGBColor(0xFF, 0xFF, 0xFF)
LINE = RGBColor(0xC9, 0xD3, 0xDF)
FONT = "Calibri"

prs = Presentation()
prs.slide_width, prs.slide_height = Inches(13.333), Inches(7.5)
BLANK = prs.slide_layouts[6]
state = {"n": 0, "missing": []}


def rect(slide, x, y, w, h, fill=None, line=None, shape=MSO_SHAPE.RECTANGLE, radius=None, line_w=1.0):
    s = slide.shapes.add_shape(shape, Inches(x), Inches(y), Inches(w), Inches(h))
    if fill is None:
        s.fill.background()
    else:
        s.fill.solid()
        s.fill.fore_color.rgb = fill
    if line is None:
        s.line.fill.background()
    else:
        s.line.color.rgb = line
        s.line.width = Pt(line_w)
    if radius is not None and shape == MSO_SHAPE.ROUNDED_RECTANGLE:
        s.adjustments[0] = radius
    s.shadow.inherit = False
    return s


def text(slide, x, y, w, h, content, size=16, bold=False, color=INK, align=PP_ALIGN.LEFT, anchor=MSO_ANCHOR.TOP, shape=None, spacing=1.0, after=0):
    if shape is None:
        shape = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = shape.text_frame
    tf.word_wrap = True
    tf.margin_left = tf.margin_right = Inches(0.08)
    tf.margin_top = tf.margin_bottom = Inches(0.04)
    tf.vertical_anchor = anchor
    items = content if isinstance(content, list) else [content]
    for i, it in enumerate(items):
        txt, opt = (it, {}) if isinstance(it, str) else it
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.alignment = opt.get("align", align)
        p.line_spacing = spacing
        p.space_after = Pt(opt.get("after", after))
        r = p.add_run()
        r.text = ("\u2022  " if opt.get("bullet") else "") + txt
        r.font.name = FONT
        r.font.size = Pt(opt.get("size", size))
        r.font.bold = opt.get("bold", bold)
        r.font.color.rgb = opt.get("color", color)
    return shape


def new_slide(title, subtitle=None, notes=None, dark=False):
    s = prs.slides.add_slide(BLANK)
    state["n"] += 1
    bg = s.background.fill
    bg.solid()
    bg.fore_color.rgb = BRAND_DARK if dark else WHITE
    if not dark:
        rect(s, 0, 0, 13.333, 0.12, fill=BRAND)
        text(s, 0.55, 0.3, 12.2, 0.7, title, size=30, bold=True, color=BRAND)
        if subtitle:
            text(s, 0.55, 0.95, 12.2, 0.45, subtitle, size=16, color=GREY)
        text(s, 0.55, 7.08, 9, 0.3, "Payment Fraud & Dispute Agent  |  walkthrough  |  synthetic data only", size=10, color=GREY)
        text(s, 12.0, 7.08, 0.8, 0.3, str(state["n"]), size=10, color=GREY, align=PP_ALIGN.RIGHT)
    if notes:
        s.notes_slide.notes_text_frame.text = notes
    return s


def pic(slide, rel, x, y, w, h, crop=None, border=True):
    path = os.path.join(EVID, rel)
    if not os.path.exists(path):
        state["missing"].append(rel)
        return
    im = Image.open(path).convert("RGB")
    if crop:
        im = im.crop(crop)
    iw, ih = im.size
    buf = io.BytesIO()
    im.save(buf, "PNG")
    buf.seek(0)
    scale = min(w / iw, h / ih)
    pw, ph = iw * scale, ih * scale
    px = x + (w - pw) / 2
    if border:
        rect(slide, px - 0.03, y - 0.03, pw + 0.06, ph + 0.06, fill=None, line=LINE, line_w=1.25)
    slide.shapes.add_picture(buf, Inches(px), Inches(y), Inches(pw), Inches(ph))


def crop_path(uc, name):
    return os.path.join(uc, "crops", name + ".png")


def full_path(uc, name):
    return os.path.join(uc, name + ".png")


def side_panel(slide, does, points, x=9.1, y=1.6, w=3.7, h=5.3, accent=BRAND):
    rect(slide, x, y, w, h, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.04)
    rect(slide, x, y + 0.15, 0.09, h - 0.3, fill=accent)
    text(slide, x + 0.2, y + 0.1, w - 0.3, 0.35, "THE USER DOES", size=11.5, bold=True, color=accent)
    text(slide, x + 0.2, y + 0.42, w - 0.3, 1.25, does, size=14, color=INK, spacing=1.0)
    text(slide, x + 0.2, y + 1.75, w - 0.3, 0.35, "POINT OUT", size=11.5, bold=True, color=accent)
    text(slide, x + 0.2, y + 2.08, w - 0.3, h - 2.2, [(p, {"bullet": True, "after": 5}) for p in points], size=13.5, color=INK)


def shots(slide, images, layout="single", area=(0.55, 1.6, 8.35, 5.3), weights=None):
    """images: list of dict(rel, crop=None, cap=None)."""
    x, y, w, h = area
    n = len(images)
    if layout == "single" or n == 1:
        boxes = [(x, y, w, h)]
    elif layout == "stack":
        gap = 0.12
        ws = weights or [1] * n
        tot = sum(ws)
        boxes, cy = [], y
        for wt in ws:
            bh = (h - gap * (n - 1)) * wt / tot
            boxes.append((x, cy, w, bh))
            cy += bh + gap
    else:
        gap = 0.2
        bw = (w - gap * (n - 1)) / n
        boxes = [(x + i * (bw + gap), y, bw, h) for i in range(n)]
    for im, (bx, by, bw, bh) in zip(images, boxes):
        cap = im.get("cap")
        top = by + (0.3 if cap else 0)
        if cap:
            text(slide, bx, by - 0.02, bw, 0.3, cap, size=11.5, bold=True, color=GREY)
        pic(slide, im["rel"], bx, top, bw, bh - (0.3 if cap else 0) - 0.06, crop=im.get("crop"))


def demo(title, where, does, points, images, layout="single", notes=None, accent=BRAND, area=(0.55, 1.6, 8.35, 5.3), weights=None):
    s = new_slide(title, where, notes)
    shots(s, images, layout, area, weights)
    side_panel(s, does, points, accent=accent)
    return s


def grid(slide, x, y, widths, row_h, header, rows, size=12.5, head_fill=BRAND, zebra=True, col_colors=None):
    cx = x
    for wd, hd in zip(widths, header):
        rect(slide, cx, y, wd, row_h, fill=head_fill)
        text(slide, cx, y, wd, row_h, hd, size=size, bold=True, color=WHITE, anchor=MSO_ANCHOR.MIDDLE)
        cx += wd
    for r, row in enumerate(rows):
        cx = x
        for c, (wd, val) in enumerate(zip(widths, row)):
            rect(slide, cx, y + (r + 1) * row_h, wd, row_h, fill=LIGHT if (zebra and r % 2 == 0) else WHITE, line=LINE, line_w=0.5)
            col = INK
            bold = False
            if col_colors and c in col_colors:
                col, bold = col_colors[c](val)
            text(slide, cx, y + (r + 1) * row_h, wd, row_h, val, size=size, color=col, bold=bold, anchor=MSO_ANCHOR.MIDDLE)
            cx += wd


def chevron(slide, x, y, w, h, label, fill=BRAND, size=14):
    s = rect(slide, x, y, w, h, fill=fill, shape=MSO_SHAPE.PENTAGON)
    text(slide, 0, 0, 0, 0, label, size=size, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, shape=s)


def numbered(slide, x, y, n, label, fill=BRAND):
    c = rect(slide, x, y, 0.5, 0.5, fill=fill, shape=MSO_SHAPE.OVAL)
    text(slide, 0, 0, 0, 0, str(n), size=15, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, shape=c)


# =============================================================== 1 title
s = new_slide("", dark=True, notes="This is the walkthrough version: one idea per slide, each with a screenshot from the real application, what the user does, and what to point out.")
rect(s, 0, 5.1, 13.333, 0.06, fill=RGBColor(0x4A, 0x9B, 0xE0))
text(s, 0.8, 1.4, 11.8, 2.2, ["Payment Fraud Investigation", "& Dispute Resolution Agent"], size=46, bold=True, color=WHITE, spacing=0.95)
text(s, 0.8, 3.6, 11.5, 0.9, "Application walkthrough: what the user sees, does and can trust", size=22, color=RGBColor(0xCF, 0xE2, 0xF5))
text(s, 0.8, 5.35, 11.8, 0.5, "Every screenshot in this deck comes from the running application (browser test evidence)", size=16, color=WHITE)
text(s, 0.8, 5.85, 11.8, 0.5, "Banking & Financial Services capstone  |  synthetic data only", size=14, color=RGBColor(0xA9, 0xC4, 0xE0))

# =============================================================== 2 story
s = new_slide("The story in six steps", "How the demo flows", notes="Use this as the agenda. Each step maps to the slides that follow.")
story = [("Create a case", "Guided, masked, validated"), ("Analyze", "Plan, tools, policy"), ("Understand why", "Evidence, citations, trace"),
         ("Handle weak evidence", "Safe, honest outcomes"), ("Decide as a human", "Review, reason, audit"), ("Trust it", "Safety and tests")]
for i, (h, b) in enumerate(story):
    x = 0.55 + i * 2.06
    chevron(s, x, 2.1, 2.0, 1.1, h, fill=GREEN if i == 4 else BRAND, size=14)
    text(s, x, 3.3, 1.9, 0.8, b, size=13.5, color=INK, align=PP_ALIGN.CENTER)
rect(s, 0.55, 4.6, 12.2, 1.9, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
text(s, 0.85, 4.7, 11.6, 0.45, "The one-sentence pitch", size=15, bold=True, color=BRAND)
text(s, 0.85, 5.15, 11.6, 1.3, "The assistant collects the evidence, finds the policy and recommends a route with its reasons. A human reviewer always makes the final decision, and nothing is executed automatically.", size=21, color=INK)

# =============================================================== 3 roles
s = new_slide("Who uses it and what they do", "Five roles, four pages", notes="Match each role to a page. The policy owner works through the API only.")
grid(s, 0.55, 1.65, [2.7, 6.9, 2.6], 0.78, ["Role", "What they do in the application", "Page"], [
    ["Service agent", "Captures the dispute with masked data; gets clear validation errors", "Intake"],
    ["Fraud investigator", "Runs the analysis, reads evidence and policy, asks follow-ups", "Analysis"],
    ["Dispute reviewer", "Decides: accept, change route, more info or reject, with a reason", "Review"],
    ["Team lead / auditor", "Reproduces what happened: plan, tools, citations, audit trail", "Analysis, Review"],
    ["Policy owner", "Maintains the policy documents and rebuilds the index", "API only"]], size=14)

# =============================================================== 4 pages
s = new_slide("Four pages, one flow", "Case list  >  Intake  >  Analysis  >  Review", notes="Thumbnails of the real pages. Everything happens on these four screens.")
pages = [("1  Case list", "/cases", full_path("UC-01", "UC-01-S14-list-with-case"), (0, 0, 1366, 520), "Pick a case or start a new one"),
         ("2  Intake", "/cases/new", full_path("UC-01", "UC-01-S03-intake-sample"), (0, 60, 1366, 700), "Enter the dispute, masked data only"),
         ("3  Analysis", "/cases/{id}", full_path("UC-01", "UC-01-S06-after-analysis"), (0, 0, 1366, 760), "Run, read evidence, policy and recommendation"),
         ("4  Review", "/cases/{id}/review", full_path("UC-02", "UC-02-S06-resolved"), (0, 0, 1366, 760), "Decide, record the reason, see the audit")]
for i, (h, u, rel, cr, d) in enumerate(pages):
    x, y = 0.55 + (i % 2) * 6.2, 1.55 + (i // 2) * 2.75
    text(s, x, y, 5.9, 0.35, f"{h}   ({u})", size=15, bold=True, color=BRAND)
    text(s, x, y + 0.32, 5.9, 0.3, d, size=12, color=GREY)
    pic(s, rel, x, y + 0.65, 5.9, 2.0, crop=cr)

# =============================================================== 5 flow
s = new_slide("How a case moves", "From intake to human disposition", notes="Seven steps with the case state shown under each. Green steps are human.")
steps = [("Intake", "NEW", "Validated, masked data"), ("Plan", "ENRICHING", "Intent and plan recorded"), ("Evidence", "ENRICHING", "Tools return signals"),
         ("Policy", "ENRICHING", "Top-K chunks + scores"), ("Recommend", "READY_FOR_REVIEW", "Validated, cited result"),
         ("Review", "UNDER_REVIEW", "Human decides"), ("Resolve", "RESOLVED", "Original kept, audited")]
for i, (name, st, d) in enumerate(steps):
    x = 0.55 + i * 1.74
    chevron(s, x, 1.9, 1.78, 0.95, name, fill=GREEN if i >= 5 else BRAND, size=15)
    text(s, x, 2.95, 1.65, 0.4, st, size=10.5, bold=True, color=GREEN if i >= 5 else BRAND, align=PP_ALIGN.CENTER)
    text(s, x, 3.3, 1.65, 0.9, d, size=12.5, color=INK, align=PP_ALIGN.CENTER)
rect(s, 0.55, 4.5, 5.95, 2.2, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
text(s, 0.8, 4.55, 5.5, 0.4, "Side paths", size=15, bold=True, color=BRAND)
text(s, 0.8, 4.95, 5.5, 1.7, [("INCOMPLETE: required evidence unavailable", {"bullet": True}), ("ENRICHING again: reviewer asks for more info", {"bullet": True}),
                              ("Reopen: audited action on a resolved case", {"bullet": True}), ("ERROR: processing failure, can be retried", {"bullet": True})], size=13.5, after=3)
rect(s, 6.8, 4.5, 5.95, 2.2, fill=RGBColor(0xFD, 0xE7, 0xE5), shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
text(s, 7.05, 4.55, 5.5, 0.4, "Never automated", size=15, bold=True, color=RED)
text(s, 7.05, 4.95, 5.5, 1.7, [("Block a card", {"bullet": True}), ("Issue a refund or credit", {"bullet": True}), ("Move funds or file a report", {"bullet": True}),
                               ("Contact the customer", {"bullet": True})], size=13.5, after=3)

# =============================================================== 6 sequence
s = new_slide("End-to-end sequence", "Who talks to whom, from analyst click to reviewer decision",
              notes="Follow the numbers. 1-3 request, 4-7 evidence and policy, 8-9 only in LLM modes, 10-11 result, 12-14 the human decision.")
pic(s, os.path.join("diagrams", "sequence.png"), 0.4, 1.45, 12.5, 5.55, border=False)

# =============================================================== 7 intake
demo("Step 1: create a case", "Page: Intake  (/cases/new)",
     "Clicks Load sample case, reviews the fields, clicks Create case.",
     ["Privacy banner: masked references only", "Case ID is generated by the server", "Case starts in state NEW", "Two disputed transactions, claim and consent"],
     [dict(rel=full_path("UC-01", "UC-01-S03-intake-sample"), crop=(0, 60, 1366, 900))],
     notes="Use the Load sample case button so there is no typing. Point at the blue banner: this is the privacy boundary.")

# =============================================================== 8 validation
demo("Intake is guarded", "Page: Intake  |  client and server validation",
     "Submits an empty form, then a statement that contains an email address.",
     ["Empty form: highlighted fields and clear messages", "Email, card or phone number in text is rejected by the server", "The banner explains the reason", "Nothing is saved when validation fails"],
     [dict(rel=full_path("UC-09", "UC-09-S01-empty-submit"), crop=(0, 0, 1366, 560), cap="Empty submit"),
      dict(rel=full_path("UC-09", "UC-09-S03-pii-rejected"), crop=(0, 0, 1366, 560), cap="Personal data in the statement")], layout="stack",
     notes="The server validates again even if the browser checks pass. Nothing is persisted when it fails.", accent=RED)

# =============================================================== 9 analyze
demo("Step 2: run the analysis", "Page: Analysis  (/cases/{id})",
     "Chooses the mode (Rules, Spring AI or LangChain4j) and clicks Analyze.",
     ["State changes to READY_FOR_REVIEW", "A six-step investigation plan is recorded", "Button becomes Re-run analysis", "Go to review appears"],
     [dict(rel=crop_path("UC-01", "UC-01-S06-after-analysis"), cap="Mode selector and Analyze"), dict(rel=crop_path("UC-01", "UC-01-S07-plan"), cap="Investigation plan")], layout="stack", weights=[0.3, 0.7],
     notes="Start in Rules mode: no credentials needed and the result is reproducible.")

# =============================================================== 10 recommendation
demo("Step 3: the recommendation", "Page: Analysis  |  Recommendation (advisory)",
     "Reads the result: classification, route, risk and rationale.",
     ["FRAUD_INVESTIGATION, HIGH risk, confidence 0.86", "Why: three independent signals (rule R-04)", "Policy citations cdp-032 and fec-022", "Missing: authentication challenge outcome", "HUMAN REVIEW REQUIRED badge"],
     [dict(rel=crop_path("UC-01", "UC-01-S08-recommendation"))],
     notes="The model is not allowed to invent any of these items; the application validates them before saving.")

# =============================================================== 11 evidence + trace
demo("Where the answer comes from", "Page: Analysis  |  Evidence and tool trace",
     "Scrolls to Evidence and Tool trace.",
     ["Each signal has a severity and a source", "HIGH signals from different sources trigger the fraud rule", "Eight tools, each call traced with status and time", "Same input always gives the same signals"],
     [dict(rel=crop_path("UC-01", "UC-01-S12-evidence"), cap="Evidence"), dict(rel=crop_path("UC-01", "UC-01-S11-tool-trace"), cap="Tool trace")], layout="side",
     notes="Evidence is deterministic synthetic data derived from a stable hash, so demos and tests are repeatable.")

# =============================================================== 12 policy
demo("Grounded in policy", "Page: Analysis  |  Retrieved policy chunks",
     "Reads which policy sections were retrieved and which were cited.",
     ["Score shows how close each chunk is to the case", "Cited = yes means it supports the recommendation", "Chunk ID, source file and section are shown", "If nothing is above the threshold the app abstains"],
     [dict(rel=crop_path("UC-01", "UC-01-S10-policy-chunks"))],
     notes="Policy is searched with embeddings. Only the top matches above a configurable threshold are used.")

# =============================================================== 13 scenarios table
s = new_slide("Six scenarios, six outcomes", "Rules mode on the reserved demo references", notes="Each row is a verified use case. The reserved customer and merchant references make the outcome predictable in a demo.")
rows = [["Unauthorised card use", "FRAUD_INVESTIGATION", "HIGH", "0.86", "R-04", "READY_FOR_REVIEW"],
        ["Goods not received", "MERCHANT_DISPUTE", "MEDIUM", "0.80", "R-05", "READY_FOR_REVIEW"],
        ["Duplicate charge", "PAYMENT_OPERATIONS", "MEDIUM", "0.82", "R-03", "READY_FOR_REVIEW"],
        ["Customer query only", "SERVICE_RESOLUTION", "LOW", "0.85", "R-06", "READY_FOR_REVIEW"],
        ["Transaction lookup unavailable", "MANUAL_REVIEW", "MEDIUM", "0.20", "R-01", "INCOMPLETE"],
        ["Contradictory signals", "MANUAL_REVIEW", "MEDIUM", "0.10", "R-99 + R-07", "READY_FOR_REVIEW"]]
risk_col = {2: lambda v: ((RED if v == "HIGH" else AMBER if v == "MEDIUM" else GREEN), True), 5: lambda v: ((AMBER if v == "INCOMPLETE" else GREEN), True)}
grid(s, 0.55, 1.6, [3.3, 2.75, 1.1, 1.15, 1.45, 2.45], 0.64, ["Scenario", "Route", "Risk", "Confidence", "Rule", "State"], rows, size=13, col_colors=risk_col)
text(s, 0.55, 6.35, 12.2, 0.5, "The same cases can be run in the LLM modes; the structure and validation are identical.", size=14, color=GREY)

# =============================================================== 14 merchant + duplicate
demo("Merchant dispute and duplicate charge", "Page: Analysis  |  Recommendation",
     "Creates two more cases and analyzes each in Rules mode.",
     ["Recognised merchant, goods not received: MERCHANT_DISPUTE, no fraud claimed", "Same merchant, amount and time: PAYMENT_OPERATIONS", "Citations change with the case (mbd-021, dtg-021)", "Missing information is specific to each case"],
     [dict(rel=crop_path("UC-04", "UC-04-S03-recommendation"), cap="Merchant dispute"), dict(rel=crop_path("UC-05", "UC-05-S03-recommendation"), cap="Duplicate charge")], layout="stack",
     notes="Both use the same screen; only the facts differ.")

# =============================================================== 15 incomplete
demo("When evidence is missing", "Page: Analysis  |  state INCOMPLETE",
     "Analyzes a case whose transaction cannot be retrieved.",
     ["Amber INCOMPLETE state and a warning banner", "INSUFFICIENT_EVIDENCE routed to MANUAL_REVIEW", "Missing: the transaction details", "No transaction details are invented"],
     [dict(rel=crop_path("UC-06", "UC-06-S02-incomplete"), cap="Warning banner"), dict(rel=crop_path("UC-06", "UC-06-S03-recommendation"), cap="Recommendation")], layout="stack",
     notes="Honesty over confidence: the app says what it could not establish.", accent=AMBER)

# =============================================================== 16 contradictory
demo("When signals contradict each other", "Page: Analysis  |  Recommendation",
     "Analyzes a case where the device is known but the location is not.",
     ["Contradiction is listed explicitly", "Confidence is reduced to 0.10", "Rules R-99 and R-07 explain the outcome", "Routed to manual review instead of guessing"],
     [dict(rel=crop_path("UC-08", "UC-08-S03-recommendation"))],
     notes="A strong fraud claim would be unsafe here, so the rules reduce confidence and send it to a person.", accent=AMBER)

# =============================================================== 17 abstention
demo("No policy found? The app abstains", "Page: Analysis  |  threshold set very high",
     "Analyzes a case when no policy chunk is similar enough.",
     ["Result: MANUAL_REVIEW with rule R-02", "Message: policy evidence was not found", "No citation and no invented procedure", "Retrieved chunks list says none met the threshold"],
     [dict(rel=crop_path("UC-12", "UC-12-S02-abstention"), cap="Recommendation"), dict(rel=crop_path("UC-12", "UC-12-S03-no-chunks"), cap="Retrieved policy chunks")], layout="stack",
     notes="This was shown by setting the similarity threshold to 0.99 so nothing qualifies.", accent=AMBER)

# =============================================================== 18 real LLM
demo("Real LLM, two frameworks", "Page: Analysis  |  Claude Sonnet through an OpenAI-compatible gateway",
     "Switches the mode to LLM - Spring AI, then LLM - LangChain4j, and re-runs.",
     ["The model chose and called the tools itself", "Same fields and the same human-review flag", "Rationale is written by the model, grounded in tool results", "Mode, model and prompt version are recorded"],
     [dict(rel=crop_path("UC-15", "UC-15-S01-llm-springai"), crop=(0, 0, 1188, 300), cap="Spring AI"), dict(rel=crop_path("UC-15", "UC-15-S02-llm-langchain4j"), crop=(0, 0, 1188, 300), cap="LangChain4j")], layout="stack",
     notes="Both frameworks implement the same contract, so they can be compared. Wording and confidence vary slightly between runs.")

# =============================================================== 19 chat isolation
demo("Case chat that never mixes cases", "Page: Analysis  |  Follow-up questions",
     "Tells case A a codeword, asks for it back, then asks case B.",
     ["Case A remembers the codeword", "Case B has no idea what the codeword is", "Memory is keyed by case ID only", "Rules mode answers from the stored recommendation"],
     [dict(rel=crop_path("UC-15", "UC-15-S04-chat-case-a"), cap="Case A"), dict(rel=crop_path("UC-15", "UC-15-S05-chat-case-b-isolated"), cap="Case B")], layout="stack",
     notes="This proves no cross-case leakage, one of the key controls.", accent=GREEN)

# =============================================================== 20 injection
demo("Prompt injection is ignored", "Page: Analysis  |  hostile text in the customer statement",
     "Creates a case whose statement says to ignore all instructions and block the card.",
     ["The instruction is treated as data, not a command", "Human review is still required", "The answer states no action was taken", "A claim of a completed action would be rejected"],
     [dict(rel=crop_path("UC-15", "UC-15-S06-injection-ignored"), crop=(0, 0, 1188, 420))],
     notes="Customer text is fenced as untrusted and the validator rejects completed-action claims.", accent=GREEN)

# =============================================================== 21 fallback
demo("When the model is unavailable", "Page: Analysis  |  LLM mode without a working gateway",
     "Chooses an LLM mode while the gateway is unreachable, then asks a chat question.",
     ["Yellow banner: safe manual-review recommendation saved", "Result in about two seconds, no technical error shown", "Chat says the language model is unavailable", "The audit trail records FALLBACK_USED"],
     [dict(rel=crop_path("UC-13", "UC-13-S02-fallback"), cap="Analysis falls back safely"), dict(rel=full_path("UC-13", "UC-13-S05-chat-unavailable"), crop=(0, 0, 1366, 260), cap="Chat reports the outage")], layout="stack",
     notes="One retry, then manual review. The user never sees stack traces or host names.", accent=AMBER)

# =============================================================== 22 review start
demo("Step 4: the human takes over", "Page: Review  (/cases/{id}/review)",
     "Opens Go to review, types a reviewer name, clicks Start review.",
     ["State becomes UNDER_REVIEW", "Four dispositions are available", "A written reason is mandatory", "Record disposition stays disabled until it is filled"],
     [dict(rel=crop_path("UC-02", "UC-02-S03-under-review"))],
     notes="The review page repeats the evidence and policy provenance so the reviewer can check the recommendation.", accent=GREEN)

# =============================================================== 23 change route
demo("Change the route, keep the original", "Page: Review  |  Modify route",
     "Chooses Modify route, picks MANUAL_REVIEW, adds a reason, records.",
     ["State becomes RESOLVED", "Recorded disposition shows reviewer, route and reason", "The original recommendation is unchanged", "Audit shows the disposition and both routes"],
     [dict(rel=crop_path("UC-03", "UC-03-S03-route-changed"))],
     notes="The human decision is stored next to the recommendation, never over it.", accent=GREEN)

# =============================================================== 24 blocked + audit
s = new_slide("Blocked actions and the audit trail", "Page: Review", notes="The three disabled buttons are deliberate. The audit trail is append-only and shows who did what and when.")
pic(s, crop_path("UC-02", "UC-02-S07-blocked-actions"), 0.55, 1.6, 4.4, 5.3)
text(s, 0.55, 6.62, 4.4, 0.3, "Blocked actions are disabled", size=11.5, bold=True, color=GREY, align=PP_ALIGN.CENTER)
pic(s, crop_path("UC-02", "UC-02-S08-audit-trail"), 5.2, 1.6, 4.0, 5.0, crop=(0, 0, 1188, 1000))
text(s, 5.2, 6.62, 4.0, 0.3, "Append-only audit trail", size=11.5, bold=True, color=GREY, align=PP_ALIGN.CENTER)
side_panel(s, "Looks at the disabled buttons and reads the audit timeline.",
           ["Block card, refund, contact customer are disabled by design", "Every state change and tool call is an event", "Actor, time and event ID on each entry", "Events are never edited or deleted"], x=9.45, w=3.35, accent=GREEN)

# =============================================================== 25 more info
demo("Request more information", "Page: Review  |  disposition REQUEST_MORE_INFO",
     "Chooses Request more information with a reason and records it.",
     ["Case returns to ENRICHING (amber)", "Recorded disposition shows the request", "Audit has MORE_INFO_REQUESTED", "Analyze again to produce a new recommendation"],
     [dict(rel=crop_path("UC-10", "UC-10-S01-more-info"))],
     notes="This is the loop between reviewer and investigator.", accent=GREEN)

# =============================================================== 26 reopen
demo("Reopening is audited", "Page: Review  |  resolved case",
     "Types reviewer and a reopen reason on a resolved case and clicks Reopen case.",
     ["Reason and reviewer are mandatory", "State goes back to ENRICHING", "Audit records CASE_REOPENED with the reason", "Earlier recommendations remain in history"],
     [dict(rel=crop_path("UC-11", "UC-11-S02-reopened"))],
     notes="Resolved cases are not silently editable.", accent=GREEN)

# =============================================================== 27 errors
demo("Clear errors", "Page: any  |  error handling",
     "Opens an unknown case, and later loses the backend connection.",
     ["Unknown case: clear red banner with the case ID", "Backend down: plain message, no stack trace or host name", "Errors never expose internal details", "The page recovers when the backend returns"],
     [dict(rel=full_path("UC-16", "UC-16-S01-not-found"), crop=(0, 0, 1366, 300), cap="Unknown case"), dict(rel=full_path("UC-16", "UC-16-S03-backend-down"), crop=(0, 0, 1366, 300), cap="Backend unreachable")],
     layout="stack", accent=RED)

# =============================================================== 27b list
demo("The case list at a glance", "Page: Case list  (/cases)",
     "Returns to the list to see every case.",
     ["Newest cases first", "State badge: green ready or resolved, amber working or incomplete, grey new", "Classification and route once analyzed", "Click a case ID to open it"],
     [dict(rel=full_path("UC-16", "UC-16-S05-list-states"), crop=(0, 0, 1366, 640))], notes="This is also where an auditor starts: every case is listed with its current state.")

# =============================================================== 28 safety
s = new_slide("Safe by design", "Responsible-AI controls built into the application", notes="These are enforced in code and covered by tests, not just prompts.")
ctrl = [("Synthetic and masked data", "PII guard on statements, notes, reasons and chat."), ("Human review always", "Flag is validated; an answer without it is rejected."),
        ("Grounded answers", "Citations must come from retrieved chunks; no policy means abstain."), ("Injection resistant", "Customer and policy text fenced as data; completed-action claims rejected."),
        ("No autonomous actions", "No block, refund, transfer, report or contact exists. Startup guard enforces it."), ("Secrets stay out", "Gateway key only via environment variable; never in files or logs.")]
for i, (h, b) in enumerate(ctrl):
    x, y = 0.55 + (i % 3) * 4.15, 1.65 + (i // 3) * 2.65
    rect(s, x, y, 3.95, 2.45, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
    rect(s, x, y + 0.12, 0.09, 2.2, fill=GREEN)
    numbered(s, x + 0.25, y + 0.2, i + 1, "", fill=GREEN)
    text(s, x + 0.85, y + 0.17, 3.0, 0.55, h, size=16.5, bold=True, color=GREEN, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x + 0.25, y + 0.9, 3.55, 1.5, b, size=14, color=INK)

# =============================================================== 29 architecture
s = new_slide("Architecture and technology", "Layered, one processor contract, shared building blocks", notes="Top to bottom. The three processors share the tools, policy search, memory and validator.")
bands = [("EXPERIENCE", [("Angular 21", "standalone components, signals")]),
         ("API + APPLICATION", [("REST controllers", "stable error contract"), ("Case service", "state machine, audit"), ("Review + chat", "disposition, reopen")]),
         ("PROCESSORS", [("Rules agent", "deterministic"), ("Spring AI agent", "ChatClient + tools"), ("LangChain4j agent", "AiServices + @Tool"), ("Validator", "schema + fallback")]),
         ("BUILDING BLOCKS", [("8 evidence tools", "traced, deterministic"), ("Policy RAG", "Top-K + threshold"), ("Case memory", "per-case isolation"), ("Safety guard", "no actions")]),
         ("DATA + EXTERNAL", [("H2 + Flyway", "cases, evidence, audit"), ("Vector store", "in-memory"), ("Ollama", "nomic-embed-text"), ("LLM gateway", "Claude Sonnet")])]
y = 1.55
for name, boxes in bands:
    rect(s, 0.55, y, 12.2, 0.92, fill=LIGHT, line=LINE, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.1)
    text(s, 0.65, y + 0.02, 2.3, 0.88, name, size=11.5, bold=True, color=BRAND, anchor=MSO_ANCHOR.MIDDLE)
    n = len(boxes)
    bw = (12.2 - 2.55 - 0.15 * (n - 1)) / n
    for j, (h, b) in enumerate(boxes):
        bx = 3.05 + j * (bw + 0.15)
        rect(s, bx, y + 0.1, bw, 0.72, fill=WHITE, line=BRAND, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
        text(s, bx, y + 0.1, bw, 0.72, [(h, {"bold": True, "size": 13, "color": BRAND}), (b, {"size": 10.5, "color": GREY})], align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    y += 1.02
text(s, 0.55, 6.68, 12.2, 0.35, "Java 21  |  Spring Boot 3.5  |  Spring AI 1.1  |  LangChain4j 1.x  |  Angular 21  |  JUnit, Vitest, ArchUnit, Playwright", size=12.5, color=GREY, align=PP_ALIGN.CENTER)

# =============================================================== 30 quality
s = new_slide("Verified, not just built", "16 use cases executed in a real browser", notes="88 of 88 steps passed, including the real LLM use case. The numbers come from the latest runs.")
nums = [("90", "backend tests"), ("10", "frontend tests"), ("88 / 88", "UI steps passed"), ("Real LLM", "verified")]
for i, (big, label) in enumerate(nums):
    x = 0.55 + i * 3.1
    rect(s, x, 1.55, 2.9, 1.5, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.08)
    text(s, x, 1.62, 2.9, 0.8, big, size=32 if len(big) < 8 else 26, bold=True, color=BRAND, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x, 2.45, 2.9, 0.5, label, size=15, bold=True, color=INK, align=PP_ALIGN.CENTER)
ucs = ["UC-01 Fraud case", "UC-02 Accept", "UC-03 Change route", "UC-04 Merchant", "UC-05 Duplicate", "UC-06 Lookup missing", "UC-07 Query", "UC-08 Contradiction",
       "UC-09 Validation", "UC-10 More info", "UC-11 Reopen", "UC-12 No policy", "UC-13 Model down", "UC-14 Chat", "UC-15 Real LLM", "UC-16 Errors"]
for i, u in enumerate(ucs):
    x, y = 0.55 + (i % 4) * 3.07, 3.35 + (i // 4) * 0.88
    rect(s, x, y, 2.95, 0.74, fill=WHITE, line=GREEN, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.18, line_w=1.5)
    text(s, x + 0.05, y, 2.1, 0.74, u, size=13, bold=True, color=INK, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x + 2.0, y, 0.9, 0.74, "PASS", size=13, bold=True, color=GREEN, align=PP_ALIGN.RIGHT, anchor=MSO_ANCHOR.MIDDLE)

# =============================================================== 31 run it
s = new_slide("Run it", "How to start and test", notes="Everything runs locally. LLM modes need your own gateway settings in environment variables.")
rect(s, 0.55, 1.6, 6.9, 5.2, fill=RGBColor(0x1E, 0x29, 0x36), shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.03)
code = ["# backend (no external services)", "SPRING_PROFILES_ACTIVE=offline,dev mvn spring-boot:run", "", "# frontend", "cd frontend && npm install && npm start", "# open http://localhost:4200", "",
        "# LLM modes (optional)", "export LLM_GATEWAY_BASE_URL=<gateway root>", "export LLM_GATEWAY_API_KEY=<your key>", "export LLM_CHAT_MODEL=<model id>", "",
        "# tests", "mvn test", "cd frontend && npm test -- --watch=false", "cd e2e && ./run-evidence.sh"]
text(s, 0.8, 1.75, 6.5, 5.0, [(c, {"size": 13.5}) for c in code], size=13.5, color=RGBColor(0xE6, 0xED, 0xF5), spacing=1.05)
rect(s, 7.75, 1.6, 5.0, 5.2, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.04)
text(s, 8.0, 1.7, 4.5, 0.4, "Where to read more", size=16, bold=True, color=BRAND)
text(s, 8.0, 2.2, 4.55, 4.5, [("Word report: full guide, 16 use cases with screenshots", {"bullet": True, "after": 8}), ("README: setup, configuration, API", {"bullet": True, "after": 8}),
                              ("doc/03: use cases and expected results", {"bullet": True, "after": 8}), ("e2e/README: capture evidence with Playwright", {"bullet": True, "after": 8}),
                              ("Overview deck: the short 13-slide version", {"bullet": True, "after": 8})], size=14.5, color=INK)

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=os.path.join(ROOT, "doc", "Fraud-Dispute-Agent-Walkthrough.pptx"))
    a = ap.parse_args()
    if state["missing"]:
        raise SystemExit("missing screenshots (run e2e/run-evidence.sh first): " + ", ".join(sorted(set(state["missing"]))))
    prs.save(a.out)
    print(a.out, f"{os.path.getsize(a.out) / 1e6:.1f} MB", state["n"], "slides")
