import { Locator, Page, expect } from '@playwright/test';
import * as fs from 'node:fs';
import * as path from 'node:path';

const ROOT = path.resolve(__dirname, '..', '..');
export const EVIDENCE_DIR = path.join(ROOT, 'doc', 'evidence');
const RESULTS = path.join(ROOT, 'e2e', 'results', 'results.jsonl');

export interface Txn { id: string; amount: string; merchant: string; channel?: string; status?: string }
export interface CaseData {
  customerRef: string; statement: string; ageBand?: string; txns: Txn[];
  recognises: boolean; issue: string; contact?: string;
}

export const TD: Record<string, CaseData> = {
  merchant: { customerRef: 'CUST-MERCH-01', statement: 'I paid for an order that never arrived.', txns: [{ id: 'TXN-901', amount: '59.99', merchant: 'MRC-SHOP-22' }], recognises: true, issue: 'NOT_RECEIVED' },
  duplicate: { customerRef: 'CUST-DUP-01', statement: 'I was charged twice for the same coffee order.', ageBand: 'SIX_TO_24_MONTHS', txns: [{ id: 'TXN-701', amount: '24.50', merchant: 'MRC-CAFE-09' }, { id: 'TXN-702', amount: '24.50', merchant: 'MRC-CAFE-09' }], recognises: true, issue: 'DUPLICATE' },
  unavailable: { customerRef: 'CUST-OK-01', statement: 'I disagree with a charge on my card.', txns: [{ id: 'TXN-UNAVAILABLE-1', amount: '59.99', merchant: 'MRC-SHOP-23' }], recognises: false, issue: 'UNAUTHORISED' },
  query: { customerRef: 'CUST-QUERY-01', statement: 'What is this charge on my statement?', txns: [{ id: 'TXN-951', amount: '59.99', merchant: 'MRC-CAFE-04' }], recognises: true, issue: 'QUERY' },
  contradictory: { customerRef: 'CUST-CONTRA-01', statement: 'I do not recognise this purchase.', txns: [{ id: 'TXN-961', amount: '59.99', merchant: 'MRC-SHOP-31' }], recognises: false, issue: 'UNAUTHORISED' }
};

export function record(r: { uc: string; step: number; result: 'Pass' | 'Fail' | 'Blocked'; evidence?: string; crop?: string; caseId?: string; note?: string }) {
  fs.mkdirSync(path.dirname(RESULTS), { recursive: true });
  fs.appendFileSync(RESULTS, JSON.stringify({ ...r, at: new Date().toISOString() }) + '\n');
}

let focusTargets: Locator[] = [];
export function focus(...targets: Locator[]) {
  focusTargets = targets;
}

async function saveCrop(page: Page, uc: string, file: string, targets: Locator[]): Promise<string | undefined> {
  const boxes = [];
  for (const t of targets) {
    const b = await t.first().evaluate(el => {
      const r = el.getBoundingClientRect();
      return { x: r.x + window.scrollX, y: r.y + window.scrollY, w: r.width, h: r.height };
    }).catch(() => null);
    if (b && b.w > 0 && b.h > 0) boxes.push(b);
  }
  if (!boxes.length) return undefined;
  const pad = 10;
  const x0 = Math.max(0, Math.min(...boxes.map(b => b.x)) - pad);
  const y0 = Math.max(0, Math.min(...boxes.map(b => b.y)) - pad);
  const x1 = Math.max(...boxes.map(b => b.x + b.w)) + pad;
  const y1 = Math.max(...boxes.map(b => b.y + b.h)) + pad;
  const dir = path.join(EVIDENCE_DIR, uc, 'crops');
  fs.mkdirSync(dir, { recursive: true });
  await page.screenshot({ path: path.join(dir, `${file}.png`), fullPage: true, clip: { x: x0, y: y0, width: Math.min(x1, 1366) - x0, height: y1 - y0 } });
  return `${uc}/crops/${file}.png`;
}

async function save(page: Page, uc: string, file: string): Promise<string> {
  const dir = path.join(EVIDENCE_DIR, uc);
  fs.mkdirSync(dir, { recursive: true });
  await page.waitForTimeout(250);
  await page.screenshot({ path: path.join(dir, `${file}.png`), fullPage: true });
  return `${uc}/${file}.png`;
}

export async function step(page: Page, uc: string, n: number, name: string | null, check: () => Promise<void>, caseId?: string, blockedNote?: string) {
  const id = `${uc}-S${String(n).padStart(2, '0')}`;
  focusTargets = [];
  try {
    await check();
  } catch (e) {
    const ev = await save(page, uc, `${id}-${name ?? 'check'}-FAILED`).catch(() => undefined);
    record({ uc, step: n, result: 'Fail', evidence: ev, caseId, note: String(e).split('\n')[0].slice(0, 300) });
    throw e;
  }
  const targets = focusTargets;
  focusTargets = [];
  const ev = name ? await save(page, uc, `${id}-${name}`) : undefined;
  const crop = name && targets.length ? await saveCrop(page, uc, `${id}-${name}`, targets) : undefined;
  record({ uc, step: n, result: blockedNote ? 'Blocked' : 'Pass', evidence: ev, crop, caseId, note: blockedNote });
}

export function card(page: Page, title: string): Locator {
  return page.locator('.card').filter({ has: page.getByRole('heading', { name: title, exact: true }) });
}

export const caseIdFromUrl = (page: Page) => (page.url().match(/CASE-\d{4}-\d{4}/) ?? [''])[0];

export async function stateBadge(page: Page) {
  return page.locator('h1 .badge').first();
}

export async function fillIntake(page: Page, d: CaseData) {
  await page.locator('input[formcontrolname="customerRef"]').fill(d.customerRef);
  if (d.ageBand) await page.locator('select[formcontrolname="accountAgeBand"]').selectOption(d.ageBand);
  await page.locator('textarea[formcontrolname="statement"]').fill(d.statement);
  for (let i = 0; i < d.txns.length; i++) {
    if (i > 0) await page.getByRole('button', { name: 'Add transaction' }).click();
    const row = page.locator('[formarrayname="transactions"] > div').nth(i);
    const t = d.txns[i];
    await row.locator('input[formcontrolname="transactionId"]').fill(t.id);
    await row.locator('input[formcontrolname="amount"]').fill(t.amount);
    await row.locator('input[formcontrolname="merchant"]').fill(t.merchant);
    if (t.channel) await row.locator('select[formcontrolname="channel"]').selectOption(t.channel);
    if (t.status) await row.locator('select[formcontrolname="status"]').selectOption(t.status);
  }
  await page.locator('select[formcontrolname="claimedIssue"]').selectOption(d.issue);
  await page.locator('select[formcontrolname="contactOutcome"]').selectOption(d.contact ?? 'NOT_ATTEMPTED');
  const rec = page.locator('input[formcontrolname="recognisesMerchant"]');
  if (d.recognises) await rec.check(); else await rec.uncheck();
}

export async function newCasePage(page: Page) {
  await page.goto('/cases/new');
  await expect(page.getByRole('heading', { name: 'New dispute case' })).toBeVisible();
}

export async function createCase(page: Page, d: CaseData): Promise<string> {
  await newCasePage(page);
  await fillIntake(page, d);
  await page.getByRole('button', { name: 'Create case' }).click();
  await expect(page).toHaveURL(/\/cases\/CASE-\d{4}-\d{4}$/);
  return caseIdFromUrl(page);
}

export async function createSampleCase(page: Page, statement?: string): Promise<string> {
  await newCasePage(page);
  await page.getByRole('button', { name: 'Load sample case' }).click();
  if (statement) await page.locator('textarea[formcontrolname="statement"]').fill(statement);
  await page.getByRole('button', { name: 'Create case' }).click();
  await expect(page).toHaveURL(/\/cases\/CASE-\d{4}-\d{4}$/);
  return caseIdFromUrl(page);
}

export async function runAnalysis(page: Page, mode: 'rules' | 'llm-springai' | 'llm-langchain4j' = 'rules') {
  await page.locator('.card select').first().selectOption(mode);
  await page.getByRole('button', { name: /^(Analyze|Re-run analysis)$/ }).click();
  await expect(page.getByRole('button', { name: /^(Analyze|Re-run analysis)$/ })).toBeEnabled({ timeout: 90_000 });
  await expect(card(page, 'Recommendation (advisory)')).toBeVisible();
}

export async function gotoCase(page: Page, id: string) {
  await page.goto(`/cases/${id}`);
  await expect(page.locator('h1')).toContainText(id);
  await expect(page.locator('h1 .badge')).toBeVisible();
}

export async function gotoReview(page: Page, id: string) {
  await page.goto(`/cases/${id}/review`);
  await expect(page.getByRole('heading', { name: `Review ${id}` })).toBeVisible();
}

export const field = (page: Page, label: string) => card(page, 'Human disposition').locator('.field').filter({ hasText: label });

export async function auditTypes(page: Page): Promise<string[]> {
  return card(page, 'Audit trail (append-only)').locator('.ev > strong').allInnerTexts();
}

export async function expectSubsequence(actual: string[], expected: string[]) {
  let i = 0;
  for (const a of actual) if (i < expected.length && a === expected[i]) i++;
  expect(i, `audit order ${JSON.stringify(actual)} should contain ${JSON.stringify(expected)} in order`).toBe(expected.length);
}
