import { test, expect } from '@playwright/test';

test('DB recommendation cards show real images, prices and color detail links', async ({ page, request }) => {
  const products = await (await request.get('http://localhost:8080/products')).json();
  const product = products.find((item) => item.variants.some((option) => option.stockQuantity > 0));
  const option = product.variants.find((item) => item.stockQuantity > 0);
  const errors = [];
  page.on('pageerror', (error) => errors.push(error.message));
  let call = 0;
  await page.route('**/ai-stylist/chat', async (route) => {
    const body = route.request().postDataJSON();
    if (call++ > 0) {
      expect(body.history.some((turn) => turn.role === 'assistant')).toBe(true);
      return route.fulfill({ json: { reply: '조건에 맞는 상품이 없어요.', recommendations: [] } });
    }
    expect(body.message).toBe('상품 추천해줘');
    await route.fulfill({ json: {
      reply: `1. ${product.productName}\n\n캐주얼하게 입기 좋아요.`,
      recommendations: [{ productId: product.id, variantId: option.id, productName: product.productName,
        price: product.price, currency: product.currency, color: option.color, size: option.size,
        imageUrl: option.imageUrl, stockQuantity: option.stockQuantity, sku: option.sku }],
    } });
  });
  await page.goto('/ai-stylist');
  await page.getByLabel('도도에게 스타일 질문').fill('상품 추천해줘');
  await page.getByRole('button', { name: '질문 보내기' }).click();
  const card = page.locator('.ai-chat-product');
  await expect(card).toHaveCount(1);
  await expect(card).toContainText(product.productName);
  await expect(card).toContainText(new Intl.NumberFormat('ko-KR').format(product.price));
  await expect.poll(() => card.locator('img').evaluate((img) => img.naturalWidth)).toBeGreaterThan(0);
  await expect(card.getByRole('link')).toHaveAttribute('href', `/products/${product.id}?color=${option.color}`);
  await expect(page.locator('.ai-chat-message[aria-label="도도"]').last().locator('.ai-chat-bubble'))
    .toHaveCSS('white-space', 'pre-wrap');
  await page.getByLabel('도도에게 스타일 질문').fill('다른 조건이면?');
  await page.getByRole('button', { name: '질문 보내기' }).click();
  await expect(card).toHaveCount(0);
  await expect(page.getByRole('log')).toContainText('조건에 맞는 상품이 없어요.');
  expect(errors).toEqual([]);
});
