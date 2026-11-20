import React from "react";
import styles from "./Button.module.css";

export interface ButtonProps {
  readonly children: React.ReactNode;
  readonly secondary?: boolean;
  readonly disabled?: boolean;
  readonly className?: string;
  readonly onClick?: () => void;
}

export const Button: React.FC<ButtonProps> = ({
  children,
  secondary = false,
  disabled = false,
  className = "",
  onClick,
}) => {
  const buttonClass = [
    styles.btn,
    secondary ? styles.btnSecondary : "",
    className,
  ]
    .filter(Boolean)
    .join(" ");

  return (
    <button
      type="button"
      className={buttonClass}
      disabled={disabled}
      onClick={onClick}
    >
      {children}
    </button>
  );
};
