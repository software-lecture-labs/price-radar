import { ArrowRightIcon, HeartIcon } from "lucide-react";
import Link from "next/link";

import { Price } from "@/components/product/price";
import { FavoriteButton } from "@/components/product/favorite-button";
import { ProductImage } from "@/components/product/product-image";
import type { Favorite } from "@/lib/api/favorites";
import {
  FAVORITE_SORT_PARAM,
  FAVORITE_SORTS,
  type FavoriteSort,
  MAX_FAVORITES,
  sortFavorites,
  summarizeFavorites,
} from "@/lib/favorites";
import { routes } from "@/lib/routes";
import { cn } from "@/lib/utils";

const addedDate = new Intl.DateTimeFormat("tr-TR", { day: "numeric", month: "long" });

export function FavoritesList({
  favorites,
  sort,
}: {
  favorites: readonly Favorite[];
  sort: FavoriteSort;
}) {
  const summary = summarizeFavorites(favorites);

  if (summary.count === 0) {
    return <EmptyFavorites />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-3">
        <p className="text-sm text-ink-muted">
          {summary.count} ürün
          {summary.pricedCount < summary.count
            ? ` · ${summary.count - summary.pricedCount} üründe fiyat yok`
            : null}
          {summary.outOfStockCount > 0 ? ` · ${summary.outOfStockCount} ürün stokta yok` : null}
        </p>
        <nav aria-label="Sıralama" className="flex flex-wrap gap-1">
          {FAVORITE_SORTS.map((option) => (
            <Link
              key={option.value}
              href={`${routes.favorites}?${new URLSearchParams({ [FAVORITE_SORT_PARAM]: option.value })}`}
              aria-current={option.value === sort ? "true" : undefined}
              className={cn(
                "inline-flex min-h-9 items-center rounded-md px-3 text-xs font-medium text-ink-muted transition-colors hover:bg-subtle hover:text-ink",
                option.value === sort && "bg-subtle text-ink",
              )}
            >
              {option.label}
            </Link>
          ))}
        </nav>
      </div>

      {summary.full ? (
        <p className="rounded-md border border-border-subtle bg-card p-3 text-sm text-ink-muted">
          Favori sınırına ({MAX_FAVORITES} ürün) ulaştın. Yeni ürün eklemek için listeden ürün
          çıkarabilirsin.
        </p>
      ) : null}

      <ul className="grid grid-cols-1 gap-3 sm:grid-cols-2 sm:gap-4 xl:grid-cols-3">
        {sortFavorites(favorites, sort).map((favorite) => (
          <FavoriteCard key={favorite.productId} favorite={favorite} sort={sort} />
        ))}
      </ul>
    </div>
  );
}

function FavoriteCard({ favorite, sort }: { favorite: Favorite; sort: FavoriteSort }) {
  const href = routes.product(String(favorite.productId));
  const returnTo = `${routes.favorites}?${new URLSearchParams({ [FAVORITE_SORT_PARAM]: sort })}`;

  return (
    <li className="flex h-full flex-col rounded-lg border border-border-subtle bg-card p-3 sm:p-4">
      <div className="flex items-start justify-between gap-2">
        <span className="pt-2 text-xs text-ink-muted">
          {addedDate.format(new Date(favorite.addedAt))} tarihinde eklendi
        </span>
        <FavoriteButton
          productId={favorite.productId}
          productTitle={favorite.title}
          initialFavorite
          returnTo={returnTo}
          variant="remove"
        />
      </div>
      <Link href={href} className="group flex flex-1 flex-col">
        <ProductImage
          src={favorite.imageUrl}
          alt={favorite.title}
          sizes="(min-width: 1280px) 25vw, (min-width: 640px) 38vw, 85vw"
          className="my-4 aspect-[4/3] transition-transform duration-300 group-hover:scale-[1.03]"
        />
        <p className="mb-2 text-xs text-ink-muted">{favorite.brand ?? favorite.store.name}</p>
        <h2 className="mb-4 line-clamp-2 min-h-11 text-sm leading-[1.6] font-semibold text-ink group-hover:underline">
          {favorite.title}
        </h2>
        <div className="mt-auto">
          {typeof favorite.price === "number" ? (
            <Price amount={favorite.price} currency={favorite.currency} />
          ) : (
            <span className="text-sm text-ink-muted">Henüz fiyat bilgisi yok</span>
          )}
        </div>
        <div className="mt-4 flex items-center justify-between gap-2 border-t border-border-subtle pt-3 text-xs">
          <span className="truncate text-ink-muted">
            {favorite.store.name}
            {favorite.inStock === false ? " · Stokta yok" : null}
          </span>
          <span className="flex shrink-0 items-center gap-1 font-semibold text-ink">
            Fiyatları karşılaştır <ArrowRightIcon className="size-3.5" aria-hidden />
          </span>
        </div>
      </Link>
    </li>
  );
}

function EmptyFavorites() {
  return (
    <div className="flex flex-col items-start gap-4 rounded-lg border border-border-subtle bg-card p-6 sm:p-8">
      <HeartIcon className="size-7 text-ink-muted" strokeWidth={1.5} aria-hidden />
      <div>
        <h2 className="text-base font-semibold text-ink">Henüz favori ürünün yok.</h2>
        <p className="mt-1.5 max-w-lg text-sm leading-6 text-ink-muted">
          Takip etmek istediğin ürünlerin sayfasındaki &quot;Favorilere ekle&quot; düğmesine bas,
          hepsini burada bir arada gör.
        </p>
      </div>
      <Link
        href={routes.search()}
        className="inline-flex min-h-11 items-center gap-2 rounded-md border border-border-strong px-4 text-sm font-semibold text-ink transition-colors hover:bg-subtle"
      >
        Ürünlere göz at <ArrowRightIcon className="size-4" aria-hidden />
      </Link>
    </div>
  );
}
