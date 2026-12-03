"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";

import * as alertsApi from "@/lib/api/alerts";
import { isApiError } from "@/lib/api/problem";
import { MAX_ALERTS, parseTargetPrice } from "@/lib/alerts";
import { safeRedirectPath } from "@/lib/auth/redirect";
import { readAccessToken } from "@/lib/auth/session";
import { routes } from "@/lib/routes";

export type AlertActionResult = { ok: true; targetPrice?: number } | { ok: false; message: string };

/**
 * Sets or removes the signed-in user's price alert for a product. `targetInput` is what the user typed; pass
 * `null` to remove the alert. Without a session it sends the user to sign in and back to `returnTo` afterwards.
 */
export async function setPriceAlert(
  productId: number,
  targetInput: string | null,
  returnTo: string,
): Promise<AlertActionResult> {
  const back = safeRedirectPath(returnTo, routes.alerts);
  if (!Number.isSafeInteger(productId) || productId <= 0) {
    return { ok: false, message: "Geçersiz ürün." };
  }

  let targetPrice: number | undefined;
  if (targetInput !== null) {
    const parsed = parseTargetPrice(targetInput);
    if (!parsed.ok) {
      return { ok: false, message: parsed.message };
    }
    targetPrice = parsed.value;
  }

  const token = await readAccessToken();
  if (!token) {
    redirect(routes.login(back));
  }

  let signedOut = false;
  let failure: string | undefined;
  try {
    if (targetPrice === undefined) {
      await alertsApi.removeAlert(token, productId);
    } else {
      await alertsApi.saveAlert(token, productId, targetPrice);
    }
  } catch (error) {
    if (isApiError(error) && error.status === 401) {
      signedOut = true;
    } else if (isApiError(error) && error.status === 404) {
      failure = "Bu ürün artık bulunmuyor.";
    } else if (isApiError(error) && error.status === 409) {
      failure = `En fazla ${MAX_ALERTS} fiyat alarmı kurabilirsin.`;
    } else if (isApiError(error) && error.status === 400) {
      failure = "Hedef fiyat geçerli değil.";
    } else {
      console.error("Updating a price alert failed", error);
      failure = "Fiyat alarmı şu anda güncellenemiyor. Lütfen biraz sonra tekrar deneyin.";
    }
  }

  // redirect() works by throwing, so it stays outside the try block above.
  if (signedOut) {
    redirect(routes.login(back));
  }
  if (failure) {
    return { ok: false, message: failure };
  }

  revalidatePath(routes.alerts);
  revalidatePath(routes.product(String(productId)));
  return { ok: true, targetPrice };
}
