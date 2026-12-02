import { Link } from 'react-router-dom';
import { catalogCategories } from './categories.js';
import './CategoryPanel.css';

export function CategoryPanel({ activeCategory, onWomenAllClick }) {
  return (
    <div id="category-panel" className="category-panel" data-category={activeCategory} hidden={!activeCategory}>
      {activeCategory && <ul aria-label={activeCategory === 'women' ? '여성 상품 분류' : '남성 상품 분류'}>
        {catalogCategories.map((item) => <li key={item.label}>
          <Link to={'/' + activeCategory + '/all?' + new URLSearchParams({ category: item.value })}
            onClick={onWomenAllClick}>{item.label}</Link>
        </li>)}
      </ul>}
    </div>
  );
}