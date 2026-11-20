import { useSyncExternalStore } from "react";

/**
 * Shared unread-count store so `useChatUnreadTotal()` can be imported from
 * `src/features/chat/index.ts` and wired into the top bar with one line.
 */
let unreadTotal = 0;
const listeners = new Set<() => void>();

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

function getSnapshot(): number {
  return unreadTotal;
}

export function setChatUnreadTotal(next: number): void {
  const safe = Math.max(0, Math.floor(next));
  if (safe === unreadTotal) return;
  unreadTotal = safe;
  listeners.forEach((listener) => listener());
}

export function useChatUnreadTotal(): number {
  return useSyncExternalStore(subscribe, getSnapshot, getSnapshot);
}
