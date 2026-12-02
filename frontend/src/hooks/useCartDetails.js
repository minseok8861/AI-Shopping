import { useEffect, useState } from 'react';
import { requestJson } from '../lib/api.js';
import { toDetail } from '../lib/catalog.js';
import { reconcileCart } from '../lib/cart.js';

export function useCartDetails(cartItems, setCartItems) {
  const ids = [...new Set(cartItems.map((item) => String(item.product.id)))].sort().join(',');
  const [revision, setRevision] = useState(0);
  const [result, setResult] = useState(null);
  const key = `${ids}:${revision}`;
  useEffect(() => {
    const controller = new AbortController();
    Promise.all((ids ? ids.split(',') : []).map(async (id) => {
      try {
        return [id, toDetail(await requestJson(`/products/${encodeURIComponent(id)}`, { signal: controller.signal }))];
      } catch (error) {
        if (error.status === 404) return [id, null];
        throw error;
      }
    })).then((entries) => {
      if (controller.signal.aborted) return;
      setCartItems((items) => reconcileCart(items, new Map(entries)));
      setResult({ key, error: null });
    }).catch((error) => { if (!controller.signal.aborted) setResult({ key, error }); });
    return () => controller.abort();
  }, [ids, key, setCartItems]);
  const current = result?.key === key ? result : null;
  return { loading: !current, error: current?.error, retry: () => setRevision((value) => value + 1) };
}
