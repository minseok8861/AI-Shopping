export const numberFormat = new Intl.NumberFormat('ko-KR');
export const categoryLabels = { OUTER: '아우터', TOP: '상의', BOTTOM: '하의', DRESS: '원피스', SHOES: '신발' };
export const colorLabels = {
  WHITE: '화이트', BLACK: '블랙', GRAY: '그레이', CHARCOAL: '다크그레이', BEIGE: '베이지',
  KHAKI: '카키', OLIVE: '올리브그린', BLUE: '블루', SKY_BLUE: '스카이블루', NAVY: '네이비',
  BURGUNDY: '버건디', INDIGO: '다크블루', CHESTNUT: '브라운', IVORY: '아이보리', GREEN: '그린',
};
export const colorLabel = (code) => colorLabels[code] ?? code;

export function toCard(card) {
  return {
    ...card, name: card.productName, brand: card.brand ?? '—',
    rating: card.rating ?? '—', reviews: card.reviews ?? '—', questions: card.questions ?? '—',
  };
}

export function toDetail(detail) {
  return { ...toCard(detail), colors: detail.colors.map(toCard) };
}

export function productLink(product) {
  return `/products/${product.id}?${new URLSearchParams({ color: product.color })}`;
}

export function findOption(product, color, size) {
  return product.colors.find((card) => card.color === color)?.options.find((option) => option.size === size);
}
