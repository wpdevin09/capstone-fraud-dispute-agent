import { test } from '@playwright/test';
import * as fs from 'node:fs';
import * as path from 'node:path';
import { EVIDENCE_DIR } from './helpers';

for (const name of ['architecture', 'workflow', 'states']) {
  test(`diagram ${name}`, async ({ page }) => {
    const out = path.join(EVIDENCE_DIR, 'diagrams');
    fs.mkdirSync(out, { recursive: true });
    await page.goto('file://' + path.resolve(__dirname, '..', 'diagrams', `${name}.html`));
    await page.locator('body').screenshot({ path: path.join(out, `${name}.png`) });
  });
}
