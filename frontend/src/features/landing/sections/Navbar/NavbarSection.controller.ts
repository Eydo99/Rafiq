import { useCallback } from "react";
import { sanitizeHref } from "../../../../config/security.util";

export interface NavbarSectionControllerProps {
  readonly onNavigate: (href: string) => void;
}

export function useNavbarSectionController({
  onNavigate,
}: NavbarSectionControllerProps) {
  const handleActionClick = useCallback(
    (targetHref: string) => {
      const safeHref = sanitizeHref(targetHref);
      onNavigate(safeHref);
    },
    [onNavigate],
  );

  return {
    handleActionClick,
  };
}
