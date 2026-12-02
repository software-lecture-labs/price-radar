import type { Metadata } from "next";
import { redirect } from "next/navigation";

import { FavoritesList } from "@/components/account/favorites-list";
import { type Favorite, listFavorites } from "@/lib/api/favorites";
import { isApiError } from "@/lib/api/problem";
import { requireUser } from "@/lib/auth/dal";
import { readAccessToken } from "@/lib/auth/session";
import { FAVORITE_SORT_PARAM, parseFavoriteSort } from "@/lib/favorites";
import { routes } from "@/lib/routes";

export const metadata: Metadata = { title: "Favoriler" };

export default async function FavoritesPage(props: PageProps<"/hesabim/favoriler">) {
  await requireUser(routes.favorites);
  const sort = parseFavoriteSort((await props.searchParams)[FAVORITE_SORT_PARAM]);
  const token = await readAccessToken();
  if (!token) redirect(routes.login(routes.favorites));

  let favorites: Favorite[] | null = null;
  let signedOut = false;
  try {
    favorites = await listFavorites(token);
  } catch (error) {
    if (isApiError(error) && error.status === 401) {
      signedOut = true;
    } else {
      console.error("Could not load favorites", error);
    }
  }
  if (signedOut) redirect(routes.login(routes.favorites));

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold tracking-tight">Favoriler</h1>
      {favorites ? (
        <FavoritesList favorites={favorites} sort={sort} />
      ) : (
        <p className="rounded-lg border border-border-subtle bg-card p-6 text-sm text-ink-muted">
          Favorilerine şu anda ulaşılamıyor. Biraz sonra yeniden deneyebilirsin.
        </p>
      )}
    </div>
  );
}
