import React from "react";
import { useLocation } from "react-router-dom";
import type { SupportedLocale } from "../../../../config/env.config";
import {
  appPaths,
  isWorkspaceHref,
  workspacePages,
} from "../../../../routing/appPaths";
import { AppLink } from "../../../../routing/AppLink";
import { Button } from "../../../../components/ui/Button";
import {
  NavActionsDto,
  NavLinkDto,
} from "../../../../models/interfaces/landing.dto";
import { sanitizeHref } from "../../../../config/security.util";
import styles from "./NavbarSection.module.css";

export interface NavbarSectionProps {
  readonly navLinks: ReadonlyArray<NavLinkDto>;
  readonly navActions?: NavActionsDto;
  readonly signedIn: boolean;
  readonly locale: SupportedLocale;
  readonly isDark: boolean;
  readonly pendingProjectInvitesCount?: number;
  readonly onToggleTheme: () => void;
  readonly onToggleLocale: () => void;
}

export const NavbarSection: React.FC<NavbarSectionProps> = ({
  navLinks,
  navActions,
  signedIn,
  locale,
  isDark,
  pendingProjectInvitesCount = 0,
  onToggleTheme,
  onToggleLocale,
}) => {
  const { pathname, hash, search } = useLocation();
  const path = pathname.replace(/\/+$/, "") || "/";

  const loginLabel = navActions?.loginLabel ?? "Log in";
  const signupLabel = navActions?.signupLabel ?? "Sign up";
  const loginHref = accountHref(navActions?.loginHref, "/login");
  const signupHref = accountHref(navActions?.signupHref, "/signup");
  const preview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1";

  const [dashboard, chat, classes, projects] = workspacePages;
  const workspaceLinks = [
    { path: appPaths.home, en: "Home", ar: "الرئيسية" },
    dashboard,
    { path: appPaths.resources, en: "Study", ar: "المذاكرة" },
    chat,
    classes,
    projects,
  ];
  const links: ReadonlyArray<NavLinkDto> = signedIn
    ? workspaceLinks.map((link) => ({
        id: link.path,
        label: link[locale],
        href: link.path,
      }))
    : navLinks.filter(
        (link) => link.id !== "resources" && !isWorkspaceHref(link.href),
      );

  const toggleThemeAriaLabel =
    navActions?.toggleThemeAriaLabel ?? "Toggle dark mode";
  const switchLanguageAriaLabel =
    navActions?.switchLanguageAriaLabel ?? "Switch language";

  return (
    <nav className={styles.navbar} aria-label="Main navigation">
      <AppLink className={styles.brand} href="/">
        <picture>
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
      </AppLink>

      <div className={styles.navlinks}>
        {links.map((link) => {
          const section = link.href.startsWith("#");
          const active = section
            ? path === "/" && (hash ? hash === link.href : link.isActive)
            : path === link.href ||
              (link.href === appPaths.classes &&
                path.startsWith(`${appPaths.classes}/`)) ||
              (link.href === appPaths.projects &&
                path.startsWith(`${appPaths.projects}/`));
          const href =
            section && path !== "/"
              ? `/${link.href}`
              : preview &&
                  (link.href === "/resources" || link.href === appPaths.classes)
                ? `${link.href}?preview=1`
                : link.href;
          const showProjectBadge =
            link.href === appPaths.projects && pendingProjectInvitesCount > 0;
          return (
            <AppLink
              key={link.id}
              href={href}
              className={active ? styles.activeLink : undefined}
              aria-current={
                active ? (section ? "location" : "page") : undefined
              }
              aria-label={
                showProjectBadge
                  ? locale === "ar"
                    ? `${link.label}، الدعوات المعلّقة: ${pendingProjectInvitesCount}`
                    : `${link.label}, pending invitations: ${pendingProjectInvitesCount}`
                  : undefined
              }
            >
              {link.label}
              {showProjectBadge ? (
                <span className={styles.navBadge} aria-hidden="true">
                  {pendingProjectInvitesCount > 99
                    ? "99+"
                    : pendingProjectInvitesCount}
                </span>
              ) : null}
            </AppLink>
          );
        })}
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
        {!signedIn && (
          <>
            <Button secondary className={styles.actionBtn} href={loginHref}>
              {loginLabel}
            </Button>
            <Button className={styles.actionBtn} href={signupHref}>
              {signupLabel}
            </Button>
          </>
        )}
        {signedIn && (
          <Button
            secondary
            className={styles.actionBtn}
            href="/account/security"
          >
            {locale === "ar" ? "الحساب" : "Account"}
          </Button>
        )}
        <button
          type="button"
          className={styles.theme}
          onClick={onToggleTheme}
          aria-label={toggleThemeAriaLabel}
          aria-pressed={isDark}
        >
          {isDark ? "☼" : "◐"}
        </button>
      </div>
    </nav>
  );
};

function accountHref(href: string | undefined, fallback: string): string {
  const safe = sanitizeHref(href ?? fallback);
  return safe.startsWith("#") ? fallback : safe;
}
