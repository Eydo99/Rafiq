import { useEffect, useRef } from "react";

export function useFilterMenu() {
  const menuRef = useRef<HTMLDetailsElement>(null);

  useEffect(() => {
    function dismissOutsideClick(event: MouseEvent) {
      const menu = menuRef.current;
      if (
        menu?.open &&
        event.target instanceof Node &&
        !menu.contains(event.target)
      ) {
        menu.open = false;
      }
    }

    document.addEventListener("click", dismissOutsideClick, true);
    return () =>
      document.removeEventListener("click", dismissOutsideClick, true);
  }, []);

  return menuRef;
}
