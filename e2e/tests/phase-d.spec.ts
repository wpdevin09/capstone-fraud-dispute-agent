import { expect, test } from '@playwright/test';
import { step } from './helpers';

test('UC-16 step 3: backend stopped', async ({ page }) => {
  await step(page, 'UC-16', 3, 'backend-down', async () => {
    await page.goto('/cases');
    await expect(page.locator('.banner.error')).toContainText('Cannot reach the backend. Is it running?');
  });
});
