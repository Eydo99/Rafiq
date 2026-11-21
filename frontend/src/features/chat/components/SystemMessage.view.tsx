import styles from "./MessageBubble.module.css";

interface SystemMessageProps {
  readonly text: string;
}

export function SystemMessage({ text }: SystemMessageProps) {
  return (
    <p className={styles.systemMessage} dir="auto">
      {text}
    </p>
  );
}
