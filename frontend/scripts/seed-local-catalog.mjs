import { access, readFile } from 'node:fs/promises';

const api = 'http://localhost:8080/products';
const rows = JSON.parse(await readFile(new URL('./catalog-seed.json', import.meta.url), 'utf8'));

async function request(options) {
  const response = await fetch(api, { ...options, signal: AbortSignal.timeout(10000) });
  if (!response.ok) {
    throw new Error(`${options?.method ?? 'GET'} /products: HTTP ${response.status}`);
  }
  return response.json();
}

async function seed() {
  await Promise.all(
    rows.map(({ imagePath }) => access(new URL(`../public${imagePath}`, import.meta.url))),
  );
  const existing = await request();
  const registeredImages = new Set(existing.map(({ imageUrl }) => imageUrl));
  let added = 0;

  for (const { imagePath, ...product } of rows) {
    if (registeredImages.has(imagePath)) continue;
    try {
      await request({
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ...product, imageUrl: imagePath }),
      });
    } catch (error) {
      throw new Error(`${imagePath} 등록 실패 (이번 실행에서 ${added}개 등록): ${error.message}`);
    }
    registeredImages.add(imagePath);
    added += 1;
  }

  console.log(`등록 ${added}개, 기존 상품 ${rows.length - added}개 건너뜀`);
}

seed().catch((error) => {
  console.error(`로컬 상품 등록 실패: ${error.message}`);
  process.exitCode = 1;
});
