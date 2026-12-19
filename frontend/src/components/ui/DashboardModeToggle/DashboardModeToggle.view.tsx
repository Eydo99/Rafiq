import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../../config/env.config";
import styles from "./DashboardModeToggle.module.css";

export interface DashboardModeToggleProps {
  /** The dashboard the user is currently viewing. */
  readonly mode: "student" | "admin";
  readonly locale: SupportedLocale;
}

/**
 * Links an account that is both a student and an admin between the student
 * dashboard and the platform admin console.
 */
export function DashboardModeToggle({
  mode,
  locale,
}: DashboardModeToggleProps) {
  const arabic = locale === "ar";
  const target = mode === "student" ? "/admin" : "/dashboard";
  const label =
    mode === "student"
      ? arabic
        ? "لوحة الإدارة"
        : "Admin dashboard"
      : arabic
        ? "لوحة الطالب"
        : "Student dashboard";

  return (
    <Link className={styles.toggle} to={target}>
      <span className={styles.icon} aria-hidden="true">
        ⇄
      </span>
      {label}
    </Link>
  );
}
