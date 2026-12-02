import { useApiResource } from './useApiResource.js';
import { toColorCards } from '../lib/catalog.js';

export function useCatalogProducts({ gender, keyword, category } = {}) {
  const resource = useApiResource('/products');
  const term = keyword?.trim().toLocaleLowerCase();
  const products = [...(resource.data ?? [])]
    .filter((product) => (
      (!gender || product.gender === gender || product.gender === 'UNISEX')
      && (!category || category === 'ALL' || category === 'NEW' || product.category === category)
      && (!term || product.productName.toLocaleLowerCase().includes(term))
    ))
    .sort((a, b) => b.id - a.id)
    .slice(0, category === 'NEW' ? 10 : undefined)
    .flatMap(toColorCards);
  return { ...resource, products };
}
