import { test, expect } from '@playwright/test';

let browserErrors;
function colorCard(product, color) {
  const options = product.variants.filter((variant) => variant.color === color);
  const primary = options[0];
  return {
    ...product,
    productName: primary.displayName,
    color,
    imageUrl: primary.imageUrl,
    options: options.map((variant) => ({ ...variant, variantId: variant.id })),
  };
}

test.beforeEach(async ({ page }) => {
  browserErrors = [];
  page.on('pageerror', (error) => browserErrors.push(error.message));
});
test.afterEach(() => { expect(browserErrors).toEqual([]); });

test('real catalog data keeps the original menu, cards and sort controls', async ({ page }, testInfo) => {
  await page.goto('/women/all');
  await expect(page.locator('.women-product')).toHaveCount(53);
  await expect(page.locator('.women-catalog-sidebar li')).toHaveText(['ALL', 'NEW', '상의', '하의', '아우터', '원피스', '신발']);
  await expect(page.locator('.women-product-labels').first()).toContainText('무료배송');
  await expect(page.locator('.women-product-stats .rating-star').first()).toBeVisible();
  await expect(page.getByLabel('상품 정렬')).toHaveValue('recommended');
  const firstImage = page.locator('.women-product img').first();
  await expect(firstImage).toHaveAttribute('src', /localhost:8080\/catalog53\/.+\.png/);
  await expect.poll(() => firstImage.evaluate((image) => image.naturalWidth)).toBeGreaterThan(0);
  await page.getByLabel('상품 정렬').selectOption('price-asc');
  const prices = await page.locator('.women-product-price').allTextContents();
  const amounts = prices.map((price) => Number(price.replace(/\D/g, '')));
  expect(amounts).toEqual([...amounts].sort((a, b) => a - b));
  await expect(page.locator('.catalog-pages')).toHaveCount(0);
  await page.getByRole('button', { name: 'MEN', exact: true }).click();
  await expect(page.getByRole('list', { name: '남성 상품 분류' }).locator('li')).toHaveText(['ALL', '상의', '하의', '아우터', '원피스', '신발']);
  await page.getByRole('list', { name: '남성 상품 분류' }).getByRole('link', { name: 'ALL', exact: true }).click();
  await expect(page).toHaveURL(/\/men\/all$/);
  await expect(page.getByRole('heading', { name: 'MEN', exact: true })).toBeVisible();
  await expect(page.locator('.women-product')).toHaveCount(42);
  await expect(page.locator('.women-catalog-sidebar li')).toHaveText(['ALL', '상의', '하의', '아우터', '원피스', '신발']);
  await page.getByRole('button', { name: 'MEN', exact: true }).click();
  await page.getByRole('list', { name: '남성 상품 분류' }).getByRole('link', { name: 'ALL', exact: true }).click();
  await expect(page.locator('#category-panel')).toBeHidden();
  await page.getByRole('button', { name: 'WOMEN', exact: true }).click();
  await page.getByRole('list', { name: '여성 상품 분류' }).getByRole('link', { name: 'ALL', exact: true }).click();
  await expect(page.locator('.women-product')).toHaveCount(53);
  await page.getByRole('button', { name: 'WOMEN', exact: true }).click();
  await page.getByRole('list', { name: '여성 상품 분류' }).getByRole('link', { name: 'NEW', exact: true }).click();
  await expect(page).toHaveURL(/\/women\/new$/);
  await expect.poll(async () => new Set(await page.locator('.women-product').evaluateAll((cards) =>
    cards.map((card) => card.getAttribute('data-candidate-key')?.split('::')[0]))).size).toBeLessThanOrEqual(10);
  await expect(page.locator('.women-product')).not.toHaveCount(0);
  await page.getByRole('link', { name: 'AI 코디', exact: true }).click();
  await expect(page).toHaveURL(/\/ai-stylist$/);
  await expect(page.getByRole('heading', { name: '안녕하세요! 저는 도도(DODO)예요.' })).toBeVisible();
  await page.route('http://localhost:8080/ai-stylist/chat', (route) => route.fulfill({
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ reply: '겨울에는 따뜻한 니트에 코트를 더해 보세요.' }),
  }));
  await page.getByRole('textbox', { name: '도도에게 스타일 질문' }).fill('겨울 코디 추천해줘');
  await page.getByRole('button', { name: '질문 보내기' }).click();
  await expect(page.getByRole('log', { name: '채팅 메시지' })).toContainText('겨울 코디 추천해줘');
  await expect(page.getByRole('log', { name: '채팅 메시지' })).toContainText('겨울에는 따뜻한 니트에 코트를 더해 보세요.');
  await expect(page.getByRole('heading', { name: '도도의 추천 코디' })).toBeVisible();
  await page.goto('/women/all');
  await page.screenshot({ path: testInfo.outputPath('catalog-desktop.png'), fullPage: true });
});

test('search uses the entered keyword, handles empty results and missing details', async ({ page }) => {
  await page.goto('/products');
  const search = page.getByRole('search', { name: '상단 상품 검색' });
  await search.getByRole('searchbox').fill('원피스');
  await search.getByRole('button', { name: '상품 검색', exact: true }).click();
  await expect(page.locator('.women-product')).toHaveCount(4);
  await expect(page.locator('.search-catalog-filters')).toContainText('필터');
  await expect(page.locator('.search-catalog-filters li')).toHaveText(['필터1', '필터2']);
  await page.goto('/search?q=NO_SUCH_CATALOG_ITEM');
  await expect(page.getByText('조건에 맞는 상품이 없습니다.')).toBeVisible();
  await page.goto('/products/9223372036854775807');
  await expect(page.getByRole('heading', { name: '상품을 찾을 수 없습니다.' })).toBeVisible();
});

test('actual color options keep SKU, image, stock limits and cart after reload', async ({ page, request }, testInfo) => {
  const products = await (await request.get('http://localhost:8080/products')).json();
  const product = products.find((entry) => new Set(entry.variants.map((variant) => variant.color)).size > 1);
  const colors = [...new Set(product.variants.map((variant) => variant.color))];
  const first = colorCard(product, colors[0]);
  const second = colorCard(product, colors[1]);
  await page.goto(`/products/${first.id}?color=${first.color}`);
  await expect(page.getByRole('heading', { name: first.productName, exact: true })).toBeVisible();
  await expect(page.locator('.product-detail-media img')).toHaveAttribute('src', first.imageUrl);
  await page.getByRole('button', { name: '사이즈 선택', exact: true }).click();
  await page.getByRole('list', { name: '사이즈', exact: true }).getByRole('button', { name: first.options[0].size, exact: true }).click();
  for (let index = 1; index < first.options[0].stockQuantity; index++) await page.getByRole('button', { name: '수량 늘리기', exact: true }).click();
  await expect(page.getByRole('button', { name: '수량 늘리기', exact: true })).toBeDisabled();
  await page.getByRole('button', { name: '장바구니', exact: true }).click();
  await page.getByRole('link', { name: '장바구니 바로가기' }).click();
  const row = page.locator('.cart-item');
  await expect(row).toHaveAttribute('data-sku', first.options[0].sku);
  await expect(row.locator('.cart-item-media img')).toHaveAttribute('src', first.imageUrl);
  await expect(row.getByRole('button', { name: '수량 늘리기', exact: true })).toBeDisabled();
  await page.reload();
  await expect(row.getByRole('button', { name: '옵션 변경' })).toBeEnabled();
  await expect(row.getByRole('button', { name: '쿠폰 사용' })).toBeDisabled();
  await expect(page.locator('.cart-summary dt')).toHaveText(['상품 금액', '할인 금액', '배송비', '총 결제 금액']);
  await expect(page.locator('.cart-group-total')).toContainText('배송비 무료');
  await expect(page.getByRole('heading', { name: '다른 고객이 함께 구매한 상품' })).toBeVisible();
  await expect(page.locator('.cart-recommendations > ul > li')).toHaveCount(5);
  await page.getByRole('button', { name: '다음 추천 상품' }).click();
  await expect(page.locator('.cart-page-count strong')).toHaveText('2');
  await row.getByRole('button', { name: '옵션 변경' }).click();
  await row.getByRole('combobox', { name: '색상', exact: true }).selectOption(second.color);
  await row.getByRole('button', { name: '적용', exact: true }).click();
  await expect(row).toHaveAttribute('data-sku', second.options[0].sku);
  await expect(row.locator('.cart-item-media img')).toHaveAttribute('src', second.imageUrl);
  await page.screenshot({ path: testInfo.outputPath('cart-desktop.png'), fullPage: true });
  await row.getByRole('button', { name: second.productName + ' 삭제', exact: true }).click();
  await expect(page.getByText('장바구니가 비어 있습니다.', { exact: false })).toBeVisible();
});

test('failed list requests can be retried and loading state is visible', async ({ page }) => {
  let fail = true;
  await page.route('http://localhost:8080/products', async (route) => {
    if (fail) {
      await new Promise((resolve) => setTimeout(resolve, 1000));
      await route.fulfill({ status: 503, contentType: 'application/json', body: '{}' });
    }
    else await route.continue();
  });
  await page.goto('/products');
  await expect(page.getByText('상품을 불러오는 중입니다.', { exact: true })).toBeVisible();
  await expect(page.getByRole('alert')).toContainText('상품 정보를 불러오지 못했습니다.');
  fail = false;
  await page.getByRole('button', { name: '다시 시도' }).click();
  await expect(page.locator('.women-product')).toHaveCount(53);
});

test('sold-out size cannot be selected and mobile layout stays within the viewport', async ({ page, request }, testInfo) => {
  const products = await (await request.get('http://localhost:8080/products')).json();
  const card = colorCard(products[0], products[0].variants[0].color);
  const detail = await (await request.get(`http://localhost:8080/products/${card.id}`)).json();
  const selected = detail.variants.filter((variant) => variant.color === card.color);
  selected[0].stockQuantity = 0;
  await page.route(`http://localhost:8080/products/${card.id}`, (route) => route.fulfill({ json: detail }));
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto(`/products/${card.id}?color=${card.color}`);
  await expect(page.getByRole('group', { name: '상품 정보 메뉴' }).getByRole('button')).toHaveText(['상세정보', '사이즈', '추천', '리뷰(—)', 'Q&A(—)']);
  await expect(page.locator('.product-detail-delivery')).toContainText('3일 이내 배송 시작');
  await expect(page.locator('.product-detail-shipping-badge')).toHaveText('무료배송');
  await expect(page.locator('.product-detail-description')).toHaveCount(0);
  await page.getByRole('button', { name: '사이즈 선택', exact: true }).click();
  await expect(page.getByRole('button', { name: selected[0].size + ' (품절)', exact: true })).toBeDisabled();
  await expect(page.getByRole('button', { name: '장바구니', exact: true })).toBeDisabled();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath('detail-mobile.png'), fullPage: true });
});

test('existing login, account lookup and logout still work from the frontend', async ({ page, request }) => {
  const name = 'e2e' + Date.now();
  const password = 'TestPassword123';
  const email = `${name}@example.com`;
  const signup = await request.post('http://localhost:8080/member/signup', {
    form: { name, email, password, password2: password },
  });
  expect(await signup.text()).toBe('회원가입이 완료되었습니다.');
  try {
    await page.goto('/login/email');
    await page.getByLabel('이름', { exact: true }).fill(name);
    await page.getByLabel('비밀번호', { exact: true }).fill(password);
    await page.getByRole('button', { name: '로그인', exact: true }).click();
    await expect(page.getByRole('link', { name: '내 정보 관리' })).toBeVisible();
    await page.getByRole('link', { name: '내 정보 관리' }).click();
    await expect(page.getByLabel('이메일', { exact: true })).toHaveValue(email);
    await page.goto('/products');
    await page.getByRole('button', { name: '로그아웃', exact: true }).click();
    await expect(page.getByRole('link', { name: '로그인 / 회원가입', exact: true })).toBeVisible();
  } finally {
    await request.post('http://localhost:8080/login', { form: { username: name, password } });
    expect((await request.delete('http://localhost:8080/member/me', { data: { currentPassword: password } })).status()).toBe(204);
  }
});
