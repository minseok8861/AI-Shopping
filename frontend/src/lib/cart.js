import { findOption } from './catalog.js';

export const cartStorageKey = 'ondo-cart-v2';

export function createCartItem(product, color, size, quantity = 1) {
  const card = product.colors.find((entry) => entry.color === color);
  const option = findOption(product, color, size);
  if (!card || !option || option.stockQuantity <= 0 || !Number.isInteger(quantity) || quantity < 1) return null;
  return {
    key: option.sku, sku: option.sku, variantId: option.variantId, color, size,
    sizeUnit: option.sizeUnit, stockQuantity: option.stockQuantity,
    quantity: Math.min(quantity, option.stockQuantity),
    product: { ...product, name: card.name, candidateKey: card.candidateKey, imageUrl: card.imageUrl },
  };
}

export function addCartItem(items, item) {
  if (!item) return items;
  const existing = items.find((entry) => entry.sku === item.sku);
  return existing
    ? items.map((entry) => entry === existing ? { ...item, quantity: Math.min(entry.quantity + item.quantity, item.stockQuantity) } : entry)
    : [...items, item];
}

export function changeQuantity(items, key, delta) {
  return items.map((item) => item.key === key && item.stockQuantity > 0
    ? { ...item, quantity: Math.min(item.stockQuantity, Math.max(1, item.quantity + delta)) } : item);
}

export function replaceCartOption(items, key, product, color, size) {
  const current = items.find((item) => item.key === key);
  if (!current) return items;
  const replacement = createCartItem(product, color, size, current.quantity);
  if (!replacement) return items;
  return addCartItem(items.filter((item) => item.key !== key), replacement);
}

export function reconcileCart(items, details) {
  return items.map((item) => {
    const product = details.get(String(item.product.id));
    const option = product && findOption(product, item.color, item.size);
    // A replaced/deleted SKU must never silently become a different purchasable option.
    if (!option || option.sku !== item.sku || option.stockQuantity <= 0) return { ...item, stockQuantity: 0, unavailable: true };
    return createCartItem(product, item.color, item.size, item.quantity);
  });
}

export function readCart(storage) {
  try {
    const items = JSON.parse(storage.getItem(cartStorageKey));
    return Array.isArray(items) ? items.filter((item) => item && item.key === item.sku
      && typeof item.sku === 'string' && Number.isInteger(item.variantId)
      && item.product?.id && Array.isArray(item.product.colors)
      && Number.isInteger(item.quantity) && item.quantity > 0) : [];
  } catch {
    return [];
  }
}
