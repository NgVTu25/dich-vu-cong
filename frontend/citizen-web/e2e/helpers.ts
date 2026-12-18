/* Tiện ích E2E: nơi lưu ảnh chụp evidence. */
import path from "node:path";
import type { Page } from "@playwright/test";

const EVIDENCE_DIR = process.env.EVIDENCE_DIR ?? path.resolve(__dirname, "../../../docs/evidence/latest");

export async function evidence(page: Page, name: string) {
  await page.screenshot({ path: path.join(EVIDENCE_DIR, `${name}.png`), fullPage: true });
}
