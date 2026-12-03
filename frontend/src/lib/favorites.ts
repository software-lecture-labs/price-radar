import type { Favorite } from "./api/favorites";

/** Upper bound enforced by the backend (FavoriteService.MAX_FAVORITES). */
export const MAX_FAVORITES = 200;

/** Query parameter for the favourites page's sort order. */
export const FAVORITE_SORT_PARAM = "sirala";

export const FAVORITE_SORTS = [
  { value: "yeni", label: "Son eklenen" },
  { value: "ucuz", label: "En düşük fiyat" },
  { value: "pahali", label: "En yüksek fiyat" },
  { value: "ad", label: "Ürün adı" },
] as const;

export type FavoriteSort = (typeof FAVORITE_SORTS)[number]["value"];

export const DEFAULT_FAVORITE_SORT: FavoriteSort = "yeni";

/** Anything that is not a known sort, including a repeated `?sirala=` parameter, falls back to the default. */
export function parseFavoriteSort(value: unknown): FavoriteSort {
  return FAVORITE_SORTS.some((sort) => sort.value === value)
    ? (value as FavoriteSort)
    : DEFAULT_FAVORITE_SORT;
}

const titleCollator = new Intl.Collator("tr", { sensitivity: "base", numeric: true });

function hasPrice(favorite: Favorite): favorite is Favorite & { price: number } {
  return typeof favorite.price === "number" && Number.isFinite(favorite.price);
}

function byNewest(a: Favorite, b: Favorite): number {
  return Date.parse(b.addedAt) - Date.parse(a.addedAt) || b.productId - a.productId;
}

/**
 * Returns a sorted copy. For the price sorts, favourites without a price go last in their newest-first order,
 * so a missing price never looks like the cheapest or the most expensive offer.
 */
export function sortFavorites(favorites: readonly Favorite[], sort: FavoriteSort): Favorite[] {
  const sorted = [...favorites];
  switch (sort) {
    case "ucuz":
    case "pahali": {
      const direction = sort === "ucuz" ? 1 : -1;
      return sorted.sort((a, b) => {
        if (hasPrice(a) && hasPrice(b)) {
          return (a.price - b.price) * direction || byNewest(a, b);
        }
        if (hasPrice(a) !== hasPrice(b)) {
          return hasPrice(a) ? -1 : 1;
        }
        return byNewest(a, b);
      });
    }
    case "ad":
      return sorted.sort((a, b) => titleCollator.compare(a.title, b.title) || byNewest(a, b));
    case "yeni":
      return sorted.sort(byNewest);
  }
}

export interface FavoritesSummary {
  count: number;
  pricedCount: number;
  outOfStockCount: number;
  /** True when the backend will refuse another favourite. */
  full: boolean;
}

export function summarizeFavorites(favorites: readonly Favorite[]): FavoritesSummary {
  return {
    count: favorites.length,
    pricedCount: favorites.filter(hasPrice).length,
    outOfStockCount: favorites.filter((favorite) => favorite.inStock === false).length,
    full: favorites.length >= MAX_FAVORITES,
  };
}
