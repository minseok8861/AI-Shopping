import { createContext, useContext } from 'react';

export const ProductLikesContext = createContext(null);

export function useProductLike(product) {
  const { likesById, setLikesById } = useContext(ProductLikesContext);
  const initiallyLiked = Boolean(product.liked);
  const key = product.candidateKey;
  const liked = likesById[key] ?? initiallyLiked;

  function setLiked(nextLiked) {
    setLikesById((previous) => ({ ...previous, [key]: nextLiked }));
  }

  return {
    liked,
    setLiked,
    likeCount: (product.likes ?? 0) + Number(liked) - Number(initiallyLiked),
  };
}
