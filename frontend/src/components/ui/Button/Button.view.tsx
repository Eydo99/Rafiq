import React from "react";
import { AppLink } from "../../../routing/AppLink";
import styles from "./Button.module.css";

export interface ButtonProps {
  readonly children: React.ReactNode;
  readonly secondary?: boolean;
  readonly disabled?: boolean;
  readonly className?: string;
  readonly onClick?: () => void;
  readonly href?: string;
}

export const Button: React.FC<ButtonProps> = ({
  children,
  secondary = false,
  disabled = false,
  className = "",
  onClick,
  href,
}) => {
  const buttonClass = [
    styles.btn,
    secondary ? styles.btnSecondary : "",
    className,
  ]
    .filter(Boolean)
    .join(" ");

  if (href && !disabled) {
    return (
      <AppLink className={buttonClass} href={href}>
        {children}
      </AppLink>
    );
  }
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
