import type { Metadata } from "next";
import { redirect } from "next/navigation";

import { AlertsList } from "@/components/account/alerts-list";
import { listAlerts, type PriceAlert } from "@/lib/api/alerts";
import { isApiError } from "@/lib/api/problem";
import { requireUser } from "@/lib/auth/dal";
import { readAccessToken } from "@/lib/auth/session";
import { routes } from "@/lib/routes";

export const metadata: Metadata = { title: "Fiyat alarmları" };

export default async function AlertsPage() {
  await requireUser(routes.alerts);
  const token = await readAccessToken();
  if (!token) redirect(routes.login(routes.alerts));

  let alerts: PriceAlert[] | null = null;
  let signedOut = false;
  try {
    alerts = await listAlerts(token);
  } catch (error) {
    if (isApiError(error) && error.status === 401) {
      signedOut = true;
    } else {
      console.error("Could not load price alerts", error);
    }
  }
  if (signedOut) redirect(routes.login(routes.alerts));

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold tracking-tight">Fiyat alarmları</h1>
      {alerts ? (
        <AlertsList alerts={alerts} />
      ) : (
        <p className="rounded-lg border border-border-subtle bg-card p-6 text-sm text-ink-muted">
          Fiyat alarmlarına şu anda ulaşılamıyor. Biraz sonra yeniden deneyebilirsin.
        </p>
      )}
    </div>
  );
}
