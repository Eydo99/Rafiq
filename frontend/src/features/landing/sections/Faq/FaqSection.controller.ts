import { useMemo } from "react";

export function useFaqSectionController(heading: string) {
  const headingLines = useMemo(() => heading.split("\n"), [heading]);

  return {
    headingLines,
  };
}
