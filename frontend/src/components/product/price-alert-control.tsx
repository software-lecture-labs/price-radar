import { BellIcon } from "lucide-react";
import Link from "next/link";

import { PriceAlertForm } from "@/components/product/price-alert-form";
import { getAlertStatus } from "@/lib/api/alerts";
import { isApiError } from "@/lib/api/problem";
import { readAccessToken } from "@/lib/auth/session";
import { routes } from "@/lib/routes";
import { cn } from "@/lib/utils";

interface PriceAlertControlProps {
  productId: number;
  productTitle: string;
  className?: string;
}

/**
 * The product page's price alert control. Signed-out visitors get a link to sign in that brings them back here;
 * if the alert cannot be loaded, the control starts as "no alert" rather than breaking the page.
 */
export async function PriceAlertControl({
  productId,
  productTitle,
  className,
}: PriceAlertControlProps) {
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
        <BellIcon className="size-4" aria-hidden /> Fiyat alarmı için giriş yap
      </Link>
    );
  }

  let initialTarget: number | undefined;
  try {
    const status = await getAlertStatus(token, productId);
    initialTarget = status.active ? status.targetPrice : undefined;
  } catch (error) {
    if (!isApiError(error) || error.status !== 401) {
      console.error("Could not load the price alert", error);
    }
  }

  return (
    <PriceAlertForm
      productId={productId}
      productTitle={productTitle}
      initialTarget={initialTarget}
      returnTo={returnTo}
      className={className}
    />
  );
}
