import { HeartIcon } from "lucide-react";
import Link from "next/link";

import { FavoriteButton } from "@/components/product/favorite-button";
import { getFavoriteStatus } from "@/lib/api/favorites";
import { isApiError } from "@/lib/api/problem";
import { readAccessToken } from "@/lib/auth/session";
import { routes } from "@/lib/routes";
import { cn } from "@/lib/utils";

interface FavoriteControlProps {
  productId: number;
  productTitle: string;
  className?: string;
}

/**
 * The product page's favourite button. Signed-out visitors get a link to sign in that brings them back here;
 * if the favourite status cannot be loaded, the button starts as "not a favourite" rather than breaking the page.
 */
export async function FavoriteControl({
  productId,
  productTitle,
  className,
}: FavoriteControlProps) {
  const returnTo = routes.product(String(productId));
  const token = await readAccessToken();

  if (!token) {
    return (
      <Link
        href={routes.login(returnTo)}
        className={cn(
          "inline-flex min-h-11 items-center gap-2 rounded-md border border-border-strong px-4 text-sm font-semibold text-ink transition-colors hover:bg-subtle",
          className,
        )}
      >
        <HeartIcon className="size-4" aria-hidden /> Favorilere eklemek için giriş yap
      </Link>
    );
  }

  let initialFavorite = false;
  try {
    initialFavorite = (await getFavoriteStatus(token, productId)).favorite;
  } catch (error) {
    if (!isApiError(error) || error.status !== 401) {
      console.error("Could not load the favorite status", error);
    }
  }

  return (
    <FavoriteButton
      productId={productId}
      productTitle={productTitle}
      initialFavorite={initialFavorite}
      returnTo={returnTo}
      className={className}
    />
  );
}
