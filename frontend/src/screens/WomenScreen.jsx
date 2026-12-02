import { NavLink, useMatch, useParams } from 'react-router-dom';
import { CatalogResults } from '../components/CatalogResults.jsx';
import { CategoryPanel } from '../components/CategoryPanel.jsx';
import {
  categoryLabels,
  categoryPath,
  menCategories,
  womenCategories,
} from '../components/categories.js';
import { Header } from '../components/Header.jsx';
import { useCategoryPanel } from '../hooks/useCategoryPanel.js';
import './WomenScreen.css';

export function WomenScreen({ accountActions }) {
  const { activeCategory, toggleCategory, handleCategoryKeyDown } = useCategoryPanel();
  const { category } = useParams();
  const isMen = Boolean(useMatch('/men/:category'));
  const department = isMen ? 'men' : 'women';
  const gender = isMen ? 'MEN' : 'WOMEN';
  const categories = isMen ? menCategories : womenCategories;
  const selectedCategory = category?.toUpperCase();
  return (
    <div className="storefront women-storefront" onKeyDown={handleCategoryKeyDown}>
      <Header
        links={{ home: '/', best: '/#outfits' }}
        activeCategory={activeCategory}
        onCategoryClick={toggleCategory}
        accountActions={accountActions}
        showUnavailableActions
      />
      <main className="women-catalog" aria-labelledby="women-catalog-title">
        <aside className="women-catalog-sidebar">
          <h1 id="women-catalog-title">{gender}</h1>
          <ul>
            {categories.map((category) => (
              <li key={category}>
                <NavLink to={categoryPath(department, category)}>{categoryLabels[category]}</NavLink>
              </li>
            ))}
          </ul>
        </aside>
        {categories.includes(selectedCategory) ? (
          <CatalogResults
            label={`${isMen ? '남성' : '여성'} ${categoryLabels[selectedCategory]} 상품`}
            gender={gender}
            category={selectedCategory}
          />
        ) : (
          <p>상품 분류를 찾을 수 없습니다.</p>
        )}
        <CategoryPanel
          activeCategory={activeCategory}
          onCategorySelect={() => toggleCategory(activeCategory)}
        />
      </main>
    </div>
  );
}
