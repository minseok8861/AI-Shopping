import { useId, useLayoutEffect, useRef, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { CategoryPanel } from '../components/CategoryPanel.jsx';
import { Header } from '../components/Header.jsx';
import { categoryLabels, colorLabel, numberFormat, toDetail } from '../lib/catalog.js';
import { useApiResource } from '../hooks/useApiResource.js';
import { Button, ColorSwatch, HeartButton } from '../components/ui/index.js';
import { useCategoryPanel } from '../hooks/useCategoryPanel.js';
import { useCart } from '../hooks/useCart.js';
import { useProductLike } from '../hooks/useProductLike.js';
import './ProductDetailScreen.css';

function OptionPicker({ label, title, options, selected, open, onToggle, onSelect, showSwatches, soldOut = [] }) {
  const listId = useId();
  const toggleRef = useRef(null);

  return (
    <div className="product-detail-picker">
      <button ref={toggleRef} type="button" className="product-detail-picker-toggle"
        aria-label={selected ? `${label} 선택 (${selected})` : `${label} 선택`}
        aria-expanded={open} aria-controls={listId} onClick={onToggle}>
        <span className="product-detail-picker-value">
          {title}
          {selected && (
            <strong className="product-detail-selected-value">
              {showSwatches && <ColorSwatch color={colorLabel(selected)} />}
              {showSwatches ? colorLabel(selected) : selected}
            </strong>
          )}
        </span>
      </button>
      <ul id={listId} aria-label={label} hidden={!open}>
        {options.map((option) => (
          <li key={option}>
            <button type="button" disabled={soldOut.includes(option)} aria-pressed={selected === option} onClick={() => {
              onSelect(option);
              toggleRef.current?.focus();
            }}>
              {showSwatches && <ColorSwatch color={colorLabel(option)} />}
              {showSwatches ? colorLabel(option) : option}{soldOut.includes(option) ? ' (품절)' : ''}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

function ProductDetail({ product, initialColor }) {
  const { addToCart, cartItems } = useCart();
  const cartDialogRef = useRef(null);
  const [section, setSection] = useState('details');
  const [colorOpen, setColorOpen] = useState(false);
  const [sizeOpen, setSizeOpen] = useState(false);
  const [color, setColor] = useState(() => product.colors.some((card) => card.color === initialColor) ? initialColor : product.colors[0].color);
  const [size, setSize] = useState('');
  const [quantity, setQuantity] = useState(1);
  const card = product.colors.find((entry) => entry.color === color);
  const { liked, setLiked, likeCount } = useProductLike(card);
  const option = card.options.find((entry) => entry.size === size);
  const alreadyInCart = cartItems.find((entry) => entry.sku === option?.sku)?.quantity ?? 0;
  const remainingStock = Math.max(0, (option?.stockQuantity ?? 0) - alreadyInCart);
  const hasSelection = remainingStock > 0;
  const total = `${numberFormat.format(product.price * quantity)}원`;
  const sections = [
    { id: 'details', label: '상세정보' },
    { id: 'sizes', label: '사이즈' },
    { id: 'recommended', label: '추천' },
    { id: 'reviews', label: `리뷰(${product.reviews ?? '—'})` },
    { id: 'questions', label: product.questions ? `Q&A(${product.questions})` : 'Q&A' },
  ];

  function selectOption(option, current, setOption, setOpen) {
    setOption(option);
    setOpen(false);
    if (option !== current) setQuantity(1);
  }

  function handleAddToCart() {
    if (!hasSelection) return;
    addToCart(product, color, size, Math.min(quantity, remainingStock));
    setQuantity(1);
    cartDialogRef.current.showModal();
  }

  return (
    <>
      <div className="product-detail-grid">
        <div className="product-detail-media">{card.imageUrl && <img src={card.imageUrl} alt={card.name} />}</div>
        <section className="product-detail-info" aria-labelledby="product-detail-title">
          <p className="product-detail-brand">{product.brand}</p>
          <p className="product-detail-category"><Link to="/women/all">WOMEN</Link> › {categoryLabels[product.category]}</p>
          <h1 id="product-detail-title">{card.name}</h1>
          <p className="product-detail-rating">
            {product.rating && <><span className="rating-star" aria-hidden="true">★</span> {product.rating} · </>}
            리뷰 {product.reviews}개
          </p>
          <span className="product-detail-shipping-badge">무료배송</span>

          <div className="product-detail-price">
            {product.originalPrice && <del>{numberFormat.format(product.originalPrice)}원</del>}
            <p>
              {product.discount && <span>{product.discount}% </span>}
              <strong>{numberFormat.format(product.price)}원</strong>
            </p>
          </div>

          <dl className="product-detail-delivery">
            <dt>배송정보</dt><dd>3일 이내 배송 시작</dd>
            <dt>배송비</dt><dd>무료배송<small>제주/도서산간 3,000원 추가</small></dd>
          </dl>

          <div className="product-detail-options">
            <OptionPicker label="색상" title="COLOR" options={product.colors.map((entry) => entry.color)} selected={color}
              open={colorOpen} onToggle={() => setColorOpen(!colorOpen)} showSwatches
              onSelect={(value) => { selectOption(value, color, setColor, setColorOpen); setSize(''); }} />
            <OptionPicker label="사이즈" title="SIZE" options={card.options.map((entry) => entry.size)} selected={size}
              soldOut={card.options.filter((entry) => entry.stockQuantity <= 0).map((entry) => entry.size)}
              open={sizeOpen} onToggle={() => setSizeOpen(!sizeOpen)}
              onSelect={(option) => selectOption(option, size, setSize, setSizeOpen)} />
          </div>

          {hasSelection && (
            <>
              <div className="product-detail-selection">
                <div>
                  <strong className="product-detail-selected-value">
                    <ColorSwatch color={colorLabel(color)} />
                    {colorLabel(color)} · {size}{option.sizeUnit === 'MM' ? ' mm' : ''}
                  </strong>
                  <p>3일 이내 배송 시작</p>
                </div>
                <div className="product-detail-quantity" role="group" aria-label="수량">
                  <button type="button" aria-label="수량 줄이기" disabled={quantity === 1}
                    onClick={() => setQuantity((previous) => Math.max(1, previous - 1))}>−</button>
                  <span aria-live="polite">{quantity}</span>
                  <button type="button" aria-label="수량 늘리기" disabled={quantity >= remainingStock}
                    onClick={() => setQuantity((previous) => Math.min(remainingStock, previous + 1))}>+</button>
                </div>
                <strong className="product-detail-selection-price">{total}</strong>
              </div>
              <div className="product-detail-total" aria-live="polite">
                <span>총 상품 금액</span><strong>{total}</strong>
              </div>
            </>
          )}

          <div className="product-detail-actions">
            <div className="product-detail-likes">
              <HeartButton pressed={liked} onPressedChange={setLiked} />
              <span>{likeCount}</span>
            </div>
            <Button disabled={!hasSelection} onClick={handleAddToCart}>장바구니</Button>
            <Button variant="black" disabled>구매하기</Button>
          </div>
        </section>
      </div>
      <div className="product-detail-sections" role="group" aria-label="상품 정보 메뉴">
        {sections.map(({ id, label }) => (
          <button key={id} type="button" aria-pressed={id === section} onClick={() => setSection(id)}>
            {label}
          </button>
        ))}
      </div>
      <dialog ref={cartDialogRef} className="product-detail-cart-dialog" aria-labelledby="cart-confirmation-title">
        <h2 id="cart-confirmation-title">장바구니에 상품을 담았습니다</h2>
        <div className="product-detail-cart-dialog-actions">
          <form method="dialog">
            <Button type="submit" autoFocus>닫기</Button>
          </form>
          <Link to="/cart" className="ui-button ui-button-black"
            onClick={() => cartDialogRef.current.close()}>
            장바구니 바로가기
          </Link>
        </div>
      </dialog>
    </>
  );
}

export function ProductDetailScreen({ accountActions }) {
  const { productId } = useParams();
  const [params] = useSearchParams();
  const initialColor = params.get('color');
  const { data, loading, error, retry } = useApiResource(`/products/${encodeURIComponent(productId)}`);
  const product = data ? toDetail(data) : null;
  const { activeCategory, toggleCategory, handleCategoryKeyDown } = useCategoryPanel();

  useLayoutEffect(() => {
    window.scrollTo(0, 0);
  }, [productId]);

  return (
    <div className="storefront" onKeyDown={handleCategoryKeyDown}>
      <Header
        links={{ home: '/', best: '/#outfits', outfits: '/#outfits' }}
        activeCategory={activeCategory}
        onCategoryClick={toggleCategory}
        accountActions={accountActions}
        showUnavailableActions
      />
      <main className="product-detail">
        <CategoryPanel activeCategory={activeCategory} />
        {loading && <p role="status">상품을 불러오는 중입니다.</p>}
        {error && <div role="alert"><h1>{error.message}</h1>{error.status !== 404 && <Button onClick={retry}>다시 시도</Button>}<Link to="/women/all">여성 상품 목록으로 돌아가기</Link></div>}
        {product && <ProductDetail key={`${product.id}:${initialColor}`} product={product} initialColor={initialColor} />}
      </main>
    </div>
  );
}
