import type { ComponentPropsWithoutRef } from "react";
import { Link } from "react-router-dom";
import { isAppHref } from "./appPaths";

type Props = ComponentPropsWithoutRef<"a"> & { readonly href: string };

export function AppLink({ href, children, ...props }: Props) {
  if (isAppHref(href) && props.download === undefined) {
    return (
      <Link to={href} {...props}>
        {children}
      </Link>
    );
  }
  return (
    <a href={href} {...props}>
      {children}
    </a>
  );
}
