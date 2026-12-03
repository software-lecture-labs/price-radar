import { apiFetch } from "@/lib/api/client";
import type { StoreRef } from "@/lib/api/products";

/**
 * One price alert, as returned by `GET /api/v1/me/alerts`. `currentPrice` and the fields after it are absent until
 * a price is observed; `reached` is worked out by the backend from the latest price.
 */
export interface PriceAlert {
  productId: number;
  title: string;
  brand?: string;
  imageUrl?: string;
  store: StoreRef;
  targetPrice: number;
  currentPrice?: number;
  currency?: string;
  inStock?: boolean;
  reached: boolean;
  createdAt: string;
}

export interface PriceAlertStatus {
  productId: number;
  active: boolean;
  targetPrice?: number;
}

// Called only from the server (Server Components and Server Actions): the access token stays in its cookie.

export function listAlerts(accessToken: string): Promise<PriceAlert[]> {
  return apiFetch<PriceAlert[]>("/me/alerts", { token: accessToken, cache: "no-store" });
}

export function getAlertStatus(accessToken: string, productId: number): Promise<PriceAlertStatus> {
  return apiFetch<PriceAlertStatus>(`/me/alerts/${productId}`, {
    token: accessToken,
    cache: "no-store",
  });
}

export function saveAlert(
  accessToken: string,
  productId: number,
  targetPrice: number,
): Promise<PriceAlertStatus> {
  return apiFetch<PriceAlertStatus>(`/me/alerts/${productId}`, {
    method: "PUT",
    token: accessToken,
    body: { targetPrice },
    cache: "no-store",
  });
}

export function removeAlert(accessToken: string, productId: number): Promise<void> {
  return apiFetch<void>(`/me/alerts/${productId}`, {
    method: "DELETE",
    token: accessToken,
    cache: "no-store",
  });
}
