import { useApiResource } from './useApiResource.js';
import { toCard } from '../lib/catalog.js';

export function useCatalogProducts({ gender, keyword } = {}) {
  const resource = useApiResource('/products');
  const term = keyword?.trim().toLocaleLowerCase();
  const products = (resource.data ?? []).filter((card) => (
    (!gender || card.gender === gender || card.gender === 'UNISEX')
    && (!term || card.productName.toLocaleLowerCase().includes(term))
  )).map(toCard);
  return { ...resource, products };
}
