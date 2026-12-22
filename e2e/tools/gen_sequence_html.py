#!/usr/bin/env python3
"""Generates diagrams/sequence.html (high-level sequence diagram used in the overview deck)."""
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "diagrams", "sequence.html")
P = [("User", "Analyst / Reviewer"), ("UI", "Angular UI"), ("API", "Spring Boot API"), ("AGENT", "Agent<br>Rules | Spring AI | LangChain4j"),
     ("TOOLS", "Evidence tools (8)"), ("RAG", "Policy search (RAG)"), ("LLM", "LLM gateway")]
W, TOP, X0, DX = 1450, 96, 112, 204
xs = {k: X0 + i * DX for i, (k, _) in enumerate(P)}
BLUE, GREY, AMBER, GREEN = "#0b4f8a", "#6b7886", "#b07400", "#1a7f37"
msgs = [
    ("User", "UI", "Enter case, choose mode, click Analyze", BLUE, False),
    ("UI", "API", "Create + analyze (masked data validated)", BLUE, False),
    ("API", "AGENT", "analyze(case)   state: ENRICHING", BLUE, False),
    ("AGENT", "TOOLS", "Call approved tools (every call traced)", BLUE, False),
    ("TOOLS", "AGENT", "Signals + provenance", GREY, True),
    ("AGENT", "RAG", "Search policy: Top-K above threshold", BLUE, False),
    ("RAG", "AGENT", "Chunks + scores (none = abstain)", GREY, True),
    ("AGENT", "LLM", "Prompt + tools  (LLM modes only)", AMBER, False),
    ("LLM", "AGENT", "Structured JSON answer", AMBER, True),
    ("AGENT", "API", "Validated recommendation, human review = true", GREY, True),
    ("API", "UI", "Plan, evidence, citations, route   READY_FOR_REVIEW", GREY, True),
    ("User", "UI", "Reviewer: accept / change / more info + reason", GREEN, False),
    ("UI", "API", "Record disposition (append audit events)", GREEN, False),
    ("API", "UI", "RESOLVED; original recommendation kept", GREY, True),
]
STEP, Y0 = 35, TOP + 50
H = Y0 + STEP * len(msgs) + 96
svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" font-family="Segoe UI, Roboto, DejaVu Sans, sans-serif">',
       '<defs>' + ''.join(f'<marker id="a{c[1:]}" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{c}"/></marker>' for c in (BLUE, GREY, AMBER, GREEN)) + '</defs>',
       f'<rect width="{W}" height="{H}" fill="#ffffff"/>']
for k, label in P:
    x = xs[k]
    svg.append(f'<line x1="{x}" y1="{TOP}" x2="{x}" y2="{H - 70}" stroke="#c9d3df" stroke-width="2" stroke-dasharray="6,6"/>')
    parts = label.split("<br>")
    h = 46 if len(parts) == 1 else 62
    svg.append(f'<rect x="{x - 99}" y="{TOP - h - 8}" width="198" height="{h}" rx="10" fill="#0b4f8a"/>')
    for i, t in enumerate(parts):
        cy = TOP - h - 8 + (h / 2) + (i - (len(parts) - 1) / 2) * 20 + 6
        svg.append(f'<text x="{x}" y="{cy}" text-anchor="middle" fill="#fff" font-size="{16 if i == 0 else 10.5}" font-weight="{700 if i == 0 else 400}">{t}</text>')
svg.append(f'<rect x="{xs["LLM"] - 62}" y="{Y0 + 7 * STEP - 22}" width="124" height="{2 * STEP + 6}" rx="8" fill="#fff4d6" opacity="0.8"/>')
for i, (a, b, label, color, dashed) in enumerate(msgs):
    y = Y0 + i * STEP
    x1, x2 = xs[a], xs[b]
    d = 1 if x2 > x1 else -1
    svg.append(f'<line x1="{x1 + 6 * d}" y1="{y}" x2="{x2 - 6 * d}" y2="{y}" stroke="{color}" stroke-width="2.4" {"stroke-dasharray=\"7,5\"" if dashed else ""} marker-end="url(#a{color[1:]})"/>')
    cx = (x1 + x2) / 2
    svg.append(f'<text x="{cx}" y="{y - 9}" text-anchor="middle" fill="#1d2733" font-size="16.5" stroke="#ffffff" stroke-width="6" paint-order="stroke" stroke-linejoin="round"><tspan font-weight="700" fill="{color}">{i + 1}.</tspan> {label}</text>')
    svg.append(f'<circle cx="{min(x1, x2) - 22 if abs(x2 - x1) > 1 else x1}" cy="{y}" r="0" />')
    nx = min(x1, x2) + 16
    svg.append(f'<circle cx="{nx}" cy="{y + 14}" r="0"/>')
ly = H - 56
leg = [(BLUE, "request", False), (GREY, "response", True), (AMBER, "LLM modes only", False), (GREEN, "human review", False)]
x = 120
for c, t, dsh in leg:
    svg.append(f'<line x1="{x}" y1="{ly}" x2="{x + 60}" y2="{ly}" stroke="{c}" stroke-width="3" {"stroke-dasharray=\"7,5\"" if dsh else ""}/>')
    svg.append(f'<text x="{x + 70}" y="{ly + 5}" font-size="15" fill="#1d2733">{t}</text>')
    x += 230
svg.append(f'<text x="120" y="{ly + 34}" text-anchor="start" font-size="15" fill="#b3261e" font-weight="600">If the model fails or output is invalid: safe manual-review fallback. Nothing is executed automatically.</text>')
svg.append('</svg>')
html = '<!doctype html><html><head><meta charset="utf-8"><style>body{margin:0;background:#fff}</style></head><body>' + "\n".join(svg) + '</body></html>'
open(OUT, "w", encoding="utf-8").write(html)
print("written", OUT, W, H)
