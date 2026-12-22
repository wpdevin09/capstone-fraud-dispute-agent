import { test } from '@playwright/test';
import * as fs from 'node:fs';
import * as path from 'node:path';
import { EVIDENCE_DIR } from './helpers';

test.use({ deviceScaleFactor: 2 });

test('deck diagram: sequence', async ({ page }) => {
  const out = path.join(EVIDENCE_DIR, 'diagrams');
  fs.mkdirSync(out, { recursive: true });
  await page.goto('file://' + path.resolve(__dirname, '..', 'diagrams', 'sequence.html'));
  await page.locator('svg').screenshot({ path: path.join(out, 'sequence.png') });
});
