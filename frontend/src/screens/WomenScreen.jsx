import { CatalogResults } from '../components/CatalogResults.jsx';
import { CategoryPanel } from '../components/CategoryPanel.jsx';
import { menCategories, womenCategories } from '../components/categories.js';
import { Header } from '../components/Header.jsx';
import { useCategoryPanel } from '../hooks/useCategoryPanel.js';
import './WomenScreen.css';

export function WomenScreen({ accountActions, gender = 'WOMEN' }) {
  const categories = gender === 'MEN' ? menCategories : womenCategories;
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
          <h1 id="women-catalog-title">{gender || 'WOMEN'}</h1>
          <ul>
            {categories.map((category) => (
              <li key={category} aria-current={category === 'ALL' ? 'page' : undefined}>
                {category}
              </li>
            ))}
          </ul>
        </aside>
        <CatalogResults label={gender === 'MEN' ? '남성 전체 상품' : '여성 전체 상품'} filters={{ gender }} />
        <CategoryPanel
          activeCategory={activeCategory}
          onWomenAllClick={() => toggleCategory(activeCategory)}
        />
      </main>
    </div>
  );
}
