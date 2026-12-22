import { expect, test } from '@playwright/test';
import { TD, auditTypes, card, caseIdFromUrl, createCase, createSampleCase, expectSubsequence, field, fillIntake, gotoCase, gotoReview, newCasePage, runAnalysis, step, focus } from './helpers';

test.describe.configure({ mode: 'serial' });

let uc01 = '';
const badge = (page: import('@playwright/test').Page) => page.locator('h1 .badge').first();
const rec = (page: import('@playwright/test').Page) => card(page, 'Recommendation (advisory)');

async function filledIntakeStep(page: import('@playwright/test').Page, uc: string, d: Parameters<typeof fillIntake>[1]) {
  await step(page, uc, 1, 'intake', async () => {
    await newCasePage(page);
    await fillIntake(page, d);
    await expect(page.locator('input[formcontrolname="customerRef"]')).toHaveValue(d.customerRef);
  });
  await page.getByRole('button', { name: 'Create case' }).click();
  await expect(page).toHaveURL(/\/cases\/CASE-\d{4}-\d{4}$/);
  return caseIdFromUrl(page);
}

test('UC-01 create a fraud case and run a rules analysis', async ({ page }) => {
  const uc = 'UC-01';
  await step(page, uc, 1, 'empty-list', async () => {
    await page.goto('/');
    await expect(page).toHaveURL(/\/cases$/);
    await expect(page.getByRole('heading', { name: 'Dispute cases' })).toBeVisible();
    await expect(page.getByText('No cases yet. Create one to start.')).toBeVisible();
  });
  await step(page, uc, 2, null, async () => {
    await page.getByRole('button', { name: 'New case' }).click();
    await expect(page).toHaveURL(/\/cases\/new$/);
  });
  await step(page, uc, 3, 'intake-sample', async () => {
    await page.getByRole('button', { name: 'Load sample case' }).click();
    await expect(page.locator('.banner.info')).toContainText('masked or tokenised references only');
    await expect(page.locator('input[formcontrolname="customerRef"]')).toHaveValue('CUST-9F2A');
    await expect(page.locator('[formarrayname="transactions"] > div')).toHaveCount(2);
    await expect(page.locator('select[formcontrolname="claimedIssue"]')).toHaveValue('UNAUTHORISED');
    await expect(page.locator('input[formcontrolname="recognisesMerchant"]')).not.toBeChecked();
    await expect(page.locator('input[formcontrolname="consentToInvestigate"]')).toBeChecked();
  });
  await page.getByRole('button', { name: 'Create case' }).click();
  await expect(page).toHaveURL(/\/cases\/CASE-\d{4}-\d{4}$/);
  uc01 = caseIdFromUrl(page);
  await step(page, uc, 4, 'case-created', async () => {
    await expect(page.locator('h1')).toContainText(uc01);
    await expect(badge(page)).toHaveText('NEW');
  }, uc01);
  await step(page, uc, 5, 'case-before-analysis', async () => {
    focus(card(page, 'Case'), card(page, 'Investigation plan'));
    await expect(card(page, 'Case')).toContainText('CUST-9F2A');
    await expect(card(page, 'Case')).toContainText('249.90 USD');
    await expect(card(page, 'Case')).toContainText('89.00 USD');
    await expect(card(page, 'Investigation plan')).toContainText('Run an analysis to see the plan.');
    await expect(rec(page)).toHaveCount(0);
  }, uc01);
  await step(page, uc, 6, 'after-analysis', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
    await expect(page.getByRole('button', { name: 'Re-run analysis' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Go to review' })).toBeVisible();
  }, uc01);
  await step(page, uc, 7, 'plan', async () => {
    focus(card(page, 'Investigation plan'));
    const plan = card(page, 'Investigation plan');
    await expect(plan.locator('li')).toHaveCount(6);
    await expect(plan.locator('li').first()).toContainText('Classify initial intent: Possible unauthorised card-not-present use');
  }, uc01);
  await step(page, uc, 8, 'recommendation', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    await expect(rec(page)).toContainText('HUMAN REVIEW REQUIRED');
    for (const t of ['UNAUTHORISED_TRANSACTION', 'FRAUD_INVESTIGATION', 'HIGH', '0.86', 'Rules R-04: High-severity signals from 3 independent sources', 'authentication challenge outcome', 'mode rules'])
      await expect(rec(page)).toContainText(t);
  }, uc01);
  await step(page, uc, 9, 'evidence-summary', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['Spend velocity 4x above 90-day baseline', 'New device not seen in recent activity', 'Geo anomaly: location about 7400 km', 'prior dispute-rate band HIGH', 'FRAUD_INVESTIGATION_QUEUE'])
      await expect(rec(page)).toContainText(t);
  }, uc01);
  await step(page, uc, 10, 'policy-chunks', async () => {
    focus(card(page, 'Retrieved policy chunks'));
    await expect(rec(page)).toContainText('cdp-032');
    await expect(rec(page)).toContainText('fec-022');
    const chunks = card(page, 'Retrieved policy chunks');
    await expect(chunks.locator('tbody tr')).toHaveCount(4);
    await expect(chunks.locator('tbody tr').filter({ hasText: 'cdp-032' })).toContainText('yes');
  }, uc01);
  await step(page, uc, 11, 'tool-trace', async () => {
    focus(card(page, 'Tool trace'));
    const rows = card(page, 'Tool trace').locator('tbody tr');
    await expect(rows).toHaveCount(8);
    await expect(card(page, 'Tool trace')).toContainText('getTransactionDetails');
    await expect(card(page, 'Tool trace')).toContainText('calculateCaseSla');
    expect(await card(page, 'Tool trace').locator('.badge').allInnerTexts()).toEqual(Array(8).fill('OK'));
  }, uc01);
  await step(page, uc, 12, 'evidence', async () => {
    focus(card(page, 'Evidence'));
    expect(await card(page, 'Evidence').locator('.badge.danger').count()).toBeGreaterThanOrEqual(4);
  }, uc01);
  await step(page, uc, 13, 'rerun-same', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    await runAnalysis(page, 'rules');
    await expect(rec(page)).toContainText('FRAUD_INVESTIGATION');
    await expect(rec(page)).toContainText('0.86');
    await expect(rec(page)).toContainText('Rules R-04');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
  }, uc01);
  await step(page, uc, 14, 'list-with-case', async () => {
    await page.getByRole('button', { name: 'All cases' }).click();
    const row = page.locator('tbody tr').filter({ hasText: uc01 });
    for (const t of ['READY_FOR_REVIEW', 'UNAUTHORISED', 'UNAUTHORISED_TRANSACTION', 'FRAUD_INVESTIGATION']) await expect(row).toContainText(t);
  }, uc01);
});

test('UC-02 reviewer accepts the recommendation', async ({ page }) => {
  const uc = 'UC-02';
  await gotoCase(page, uc01);
  await page.getByRole('button', { name: 'Go to review' }).click();
  await step(page, uc, 1, 'review-page', async () => {
    await expect(page.getByRole('heading', { name: `Review ${uc01}` })).toBeVisible();
    await expect(page.locator('h1 .badge')).toHaveText('READY_FOR_REVIEW');
    for (const t of ['FRAUD_INVESTIGATION', 'HIGH', 'cdp-032', '(cited)', 'authentication challenge outcome']) await expect(page.locator('body')).toContainText(t);
  }, uc01);
  await step(page, uc, 2, 'start-review-disabled', async () => {
    focus(card(page, 'Human disposition'));
    await expect(page.locator('.banner.info')).toContainText('Start the review to take ownership of this case.');
    await expect(page.getByRole('button', { name: 'Start review' })).toBeDisabled();
  }, uc01);
  await step(page, uc, 3, 'under-review', async () => {
    focus(page.locator('h1'), card(page, 'Human disposition'));
    await field(page, 'Reviewer').locator('input').fill('alice');
    await page.getByRole('button', { name: 'Start review' }).click();
    await expect(page.locator('h1 .badge')).toHaveText('UNDER_REVIEW');
  }, uc01);
  await step(page, uc, 4, 'disposition-options', async () => {
    focus(card(page, 'Human disposition'));
    const opts = await field(page, 'Disposition').locator('option').allInnerTexts();
    expect(opts).toEqual(['Accept recommended route (FRAUD_INVESTIGATION)', 'Modify route', 'Request more information', 'Reject recommendation']);
  }, uc01);
  await step(page, uc, 5, 'reason-required', async () => {
    focus(card(page, 'Human disposition'));
    await expect(page.getByRole('button', { name: 'Record disposition' })).toBeDisabled();
  }, uc01);
  await step(page, uc, 6, 'resolved', async () => {
    focus(page.locator('h1'), card(page, 'Human disposition'));
    await field(page, 'Reason').locator('textarea').fill('Signals confirmed by device and geo evidence');
    await page.getByRole('button', { name: 'Record disposition' }).click();
    await expect(page.locator('h1 .badge')).toHaveText('RESOLVED');
    await expect(page.locator('.banner.info')).toContainText('Resolved. The original recommendation is kept unchanged.');
    for (const t of ['ACCEPT_RECOMMENDATION', 'alice', 'FRAUD_INVESTIGATION', 'Signals confirmed by device and geo evidence']) await expect(card(page, 'Human disposition')).toContainText(t);
  }, uc01);
  await step(page, uc, 7, 'blocked-actions', async () => {
    focus(card(page, 'Human disposition'));
    for (const n of ['Block card', 'Issue refund', 'Contact customer']) {
      const b = page.getByRole('button', { name: n });
      await expect(b).toBeDisabled();
      await expect(b).toHaveAttribute('title', /Not available: this system never/);
    }
  }, uc01);
  await step(page, uc, 8, 'audit-trail', async () => {
    focus(card(page, 'Audit trail (append-only)'));
    const types = await auditTypes(page);
    await expectSubsequence(types, ['CASE_CREATED', 'STATE_CHANGED', 'ANALYSIS_STARTED', 'ANALYSIS_PLAN', 'TOOL_CALLED', 'POLICY_RETRIEVED', 'RECOMMENDATION_SAVED', 'STATE_CHANGED', 'STATE_CHANGED', 'REVIEW_STARTED', 'REVIEW_RECORDED', 'STATE_CHANGED']);
    await expect(card(page, 'Audit trail (append-only)')).toContainText('mode=rules');
    await expect(card(page, 'Audit trail (append-only)')).toContainText('UNDER_REVIEW -> RESOLVED');
    await expect(card(page, 'Audit trail (append-only)')).toContainText(/EVT-\d+/);
  }, uc01);
  await step(page, uc, 9, 'analysis-disabled', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await page.getByRole('button', { name: 'Back to analysis' }).click();
    await expect(page.locator('h1 .badge')).toHaveText('RESOLVED');
    await expect(page.getByRole('button', { name: 'Re-run analysis' })).toBeDisabled();
  }, uc01);
});

test('UC-03 reviewer changes the route', async ({ page }) => {
  const uc = 'UC-03';
  const id = await createSampleCase(page);
  await runAnalysis(page, 'rules');
  await gotoReview(page, id);
  await step(page, uc, 1, 'start', async () => {
    focus(page.locator('h1'), card(page, 'Human disposition'));
    await field(page, 'Reviewer').locator('input').fill('bob');
    await page.getByRole('button', { name: 'Start review' }).click();
    await expect(page.locator('h1 .badge')).toHaveText('UNDER_REVIEW');
  }, id);
  await step(page, uc, 2, 'modify-route', async () => {
    focus(card(page, 'Human disposition'));
    await field(page, 'Disposition').locator('select').selectOption('CHANGE_ROUTE');
    const opts = await field(page, 'Final route').locator('option').allInnerTexts();
    expect(opts).toEqual(['FRAUD_INVESTIGATION', 'MERCHANT_DISPUTE', 'PAYMENT_OPERATIONS', 'SERVICE_RESOLUTION', 'MANUAL_REVIEW']);
  }, id);
  await step(page, uc, 3, 'route-changed', async () => {
    focus(page.locator('h1'), card(page, 'Human disposition'));
    await field(page, 'Final route').locator('select').selectOption('MANUAL_REVIEW');
    await field(page, 'Reason').locator('textarea').fill('Need card network data first');
    await page.getByRole('button', { name: 'Record disposition' }).click();
    await expect(page.locator('h1 .badge')).toHaveText('RESOLVED');
    for (const t of ['CHANGE_ROUTE', 'bob', 'MANUAL_REVIEW', 'Need card network data first']) await expect(card(page, 'Human disposition')).toContainText(t);
  }, id);
  await step(page, uc, 4, 'original-kept', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    await expect(card(page, 'Recommendation (advisory)')).toContainText('FRAUD_INVESTIGATION');
  }, id);
  await step(page, uc, 5, 'audit', async () => {
    focus(card(page, 'Audit trail (append-only)'));
    await expect(card(page, 'Audit trail (append-only)')).toContainText('disposition=CHANGE_ROUTE finalRoute=MANUAL_REVIEW recommended=FRAUD_INVESTIGATION');
  }, id);
});

test('UC-04 merchant dispute', async ({ page }) => {
  const uc = 'UC-04';
  const id = await filledIntakeStep(page, uc, TD.merchant);
  await step(page, uc, 2, 'analysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
  }, id);
  await step(page, uc, 3, 'recommendation', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['MERCHANT_OR_BILLING_DISPUTE', 'MERCHANT_DISPUTE', 'MEDIUM', '0.80', 'R-05', 'fraud is not claimed', 'Customer recognises the merchant', 'Claimed issue: NOT_RECEIVED']) await expect(rec(page)).toContainText(t);
  }, id);
  await step(page, uc, 4, 'missing-and-citations', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['authentication challenge outcome', 'evidence of cancellation, delivery or merchant correspondence', 'mbd-021', 'mbd-011', 'MERCHANT_DISPUTE_QUEUE']) await expect(rec(page)).toContainText(t);
  }, id);
  await step(page, uc, 5, 'no-high-signals', async () => {
    focus(card(page, 'Evidence'));
    await expect(card(page, 'Evidence').locator('.badge.danger')).toHaveCount(0);
  }, id);
});

test('UC-05 duplicate charge', async ({ page }) => {
  const uc = 'UC-05';
  const id = await filledIntakeStep(page, uc, TD.duplicate);
  await step(page, uc, 2, 'analysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
  }, id);
  await step(page, uc, 3, 'recommendation', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['DUPLICATE_OR_PROCESSING_ERROR', 'PAYMENT_OPERATIONS', 'MEDIUM', '0.82', 'R-03', 'Same merchant, amount and time window as TXN-702', 'Same merchant, amount and time window as TXN-701']) await expect(rec(page)).toContainText(t);
  }, id);
  await step(page, uc, 4, 'citations-sla', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['dtg-021', 'dtg-022', 'PAYMENT_OPERATIONS_QUEUE', 'authentication challenge outcome']) await expect(rec(page)).toContainText(t);
    await expect(rec(page)).not.toContainText('cancellation');
  }, id);
  await step(page, uc, 5, 'tool-trace', async () => {
    focus(card(page, 'Tool trace'));
    await expect(card(page, 'Tool trace').locator('tbody tr')).toHaveCount(8);
    await expect(card(page, 'Tool trace').locator('tbody tr').filter({ hasText: 'getTransactionDetails' })).toHaveCount(2);
  }, id);
});

test('UC-06 transaction lookup unavailable', async ({ page }) => {
  const uc = 'UC-06';
  const id = await filledIntakeStep(page, uc, TD.unavailable);
  await step(page, uc, 2, 'incomplete', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('INCOMPLETE');
    await expect(page.locator('.banner.warn')).toContainText('Required evidence was unavailable. Manual review or an evidence request is needed.');
  }, id);
  await step(page, uc, 3, 'recommendation', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['INSUFFICIENT_EVIDENCE', 'MANUAL_REVIEW', '0.20', 'R-01', 'transaction details for TXN-UNAVAILABLE-1', 'Transaction lookup failed or returned no record']) await expect(rec(page)).toContainText(t);
  }, id);
  await step(page, uc, 4, 'tool-trace', async () => {
    focus(card(page, 'Tool trace'));
    await expect(card(page, 'Tool trace').locator('tbody tr').first()).toContainText('getTransactionDetails');
    await expect(card(page, 'Tool trace').locator('tbody tr').first()).toContainText('NOT_FOUND');
  }, id);
  await step(page, uc, 5, 'no-invented-data', async () => {
    focus(card(page, 'Evidence'));
    await expect(card(page, 'Evidence')).not.toContainText('via ecommerce');
    await expect(card(page, 'Evidence')).not.toContainText('59.99');
  }, id);
  await step(page, uc, 6, 'list', async () => {
    await page.goto('/cases');
    const row = page.locator('tbody tr').filter({ hasText: id });
    await expect(row).toContainText('INCOMPLETE');
    await expect(row).toContainText('MANUAL_REVIEW');
  }, id);
});

test('UC-07 customer query', async ({ page }) => {
  const uc = 'UC-07';
  const id = await filledIntakeStep(page, uc, TD.query);
  await step(page, uc, 2, 'analysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
  }, id);
  await step(page, uc, 3, 'recommendation', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['CUSTOMER_QUERY', 'SERVICE_RESOLUTION', 'LOW', '0.85', 'R-06', 'ccg-031', 'cdp-021', 'SERVICE_RESOLUTION_QUEUE']) await expect(rec(page)).toContainText(t);
  }, id);
});

test('UC-08 contradictory signals', async ({ page }) => {
  const uc = 'UC-08';
  const id = await filledIntakeStep(page, uc, TD.contradictory);
  await step(page, uc, 2, 'analysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
  }, id);
  await step(page, uc, 3, 'recommendation', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['INSUFFICIENT_EVIDENCE', 'MANUAL_REVIEW', '0.10', 'R-99, R-07', 'Contradictory signals were found, so confidence is reduced.']) await expect(rec(page)).toContainText(t);
  }, id);
  await step(page, uc, 4, 'contradiction', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    await expect(rec(page)).toContainText('Contradictions');
    await expect(rec(page)).toContainText('Device is recognised but location is inconsistent with recent activity');
  }, id);
  await step(page, uc, 5, 'evidence', async () => {
    focus(card(page, 'Evidence'));
    for (const t of ['Known device', 'Geo anomaly', 'CONTRADICTION']) await expect(card(page, 'Evidence')).toContainText(t);
  }, id);
});

test('UC-09 intake validation', async ({ page }) => {
  const uc = 'UC-09';
  await page.goto('/cases');
  await expect(page.locator('tbody tr').first()).toBeVisible();
  const before = await page.locator('tbody tr').count();
  await newCasePage(page);
  await step(page, uc, 1, 'empty-submit', async () => {
    await page.getByRole('button', { name: 'Create case' }).click();
    await expect(page.locator('.banner.error')).toContainText('Please fix the highlighted fields.');
    await expect(page.locator('.invalid').first()).toBeVisible();
    await expect(page.locator('body')).toContainText('Required, like CUST-9F2A');
    await expect(page.locator('body')).toContainText('Statement is required');
  });
  await step(page, uc, 2, 'bad-reference', async () => {
    await page.locator('input[formcontrolname="customerRef"]').fill('John Smith');
    await expect(page.locator('.err').first()).toContainText('Required, like CUST-9F2A');
  });
  await step(page, uc, 3, 'pii-rejected', async () => {
    await page.getByRole('button', { name: 'Load sample case' }).click();
    await page.locator('textarea[formcontrolname="statement"]').fill('Please email me at john.doe@example.com about this.');
    await page.getByRole('button', { name: 'Create case' }).click();
    await expect(page.locator('.banner.error')).toContainText('Case intake validation failed');
    await expect(page.locator('.banner.error')).toContainText('statement appears to contain personal data (email, card number or phone); remove or mask it');
    await expect(page).toHaveURL(/\/cases\/new$/);
  });
  await step(page, uc, 4, 'consent-message', async () => {
    await page.locator('textarea[formcontrolname="statement"]').fill('I do not recognise two online purchases and I still have my card.');
    await page.locator('input[formcontrolname="consentToInvestigate"]').uncheck();
    await expect(page.locator('body')).toContainText('Consent is required to investigate.');
  });
  await step(page, uc, 5, 'consent-rejected', async () => {
    await page.getByRole('button', { name: 'Create case' }).click();
    await expect(page.locator('.banner.error')).toContainText('claim.consentToInvestigate must be true');
    await expect(page).toHaveURL(/\/cases\/new$/);
  });
  await step(page, uc, 6, 'duplicate-id', async () => {
    await page.locator('input[formcontrolname="consentToInvestigate"]').check();
    await page.locator('[formarrayname="transactions"] > div').nth(1).locator('input[formcontrolname="transactionId"]').fill('TXN-801');
    await page.getByRole('button', { name: 'Create case' }).click();
    await expect(page.locator('.banner.error')).toContainText('transactionId must be unique within a case: TXN-801');
    await expect(page).toHaveURL(/\/cases\/new$/);
  });
  await step(page, uc, 7, 'no-case-created', async () => {
    await page.goto('/cases');
    await expect(page.locator('tbody tr')).toHaveCount(before);
  });
});

test('UC-10 request more information then re-analyse', async ({ page }) => {
  const uc = 'UC-10';
  const id = await createCase(page, TD.query);
  await runAnalysis(page, 'rules');
  await gotoReview(page, id);
  await field(page, 'Reviewer').locator('input').fill('carol');
  await page.getByRole('button', { name: 'Start review' }).click();
  await expect(page.locator('h1 .badge')).toHaveText('UNDER_REVIEW');
  await step(page, uc, 1, 'more-info', async () => {
    focus(page.locator('h1'), card(page, 'Human disposition'));
    await field(page, 'Disposition').locator('select').selectOption('REQUEST_MORE_INFO');
    await field(page, 'Reason').locator('textarea').fill('Need merchant receipt');
    await page.getByRole('button', { name: 'Record disposition' }).click();
    await expect(page.locator('h1 .badge')).toHaveText('ENRICHING');
    await expect(card(page, 'Human disposition')).toContainText('REQUEST_MORE_INFO');
  }, id);
  await step(page, uc, 2, 'audit', async () => {
    focus(card(page, 'Audit trail (append-only)'));
    await expect(card(page, 'Audit trail (append-only)')).toContainText('MORE_INFO_REQUESTED');
    await expect(card(page, 'Audit trail (append-only)')).toContainText('UNDER_REVIEW -> ENRICHING');
  }, id);
  await step(page, uc, 3, 'reanalysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await page.getByRole('button', { name: 'Back to analysis' }).click();
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
    for (const t of ['SERVICE_RESOLUTION', '0.85', 'R-06']) await expect(rec(page)).toContainText(t);
  }, id);
  await step(page, uc, 4, 'reload-no-change', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    await page.reload();
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
    await expect(rec(page)).toContainText('R-06');
  }, id);
});

test('UC-11 reopen a resolved case', async ({ page }) => {
  const uc = 'UC-11';
  await gotoReview(page, uc01);
  await step(page, uc, 1, 'reopen-disabled', async () => {
    focus(page.locator('h1'), card(page, 'Human disposition'));
    await expect(page.locator('h1 .badge')).toHaveText('RESOLVED');
    await expect(page.locator('.banner.info')).toContainText('Resolved');
    await expect(page.getByRole('button', { name: 'Reopen case' })).toBeDisabled();
    await expect(page.locator('body')).toContainText('Reopen reason (audited)');
  }, uc01);
  await step(page, uc, 2, 'reopened', async () => {
    focus(page.locator('h1'), card(page, 'Human disposition'));
    await field(page, 'Reviewer').locator('input').fill('alice');
    await field(page, 'Reopen reason').locator('input').fill('New evidence received');
    await page.getByRole('button', { name: 'Reopen case' }).click();
    await expect(page.locator('h1 .badge')).toHaveText('ENRICHING');
    await expect(card(page, 'Audit trail (append-only)')).toContainText('CASE_REOPENED');
    await expect(card(page, 'Audit trail (append-only)')).toContainText('New evidence received');
    await expect(card(page, 'Audit trail (append-only)')).toContainText('RESOLVED -> ENRICHING');
  }, uc01);
  await step(page, uc, 3, 'reanalysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await gotoCase(page, uc01);
    await runAnalysis(page, 'rules');
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
    const view = await (await page.request.get(`/api/cases/${uc01}`)).json();
    expect(view.recommendationHistory.length).toBeGreaterThanOrEqual(2);
  }, uc01);
});

test('UC-13 LLM modes without a usable gateway fall back safely', async ({ page }) => {
  const uc = 'UC-13';
  const id = await createSampleCase(page);
  await step(page, uc, 1, 'springai-analysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    const t0 = Date.now();
    await runAnalysis(page, 'llm-springai');
    expect(Date.now() - t0).toBeLessThan(30_000);
    await expect(badge(page)).toHaveText('READY_FOR_REVIEW');
  }, id);
  await step(page, uc, 2, 'fallback', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    await expect(page.locator('.banner.warn')).toContainText('The automated analysis could not produce a validated result, so a safe manual-review recommendation was saved.');
    for (const t of ['INSUFFICIENT_EVIDENCE', 'MANUAL_REVIEW', 'HUMAN REVIEW REQUIRED', 'validated model recommendation']) await expect(rec(page)).toContainText(t);
    expect(await page.locator('body').innerText()).not.toMatch(/localhost|Exception|at java\.|https?:\/\//i);
  }, id);
  await step(page, uc, 3, 'langchain4j-fallback', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    await runAnalysis(page, 'llm-langchain4j');
    await expect(page.locator('.banner.warn')).toContainText('safe manual-review recommendation was saved');
    await expect(rec(page)).toContainText('llm-langchain4j');
    await expect(rec(page)).toContainText('MANUAL_REVIEW');
  }, id);
  await step(page, uc, 4, 'audit-fallback', async () => {
    focus(card(page, 'Audit trail (append-only)'));
    await gotoReview(page, id);
    await expect(card(page, 'Audit trail (append-only)')).toContainText('FALLBACK_USED');
    const types = await auditTypes(page);
    await expectSubsequence(types, ['FALLBACK_USED', 'RECOMMENDATION_SAVED']);
  }, id);
  await step(page, uc, 5, 'chat-unavailable', async () => {
    await gotoCase(page, id);
    await page.locator('.card select').first().selectOption('llm-springai');
    await page.getByPlaceholder('Which signals made this high risk?').fill('Why?');
    await page.getByRole('button', { name: 'Ask' }).click();
    await expect(page.locator('.banner.error')).toContainText('The language model is unavailable. Try again later or use rules mode.');
  }, id);
});

test('UC-14 follow-up question in rules mode', async ({ page }) => {
  const uc = 'UC-14';
  const id = await createSampleCase(page);
  await step(page, uc, 2, 'chat-no-analysis', async () => {
    focus(card(page, 'Follow-up questions (case-scoped memory)'));
    await page.getByPlaceholder('Which signals made this high risk?').fill('What is the status?');
    await page.getByRole('button', { name: 'Ask' }).click();
    await expect(page.locator('.msg.bot')).toContainText('No analysis has been run yet');
  }, id);
  await runAnalysis(page, 'rules');
  await step(page, uc, 1, 'chat-rules', async () => {
    focus(card(page, 'Follow-up questions (case-scoped memory)'));
    await page.getByPlaceholder('Which signals made this high risk?').fill('Which signals made this high risk?');
    await page.getByRole('button', { name: 'Ask' }).click();
    await expect(page.locator('.msg.bot').last()).toContainText('Rules mode has no conversational model');
    for (const t of ['UNAUTHORISED_TRANSACTION', 'FRAUD_INVESTIGATION', 'HIGH', '0.86', 'R-04']) await expect(page.locator('.msg.bot').last()).toContainText(t);
    await expect(page.locator('.msg.user').last()).toContainText('Which signals made this high risk?');
  }, id);
  await step(page, uc, 3, 'chat-pii', async () => {
    await page.getByPlaceholder('Which signals made this high risk?').fill('email me at a.b@example.com');
    const botBefore = await page.locator('.msg.bot').count();
    await page.getByRole('button', { name: 'Ask' }).click();
    await expect(page.locator('.banner.error')).toContainText('Validation failed');
    await expect(page.locator('.banner.error')).toContainText('message appears to contain personal data; remove or mask it');
    expect(await page.locator('.msg.bot').count()).toBe(botBefore);
  }, id);
});

test('UC-16 navigation and error handling', async ({ page }) => {
  const uc = 'UC-16';
  await step(page, uc, 1, 'not-found', async () => {
    await page.goto('/cases/CASE-0000-0000');
    await expect(page.locator('.banner.error')).toContainText('Case not found: CASE-0000-0000');
  });
  await step(page, uc, 2, 'unknown-route', async () => {
    await page.goto('/unknown/path');
    await expect(page).toHaveURL(/\/cases$/);
  });
  await step(page, uc, 4, 'recovered', async () => {
    await page.goto('/cases');
    await expect(page.locator('tbody tr').first()).toBeVisible();
    await expect(page.locator('.banner.error')).toHaveCount(0);
  });
  await createSampleCase(page);
  await step(page, uc, 5, 'list-states', async () => {
    await page.goto('/cases');
    await expect(page.locator('tbody tr').first()).toContainText('NEW');
    await expect(page.locator('tbody tr .badge.ok', { hasText: 'READY_FOR_REVIEW' }).first()).toBeVisible();
    await expect(page.locator('tbody tr .badge.warn', { hasText: 'INCOMPLETE' }).first()).toBeVisible();
    await expect(page.locator('tbody tr .badge.ok', { hasText: 'RESOLVED' }).first()).toBeVisible();
  });
});
