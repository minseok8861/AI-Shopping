export const categoryLabels = {
  ALL: 'ALL',
  NEW: 'NEW',
  TOP: '상의',
  BOTTOM: '하의',
  OUTER: '아우터',
  DRESS: '원피스',
  SHOES: '신발',
};

const productCategories = ['TOP', 'BOTTOM', 'OUTER', 'DRESS', 'SHOES'];

export const womenCategories = ['ALL', 'NEW', ...productCategories];
export const menCategories = ['ALL', ...productCategories];

export function categoryPath(department, category) {
  return `/${department}/${category.toLowerCase()}`;
}
