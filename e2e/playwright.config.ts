import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './tests',
  timeout: 180_000,
  expect: { timeout: 20_000 },
  workers: 1,
  fullyParallel: false,
  retries: 0,
  reporter: [['list']],
  use: {
    baseURL: process.env.UI_URL ?? 'http://localhost:4200',
    viewport: { width: 1366, height: 900 },
    channel: 'chrome',
    headless: true,
    screenshot: 'off'
  }
});
