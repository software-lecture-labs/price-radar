import assert from "node:assert/strict";
import test from "node:test";

import {
  DEFAULT_FAVORITE_SORT,
  FAVORITE_SORTS,
  MAX_FAVORITES,
  parseFavoriteSort,
  sortFavorites,
  summarizeFavorites,
} from "../src/lib/favorites.ts";

function favorite(productId, title, price, addedAt, extra = {}) {
  return {
    productId,
    title,
    store: { code: "trendyol", name: "Trendyol" },
    ...(price === undefined ? {} : { price, currency: "TRY" }),
    addedAt,
    ...extra,
  };
}

const phone = favorite(1, "Telefon", 44000, "2026-11-01T10:00:00Z");
const headphones = favorite(2, "Kulaklık", 1500, "2026-11-03T10:00:00Z", { inStock: false });
const laptop = favorite(3, "Dizüstü bilgisayar", undefined, "2026-11-02T10:00:00Z");
const charger = favorite(4, "Şarj aleti", undefined, "2026-11-04T10:00:00Z");
const all = [phone, headphones, laptop, charger];

const ids = (list) => list.map((item) => item.productId);

test("parses known sorts and falls back to the default for anything else", () => {
  for (const { value } of FAVORITE_SORTS) {
    assert.equal(parseFavoriteSort(value), value);
  }
  for (const value of [undefined, null, "", "price", "YENI", ["ucuz", "ad"], 3]) {
    assert.equal(parseFavoriteSort(value), DEFAULT_FAVORITE_SORT);
  }
});

test("newest first is the default order", () => {
  assert.deepEqual(ids(sortFavorites(all, "yeni")), [4, 2, 3, 1]);
});

test("ties on the date are broken by the higher product id", () => {
  const first = favorite(10, "A", 1, "2026-11-01T10:00:00Z");
  const second = favorite(11, "B", 1, "2026-11-01T10:00:00Z");
  assert.deepEqual(ids(sortFavorites([first, second], "yeni")), [11, 10]);
});

test("price sorts put favourites without a price last, newest first", () => {
  assert.deepEqual(ids(sortFavorites(all, "ucuz")), [2, 1, 4, 3]);
  assert.deepEqual(ids(sortFavorites(all, "pahali")), [1, 2, 4, 3]);
});

test("equal prices fall back to newest first", () => {
  const older = favorite(20, "A", 100, "2026-11-01T10:00:00Z");
  const newer = favorite(21, "B", 100, "2026-11-05T10:00:00Z");
  assert.deepEqual(ids(sortFavorites([older, newer], "ucuz")), [21, 20]);
  assert.deepEqual(ids(sortFavorites([older, newer], "pahali")), [21, 20]);
});

test("title sort follows Turkish alphabetical order", () => {
  // Turkish order: D, K, Ş, T — "Ş" comes after "S" and before "T".
  assert.deepEqual(ids(sortFavorites(all, "ad")), [3, 2, 4, 1]);
});

test("sorting returns a copy and leaves the input untouched", () => {
  const input = [...all];
  const sorted = sortFavorites(input, "ucuz");
  assert.notEqual(sorted, input);
  assert.deepEqual(ids(input), [1, 2, 3, 4]);
});

test("summarizes counts of priced and out-of-stock favourites", () => {
  assert.deepEqual(summarizeFavorites(all), {
    count: 4,
    pricedCount: 2,
    outOfStockCount: 1,
    full: false,
  });
  assert.deepEqual(summarizeFavorites([]), {
    count: 0,
    pricedCount: 0,
    outOfStockCount: 0,
    full: false,
  });
});

test("a list at the backend limit is full", () => {
  const many = Array.from({ length: MAX_FAVORITES }, (_, index) =>
    favorite(index + 1, `Ürün ${index + 1}`, index, "2026-11-01T10:00:00Z"),
  );
  assert.equal(summarizeFavorites(many).full, true);
  assert.equal(summarizeFavorites(many.slice(1)).full, false);
});
