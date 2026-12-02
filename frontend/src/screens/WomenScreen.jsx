import { CatalogResults } from '../components/CatalogResults.jsx';
import { CategoryPanel } from '../components/CategoryPanel.jsx';
import { catalogCategories } from '../components/categories.js';
import { Link, useSearchParams } from 'react-router-dom';
import { Header } from '../components/Header.jsx';
import { useCategoryPanel } from '../hooks/useCategoryPanel.js';
import './WomenScreen.css';

export function WomenScreen({ accountActions, gender = 'WOMEN' }) {
  const [params] = useSearchParams();
  const category = params.get('category') ?? '';
  const title = gender || 'ALL';
  const route = gender === 'WOMEN' ? '/women/all' : gender === 'MEN' ? '/men/all' : '/products';
  const { activeCategory, toggleCategory, handleCategoryKeyDown } = useCategoryPanel();
  return (
    <div className="storefront women-storefront" onKeyDown={handleCategoryKeyDown}>
      <Header
        links={{ home: '/', best: '/#outfits', outfits: '/#outfits' }}
        activeCategory={activeCategory}
        onCategoryClick={toggleCategory}
        accountActions={accountActions}
        showUnavailableActions
      />
      <main className="women-catalog" aria-labelledby="women-catalog-title">
        <aside className="women-catalog-sidebar">
          <h1 id="women-catalog-title">{title}</h1>
          <ul>
            {catalogCategories.map((item) => (
              <li key={item.label}>
                <Link to={`${route}?${new URLSearchParams({ category: item.value })}`}
                  aria-current={category === item.value ? 'page' : undefined}>{item.label}</Link>
              </li>
            ))}
          </ul>
        </aside>
        <CatalogResults key={`${gender}:${category}`} label={`${title} 상품 목록`} filters={{ gender, category }} />
        <CategoryPanel
          activeCategory={activeCategory}
          onWomenAllClick={() => toggleCategory(activeCategory)}
        />
      </main>
    </div>
  );
}
