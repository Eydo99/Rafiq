import type { ChatReplyRef } from "../types/chat.types";
import styles from "./MessageBubble.module.css";

interface ReplyQuoteProps {
  readonly replyTo: ChatReplyRef;
}

export function ReplyQuote({ replyTo }: ReplyQuoteProps) {
  return (
    <div className={styles.replyQuote}>
      <strong className={styles.replyAuthor}>{replyTo.authorName}</strong>
      <span className={styles.replySnippet} dir="auto">
        {replyTo.snippet}
      </span>
    </div>
  );
}
