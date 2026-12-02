import test from 'node:test';
import assert from 'node:assert/strict';
import { addCartItem, changeQuantity, createCartItem, readCart, reconcileCart, replaceCartOption } from '../src/lib/cart.js';
import { productLink, toDetail } from '../src/lib/catalog.js';
import { productQuery } from '../src/lib/api.js';

function detail() {
  return toDetail({ id: 1, productCode: 'PRD-TEST', productName: '공통 상품', price: 19000, variants: [
    { id: 11, sku: 'WHITE-M', displayName: '화이트 상품', color: 'WHITE', size: 'M', sizeUnit: 'ALPHA', stockQuantity: 3, imageUrl: '/white.png' },
    { id: 12, sku: 'WHITE-L', displayName: '화이트 상품', color: 'WHITE', size: 'L', sizeUnit: 'ALPHA', stockQuantity: 0, imageUrl: '/white.png' },
    { id: 13, sku: 'BLACK-M', displayName: '블랙 상품', color: 'BLACK', size: 'M', sizeUnit: 'ALPHA', stockQuantity: 5, imageUrl: '/black.png' },
  ] });
}

test('same product ID keeps separate color identities and deep links', () => {
  const [white, black] = detail().colors;
  assert.notEqual(white.candidateKey, black.candidateKey);
  assert.equal(productLink(black), '/products/1?color=BLACK');
  assert.equal(productQuery({ keyword: '원피스 & 코트', page: 0, inStock: false }), '/products/filter?keyword=%EC%9B%90%ED%94%BC%EC%8A%A4+%26+%EC%BD%94%ED%8A%B8&page=0&inStock=false');
});

test('cart uses actual SKU, variant, image and size unit and rejects sold-out options', () => {
  const item = createCartItem(detail(), 'WHITE', 'M', 2);
  assert.equal(item.key, 'WHITE-M'); assert.equal(item.variantId, 11);
  assert.equal(item.product.imageUrl, '/white.png'); assert.equal(item.sizeUnit, 'ALPHA');
  assert.equal(createCartItem(detail(), 'WHITE', 'L', 1), null);
  assert.equal(createCartItem(detail(), 'WHITE', 'UNKNOWN', 1), null);
});

test('adding and increasing quantities cannot exceed stock', () => {
  const item = createCartItem(detail(), 'WHITE', 'M', 2);
  const items = addCartItem([item], item);
  assert.equal(items.length, 1); assert.equal(items[0].quantity, 3);
  assert.equal(changeQuantity(items, item.key, 1)[0].quantity, 3);
  assert.equal(changeQuantity(items, item.key, -20)[0].quantity, 1);
});

test('changing to an existing color merges by SKU and updates its image', () => {
  const product = detail();
  const white = createCartItem(product, 'WHITE', 'M', 2);
  const black = createCartItem(product, 'BLACK', 'M', 4);
  const result = replaceCartOption([white, black], white.key, product, 'BLACK', 'M');
  assert.equal(result.length, 1); assert.equal(result[0].sku, 'BLACK-M');
  assert.equal(result[0].quantity, 5); assert.equal(result[0].product.imageUrl, '/black.png');
});

test('refresh applies new prices and stock and marks deleted SKUs unavailable', () => {
  const product = detail();
  const item = createCartItem(product, 'WHITE', 'M', 3);
  product.price = 23000; product.colors[0].options[0].stockQuantity = 1;
  const updated = reconcileCart([item], new Map([['1', product]]))[0];
  assert.equal(updated.quantity, 1); assert.equal(updated.product.price, 23000);
  product.colors[0].options[0].sku = 'REPLACEMENT-M';
  assert.equal(reconcileCart([item], new Map([['1', product]]))[0].unavailable, true);
  assert.equal(reconcileCart([item], new Map())[0].stockQuantity, 0);
});

test('invalid or legacy browser cart data cannot enter the new cart', () => {
  assert.deepEqual(readCart({ getItem: () => 'invalid json' }), []);
  assert.deepEqual(readCart({ getItem: () => JSON.stringify([{ product: { id: 1 }, quantity: 1 }]) }), []);
  assert.deepEqual(readCart({ getItem: () => { throw new Error('storage disabled'); } }), []);
});
