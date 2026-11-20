import React from "react";
import { Button } from "../../../../components/ui/Button";
import {
  NavActionsDto,
  NavLinkDto,
} from "../../../../models/interfaces/landing.dto";
import { useNavbarSectionController } from "./NavbarSection.controller";
import styles from "./NavbarSection.module.css";

export interface NavbarSectionProps {
  readonly navLinks: ReadonlyArray<NavLinkDto>;
  readonly navActions?: NavActionsDto;
  readonly isDark: boolean;
  readonly onToggleTheme: () => void;
  readonly onToggleLocale: () => void;
  readonly onNavigate: (href: string) => void;
}

export const NavbarSection: React.FC<NavbarSectionProps> = ({
  navLinks,
  navActions,
  isDark,
  onToggleTheme,
  onToggleLocale,
  onNavigate,
}) => {
  const { handleActionClick } = useNavbarSectionController({ onNavigate });

  const loginLabel = navActions?.loginLabel ?? "Log in";
  const loginHref = navActions?.loginHref ?? "#about";
  const signupLabel = navActions?.signupLabel ?? "Sign up";
  const signupHref = navActions?.signupHref ?? "#faq";
  const toggleThemeAriaLabel =
    navActions?.toggleThemeAriaLabel ?? "Toggle dark mode";
  const switchLanguageAriaLabel =
    navActions?.switchLanguageAriaLabel ?? "Switch language";

  return (
    <nav className={styles.navbar}>
      <picture className={styles.brand}>
        <img
          className={styles.brandLight}
          src="/brand/rafiq-nav-light-ltr.svg"
          alt="Rafiq"
        />
        <img
          className={styles.brandDark}
          src="/brand/rafiq-nav-dark-ltr.svg"
          alt="Rafiq"
        />
      </picture>

      <div className={styles.navlinks}>
        {navLinks.map((link) => (
          <a
            key={link.id}
            href={link.href}
            className={link.isActive ? styles.activeLink : undefined}
          >
            {link.label}
          </a>
        ))}
      </div>

      <div className={styles.actions}>
        <button
          type="button"
          className={styles.language}
          onClick={onToggleLocale}
          aria-label={switchLanguageAriaLabel}
        >
          EN <span>|</span> عربي
        </button>
        <Button
          secondary
          className={styles.actionBtn}
          onClick={() => handleActionClick(loginHref)}
        >
          {loginLabel}
        </Button>
        <Button
          className={styles.actionBtn}
          onClick={() => handleActionClick(signupHref)}
        >
          {signupLabel}
        </Button>
        <button
          type="button"
          className={styles.theme}
          onClick={onToggleTheme}
          aria-label={toggleThemeAriaLabel}
        >
          {isDark ? "☼" : "◐"}
        </button>
      </div>
    </nav>
  );
};
