import { sanitizeHref } from "../config/security.util";
import { LandingPageResponseDto } from "./interfaces/landing.dto";

export type LandingPageModel = LandingPageResponseDto;

export const LandingDomainModel = {
  fromApiDto(dto: LandingPageResponseDto): LandingPageModel {
    return {
      ...dto,
      navLinks: dto.navLinks.map((link) => ({
        ...link,
        href: sanitizeHref(link.href),
      })),
      ...(dto.navActions
        ? {
            navActions: {
              ...dto.navActions,
              loginHref: sanitizeHref(dto.navActions.loginHref),
              signupHref: sanitizeHref(dto.navActions.signupHref),
            },
          }
        : {}),
      hero: {
        ...dto.hero,
        primaryCtaHref: sanitizeHref(dto.hero.primaryCtaHref),
      },
      closingCta: {
        ...dto.closingCta,
        buttonHref: sanitizeHref(dto.closingCta.buttonHref),
      },
      footer: {
        ...dto.footer,
        columns: dto.footer.columns.map((column) => ({
          ...column,
          links: column.links.map((link) => ({
            ...link,
            href: sanitizeHref(link.href),
          })),
        })),
      },
    };
  },
};
