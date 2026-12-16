import {
  lazy,
  Suspense,
  useState,
  type ComponentPropsWithoutRef,
  type MouseEvent,
} from "react";
import { AppLink } from "../../routing/AppLink";
import { resolvePreviewUrl } from "./pdfUrl";

// Lazy so react-pdf / pdf.js are only downloaded when someone opens a PDF
// (also keeps them out of every other test and page).
const PdfViewerModal = lazy(() =>
  import("./PdfViewerModal").then((m) => ({ default: m.PdfViewerModal })),
);

type Props = ComponentPropsWithoutRef<"a"> & {
  readonly href: string;
  readonly documentTitle?: string;
  /** Needed to open Google Drive / Docs links through the backend. */
  readonly resourceId?: string;
  /** Open with the solving board beside the document (sheets and labs). */
  readonly solve?: boolean;
};

/**
 * Drop-in replacement for AppLink. For same-origin PDFs and Google Drive /
 * Docs links (with a resource id) a plain left-click
 * opens the in-app viewer; everything else (other URLs, ctrl/cmd/middle
 * click, "open in new tab") behaves exactly like AppLink.
 */
export function PdfViewerLink({
  href,
  documentTitle,
  resourceId,
  solve = false,
  children,
  onClick,
  ...props
}: Props) {
  const [open, setOpen] = useState(false);
  const previewUrl = resolvePreviewUrl(href, resourceId);

  function handleClick(event: MouseEvent<HTMLAnchorElement>) {
    onClick?.(event);
    if (event.defaultPrevented || !previewUrl) return;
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
      {open && previewUrl && (
        <Suspense fallback={null}>
          <PdfViewerModal
            url={previewUrl}
            openHref={href}
            title={documentTitle ?? "Document"}
            onClose={() => setOpen(false)}
            startWithBoard={solve}
            boardId={resourceId}
          />
        </Suspense>
      )}
    </>
  );
}
