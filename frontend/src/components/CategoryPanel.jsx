import { Link } from 'react-router-dom';
import { categoryLabels, categoryPath, menCategories, womenCategories } from './categories.js';
import './CategoryPanel.css';

const categories = {
  women: womenCategories,
  men: menCategories,
};

export function CategoryPanel({ activeCategory, onCategorySelect }) {
  return (
    <div
      id="category-panel"
      className="category-panel"
      data-category={activeCategory}
      hidden={!activeCategory}
    >
      {activeCategory && (
        <ul aria-label={activeCategory === 'women' ? '여성 상품 분류' : '남성 상품 분류'}>
          {categories[activeCategory].map((category) => (
            <li key={category}>
              <Link to={categoryPath(activeCategory, category)} onClick={onCategorySelect}>
                {categoryLabels[category]}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
