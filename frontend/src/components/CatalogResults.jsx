import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useProductLike } from '../hooks/useProductLike.js';
import { useApiResource } from '../hooks/useApiResource.js';
import { productQuery } from '../lib/api.js';
import { colorLabel, numberFormat, productLink, toCard } from '../lib/catalog.js';
import { HeartButton } from './ui/index.js';

export function ProductCard({ product }) {
  const { liked, setLiked } = useProductLike(product);
  return (
    <article className="women-product" data-candidate-key={product.candidateKey}>
      <div className="women-product-media">
        {product.imageUrl && <img src={product.imageUrl} alt={product.name} loading="lazy" />}
        <HeartButton className="women-product-heart" aria-label={product.name + ' 좋아요'}
          pressed={liked} onPressedChange={setLiked} />
      </div>
      <p className="women-product-brand">{product.brand}</p>
      <h2><Link to={productLink(product)}>{product.name}</Link></h2>
      <p className="women-product-price">{numberFormat.format(product.price)}원</p>
      <p className="women-product-stats">{colorLabel(product.color)} · {product.availableSizes.join(', ')}</p>
    </article>
  );
}

export function CatalogResults({ label, filters = {} }) {
  const [sort, setSort] = useState('latest');
  const [page, setPage] = useState(0);
  const { data, loading, error, retry } = useApiResource(productQuery({ ...filters, sort, page, pageSize: 12 }));
  return (
    <section className="women-catalog-results" aria-label={label} aria-busy={loading}>
      <div className="women-catalog-toolbar">
        {data && <span role="status">총 {data.totalElements}개</span>}
        <select aria-label="상품 정렬" value={sort} onChange={(event) => { setSort(event.target.value); setPage(0); }}>
          <option value="latest">최신순</option><option value="priceAsc">낮은 가격순</option><option value="priceDesc">높은 가격순</option>
        </select>
      </div>
      {loading && <p role="status" className="catalog-state">상품을 불러오는 중입니다.</p>}
      {error && <div role="alert" className="catalog-state"><p>{error.message}</p><button type="button" onClick={retry}>다시 시도</button></div>}
      {data && data.content.length === 0 && <p role="status" className="catalog-state">조건에 맞는 상품이 없습니다.</p>}
      {data && <div className="women-catalog-grid">{data.content.map((card) => <ProductCard key={card.candidateKey} product={toCard(card)} />)}</div>}
      {data?.totalPages > 1 && <nav className="catalog-pages" aria-label="상품 페이지">
        <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>이전</button>
        <span aria-live="polite">{page + 1} / {data.totalPages}</span>
        <button type="button" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>다음</button>
      </nav>}
    </section>
  );
}