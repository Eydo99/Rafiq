import React from "react";
import styles from "./PillBadge.module.css";

export interface PillBadgeProps {
  readonly children: React.ReactNode;
}

export const PillBadge: React.FC<PillBadgeProps> = ({ children }) => {
  return (
    <span className={styles.pill}>
      <i aria-hidden="true">✓</i>
      {children}
    </span>
  );
};
