import React from "react";
import styles from "./KhayamiyaCanvas.module.css";

export interface KhayamiyaCanvasProps {
  readonly children: React.ReactNode;
}

export const KhayamiyaCanvas: React.FC<KhayamiyaCanvasProps> = ({
  children,
}) => {
  return <div className={styles.siteCanvas}>{children}</div>;
};
