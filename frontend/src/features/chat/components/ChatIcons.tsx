import type { ReactNode } from "react";

export type ChatIconName =
  | "bell"
  | "bellOff"
  | "lock"
  | "megaphone"
  | "pin"
  | "bubble"
  | "search"
  | "more"
  | "send"
  | "clip"
  | "fwd"
  | "check"
  | "shield"
  | "star"
  | "cloudOff"
  | "retry"
  | "clock"
  | "warn"
  | "sheet"
  | "book"
  | "down"
  | "ban";

const ICON_PATHS: Record<ChatIconName, ReactNode> = {
  bell: (
    <path d="M18 8a6 6 0 0 0-12 0c0 7-3 8-3 8h18s-3-1-3-8M10 20a2 2 0 0 0 4 0" />
  ),
  bellOff: (
    <path d="M18 8a6 6 0 0 0-9.3-5M6 8c0 7-3 8-3 8h13M10 20a2 2 0 0 0 4 0M3 3l18 18" />
  ),
  lock: (
    <>
      <rect x="5" y="10" width="14" height="11" rx="2" />
      <path d="M8 10V7a4 4 0 0 1 8 0v3" />
    </>
  ),
  megaphone: (
    <path d="M3 11v2a1 1 0 0 0 1 1h2l8 4V6L6 10H4a1 1 0 0 0-1 1zM18 8a4 4 0 0 1 0 8" />
  ),
  pin: <path d="m15 4 5 5-3 1-3 3v3h-2l-4-4v-2h3l3-3 1-3ZM10 14l-6 6" />,
  bubble: <path d="M4 5h16v11H9l-5 4z" />,
  search: (
    <>
      <circle cx="10.5" cy="10.5" r="6.5" />
      <path d="m16 16 5 5" />
    </>
  ),
  more: (
    <>
      <circle cx="5" cy="12" r="1.2" fill="currentColor" stroke="none" />
      <circle cx="12" cy="12" r="1.2" fill="currentColor" stroke="none" />
      <circle cx="19" cy="12" r="1.2" fill="currentColor" stroke="none" />
    </>
  ),
  send: <path d="M4 12 20 4l-6 16-3-7z" />,
  clip: (
    <path d="m20 12-8 8a5 5 0 0 1-7-7l9-9a3 3 0 0 1 4 4l-9 9a1 1 0 0 1-2-2l8-8" />
  ),
  fwd: <path d="m9 18 6-6-6-6" />,
  check: <path d="m5 12 4 4L19 6" />,
  shield: <path d="M12 3l8 3v6c0 5-3 8-8 9-5-1-8-4-8-9V6z" />,
  star: (
    <path d="m12 3 2.6 5.6 6 .7-4.5 4.1 1.2 6L12 16.5l-5.3 2.9 1.2-6-4.5-4.1 6-.7z" />
  ),
  cloudOff: <path d="M3 3l18 18M8 8a5 5 0 0 0-1 9h11M17 13a4 4 0 0 0-5-4" />,
  retry: <path d="M20 11a8 8 0 1 0-2 6M20 4v7h-7" />,
  clock: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </>
  ),
  warn: <path d="M12 3 2 20h20zM12 10v4M12 17h.01" />,
  sheet: (
    <>
      <path d="M6 2h8l4 4v16H6z" />
      <path d="M14 2v5h5M9 12h6m-6 4h6" />
    </>
  ),
  book: (
    <>
      <path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20V5H6.5A2.5 2.5 0 0 0 4 7.5z" />
      <path d="M8 7h8M8 11h6" />
    </>
  ),
  down: <path d="m6 9 6 6 6-6" />,
  ban: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="m5.6 5.6 12.8 12.8" />
    </>
  ),
};

interface ChatIconProps {
  readonly name: ChatIconName;
  readonly size?: number;
  readonly className?: string;
}

export function ChatIcon({ name, size = 18, className }: ChatIconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.85}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      className={className}
    >
      {ICON_PATHS[name]}
    </svg>
  );
}
