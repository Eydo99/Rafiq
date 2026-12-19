import { useChatT } from "../i18n/chat.strings";
import type { ConnectionState } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import styles from "./ConnectionBanner.module.css";

interface ConnectionBannerProps {
  readonly connectionState: ConnectionState;
}

export function ConnectionBanner({ connectionState }: ConnectionBannerProps) {
  const { t } = useChatT();

  if (connectionState === "connected" || connectionState === "connecting") {
    return null;
  }

  const isOffline = connectionState === "offline";

  return (
    <div
      className={`${styles.banner} ${isOffline ? styles.offline : styles.reconnecting}`}
      role="status"
      aria-live="polite"
    >
      <ChatIcon name={isOffline ? "cloudOff" : "retry"} size={16} />
      <span>{isOffline ? t("offline") : t("reconnecting")}</span>
    </div>
  );
}
