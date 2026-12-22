import { expect, test } from '@playwright/test';
import { card, createSampleCase, runAnalysis, step, focus } from './helpers';

test('UC-12 policy abstention (threshold 0.99)', async ({ page }) => {
  const uc = 'UC-12';
  const id = await createSampleCase(page);
  await step(page, uc, 1, 'analysed', async () => {
    focus(page.locator('h1'), card(page, 'Run analysis'));
    await runAnalysis(page, 'rules');
    await expect(page.locator('h1 .badge').first()).toHaveText('READY_FOR_REVIEW');
  }, id);
  const rec = card(page, 'Recommendation (advisory)');
  await step(page, uc, 2, 'abstention', async () => {
    focus(card(page, 'Recommendation (advisory)'));
    for (const t of ['INSUFFICIENT_EVIDENCE', 'MANUAL_REVIEW', 'R-02', 'Policy evidence was not found, so no procedure is stated. Route to manual review rather than inventing a procedure.',
      'No policy citation (policy evidence not found or not required for this outcome).']) await expect(rec).toContainText(t);
  }, id);
  await step(page, uc, 3, 'no-chunks', async () => {
    focus(card(page, 'Retrieved policy chunks'));
    await expect(card(page, 'Retrieved policy chunks')).toContainText('No chunk met the similarity threshold. The system does not invent a procedure.');
  }, id);
});
