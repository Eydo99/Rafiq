import React from "react";
import { AppLink } from "../../../../routing/AppLink";
import { isExternalHref, sanitizeHref } from "../../../../config/security.util";
import { LandingPageResponseDto } from "../../../../models/interfaces/landing.dto";
import styles from "./FooterSection.module.css";

export interface FooterSectionProps {
  readonly data: LandingPageResponseDto["footer"];
  readonly onToggleLocale: () => void;
  readonly switchLanguageAriaLabel?: string;
}

export const FooterSection: React.FC<FooterSectionProps> = ({
  data,
  onToggleLocale,
  switchLanguageAriaLabel = "Switch language",
}) => {
  return (
    <footer id="about" className={styles.footer}>
      <div className={`${styles.footerGrid} wrap`}>
        <div>
          <picture className={styles.brandFooter}>
            <img
              className={styles.brandLight}
              src="/brand/rafiq-lockup-horizontal-light-flat.svg"
              alt="Rafiq"
            />
            <img
              className={styles.brandDark}
              src="/brand/rafiq-lockup-horizontal-dark-transparent.svg"
              alt="Rafiq"
            />
          </picture>
          <p>{data.tagline}</p>
        </div>

        {data.columns.map((column) => (
          <div className={styles.footerCol} key={column.id}>
            <b>{column.title}</b>
            {column.links.map((link) => {
              const safeHref = sanitizeHref(link.href);
              if (safeHref === "#")
                return <span key={link.label}>{link.label}</span>;
              const external = isExternalHref(safeHref);
              return (
                <AppLink
                  href={safeHref}
                  key={link.label}
                  target={external ? "_blank" : undefined}
                  rel={external ? "noopener noreferrer" : undefined}
                >
                  {link.label}
                </AppLink>
              );
            })}
          </div>
        ))}
      </div>

      <div className={`${styles.bottom} wrap`}>
        <span>{data.copyright}</span>
        <a className={styles.policyLink} href="/privacy.html">
          Privacy Policy
        </a>
        <button
          type="button"
          className={styles.language}
          onClick={onToggleLocale}
          aria-label={switchLanguageAriaLabel}
        >
          EN <span>|</span> عربي
        </button>
      </div>
    </footer>
  );
};
