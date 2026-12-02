import { useEffect, useState } from 'react';

const apiBase = import.meta.env.VITE_PRODUCT_API_BASE_URL || 'http://localhost:8080';

export function toDisplayProduct(product) {
  return {
    ...product,
    name: product.productName,
    colors: product.color ? [product.color] : [],
    sizes: product.size ? [product.size] : [],
    likes: 0,
  };
}

export function useProductRequest(path) {
  const [result, setResult] = useState(null);

  useEffect(() => {
    const controller = new AbortController();

    async function request() {
      try {
        const response = await fetch(`${apiBase}${path}`, { signal: controller.signal });
        if (!response.ok) {
          if (!controller.signal.aborted)
            setResult({ path, status: response.status === 404 ? 'missing' : 'error' });
          return;
        }
        const data = await response.json();
        if (!controller.signal.aborted) setResult({ path, status: 'ready', data });
      } catch {
        if (!controller.signal.aborted) setResult({ path, status: 'error' });
      }
    }

    request();
    return () => controller.abort();
  }, [path]);

  return result?.path === path ? result : { status: 'loading' };
}
