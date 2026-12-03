import { apiFetch } from "@/lib/api/client";
import type { StoreRef } from "@/lib/api/products";

/** One favourite, as returned by `GET /api/v1/me/favorites`. Price fields are absent until a price is observed. */
export interface Favorite {
  productId: number;
  title: string;
  brand?: string;
  imageUrl?: string;
  store: StoreRef;
  price?: number;
  currency?: string;
  inStock?: boolean;
  addedAt: string;
}

export interface FavoriteStatus {
  productId: number;
  favorite: boolean;
}

// Called only from the server (Server Components and Server Actions): the access token stays in its cookie.

export function listFavorites(accessToken: string): Promise<Favorite[]> {
  return apiFetch<Favorite[]>("/me/favorites", { token: accessToken, cache: "no-store" });
}

export function getFavoriteStatus(accessToken: string, productId: number): Promise<FavoriteStatus> {
  return apiFetch<FavoriteStatus>(`/me/favorites/${productId}`, {
    token: accessToken,
    cache: "no-store",
  });
}

export function addFavorite(accessToken: string, productId: number): Promise<FavoriteStatus> {
  return apiFetch<FavoriteStatus>(`/me/favorites/${productId}`, {
    method: "PUT",
    token: accessToken,
    cache: "no-store",
  });
}

export function removeFavorite(accessToken: string, productId: number): Promise<void> {
  return apiFetch<void>(`/me/favorites/${productId}`, {
    method: "DELETE",
    token: accessToken,
    cache: "no-store",
  });
}
