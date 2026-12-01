import {
  lazy,
  Suspense,
  useState,
  type ComponentPropsWithoutRef,
  type MouseEvent,
} from "react";
import { AppLink } from "../../routing/AppLink";
import { canPreviewInApp } from "./pdfUrl";

// Lazy so react-pdf / pdf.js are only downloaded when someone opens a PDF
// (also keeps them out of every other test and page).
const PdfViewerModal = lazy(() =>
  import("./PdfViewerModal").then((m) => ({ default: m.PdfViewerModal })),
);

type Props = ComponentPropsWithoutRef<"a"> & {
  readonly href: string;
  readonly documentTitle?: string;
};

/**
 * Drop-in replacement for AppLink. For supported documents a plain left-click
 * opens the in-app viewer; everything else (other URLs, ctrl/cmd/middle
 * click, "open in new tab") behaves exactly like AppLink.
 */
export function PdfViewerLink({
  href,
  documentTitle,
  children,
  onClick,
  ...props
}: Props) {
  const [open, setOpen] = useState(false);

  function handleClick(event: MouseEvent<HTMLAnchorElement>) {
    onClick?.(event);
    if (event.defaultPrevented || !canPreviewInApp(href)) return;
    if (
      event.button !== 0 ||
      event.metaKey ||
      event.ctrlKey ||
      event.shiftKey ||
      event.altKey
    ) {
      return;
    }
    event.preventDefault();
    setOpen(true);
  }

  return (
    <>
      <AppLink href={href} onClick={handleClick} {...props}>
        {children}
      </AppLink>
      {open && (
        <Suspense fallback={null}>
          <PdfViewerModal
            url={href}
            title={documentTitle ?? "Document"}
            onClose={() => setOpen(false)}
          />
        </Suspense>
      )}
    </>
  );
}
