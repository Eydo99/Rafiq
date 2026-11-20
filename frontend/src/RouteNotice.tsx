import type { SupportedLocale } from "./config/env.config";
import { Link } from "react-router-dom";
import styles from "./RouteNotice.module.css";

interface Props {
  readonly path: string;
  readonly locale: SupportedLocale;
}

export function RouteNotice({ path, locale }: Props) {
  const isArabic = locale === "ar";
  const isSignup = path === "/signup";
  const title = isSignup
    ? isArabic
      ? "إنشاء حساب"
      : "Sign up"
    : isArabic
      ? "الصفحة غير موجودة"
      : "Page not found";

  return (
    <main className={styles.notice}>
      <h1>{title}</h1>
      <p>
        {isSignup
          ? isArabic
            ? "خدمة الحسابات لم تفتح بعد."
            : "Account access isn’t ready yet."
          : isArabic
            ? "تعذر العثور على الصفحة المطلوبة."
            : "We couldn’t find that page."}
      </p>
      <Link to="/">{isArabic ? "العودة للرئيسية" : "Back to home"}</Link>
    </main>
  );
}
