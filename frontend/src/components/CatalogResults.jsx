import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useProductLike } from '../hooks/useProductLike.js';
import { colorPalette } from './colorPalette.js';
import { numberFormat } from './products.js';
import { useCatalogProducts } from '../hooks/useCatalogProducts.js';
import { productLink } from '../lib/catalog.js';
import { HeartButton } from './ui/index.js';

function ProductCard({ product }) {
  const { liked, setLiked, likeCount } = useProductLike(product);

  return (
    <article className="women-product" data-candidate-key={product.candidateKey}>
      <div className="women-product-media">
        {product.imageUrl && <img src={product.imageUrl} alt={product.name} loading="lazy" />}
        <HeartButton
          className="women-product-heart"
          aria-label={`${product.name} 좋아요`}
          pressed={liked}
          onPressedChange={setLiked}
        />
      </div>
      <p className="women-product-brand">{product.brand}</p>
      <h2><Link to={productLink(product)}>{product.name}</Link></h2>
      <p className="women-product-price">
        {product.discount && <span>{product.discount}%</span>}
        {numberFormat.format(product.price)}
      </p>
      <p className="women-product-labels">
        {product.coupon && <span>쿠폰</span>}
        <span>무료배송</span>
      </p>
      <p className="women-product-stats">
        <span aria-label={`좋아요 ${likeCount}`} style={{ color: colorPalette.레드 }}>♥ {likeCount}</span>
        {product.rating && <span aria-label={`평점 ${product.rating}, 리뷰 ${product.reviews}개`}>
          <span className="rating-star" aria-hidden="true">★</span> {product.rating} ({product.reviews})
        </span>}
      </p>
    </article>
  );
}

export function CatalogResults({ label, filters }) {
  const { products, loading, error, retry } = useCatalogProducts(filters);
  const [sort, setSort] = useState('recommended');
  const sortedProducts = sort === 'recommended' ? products : [...products].sort((a, b) => (
    sort === 'price-asc' ? a.price - b.price : b.price - a.price
  ));

  return (
    <section className="women-catalog-results" aria-label={label}>
      <div className="women-catalog-toolbar">
        <select aria-label="상품 정렬" value={sort} onChange={(event) => setSort(event.target.value)}>
          <option value="recommended">추천순</option>
          <option value="price-asc">낮은 가격순</option>
          <option value="price-desc">높은 가격순</option>
        </select>
      </div>
      {loading && <p role="status">상품을 불러오는 중입니다.</p>}
      {error && <div role="alert"><p>{error.message}</p><button type="button" onClick={retry}>다시 시도</button></div>}
      {!loading && !error && !products.length && <p role="status">조건에 맞는 상품이 없습니다.</p>}
      <div className="women-catalog-grid">
        {sortedProducts.map((product) => <ProductCard key={product.candidateKey} product={product} />)}
      </div>
    </section>
  );
}
