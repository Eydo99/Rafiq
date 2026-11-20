import React from "react";
import styles from "./OuterLatticeFrame.module.css";

export interface OuterLatticeFrameProps {
  readonly children: React.ReactNode;
  readonly isDark?: boolean;
  readonly isSwitching?: boolean;
}

export const OuterLatticeFrame: React.FC<OuterLatticeFrameProps> = ({
  children,
  isDark = false,
  isSwitching = false,
}) => {
  const frameClassName = [
    styles.outerFrame,
    isDark ? "dark" : "",
    isSwitching ? "switching" : "",
  ]
    .filter(Boolean)
    .join(" ");

  return (
    <main className={frameClassName}>
      <div className="qamariya-shutter" aria-hidden="true">
        <i />
        <i />
        <i />
        <i />
      </div>
      {children}
    </main>
  );
};
