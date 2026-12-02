import { test, expect } from '@playwright/test';

let browserErrors;
test.beforeEach(async ({ page }) => {
  browserErrors = [];
  page.on('pageerror', (error) => browserErrors.push(error.message));
});
test.afterEach(() => { expect(browserErrors).toEqual([]); });

test('real catalog images, sorting, pagination, category and gender filters', async ({ page }, testInfo) => {
  await page.goto('/products');
  await expect(page.getByText('총 53개', { exact: true })).toBeVisible();
  await expect(page.locator('.women-product')).toHaveCount(12);
  const firstImage = page.locator('.women-product img').first();
  await expect(firstImage).toHaveAttribute('src', /localhost:8080\/catalog53\/.+\.png/);
  await expect.poll(() => firstImage.evaluate((image) => image.naturalWidth)).toBeGreaterThan(0);
  await page.getByLabel('상품 정렬').selectOption('priceAsc');
  await expect(page.getByText('총 53개', { exact: true })).toBeVisible();
  const prices = await page.locator('.women-product-price').allTextContents();
  const amounts = prices.map((price) => Number(price.replace(/\D/g, '')));
  expect(amounts).toEqual([...amounts].sort((a, b) => a - b));
  await page.getByRole('button', { name: '다음', exact: true }).click();
  await expect(page.getByText('2 / 5', { exact: true })).toBeVisible();
  await page.getByRole('link', { name: '원피스', exact: true }).click();
  await expect(page.getByText('총 4개', { exact: true })).toBeVisible();
  await expect(page.locator('.women-product')).toHaveCount(4);
  await page.screenshot({ path: testInfo.outputPath('catalog-desktop.png'), fullPage: true });
  await page.goto('/men/all');
  await expect(page.getByText('총 42개', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'MEN', exact: true }).click();
  await page.getByRole('list', { name: '남성 상품 분류' }).getByRole('link', { name: '하의', exact: true }).click();
  await expect(page.getByText('총 11개', { exact: true })).toBeVisible();
  await expect(page.locator('#category-panel')).toBeHidden();
  await page.goto('/women/all');
  await expect(page.getByText('총 53개', { exact: true })).toBeVisible();
});

test('search uses the entered keyword, handles empty results and missing details', async ({ page }) => {
  await page.goto('/products');
  const search = page.getByRole('search', { name: '상단 상품 검색' });
  await search.getByRole('searchbox').fill('원피스');
  await search.getByRole('button', { name: '상품 검색', exact: true }).click();
  await expect(page.getByText('총 4개', { exact: true })).toBeVisible();
  await expect(page.locator('.women-product')).toHaveCount(4);
  await page.goto('/search?q=NO_SUCH_CATALOG_ITEM');
  await expect(page.getByText('조건에 맞는 상품이 없습니다.')).toBeVisible();
  await page.goto('/products/9223372036854775807');
  await expect(page.getByRole('heading', { name: '상품을 찾을 수 없습니다.' })).toBeVisible();
});

test('actual color options keep SKU, image, stock limits and cart after reload', async ({ page, request }, testInfo) => {
  const cards = await (await request.get('http://localhost:8080/products')).json();
  const first = cards.find((card) => cards.some((other) => other.id === card.id && other.color !== card.color));
  const second = cards.find((card) => card.id === first.id && card.color !== first.color);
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
  await page.route('http://localhost:8080/products/filter?**', async (route) => {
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
  await expect(page.getByText('총 53개', { exact: true })).toBeVisible();
});

test('sold-out size cannot be selected and mobile layout stays within the viewport', async ({ page, request }, testInfo) => {
  const cards = await (await request.get('http://localhost:8080/products')).json();
  const card = cards[0];
  const detail = await (await request.get(`http://localhost:8080/products/${card.id}`)).json();
  const selected = detail.colors.find((color) => color.color === card.color);
  selected.options[0].stockQuantity = 0;
  selected.availableSizes = [];
  await page.route(`http://localhost:8080/products/${card.id}`, (route) => route.fulfill({ json: detail }));
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto(`/products/${card.id}?color=${card.color}`);
  await page.getByRole('button', { name: '사이즈 선택', exact: true }).click();
  await expect(page.getByRole('button', { name: selected.options[0].size + ' (품절)', exact: true })).toBeDisabled();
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
