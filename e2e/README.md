# UI evidence capture (Playwright)

Drives the Angular UI in Chrome through the use cases in `doc/03-use-cases-and-test-evidence.md`. Each step performs the user action, asserts what must be true, takes a full-page screenshot (plus a cropped one of the relevant section) and records Pass/Fail.

## Prerequisites
Node 22, Google Chrome (Playwright uses the installed Chrome, no browser download), JDK 21 and Maven (the script builds the backend jar if missing).

## Run
```bash
cd e2e && npm install
./run-evidence.sh                 # phases D, A, B (no gateway needed), plus C if gateway variables are set
PHASES=C ./run-evidence.sh        # only the real-gateway use case (UC-15)
npx playwright test tests/diagrams.spec.ts     # regenerate the report diagrams
python3 tools/build_report.py --fe-tests 10    # rebuild the Word report (needs: pip install python-docx pillow)
python3 tools/gen_sequence_html.py && npx playwright test tests/deck-diagrams.spec.ts   # sequence diagram image
python3 tools/build_deck_walkthrough.py        # rebuild the screenshot-led walkthrough deck (32 slides)
python3 tools/build_deck_middle.py             # mid-length deck: selects 22 slides from the walkthrough (edit KEEP in the script)
python3 tools/build_deck.py                    # rebuild the overview deck (needs: pip install python-pptx pillow)
python3 tools/preview_deck.py ../doc/Fraud-Dispute-Agent-Overview.pptx /tmp/preview   # approximate PNG preview + overflow check
```

| Phase | Backend | Use cases |
|---|---|---|
| D | stopped | UC-16 step 3 |
| A | in-memory DB, gateway unreachable, threshold 0.2 | UC-01..UC-11, UC-13, UC-14, UC-16 |
| B | threshold 0.99 | UC-12 |
| C | gateway from your environment | UC-15 |

For phase C export `LLM_GATEWAY_BASE_URL` (gateway root, without `/v1`), `LLM_GATEWAY_API_KEY` and optionally `LLM_CHAT_MODEL` in the same terminal. They are passed to the backend process only and are never written to a file. If the gateway cannot answer, UC-15 is recorded as Blocked with the application's safe fallback as evidence.

Variables: `BACKEND_PORT` (default 8081, because 8080 is often taken), `UI_PORT` (4200), `E2E_LOG_DIR` (/tmp).

## Output
- `doc/evidence/<UC>/<UC>-S<step>-<name>.png` full-page screenshots, `doc/evidence/<UC>/crops/` focused crops, `doc/evidence/diagrams/` report diagrams.
- `e2e/results/results.jsonl` one JSON line per step (git-ignored).
- `doc/Fraud-Dispute-Agent-Demo-and-Test-Report.docx` built by `tools/build_report.py` from the use-case document, the results and the images.
