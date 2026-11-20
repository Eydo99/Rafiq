import { useEffect, useRef } from "react";
import { useLocation } from "react-router-dom";

export function RouteScroll() {
  const { pathname, hash, key } = useLocation();
  const previousPath = useRef(pathname);

  useEffect(() => {
    const changedPage = previousPath.current !== pathname;
    previousPath.current = pathname;

    if (hash) {
      document.getElementById(hash.slice(1))?.scrollIntoView?.();
    } else if (changedPage) {
      window.scrollTo(0, 0);
    }
  }, [pathname, hash, key]);

  return null;
}
