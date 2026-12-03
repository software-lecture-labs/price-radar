"use client";

import { HeartIcon, Loader2Icon, XIcon } from "lucide-react";
import { useOptimistic, useState, useTransition } from "react";

import { setFavorite } from "@/app/actions/favorites";
import { cn } from "@/lib/utils";

interface FavoriteButtonProps {
  productId: number;
  productTitle: string;
  initialFavorite: boolean;
  /** Where to come back to if the session has expired and the user has to sign in again. */
  returnTo: string;
  /** `toggle` adds and removes, as on the product page; `remove` is the compact button on the favourites page. */
  variant?: "toggle" | "remove";
  className?: string;
}

export function FavoriteButton({
  productId,
  productTitle,
  initialFavorite,
  returnTo,
  variant = "toggle",
  className,
}: FavoriteButtonProps) {
  const [favorite, setFavoriteState] = useState(initialFavorite);
  const [optimisticFavorite, setOptimisticFavorite] = useOptimistic(favorite);
  const [message, setMessage] = useState<string>();
  const [pending, startTransition] = useTransition();

  function toggle() {
    const next = !optimisticFavorite;
    setMessage(undefined);
    startTransition(async () => {
      setOptimisticFavorite(next);
      const result = await setFavorite(productId, next, returnTo);
      setFavoriteState(result.favorite);
      if (!result.ok) {
        setMessage(result.message);
      }
    });
  }

  if (variant === "remove") {
    return (
      <span className={cn("inline-flex flex-col items-end gap-1", className)}>
        <button
          type="button"
          onClick={toggle}
          disabled={pending}
          aria-label={`${productTitle} ürününü favorilerden çıkar`}
          className="inline-flex size-9 items-center justify-center rounded-md text-ink-muted transition-colors hover:bg-subtle hover:text-ink disabled:opacity-50"
        >
          {pending ? (
            <Loader2Icon className="size-4 animate-spin" aria-hidden />
          ) : (
            <XIcon className="size-4" aria-hidden />
          )}
        </button>
        <FavoriteMessage message={message} />
      </span>
    );
  }

  return (
    <span className={cn("inline-flex flex-col gap-1.5", className)}>
      <button
        type="button"
        onClick={toggle}
        disabled={pending}
        aria-pressed={optimisticFavorite}
        className="inline-flex min-h-11 items-center gap-2 rounded-md border border-border-strong px-4 text-sm font-semibold text-ink transition-colors hover:bg-subtle disabled:opacity-60"
      >
        <HeartIcon
          className={cn("size-4", optimisticFavorite && "fill-current text-red-600")}
          aria-hidden
        />
        {optimisticFavorite ? "Favorilerde" : "Favorilere ekle"}
      </button>
      <FavoriteMessage message={message} />
    </span>
  );
}

function FavoriteMessage({ message }: { message?: string }) {
  return (
    <span role="status" aria-live="polite" className="text-xs text-destructive">
      {message}
    </span>
  );
}
