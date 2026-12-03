export const API_BASE_URL = (import.meta.env?.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '');

export async function requestJson(path, { signal } = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, { signal, credentials: 'include' });
  if (!response.ok) {
    const error = new Error(response.status === 404 ? '상품을 찾을 수 없습니다.' : '상품 정보를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.');
    error.status = response.status;
    throw error;
  }
  return response.json();
}

export function productQuery(filters = {}) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(filters)) {
    if (value !== undefined && value !== null && value !== '') params.set(key, String(value));
  }
  return `/products/filter?${params}`;
}
