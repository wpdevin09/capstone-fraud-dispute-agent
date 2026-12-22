#!/usr/bin/env python3
"""Builds the mid-length deck (PPTX) by selecting and renumbering slides from the walkthrough deck.

Usage: python3 e2e/tools/build_deck_middle.py [--out PATH]
Requires the same screenshots as build_deck_walkthrough.py. No credentials are used.
"""
import argparse
import os

import build_deck_walkthrough as w

# Slide numbers in the walkthrough deck, in presentation order.
KEEP = [1, 2, 5, 6, 7, 8, 9, 10, 11, 12, 13, 15, 18, 19, 21, 22, 23, 24, 29, 30, 31, 32]


def prune(prs, keep):
    lst = prs.slides._sldIdLst
    for i, sld in reversed(list(enumerate(list(lst), 1))):
        if i not in keep:
            prs.part.drop_rel(sld.rId)
            lst.remove(sld)


def renumber(prs):
    for n, slide in enumerate(prs.slides, 1):
        for sh in slide.shapes:
            if sh.has_text_frame and sh.text_frame.text.strip().isdigit() and sh.left > w.Inches(11.5) and sh.top > w.Inches(7.0):
                sh.text_frame.paragraphs[0].runs[0].text = str(n)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=os.path.join(w.ROOT, "doc", "Fraud-Dispute-Agent-Middle.pptx"))
    a = ap.parse_args()
    if w.state["missing"]:
        raise SystemExit("missing screenshots (run e2e/run-evidence.sh first): " + ", ".join(sorted(set(w.state["missing"]))))
    prune(w.prs, set(KEEP))
    renumber(w.prs)
    w.prs.save(a.out)
    print(a.out, f"{os.path.getsize(a.out) / 1e6:.1f} MB", len(w.prs.slides), "slides")
