#!/usr/bin/env python3
"""Builds the short overview deck (PPTX) from native shapes plus screenshots/diagrams under doc/evidence.

Usage: python3 e2e/tools/build_deck.py [--out PATH]
Run e2e/run-evidence.sh and the diagram specs first so the images exist. No credentials are used.
"""
import argparse
import os

import io

from PIL import Image
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.util import Emu, Inches, Pt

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
state = {"n": 0}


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
    """content: str or list of str / (str, dict) paragraphs. Paragraph dict keys: size, bold, color, bullet."""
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
        runs = [(txt, {})] if "runs" not in opt else opt["runs"]
        prefix = "\u2022  " if opt.get("bullet") else ""
        first = True
        for rt, ro in runs:
            r = p.add_run()
            r.text = (prefix if first else "") + rt
            first = False
            r.font.name = FONT
            r.font.size = Pt(ro.get("size", opt.get("size", size)))
            r.font.bold = ro.get("bold", opt.get("bold", bold))
            r.font.color.rgb = ro.get("color", opt.get("color", color))
    return shape


def new_slide(title, subtitle=None, notes=None, dark=False):
    s = prs.slides.add_slide(BLANK)
    state["n"] += 1
    bg = s.background.fill
    bg.solid()
    bg.fore_color.rgb = BRAND_DARK if dark else WHITE
    if not dark:
        rect(s, 0, 0, 13.333, 0.12, fill=BRAND)
        text(s, 0.55, 0.32, 12.2, 0.7, title, size=32, bold=True, color=BRAND)
        if subtitle:
            text(s, 0.55, 1.0, 12.2, 0.5, subtitle, size=17, color=GREY)
        text(s, 0.55, 7.05, 9, 0.3, "Payment Fraud & Dispute Agent  |  training project, synthetic data only", size=10, color=GREY)
        text(s, 12.0, 7.05, 0.8, 0.3, str(state["n"]), size=10, color=GREY, align=PP_ALIGN.RIGHT)
    if notes:
        s.notes_slide.notes_text_frame.text = notes
    return s


def card(slide, x, y, w, h, head, body, accent=BRAND, head_size=17, body_size=13.5, num=None):
    rect(slide, x, y, w, h, fill=LIGHT, line=None, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
    rect(slide, x, y + 0.12, 0.09, h - 0.24, fill=accent)
    hx = x + 0.25
    if num is not None:
        c = rect(slide, x + 0.22, y + 0.17, 0.42, 0.42, fill=accent, shape=MSO_SHAPE.OVAL)
        text(slide, 0, 0, 0, 0, str(num), size=14, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, shape=c)
        hx = x + 0.75
    text(slide, hx, y + 0.12, w - (hx - x) - 0.15, 0.5, head, size=head_size, bold=True, color=accent, anchor=MSO_ANCHOR.MIDDLE)
    text(slide, x + 0.25, y + 0.68, w - 0.4, h - 0.78, body, size=body_size, color=INK)


def pic(slide, rel, x, y, w, h, border=True, align="center", crop=None):
    path = os.path.join(EVID, rel)
    im = Image.open(path).convert("RGB")
    if crop:
        im = im.crop(crop)
    iw, ih = im.size
    buf = io.BytesIO()
    im.save(buf, "PNG")
    buf.seek(0)
    scale = min(w / iw, h / ih)
    pw, ph = iw * scale, ih * scale
    px = x + (w - pw) / 2 if align == "center" else x
    py = y
    if border:
        rect(slide, px - 0.03, py - 0.03, pw + 0.06, ph + 0.06, fill=None, line=LINE, line_w=1.25)
    slide.shapes.add_picture(buf, Inches(px), Inches(py), Inches(pw), Inches(ph))
    return px, py, pw, ph


def chevron(slide, x, y, w, h, label, fill=BRAND, size=14):
    s = rect(slide, x, y, w, h, fill=fill, shape=MSO_SHAPE.PENTAGON)
    text(slide, 0, 0, 0, 0, label, size=size, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, shape=s)
    return s


# ------------------------------------------------------------------ 1 title
s = new_slide("", dark=True, notes="Open with the one-line value: the assistant recommends, a person decides. Everything shown is synthetic data.")
rect(s, 0, 5.1, 13.333, 0.06, fill=RGBColor(0x4A, 0x9B, 0xE0))
text(s, 0.8, 1.55, 11.8, 2.2, ["Payment Fraud Investigation", "& Dispute Resolution Agent"], size=46, bold=True, color=WHITE, spacing=0.95)
text(s, 0.8, 3.75, 11.5, 0.9, "An explainable, human-in-the-loop AI assistant for card-dispute triage", size=22, color=RGBColor(0xCF, 0xE2, 0xF5))
text(s, 0.8, 5.35, 11.8, 0.5, "Spring Boot  |  Spring AI  |  LangChain4j  |  Angular 21  |  H2 + Flyway", size=16, color=WHITE)
text(s, 0.8, 5.85, 11.8, 0.5, "Banking & Financial Services capstone  |  synthetic data only", size=14, color=RGBColor(0xA9, 0xC4, 0xE0))

# ------------------------------------------------------------------ 2 problem
s = new_slide("The problem and the idea", "Dispute teams lose time finding evidence and the right procedure, and struggle to explain decisions later",
              notes="Three pains on the left, one idea on the right. Stress: it does not replace the analyst, it removes the searching and writes down why.")
for i, (h, b) in enumerate([("Evidence is scattered", "Transaction, customer, device, merchant and history live in different systems."),
                            ("Policy is hard to apply consistently", "Analysts must find the right procedure and the right queue for every case."),
                            ("Decisions are hard to explain", "Why was this routed here? What was checked? Who decided?")]):
    card(s, 0.55, 1.75 + i * 1.7, 6.0, 1.5, h, b, accent=RED, num=i + 1)
rect(s, 7.0, 1.75, 5.8, 4.9, fill=BRAND, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.04)
text(s, 7.3, 2.0, 5.2, 0.5, "THE IDEA", size=14, bold=True, color=RGBColor(0xA9, 0xC4, 0xE0))
text(s, 7.3, 2.5, 5.2, 2.6, ["The assistant gathers the evidence, finds the policy and recommends the next route,", ("and a human reviewer makes the decision.", {"bold": True})], size=24, color=WHITE, spacing=1.05, after=8)
text(s, 7.3, 5.2, 5.2, 1.3, [("Every step is traced and audited.", {"bullet": True}), ("Nothing is executed automatically.", {"bullet": True})], size=17, color=RGBColor(0xCF, 0xE2, 0xF5), after=4)

# ------------------------------------------------------------------ 3 features
s = new_slide("What the application does", "Six capabilities, one workflow", notes="Walk the six tiles left to right. Each one maps to a screen in the live demo.")
feats = [("Guided intake", "Masked references only. Emails, card numbers and phone numbers are rejected. Server creates the case ID."),
         ("Evidence tools", "8 approved, deterministic tools. Every call is traced with status and duration."),
         ("Policy retrieval (RAG)", "Finds the applicable procedure, shows source, section and score, and abstains when nothing is relevant."),
         ("Recommendation", "Classification, risk, route, confidence, rationale, citations and missing information."),
         ("Human review", "Accept, change route, request more info or reject, always with a written reason."),
         ("Case chat + audit", "Follow-up questions that never mix cases, plus an append-only audit trail.")]
for i, (h, b) in enumerate(feats):
    card(s, 0.55 + (i % 3) * 4.15, 1.75 + (i // 3) * 2.6, 3.95, 2.4, h, b, num=i + 1, body_size=14)

# ------------------------------------------------------------------ 4 flow
s = new_slide("How it works at a glance", "From dispute intake to human disposition", notes="Seven steps. The state names under each step are what the user sees as the badge on the case page.")
steps = [("Intake", "NEW", "Validated, masked data"), ("Plan", "ENRICHING", "Intent and plan recorded"), ("Evidence", "ENRICHING", "Tools return signals"),
         ("Policy", "ENRICHING", "Top-K chunks + scores"), ("Recommend", "READY_FOR_REVIEW", "Validated, cited result"),
         ("Review", "UNDER_REVIEW", "Human decides"), ("Resolve", "RESOLVED", "Original kept, audited")]
w = 1.78
for i, (name, st, d) in enumerate(steps):
    x = 0.55 + i * 1.74
    chevron(s, x, 2.0, w, 0.95, name, fill=GREEN if i >= 5 else BRAND, size=15)
    text(s, x, 3.05, 1.65, 0.4, st, size=10.5, bold=True, color=GREEN if i >= 5 else BRAND, align=PP_ALIGN.CENTER)
    text(s, x, 3.4, 1.65, 0.9, d, size=12.5, color=INK, align=PP_ALIGN.CENTER)
rect(s, 0.55, 4.55, 12.2, 1.0, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
text(s, 0.8, 4.6, 11.7, 0.9, [("Three interchangeable ways to analyse:", {"bold": True, "color": BRAND, "size": 16}),
                              "Rules (no model)   |   LLM with Spring AI   |   LLM with LangChain4j   ->  same tools, same policy, same validation, same output"], size=15, anchor=MSO_ANCHOR.MIDDLE)
rect(s, 0.55, 5.8, 12.2, 0.95, fill=RGBColor(0xFD, 0xE7, 0xE5), shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
text(s, 0.8, 5.85, 11.7, 0.85, [("Never automated:", {"bold": True, "color": RED, "size": 16}), "block a card   |   issue a refund   |   move funds   |   file a report   |   contact the customer"],
     size=15, anchor=MSO_ANCHOR.MIDDLE)

# ------------------------------------------------------------------ 5 sequence
s = new_slide("End-to-end sequence", "Who talks to whom, from analyst click to reviewer decision",
              notes="Follow the numbers. 1-3 request, 4-7 evidence and policy, 8-9 only when an LLM mode is chosen, 10-11 result, 12-14 the human decision. If the model fails the agent returns a safe manual-review result.")
pic(s, os.path.join("diagrams", "sequence.png"), 0.4, 1.45, 12.5, 5.55, border=False)

# ------------------------------------------------------------------ 6 modes
s = new_slide("Three modes, one contract", "Switch per request in the UI", notes="Rules mode is the reproducible baseline and works with no credentials. The two LLM modes implement the same interface, so they can be compared fairly.")
modes = [("Rules", "No model needed", ["Deterministic rules R-01 to R-07", "Rule IDs and facts listed", "Same input, same result", "Safe baseline and fallback"], GREEN),
         ("LLM: Spring AI", "Baseline LLM implementation", ["ChatClient with tool calling", "Prompt templates, chat memory", "JSON parsed and validated", "Claude Sonnet via gateway"], BRAND),
         ("LLM: LangChain4j", "Comparison implementation", ["AiServices with @Tool methods", "MessageWindowChatMemory", "Same tools and policy", "Same validation and output"], AMBER)]
for i, (h, sub, items, col) in enumerate(modes):
    x = 0.55 + i * 4.15
    rect(s, x, 1.7, 3.95, 3.6, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.05)
    rect(s, x, 1.7, 3.95, 0.95, fill=col, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
    text(s, x + 0.2, 1.72, 3.6, 0.55, h, size=22, bold=True, color=WHITE, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x + 0.2, 2.2, 3.6, 0.4, sub, size=13, color=WHITE)
    text(s, x + 0.25, 2.85, 3.5, 2.4, [(t, {"bullet": True}) for t in items], size=15, after=6)
rect(s, 0.55, 5.55, 12.2, 1.2, fill=BRAND, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.1)
text(s, 0.8, 5.6, 11.7, 1.1, [("Safe failure", {"bold": True, "size": 17}), "Model down, malformed JSON, invented citation or claimed action? One retry, then a clear manual-review recommendation. No technical error shown."],
     size=15, color=WHITE, anchor=MSO_ANCHOR.MIDDLE)

# ------------------------------------------------------------------ 7 recommendation
s = new_slide("Explainable by design", "The recommendation is advisory, grounded and complete", notes="Point at: route and risk, the rationale, the evidence list with sources, the citations, and the missing-information list. Say: the model is not allowed to invent any of these.")
pic(s, os.path.join("UC-01", "crops", "UC-01-S08-recommendation.png"), 0.55, 1.65, 8.9, 4.3)
rect(s, 0.55, 6.0, 8.9, 0.85, fill=BRAND, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.15)
text(s, 0.75, 6.0, 8.5, 0.85, "Shown in Rules mode. The LLM modes return the same structure: same fields, same validation, same human-review flag.", size=14.5, color=WHITE, anchor=MSO_ANCHOR.MIDDLE)
pts = [("Route, risk, confidence", "FRAUD_INVESTIGATION, HIGH, 0.86"), ("Why", "3 independent high-severity signals (rule R-04)"),
       ("Grounded", "Cited policy: cdp-032, fec-022"), ("Honest", "Missing: authentication outcome"), ("Always", "HUMAN REVIEW REQUIRED")]
for i, (h, b) in enumerate(pts):
    y = 1.65 + i * 1.04
    rect(s, 9.75, y, 3.05, 0.92, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
    text(s, 9.85, y + 0.03, 2.9, 0.85, [(h, {"bold": True, "color": BRAND, "size": 14.5}), (b, {"size": 12.5})], anchor=MSO_ANCHOR.MIDDLE)

# ------------------------------------------------------------------ 8 traceability
s = new_slide("Every claim is traceable", "Which tool, which policy section, which score", notes="Left: the tool trace shows exactly which tools ran, their status and duration. Right: the policy chunks with similarity scores and which ones were cited.")
pic(s, os.path.join("UC-01", "crops", "UC-01-S11-tool-trace.png"), 0.55, 1.65, 4.9, 4.7)
text(s, 0.55, 6.4, 4.9, 0.5, "Tool trace: status and duration of every call", size=13, color=GREY, align=PP_ALIGN.CENTER)
pic(s, os.path.join("UC-01", "crops", "UC-01-S10-policy-chunks.png"), 5.75, 1.65, 4.7, 4.7, crop=(0, 0, 415, 416))
text(s, 5.75, 6.4, 4.7, 0.5, "Retrieved policy: source, section, score, cited", size=13, color=GREY, align=PP_ALIGN.CENTER)
for i, (big, small) in enumerate([("8", "tools called, all OK"), ("4", "policy chunks above threshold"), ("2", "cited in the recommendation")]):
    y = 1.65 + i * 1.62
    rect(s, 10.75, y, 2.05, 1.45, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.1)
    text(s, 10.75, y + 0.08, 2.05, 0.7, big, size=34, bold=True, color=BRAND, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, 10.8, y + 0.78, 1.95, 0.6, small, size=12.5, color=INK, align=PP_ALIGN.CENTER)

# ------------------------------------------------------------------ 9 human
s = new_slide("The human stays in control", "Review, decide, and keep the audit trail", notes="Show the review page: start review, choose a disposition, enter the reason. Note the three disabled buttons. After resolving, the original recommendation is unchanged and the audit trail lists every event.")
pic(s, os.path.join("UC-02", "crops", "UC-02-S07-blocked-actions.png"), 0.55, 1.6, 4.5, 5.3)
bul = [("Four dispositions", "Accept, modify route, request more information, reject"), ("Reason is mandatory", "Recorded with reviewer and time"),
       ("Original is kept", "The recommendation is never overwritten"), ("Blocked by design", "Block card, refund, contact customer are disabled"),
       ("Append-only audit", "Every state change, tool call and decision")]
for i, (h, b) in enumerate(bul):
    y = 1.65 + i * 1.04
    rect(s, 5.4, y, 7.4, 0.92, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
    text(s, 5.6, y + 0.03, 7.0, 0.85, [(h, {"bold": True, "color": GREEN, "size": 17}), (b, {"size": 14.5})], anchor=MSO_ANCHOR.MIDDLE)

# ------------------------------------------------------------------ 10 safety
s = new_slide("Safe by design", "Responsible-AI controls built into the application", notes="These are enforced in code and covered by tests, not just prompts. Mention the startup guard and the validator.")
ctrl = [("Synthetic and masked data", "PII guard on statements, notes, reasons and chat. Masked references only."),
        ("Human review always", "Flag is validated. A model answer without it is rejected."),
        ("Grounded answers", "Citations must come from chunks actually retrieved. No policy above threshold: abstain."),
        ("Prompt-injection resistant", "Customer and policy text fenced as data. Claims of completed actions are rejected."),
        ("No autonomous actions", "No block, refund, transfer, report or contact exists in the code. Startup guard enforces it."),
        ("Secrets stay out", "Gateway key only via environment variable. Nothing in files, logs or reports.")]
for i, (h, b) in enumerate(ctrl):
    card(s, 0.55 + (i % 3) * 4.15, 1.75 + (i // 3) * 2.6, 3.95, 2.4, h, b, accent=GREEN, body_size=14)

# ------------------------------------------------------------------ 11 architecture
s = new_slide("Architecture and technology", "Layered, with one processor contract and shared building blocks", notes="Top to bottom: UI, API, application services, the three processors, shared tools/policy/memory/validation, and the data and external services.")
bands = [("EXPERIENCE", [("Angular 21", "standalone components, signals")], LIGHT),
         ("API + APPLICATION", [("REST controllers", "stable error contract"), ("Case service", "state machine, audit"), ("Review + chat", "disposition, reopen")], LIGHT),
         ("PROCESSORS (one interface)", [("Rules agent", "deterministic"), ("Spring AI agent", "ChatClient + tools"), ("LangChain4j agent", "AiServices + @Tool"), ("Validator", "schema + fallback")], LIGHT),
         ("SHARED BUILDING BLOCKS", [("8 evidence tools", "traced, deterministic"), ("Policy RAG", "Top-K + threshold"), ("Case memory", "per-case isolation"), ("Safety guard", "no actions")], LIGHT),
         ("DATA + EXTERNAL", [("H2 + Flyway", "cases, evidence, audit"), ("Vector store", "in-memory"), ("Ollama", "nomic-embed-text"), ("LLM gateway", "Claude Sonnet")], RGBColor(0xF1, 0xF4, 0xF8))]
y = 1.55
for name, boxes, fill in bands:
    rect(s, 0.55, y, 12.2, 0.92, fill=fill, line=LINE, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.1)
    text(s, 0.65, y + 0.02, 2.3, 0.88, name, size=11.5, bold=True, color=BRAND, anchor=MSO_ANCHOR.MIDDLE)
    n = len(boxes)
    avail = 12.2 - 2.55
    bw = (avail - 0.15 * (n - 1)) / n
    for j, (h, b) in enumerate(boxes):
        bx = 3.05 + j * (bw + 0.15)
        rect(s, bx, y + 0.1, bw, 0.72, fill=WHITE, line=BRAND, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.12)
        text(s, bx, y + 0.1, bw, 0.72, [(h, {"bold": True, "size": 13, "color": BRAND}), (b, {"size": 10.5, "color": GREY})], align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    y += 1.02
text(s, 0.55, 6.68, 12.2, 0.35, "Java 21  |  Spring Boot 3.5  |  Spring AI 1.1  |  LangChain4j 1.x  |  Angular 21  |  JUnit, Vitest, ArchUnit, Playwright", size=12.5, color=GREY, align=PP_ALIGN.CENTER)

# ------------------------------------------------------------------ 12 quality
s = new_slide("Verified, not just built", "Automated tests, browser evidence and a real-gateway run", notes="Numbers come from the latest runs. The real LLM run used Claude Sonnet through an OpenAI-compatible gateway; failure paths are covered by scripted-model tests.")
nums = [("90", "backend tests", "unit, API, RAG, memory, architecture"), ("10", "frontend tests", "Angular unit tests"), ("88 / 88", "UI steps passed", "16 use cases in Chrome, screenshots as evidence"),
        ("Real LLM", "verified", "Spring AI and LangChain4j on Claude Sonnet")]
for i, (big, label, sub) in enumerate(nums):
    x = 0.55 + i * 3.1
    rect(s, x, 1.8, 2.9, 2.7, fill=LIGHT, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
    text(s, x, 1.95, 2.9, 1.0, big, size=38 if len(big) < 8 else 30, bold=True, color=BRAND, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x, 2.95, 2.9, 0.5, label, size=17, bold=True, color=INK, align=PP_ALIGN.CENTER)
    text(s, x + 0.15, 3.45, 2.6, 0.95, sub, size=12.5, color=GREY, align=PP_ALIGN.CENTER)
rect(s, 0.55, 4.8, 12.2, 1.75, fill=WHITE, line=LINE, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.06)
text(s, 0.8, 4.85, 11.7, 0.45, "Testing found real issues, now fixed", size=16, bold=True, color=BRAND)
text(s, 0.8, 5.3, 11.7, 1.4, [("A gateway outage hung analysis for minutes; the fallback now appears in about 2 seconds", {"bullet": True}),
                              ("The model rejected a temperature parameter; it is no longer sent unless configured", {"bullet": True}),
                              ("A validator wrongly rejected answers that said the customer was not contacted; it is now negation-aware", {"bullet": True})], size=13.5, after=3)

# ------------------------------------------------------------------ 13 demo
s = new_slide("See it in five minutes", "Suggested live demo and how to run it", notes="Use the sample case button so no typing is needed. Finish on the audit trail.")
demo = ["Load the sample case and create it", "Analyze in Rules mode: plan, route, evidence", "Open policy chunks and tool trace", "Switch to an LLM mode and compare", "Review: change the route, add a reason", "Show the audit trail and blocked actions"]
for i, t in enumerate(demo):
    y = 1.7 + i * 0.82
    c = rect(s, 0.6, y + 0.06, 0.52, 0.52, fill=BRAND, shape=MSO_SHAPE.OVAL)
    text(s, 0, 0, 0, 0, str(i + 1), size=16, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, shape=c)
    text(s, 1.3, y, 5.6, 0.65, t, size=17, anchor=MSO_ANCHOR.MIDDLE)
rect(s, 7.3, 1.7, 5.5, 4.95, fill=RGBColor(0x1E, 0x29, 0x36), shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.04)
text(s, 7.55, 1.85, 5.0, 0.4, "RUN IT", size=13, bold=True, color=RGBColor(0x8F, 0xB8, 0xE0))
code = ["# backend (no external services)", "SPRING_PROFILES_ACTIVE=offline,dev \\", "  mvn spring-boot:run", "", "# frontend", "cd frontend && npm install", "npm start      # localhost:4200", "", "# LLM modes: export gateway settings", "# LLM_GATEWAY_BASE_URL / _API_KEY / LLM_CHAT_MODEL"]
text(s, 7.55, 2.3, 5.1, 3.6, [(c_, {"size": 13}) for c_ in code], size=13, color=RGBColor(0xE6, 0xED, 0xF5), spacing=1.05)
for p in s.shapes:
    pass
text(s, 7.55, 5.95, 5.1, 0.6, "Full guide, 16 use cases and screenshots are in the Word report.", size=13, color=RGBColor(0xA9, 0xC4, 0xE0))

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=os.path.join(ROOT, "doc", "Fraud-Dispute-Agent-Overview.pptx"))
    a = ap.parse_args()
    for f in ("UC-01/crops/UC-01-S08-recommendation.png", "UC-01/crops/UC-01-S11-tool-trace.png", "UC-01/crops/UC-01-S10-policy-chunks.png", "UC-02/crops/UC-02-S07-blocked-actions.png", "diagrams/sequence.png"):
        assert os.path.exists(os.path.join(EVID, f)), f"missing {f}; run e2e/run-evidence.sh and the diagram specs first"
    prs.save(a.out)
    print(a.out, f"{os.path.getsize(a.out) / 1e6:.1f} MB", state["n"], "slides")
