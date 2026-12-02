import { useLayoutEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CategoryPanel } from '../components/CategoryPanel.jsx';
import { Header } from '../components/Header.jsx';
import { ProductCard } from '../components/CatalogResults.jsx';
import { Checkbox } from '../components/ui/index.js';
import { useCart } from '../hooks/useCart.js';
import { useCartDetails } from '../hooks/useCartDetails.js';
import { useApiResource } from '../hooks/useApiResource.js';
import { useCategoryPanel } from '../hooks/useCategoryPanel.js';
import { colorLabel, numberFormat, productLink, toCard } from '../lib/catalog.js';
import { productQuery } from '../lib/api.js';
import './CartScreen.css';
import './WomenScreen.css';

const won = (amount) => numberFormat.format(amount) + '원';

function CartCheckbox({ checked, mixed, ...props }) {
  return <Checkbox {...props} checked={checked} ref={(input) => { if (input) input.indeterminate = Boolean(mixed); }} />;
}

function CartItem({ item, checked, busy, onSelect, onRemove, onQuantity, onOptions }) {
  const { product, color, size, quantity } = item;
  const [editing, setEditing] = useState(false);
  const [nextColor, setNextColor] = useState(color);
  const [nextSize, setNextSize] = useState(size);
  const card = product.colors.find((entry) => entry.color === nextColor);
  const availableOptions = card?.options.filter((option) => option.stockQuantity > 0) ?? [];
  const selectedOption = availableOptions.find((option) => option.size === nextSize);
  return (
    <li className="cart-item" data-sku={item.sku}>
      <Checkbox aria-label={product.name + ' 선택'} checked={checked} onChange={onSelect} disabled={item.unavailable} />
      <div className="cart-item-content">
        <div className="cart-item-main">
          <Link className="cart-item-media" to={productLink({ ...product, color })} aria-label={product.name}>
            {product.imageUrl && <img src={product.imageUrl} alt="" />}
          </Link>
          <div className="cart-item-details">
            <Link to={productLink({ ...product, color })}>{product.name}</Link>
            <p>{colorLabel(color)} · {size}{item.sizeUnit === 'MM' ? ' mm' : ''}</p>
            <p>{item.unavailable ? '품절 또는 판매가 종료된 옵션입니다.' : '재고 ' + item.stockQuantity + '개'}</p>
            <div className="cart-quantity" role="group" aria-label={product.name + ' 수량'}>
              <button type="button" aria-label="수량 줄이기" disabled={busy || item.unavailable || quantity <= 1} onClick={() => onQuantity(-1)}>−</button>
              <span>{quantity}</span>
              <button type="button" aria-label="수량 늘리기" disabled={busy || item.unavailable || quantity >= item.stockQuantity} onClick={() => onQuantity(1)}>+</button>
            </div>
            <p className="cart-item-price"><strong>{won(product.price * quantity)}</strong></p>
          </div>
          <button type="button" className="cart-remove" aria-label={product.name + ' 삭제'} onClick={onRemove}>×</button>
        </div>
        <div className="cart-item-actions">
          <button type="button" disabled={busy || item.unavailable} onClick={() => {
            setNextColor(color); setNextSize(size); setEditing(!editing);
          }} aria-expanded={editing}>옵션 변경</button>
        </div>
        {editing && <form className="cart-options" onSubmit={(event) => {
          event.preventDefault();
          if (!selectedOption) return;
          onOptions(product, nextColor, nextSize);
          setEditing(false);
        }}>
          <label>색상<select value={nextColor} onChange={(event) => {
            const next = product.colors.find((entry) => entry.color === event.target.value);
            setNextColor(event.target.value);
            setNextSize(next.options.find((option) => option.stockQuantity > 0)?.size ?? '');
          }}>
            {product.colors.map((entry) => <option key={entry.color} value={entry.color}
              disabled={!entry.options.some((option) => option.stockQuantity > 0)}>{colorLabel(entry.color)}</option>)}
          </select></label>
          <label>사이즈<select value={nextSize} onChange={(event) => setNextSize(event.target.value)}>
            {availableOptions.map((option) => <option key={option.sku} value={option.size}>{option.size}{option.sizeUnit === 'MM' ? ' mm' : ''}</option>)}
          </select></label>
          <button type="submit" disabled={!selectedOption}>적용</button>
        </form>}
      </div>
    </li>
  );
}

function CartRecommendations({ cartItems }) {
  const { data } = useApiResource(productQuery({ page: 0, pageSize: 100 }));
  const recommendations = (data?.content ?? []).filter((card) => !cartItems.some((item) => item.product.id === card.id)).slice(0, 5);
  if (!recommendations.length) return null;
  return <section className="cart-recommendations" aria-labelledby="cart-recommendations-title">
    <h2 id="cart-recommendations-title">함께 둘러볼 상품</h2>
    <div className="women-catalog-grid">{recommendations.map((card) => <ProductCard key={card.candidateKey} product={toCard(card)} />)}</div>
  </section>;
}

export function CartScreen({ accountActions }) {
  const { cartItems, setCartItems, changeCartQuantity, removeCartItems, changeCartOptions } = useCart();
  const { loading, error, retry } = useCartDetails(cartItems, setCartItems);
  const { activeCategory, toggleCategory, handleCategoryKeyDown } = useCategoryPanel();
  const [excludedKeys, setExcludedKeys] = useState(() => new Set());
  const selectedItems = cartItems.filter((item) => !item.unavailable && !excludedKeys.has(item.key));
  const selectable = cartItems.filter((item) => !item.unavailable);
  const total = selectedItems.reduce((sum, { product, quantity }) => sum + product.price * quantity, 0);
  const busy = loading || Boolean(error);
  useLayoutEffect(() => { window.scrollTo(0, 0); }, []);
  function selectItems(items, checked) {
    setExcludedKeys((previous) => {
      const next = new Set(previous);
      for (const { key } of items) { if (checked) next.delete(key); else next.add(key); }
      return next;
    });
  }
  return (
    <div className="storefront" onKeyDown={handleCategoryKeyDown}>
      <Header links={{ home: '/', best: '/#outfits', outfits: '/#outfits' }} activeCategory={activeCategory}
        onCategoryClick={toggleCategory} accountActions={accountActions} showUnavailableActions />
      <main className="cart-screen">
        <CategoryPanel activeCategory={activeCategory} />
        <h1>장바구니</h1>
        {cartItems.length > 0 && loading && <p role="status">최신 가격과 재고를 확인하고 있습니다.</p>}
        {cartItems.length > 0 && error && <div role="alert"><p>{error.message}</p><button onClick={retry}>다시 시도</button></div>}
        {cartItems.length > 0 ? <div className="cart-layout">
          <div>
            <div className="cart-toolbar">
              <label><CartCheckbox checked={selectable.length > 0 && selectedItems.length === selectable.length}
                mixed={selectedItems.length > 0 && selectedItems.length < selectable.length}
                onChange={(event) => selectItems(selectable, event.target.checked)} />전체선택</label>
              <button type="button" disabled={!selectedItems.length} onClick={() => removeCartItems(selectedItems.map((item) => item.key))}>선택삭제</button>
            </div>
            <section className="cart-group"><h2>ONDO</h2><ul>{cartItems.map((item) => (
              <CartItem key={item.key} item={item} checked={!item.unavailable && !excludedKeys.has(item.key)} busy={busy}
                onSelect={(event) => selectItems([item], event.target.checked)}
                onRemove={() => removeCartItems([item.key])}
                onQuantity={(delta) => changeCartQuantity(item.key, delta)}
                onOptions={(product, color, size) => changeCartOptions(item.key, product, color, size)} />
            ))}</ul></section>
            <CartRecommendations cartItems={cartItems} />
          </div>
          <aside className="cart-summary" aria-labelledby="cart-summary-title">
            <h2 id="cart-summary-title">주문 금액</h2>
            <dl aria-live="polite"><div className="cart-summary-total"><dt>총 상품 금액</dt><dd>{won(total)}</dd></div></dl>
            <p>선택한 상품 {selectedItems.reduce((sum, item) => sum + item.quantity, 0)}개</p>
            <button type="button" disabled>{won(total)} 결제하기</button>
          </aside>
        </div> : <p className="cart-empty">장바구니가 비어 있습니다. <Link to="/products">상품 둘러보기</Link></p>}
      </main>
    </div>
  );
}