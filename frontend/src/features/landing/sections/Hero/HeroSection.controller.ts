import { useCallback } from "react";
import { sanitizeHref } from "../../../../config/security.util";

export interface HeroSectionControllerProps {
  readonly primaryCtaHref: string;
  readonly onNavigate: (href: string) => void;
}

export function useHeroSectionController({
  primaryCtaHref,
  onNavigate,
}: HeroSectionControllerProps) {
  const handlePrimaryCtaClick = useCallback(() => {
    onNavigate(sanitizeHref(primaryCtaHref));
  }, [primaryCtaHref, onNavigate]);

  return {
    handlePrimaryCtaClick,
  };
}
