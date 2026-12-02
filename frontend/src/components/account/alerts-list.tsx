import { ArrowRightIcon, BellIcon, CheckCircle2Icon, ClockIcon } from "lucide-react";
import Link from "next/link";

import { Price } from "@/components/product/price";
import { PriceAlertRemoveButton } from "@/components/product/price-alert-form";
import { ProductImage } from "@/components/product/product-image";
import { MAX_ALERTS, remainingDrop, sortAlerts, summarizeAlerts } from "@/lib/alerts";
import type { PriceAlert } from "@/lib/api/alerts";
import { currencyLabel, formatAmount } from "@/lib/format";
import { routes } from "@/lib/routes";
import { cn } from "@/lib/utils";

const createdDate = new Intl.DateTimeFormat("tr-TR", { day: "numeric", month: "long" });

export function AlertsList({ alerts }: { alerts: readonly PriceAlert[] }) {
  const summary = summarizeAlerts(alerts);

  if (summary.count === 0) {
    return <EmptyAlerts />;
  }

  return (
    <div className="space-y-6">
      <p className="text-sm text-ink-muted">
        {summary.count} alarm
        {summary.reachedCount > 0 ? ` · ${summary.reachedCount} ürün hedef fiyata ulaştı` : null}
      </p>

      {summary.full ? (
        <p className="rounded-md border border-border-subtle bg-card p-3 text-sm text-ink-muted">
          Alarm sınırına ({MAX_ALERTS} ürün) ulaştın. Yeni alarm kurmak için listeden alarm
          kaldırabilirsin.
        </p>
      ) : null}

      <ul className="grid grid-cols-1 gap-3 sm:grid-cols-2 sm:gap-4 xl:grid-cols-3">
        {sortAlerts(alerts).map((alert) => (
          <AlertCard key={alert.productId} alert={alert} />
        ))}
      </ul>
    </div>
  );
}

function AlertCard({ alert }: { alert: PriceAlert }) {
  const href = routes.product(String(alert.productId));
  const drop = remainingDrop(alert);

  return (
    <li
      className={cn(
        "flex h-full flex-col rounded-lg border bg-card p-3 sm:p-4",
        alert.reached ? "border-drop-foreground/40" : "border-border-subtle",
      )}
    >
      <div className="flex items-start justify-between gap-2">
        <AlertState alert={alert} />
        <PriceAlertRemoveButton
          productId={alert.productId}
          productTitle={alert.title}
          returnTo={routes.alerts}
        />
      </div>
      <Link href={href} className="group flex flex-1 flex-col">
        <ProductImage
          src={alert.imageUrl}
          alt={alert.title}
          sizes="(min-width: 1280px) 25vw, (min-width: 640px) 38vw, 85vw"
          className="my-4 aspect-[4/3] transition-transform duration-300 group-hover:scale-[1.03]"
        />
        <p className="mb-2 text-xs text-ink-muted">{alert.brand ?? alert.store.name}</p>
        <h2 className="mb-4 line-clamp-2 min-h-11 text-sm leading-[1.6] font-semibold text-ink group-hover:underline">
          {alert.title}
        </h2>
        <dl className="mt-auto grid grid-cols-2 gap-3">
          <div>
            <dt className="mb-1 text-xs text-ink-muted">Güncel fiyat</dt>
            <dd>
              {typeof alert.currentPrice === "number" ? (
                <Price amount={alert.currentPrice} currency={alert.currency} size="sm" />
              ) : (
                <span className="text-sm text-ink-muted">Fiyat yok</span>
              )}
            </dd>
          </div>
          <div>
            <dt className="mb-1 text-xs text-ink-muted">Hedef</dt>
            <dd>
              <Price amount={alert.targetPrice} currency={alert.currency} size="sm" />
            </dd>
          </div>
        </dl>
        {drop !== undefined ? (
          <p className="mt-3 text-xs text-ink-muted">
            Hedefe {formatAmount(drop)} {currencyLabel(alert.currency)} kaldı
          </p>
        ) : null}
        <div className="mt-4 flex items-center justify-between gap-2 border-t border-border-subtle pt-3 text-xs">
          <span className="truncate text-ink-muted">
            {createdDate.format(new Date(alert.createdAt))} tarihinde kuruldu
            {alert.inStock === false ? " · Stokta yok" : null}
          </span>
          <span className="flex shrink-0 items-center gap-1 font-semibold text-ink">
            Ürüne git <ArrowRightIcon className="size-3.5" aria-hidden />
          </span>
        </div>
      </Link>
    </li>
  );
}

function AlertState({ alert }: { alert: PriceAlert }) {
  if (alert.reached) {
    return (
      <span className="inline-flex items-center gap-1.5 rounded bg-drop px-2 py-1 text-xs font-semibold text-drop-foreground">
        <CheckCircle2Icon className="size-3.5" aria-hidden /> Hedefe ulaştı
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1.5 pt-2 text-xs text-ink-muted">
      <ClockIcon className="size-3.5" aria-hidden /> Bekliyor
    </span>
  );
}

function EmptyAlerts() {
  return (
    <div className="flex flex-col items-start gap-4 rounded-lg border border-border-subtle bg-card p-6 sm:p-8">
      <BellIcon className="size-7 text-ink-muted" strokeWidth={1.5} aria-hidden />
      <div>
        <h2 className="text-base font-semibold text-ink">Henüz fiyat alarmın yok.</h2>
        <p className="mt-1.5 max-w-lg text-sm leading-6 text-ink-muted">
          Bir ürünün sayfasında &quot;Fiyat alarmı kur&quot; düğmesine bas, hedef fiyatını yaz.
          Fiyat o tutara ya da altına düştüğünde burada görürsün.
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
