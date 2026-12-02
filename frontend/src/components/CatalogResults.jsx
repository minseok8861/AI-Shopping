import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useProductLike } from '../hooks/useProductLike.js';
import { colorPalette } from './colorPalette.js';
import { numberFormat } from './products.js';
import { toDisplayProduct, useProductRequest } from '../hooks/useProductRequest.js';
import { HeartButton } from './ui/index.js';

function ProductCard({ product }) {
  const { liked, setLiked, likeCount } = useProductLike(product);

  return (
    <article className="women-product">
      <div className="women-product-media">
        {product.imageUrl && <img src={product.imageUrl} alt="" loading="lazy" />}
        <HeartButton
          className="women-product-heart"
          aria-label={`${product.name} 좋아요`}
          pressed={liked}
          onPressedChange={setLiked}
        />
      </div>
      <h2>
        <Link to={`/products/${product.id}`}>{product.name}</Link>
      </h2>
      <p className="women-product-price">{numberFormat.format(product.price)}</p>
      <p className="women-product-stats">
        <span aria-label={`좋아요 ${likeCount}`} style={{ color: colorPalette.레드 }}>
          ♥ {likeCount}
        </span>
      </p>
    </article>
  );
}

export function CatalogResults({ label, keyword, gender, category = 'ALL' }) {
  const [sort, setSort] = useState('default');
  const path = keyword ? `/products/search?${new URLSearchParams({ keyword })}` : '/products';
  const { data = [], status } = useProductRequest(path);
  let products = data
    .filter((product) => !gender || product.gender === gender || product.gender === 'UNISEX')
    .filter((product) => category === 'ALL' || category === 'NEW' || product.category === category)
    .map(toDisplayProduct);
  if (category === 'NEW') {
    products = products.sort((a, b) => b.id - a.id).slice(0, 10);
  }
  const sortedProducts =
    sort === 'default'
      ? products
      : products.sort((a, b) => (sort === 'price-asc' ? a.price - b.price : b.price - a.price));

  return (
    <section className="women-catalog-results" aria-label={label}>
      <div className="women-catalog-toolbar">
        <select
          aria-label="상품 정렬"
          value={sort}
          onChange={(event) => setSort(event.target.value)}
        >
          <option value="default">기본순</option>
          <option value="price-asc">낮은 가격순</option>
          <option value="price-desc">높은 가격순</option>
        </select>
      </div>
      {status === 'loading' && <p role="status">상품을 불러오는 중입니다.</p>}
      {status === 'error' && <p role="alert">상품을 불러오지 못했습니다.</p>}
      {status === 'ready' && !sortedProducts.length && <p role="status">표시할 상품이 없습니다.</p>}
      <div className="women-catalog-grid">
        {sortedProducts.map((product) => (
          <ProductCard key={product.id} product={product} />
        ))}
      </div>
    </section>
  );
}
