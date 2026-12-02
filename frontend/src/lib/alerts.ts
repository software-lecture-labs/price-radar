import type { PriceAlert } from "./api/alerts";

/** Upper bound enforced by the backend (PriceAlertService.MAX_ALERTS). */
export const MAX_ALERTS = 50;

/** Largest target the backend's numeric(16, 2) column accepts: 14 digits before the decimal point. */
const MAX_TARGET = 99_999_999_999_999.99;

export type TargetPriceResult = { ok: true; value: number } | { ok: false; message: string };

/**
 * Reads a target price typed the way people write prices in Turkish: "15000", "15.000", "15.000,50", "14999,9"
 * or "15000.50". A comma is always the decimal separator; a dot is a thousands separator when it splits the
 * number into groups of three ("15.000", "1.250.000"), otherwise it is a decimal point. "TL", "₺" and spaces
 * are ignored.
 */
export function parseTargetPrice(input: string): TargetPriceResult {
  const text = input.replace(/\s+/g, "").replace(/₺|tl$/i, "");
  if (text === "") {
    return { ok: false, message: "Hedef fiyatı yaz." };
  }

  let normalized: string;
  if (text.includes(",")) {
    if (!/^\d{1,3}(\.\d{3})*,\d+$|^\d+,\d+$/.test(text)) {
      return { ok: false, message: "Fiyatı 15.000 ya da 15.000,50 gibi yaz." };
    }
    normalized = text.replace(/\./g, "").replace(",", ".");
  } else if (/^\d{1,3}(\.\d{3})+$/.test(text)) {
    normalized = text.replace(/\./g, "");
  } else if (/^\d+(\.\d+)?$/.test(text)) {
    normalized = text;
  } else {
    return { ok: false, message: "Fiyatı 15.000 ya da 15.000,50 gibi yaz." };
  }

  const fraction = normalized.split(".")[1];
  if (fraction !== undefined && fraction.length > 2) {
    return { ok: false, message: "Kuruş en fazla iki basamak olabilir." };
  }
  const value = Number(normalized);
  if (!Number.isFinite(value) || value <= 0) {
    return { ok: false, message: "Hedef fiyat sıfırdan büyük olmalı." };
  }
  if (value > MAX_TARGET) {
    return { ok: false, message: "Bu fiyat çok yüksek." };
  }
  return { ok: true, value };
}

/** How far the current price still is above the target, or `undefined` when there is no price or it is reached. */
export function remainingDrop(alert: PriceAlert): number | undefined {
  if (typeof alert.currentPrice !== "number" || alert.reached) {
    return undefined;
  }
  // Prices have at most two decimals; rounding hides floating-point noise such as 0.30000000000000004.
  return Math.round((alert.currentPrice - alert.targetPrice) * 100) / 100;
}

function byNewest(a: PriceAlert, b: PriceAlert): number {
  return Date.parse(b.createdAt) - Date.parse(a.createdAt) || b.productId - a.productId;
}

/** Returns a sorted copy: alerts whose target is reached come first, then the rest; newest first within each. */
export function sortAlerts(alerts: readonly PriceAlert[]): PriceAlert[] {
  return [...alerts].sort((a, b) => Number(b.reached) - Number(a.reached) || byNewest(a, b));
}

export interface AlertsSummary {
  count: number;
  reachedCount: number;
  /** True when the backend will refuse another alert. */
  full: boolean;
}

export function summarizeAlerts(alerts: readonly PriceAlert[]): AlertsSummary {
  return {
    count: alerts.length,
    reachedCount: alerts.filter((alert) => alert.reached).length,
    full: alerts.length >= MAX_ALERTS,
  };
}
