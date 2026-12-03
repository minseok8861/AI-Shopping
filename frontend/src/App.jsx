import { useEffect, useState } from 'react';
import { BrowserRouter, Link, Route, Routes } from 'react-router-dom';
import Login, { LoginScreen } from './Login.jsx';
import Signup from './SIgnup.jsx';
import Account from './Account.jsx';
import { Button } from './components/ui/index.js';
import { HomeScreen } from './screens/HomeScreen.jsx';
import { AIStylistScreen } from './screens/AIStylistScreen.jsx';
import { WomenScreen } from './screens/WomenScreen.jsx';
import { SearchScreen } from './screens/SearchScreen.jsx';
import { ProductDetailScreen } from './screens/ProductDetailScreen.jsx';
import { CartScreen } from './screens/CartScreen.jsx';
import { CartContext } from './hooks/useCart.js';
import { ProductLikesContext } from './hooks/useProductLike.js';
import { addCartItem, cartStorageKey, changeQuantity, createCartItem, readCart, replaceCartOption } from './lib/cart.js';
import { API_BASE_URL } from './lib/api.js';

function MenScreen(props) { return <WomenScreen {...props} gender="MEN" />; }
function AllProductsScreen(props) { return <WomenScreen {...props} gender="" />; }

function Storefront({ Screen = HomeScreen }) {
  const [member, setMember] = useState(null);

  useEffect(() => {
    const controller = new AbortController();

    fetch(`${API_BASE_URL}/member/status`, {
      credentials: 'include',
      signal: controller.signal,
    })
      .then((response) => response.json())
      .then((data) => {
        if (!controller.signal.aborted && data.loggedIn) setMember(data);
      })
      .catch((error) => {
        if (error.name !== 'AbortError') console.error('로그인 상태 확인 실패:', error);
      });

    return () => controller.abort();
  }, []);

  async function handleLogout() {
    try {
      const response = await fetch(`${API_BASE_URL}/logout`, {
        method: 'POST',
        credentials: 'include',
      });
      if (response.ok) setMember(null);
    } catch (error) {
      console.error('로그아웃 실패:', error);
    }
  }

  return (
    <Screen
      accountActions={member ? (
        <>
          <span>환영합니다!</span>
          <Link to="/account" className="site-header-account ui-button ui-button-account">내 정보 관리</Link>
          <Button variant="account" className="site-header-account" onClick={handleLogout}>
            로그아웃
          </Button>
        </>
      ) : (
        <Link to="/login" className="site-header-account ui-button ui-button-account">
          로그인 / 회원가입
        </Link>
      )}
    />
  );
}

export default function App() {
  const [likesById, setLikesById] = useState({});
  const [cartItems, setCartItems] = useState(() => {
    try { return readCart(sessionStorage); } catch { return []; }
  });

  useEffect(() => {
    try {
      sessionStorage.setItem(cartStorageKey, JSON.stringify(cartItems));
    } catch {
      // Keep the cart available in memory when browser storage is unavailable.
    }
  }, [cartItems]);

  function addToCart(product, color, size, quantity) {
    setCartItems((items) => addCartItem(items, createCartItem(product, color, size, quantity)));
  }

  function changeCartQuantity(key, delta) {
    setCartItems((items) => changeQuantity(items, key, delta));
  }

  function removeCartItems(keys) {
    setCartItems((items) => items.filter((item) => !keys.includes(item.key)));
  }

  function changeCartOptions(key, product, color, size) {
    setCartItems((items) => replaceCartOption(items, key, product, color, size));
  }

  return (
    <BrowserRouter>
      <CartContext.Provider value={{ cartItems, setCartItems, addToCart, changeCartQuantity, removeCartItems, changeCartOptions }}>
        <ProductLikesContext.Provider value={{ likesById, setLikesById }}>
          <Routes>
            <Route path="/" element={<Storefront />} />
            <Route path="/ai-stylist" element={<Storefront Screen={AIStylistScreen} />} />
            <Route path="/women/all" element={<Storefront Screen={WomenScreen} />} />
            <Route path="/men/all" element={<Storefront Screen={MenScreen} />} />
            <Route path="/women/:category" element={<Storefront Screen={WomenScreen} />} />
            <Route path="/men/:category" element={<Storefront Screen={MenScreen} />} />
            <Route path="/products" element={<Storefront Screen={AllProductsScreen} />} />
            <Route path="/search" element={<Storefront Screen={SearchScreen} />} />
            <Route path="/products/:productId" element={<Storefront Screen={ProductDetailScreen} />} />
            <Route path="/cart" element={<Storefront Screen={CartScreen} />} />
            <Route path="/login" element={<Storefront Screen={LoginScreen} />} />
            <Route path="/login/email" element={<Storefront Screen={Login} />} />
            <Route path="/signup" element={<Storefront Screen={Signup} />} />
            <Route path="/account" element={<Account />} />
          </Routes>
        </ProductLikesContext.Provider>
      </CartContext.Provider>
    </BrowserRouter>
  );
}
