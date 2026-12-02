"use client";

import { BellIcon, BellRingIcon, Loader2Icon, XIcon } from "lucide-react";
import { useId, useState, useTransition } from "react";

import { setPriceAlert } from "@/app/actions/alerts";
import { currencyLabel, formatAmount } from "@/lib/format";
import { cn } from "@/lib/utils";

interface PriceAlertFormProps {
  productId: number;
  productTitle: string;
  /** The current target, or `undefined` when the user has no alert for this product. */
  initialTarget?: number;
  /** Where to come back to if the session has expired and the user has to sign in again. */
  returnTo: string;
  className?: string;
}

const buttonClass =
  "inline-flex min-h-11 items-center gap-2 rounded-md border border-border-strong px-4 text-sm font-semibold text-ink transition-colors hover:bg-subtle disabled:opacity-60";

/** Sets, changes or removes the price alert for one product on its page. */
export function PriceAlertForm({
  productId,
  productTitle,
  initialTarget,
  returnTo,
  className,
}: PriceAlertFormProps) {
  const inputId = useId();
  const [target, setTarget] = useState(initialTarget);
  const [editing, setEditing] = useState(false);
  const [input, setInput] = useState("");
  const [message, setMessage] = useState<string>();
  const [pending, startTransition] = useTransition();

  function startEditing() {
    setInput(target === undefined ? "" : formatAmount(target));
    setMessage(undefined);
    setEditing(true);
  }

  function submit(targetInput: string | null) {
    setMessage(undefined);
    startTransition(async () => {
      const result = await setPriceAlert(productId, targetInput, returnTo);
      if (result.ok) {
        setTarget(result.targetPrice);
        setEditing(false);
      } else {
        setMessage(result.message);
      }
    });
  }

  if (editing) {
    return (
      <form
        className={cn("flex flex-col gap-2", className)}
        onSubmit={(event) => {
          event.preventDefault();
          submit(input);
        }}
      >
        <label htmlFor={inputId} className="text-sm font-medium text-ink">
          Fiyat bu tutarın altına düşünce haber ver
        </label>
        <div className="flex flex-wrap items-center gap-2">
          <span className="relative">
            <input
              id={inputId}
              inputMode="decimal"
              autoComplete="off"
              autoFocus
              value={input}
              onChange={(event) => setInput(event.target.value)}
              placeholder="Örn. 15.000"
              aria-invalid={message ? true : undefined}
              aria-describedby={message ? `${inputId}-message` : undefined}
              className="h-11 w-40 rounded-md border border-border-strong bg-transparent pr-9 pl-3 font-mono text-sm text-ink tabular-nums outline-none focus-visible:ring-2 focus-visible:ring-ring aria-invalid:border-destructive"
            />
            <span className="pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 text-xs text-ink-muted">
              TL
            </span>
          </span>
          <button type="submit" disabled={pending} className={buttonClass}>
            {pending ? <Loader2Icon className="size-4 animate-spin" aria-hidden /> : null}
            Kaydet
          </button>
          <button
            type="button"
            disabled={pending}
            onClick={() => setEditing(false)}
            className="inline-flex min-h-11 items-center px-2 text-sm text-ink-muted hover:text-ink disabled:opacity-60"
          >
            Vazgeç
          </button>
        </div>
        <AlertMessage id={`${inputId}-message`} message={message} />
      </form>
    );
  }

  if (target === undefined) {
    return (
      <span className={cn("inline-flex flex-col gap-1.5", className)}>
        <button type="button" onClick={startEditing} className={buttonClass}>
          <BellIcon className="size-4" aria-hidden /> Fiyat alarmı kur
        </button>
        <AlertMessage message={message} />
      </span>
    );
  }

  return (
    <span className={cn("inline-flex flex-col gap-1.5", className)}>
      <span className="inline-flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
        <span className="inline-flex items-center gap-2 font-semibold text-ink">
          <BellRingIcon className="size-4" aria-hidden />
          Alarm: {formatAmount(target)} {currencyLabel()} ve altı
        </span>
        <button
          type="button"
          onClick={startEditing}
          disabled={pending}
          className="min-h-9 text-ink-muted underline-offset-4 hover:text-ink hover:underline disabled:opacity-60"
        >
          Değiştir
        </button>
        <button
          type="button"
          onClick={() => submit(null)}
          disabled={pending}
          aria-label={`${productTitle} için fiyat alarmını kaldır`}
          className="min-h-9 text-ink-muted underline-offset-4 hover:text-ink hover:underline disabled:opacity-60"
        >
          {pending ? <Loader2Icon className="size-4 animate-spin" aria-hidden /> : "Kaldır"}
        </button>
      </span>
      <AlertMessage message={message} />
    </span>
  );
}

/** The compact remove button on the alerts page. */
export function PriceAlertRemoveButton({
  productId,
  productTitle,
  returnTo,
}: {
  productId: number;
  productTitle: string;
  returnTo: string;
}) {
  const [message, setMessage] = useState<string>();
  const [pending, startTransition] = useTransition();

  return (
    <span className="inline-flex flex-col items-end gap-1">
      <button
        type="button"
        disabled={pending}
        aria-label={`${productTitle} için fiyat alarmını kaldır`}
        onClick={() => {
          setMessage(undefined);
          startTransition(async () => {
            const result = await setPriceAlert(productId, null, returnTo);
            if (!result.ok) {
              setMessage(result.message);
            }
          });
        }}
        className="inline-flex size-9 items-center justify-center rounded-md text-ink-muted transition-colors hover:bg-subtle hover:text-ink disabled:opacity-50"
      >
        {pending ? (
          <Loader2Icon className="size-4 animate-spin" aria-hidden />
        ) : (
          <XIcon className="size-4" aria-hidden />
        )}
      </button>
      <AlertMessage message={message} />
    </span>
  );
}

function AlertMessage({ id, message }: { id?: string; message?: string }) {
  return (
    <span id={id} role="status" aria-live="polite" className="text-xs text-destructive">
      {message}
    </span>
  );
}
