"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";

import * as favoritesApi from "@/lib/api/favorites";
import { isApiError } from "@/lib/api/problem";
import { safeRedirectPath } from "@/lib/auth/redirect";
import { readAccessToken } from "@/lib/auth/session";
import { MAX_FAVORITES } from "@/lib/favorites";
import { routes } from "@/lib/routes";

export type FavoriteActionResult =
  { ok: true; favorite: boolean } | { ok: false; favorite: boolean; message: string };

/**
 * Adds or removes a favourite for the signed-in user. Without a session it sends the user to sign in and
 * brings them back to `returnTo` afterwards.
 */
export async function setFavorite(
  productId: number,
  favorite: boolean,
  returnTo: string,
): Promise<FavoriteActionResult> {
  const back = safeRedirectPath(returnTo, routes.favorites);
  if (!Number.isSafeInteger(productId) || productId <= 0) {
    return { ok: false, favorite: !favorite, message: "Geçersiz ürün." };
  }

  const token = await readAccessToken();
  if (!token) {
    redirect(routes.login(back));
  }

  let signedOut = false;
  let failure: string | undefined;
  try {
    if (favorite) {
      await favoritesApi.addFavorite(token, productId);
    } else {
      await favoritesApi.removeFavorite(token, productId);
    }
  } catch (error) {
    if (isApiError(error) && error.status === 401) {
      signedOut = true;
    } else if (isApiError(error) && error.status === 404) {
      failure = "Bu ürün artık bulunmuyor.";
    } else if (isApiError(error) && error.status === 409) {
      failure = `En fazla ${MAX_FAVORITES} ürünü favorilerine ekleyebilirsin.`;
    } else {
      console.error("Updating a favorite failed", error);
      failure = "Favoriler şu anda güncellenemiyor. Lütfen biraz sonra tekrar deneyin.";
    }
  }

  // redirect() works by throwing, so it stays outside the try block above.
  if (signedOut) {
    redirect(routes.login(back));
  }
  if (failure) {
    return { ok: false, favorite: !favorite, message: failure };
  }

  revalidatePath(routes.favorites);
  revalidatePath(routes.product(String(productId)));
  return { ok: true, favorite };
}
