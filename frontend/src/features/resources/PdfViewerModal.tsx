import {
  memo,
  useCallback,
  useEffect,
  useRef,
  useState,
  type CSSProperties,
  type KeyboardEvent,
  type PointerEvent,
} from "react";
import { createPortal } from "react-dom";
import { Document, Page, pdfjs } from "react-pdf";
import "react-pdf/dist/Page/AnnotationLayer.css";
import "react-pdf/dist/Page/TextLayer.css";
import { ResourcesApiService } from "../../services/ResourcesApiService";
import { DrawingBoard } from "./DrawingBoard";
import styles from "./PdfViewerModal.module.css";

const UUID_PATTERN =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const progressWriter = new ResourcesApiService();

// Worker file is copied into /public by the "copy-pdf-worker" npm script.
pdfjs.GlobalWorkerOptions.workerSrc = `${process.env.PUBLIC_URL}/pdf.worker.min.js`;

// Defined once: react-pdf reloads the document if these change.
const DOCUMENT_OPTIONS = { withCredentials: true } as const;
const LOADING_DOCUMENT = (
  <p role="status" className={styles.message}>
    Loading document…
  </p>
);
const DEFAULT_ASPECT = 1.414;
const OBSERVER_ROOT_MARGIN = "600px 0px";
const MAX_DPR = 2;

const MIN_ZOOM = 0.5;
const MAX_ZOOM = 3;
const ZOOM_STEP = 0.25;
const PAGE_GAP_TOP = 8;

/** Share of the width the document takes in split view. */
const SPLIT_DEFAULT = 0.5;
const SPLIT_MIN = 0.25;
const SPLIT_MAX = 0.75;
const SPLIT_STEP = 0.05;
const clampSplit = (value: number) =>
  Math.min(SPLIT_MAX, Math.max(SPLIT_MIN, value));

interface Props {
  readonly url: string;
  /** Link for "Open in new tab" and the error fallback; defaults to url. */
  readonly openHref?: string;
  readonly title: string;
  readonly onClose: () => void;
  /** Open with the solving board beside the document (sheets and labs). */
  readonly startWithBoard?: boolean;
  /** Keeps the board's drawing per document; usually the resource id. */
  readonly boardId?: string;
}

interface SlotProps {
  readonly pageNumber: number;
  readonly width: number;
  readonly defaultAspect: number;
  readonly near: boolean;
  readonly devicePixelRatio: number | undefined;
  readonly register: (page: number, element: HTMLDivElement | null) => void;
}

/**
 * One page of the continuous scroll. A page is only drawn while it is near the
 * visible area; far-away pages are empty boxes of the right size, so large
 * PDFs stay light on memory.
 */
const PageSlot = memo(function PageSlot({
  pageNumber,
  width,
  defaultAspect,
  near,
  devicePixelRatio,
  register,
}: SlotProps) {
  const ref = useRef<HTMLDivElement>(null);
  const [ownAspect, setOwnAspect] = useState<number | null>(null);
  const aspect = ownAspect ?? defaultAspect;

  useEffect(() => {
    const element = ref.current;
    if (!element) return;
    register(pageNumber, element);
    return () => register(pageNumber, null);
  }, [pageNumber, register]);

  const handleLoadSuccess = useCallback(
    (p: { originalHeight: number; originalWidth: number }) => {
      if (!p.originalWidth || !p.originalHeight) return;
      const nextAspect = p.originalHeight / p.originalWidth;
      setOwnAspect((prev) => {
        const baseline = prev ?? defaultAspect;
        return Math.abs(nextAspect - baseline) > 0.005 ? nextAspect : prev;
      });
    },
    [defaultAspect],
  );

  return (
    <div
      ref={ref}
      className={styles.slot}
      style={{ minHeight: Math.round(width * aspect) }}
      data-page={pageNumber}
    >
      {near && (
        <Page
          pageNumber={pageNumber}
          width={width}
          devicePixelRatio={devicePixelRatio}
          loading={null}
          error={null}
          onLoadSuccess={handleLoadSuccess}
        />
      )}
    </div>
  );
});

export function PdfViewerModal({
  url,
  openHref,
  title,
  onClose,
  startWithBoard = false,
  boardId,
}: Props) {
  const [numPages, setNumPages] = useState(0);
  const [page, setPage] = useState(1);
  const [draft, setDraft] = useState<string | null>(null);
  const [zoom, setZoom] = useState(1);
  const [failed, setFailed] = useState(false);
  const [width, setWidth] = useState(800);
  const [defaultAspect, setDefaultAspect] = useState(DEFAULT_ASPECT);
  const [nearPages, setNearPages] = useState<Set<number>>(
    () => new Set([1, 2]),
  );
  const [expanded, setExpanded] = useState(false);
  const [showBoard, setShowBoard] = useState(startWithBoard);
  const [split, setSplit] = useState(SPLIT_DEFAULT);
  const [boardOpened, setBoardOpened] = useState(startWithBoard);
  if (showBoard && !boardOpened) setBoardOpened(true);
  const workspaceRef = useRef<HTMLDivElement>(null);
  const dialogRef = useRef<HTMLDivElement>(null);
  const bodyRef = useRef<HTMLDivElement>(null);
  const closeRef = useRef<HTMLButtonElement>(null);
  const slots = useRef(new Map<number, HTMLDivElement>());
  const observerRef = useRef<IntersectionObserver | null>(null);
  const activeUrlRef = useRef(url);
  const keepPage = useRef<number | null>(null);
  const frame = useRef(0);
  const canObserve = typeof IntersectionObserver !== "undefined";
  const devicePixelRatio =
    typeof window !== "undefined" && window.devicePixelRatio
      ? Math.min(window.devicePixelRatio, MAX_DPR)
      : undefined;

  // Focus management + scroll lock; leave fullscreen when the viewer closes.
  useEffect(() => {
    const previous = document.activeElement as HTMLElement | null;
    const overflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    closeRef.current?.focus();
    return () => {
      document.body.style.overflow = overflow;
      previous?.focus?.();
      if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
    };
  }, []);

  // Keep our "expanded" state in step when the browser leaves fullscreen (Esc).
  useEffect(() => {
    const onChange = () => {
      if (!document.fullscreenElement) setExpanded(false);
    };
    document.addEventListener("fullscreenchange", onChange);
    return () => document.removeEventListener("fullscreenchange", onChange);
  }, []);

  // Reset state if url changes while mounted; invalidate async loads on unmount.
  useEffect(() => {
    const changed = activeUrlRef.current !== url;
    activeUrlRef.current = url;
    if (!changed) return;
    setNumPages(0);
    setPage(1);
    setFailed(false);
    setDefaultAspect(DEFAULT_ASPECT);
    setNearPages(new Set([1, 2]));
  }, [url]);

  useEffect(
    () => () => {
      activeUrlRef.current = "";
    },
    [],
  );

  // One shared IntersectionObserver tracks which page slots are near the viewport.
  useEffect(() => {
    const root = bodyRef.current;
    if (!root || !canObserve) return;
    const observer = new IntersectionObserver(
      (entries) => {
        setNearPages((prev) => {
          let next: Set<number> | null = null;
          for (const entry of entries) {
            const pageNum = Number((entry.target as HTMLElement).dataset.page);
            if (!pageNum) continue;
            const wasNear = prev.has(pageNum);
            if (entry.isIntersecting && !wasNear) {
              next ??= new Set(prev);
              next.add(pageNum);
            } else if (!entry.isIntersecting && wasNear) {
              next ??= new Set(prev);
              next.delete(pageNum);
            }
          }
          return next ?? prev;
        });
      },
      { root, rootMargin: OBSERVER_ROOT_MARGIN },
    );
    observerRef.current = observer;
    slots.current.forEach((element) => observer.observe(element));
    return () => {
      observer.disconnect();
      observerRef.current = null;
    };
  }, [canObserve]);

  // Fit pages to the available width.
  useEffect(() => {
    const el = bodyRef.current;
    if (!el) return;
    const measure = () => setWidth(Math.max(240, el.clientWidth - 48));
    measure();
    if (typeof ResizeObserver === "undefined") return;
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  const pageWidth = Math.round(width * zoom);

  const register = useCallback((n: number, element: HTMLDivElement | null) => {
    if (element) {
      slots.current.set(n, element);
      observerRef.current?.observe(element);
    } else {
      const prev = slots.current.get(n);
      if (prev) observerRef.current?.unobserve(prev);
      slots.current.delete(n);
    }
  }, []);

  const handleDocumentLoad = useCallback(
    async (pdf: {
      numPages: number;
      getPage?: (pageNumber: number) => Promise<{
        getViewport: (params: { scale: number }) => {
          width: number;
          height: number;
        };
      }>;
    }) => {
      const loadUrl = url;
      if (typeof pdf.getPage === "function" && pdf.numPages >= 1) {
        try {
          const firstPage = await pdf.getPage(1);
          if (activeUrlRef.current !== loadUrl) return;
          const viewport = firstPage.getViewport({ scale: 1 });
          if (viewport.width > 0 && viewport.height > 0) {
            setDefaultAspect(viewport.height / viewport.width);
          }
        } catch {
          // Keep the default aspect ratio if page 1 metadata cannot be read.
        }
      }
      if (activeUrlRef.current !== loadUrl) return;
      setFailed(false);
      setNumPages(pdf.numPages);
      setPage(1);
    },
    [url],
  );

  const handleDocumentError = useCallback(() => setFailed(true), []);

  const scrollToPage = useCallback(
    (n: number, behavior: ScrollBehavior = "smooth") => {
      const body = bodyRef.current;
      const slot = slots.current.get(n);
      if (!body || !slot) return;
      body.scrollTo({ top: slot.offsetTop - PAGE_GAP_TOP, behavior });
    },
    [],
  );

  const goTo = (n: number) => {
    if (numPages < 1) return;
    const next = Math.min(Math.max(n, 1), numPages);
    setPage(next);
    scrollToPage(next);
  };

  // Work out which page is in view while scrolling.
  const updateCurrentPage = useCallback(() => {
    const body = bodyRef.current;
    if (!body) return;
    let current = 1;
    if (
      body.scrollTop > 0 &&
      body.scrollTop + body.clientHeight >= body.scrollHeight - 2
    ) {
      current = Math.max(slots.current.size ? numPages : 1, 1);
    } else {
      const probe = body.scrollTop + body.clientHeight * 0.35;
      for (let n = 1; n <= numPages; n += 1) {
        const slot = slots.current.get(n);
        if (!slot) break;
        if (slot.offsetTop <= probe) current = n;
        else break;
      }
    }
    setPage(current);
  }, [numPages]);

  const handleScroll = () => {
    cancelAnimationFrame(frame.current);
    frame.current = requestAnimationFrame(updateCurrentPage);
  };
  useEffect(() => () => cancelAnimationFrame(frame.current), []);

  // Persist last viewed page for Resume when viewing a tracked workspace resource.
  useEffect(() => {
    if (!boardId || !UUID_PATTERN.test(boardId) || numPages < 1) return;
    const timer = window.setTimeout(() => {
      void progressWriter
        .updateProgress(boardId, { currentPage: page, totalPages: numPages })
        .catch(() => {});
    }, 450);
    return () => window.clearTimeout(timer);
  }, [boardId, page, numPages]);

  // After zooming, stay on the same page.
  useEffect(() => {
    if (keepPage.current !== null) {
      scrollToPage(keepPage.current, "auto");
      keepPage.current = null;
    }
  }, [zoom, scrollToPage]);

  const zoomBy = (delta: number) => {
    keepPage.current = page;
    setZoom((z) => Math.min(MAX_ZOOM, Math.max(MIN_ZOOM, z + delta)));
  };

  async function toggleFullscreen() {
    if (expanded) {
      setExpanded(false);
      if (document.fullscreenElement) {
        try {
          await document.exitFullscreen();
        } catch {
          /* already left */
        }
      }
      return;
    }
    // Always fill the window; also ask the browser for real fullscreen
    // (not available on every device, e.g. iPhone).
    setExpanded(true);
    try {
      await dialogRef.current?.requestFullscreen?.();
    } catch {
      /* stay in the expanded window */
    }
  }

  function commitDraft() {
    if (draft !== null) {
      const n = Number(draft);
      if (Number.isFinite(n) && n >= 1) goTo(Math.round(n));
    }
    setDraft(null);
  }

  function handleKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    if (event.key === "Escape") {
      event.stopPropagation();
      onClose();
      return;
    }
    if (event.key === "Tab") {
      // Keep focus inside the dialog.
      const focusable = Array.from(
        dialogRef.current?.querySelectorAll<HTMLElement>(
          "button:not(:disabled), a[href], input, [tabindex='0']",
        ) ?? [],
      ).filter((element) => !element.closest("[hidden]"));
      if (!focusable.length) return;
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
      return;
    }
    if (event.target instanceof HTMLInputElement) return;
    // Arrow keys turn document pages, but not while using the board or divider.
    if (
      event.target instanceof Element &&
      event.target.closest("[data-pane='board'], [role='separator']")
    ) {
      return;
    }
    if (event.key === "ArrowLeft") goTo(page - 1);
    if (event.key === "ArrowRight") goTo(page + 1);
  }

  /* ---- Divider between the document and the board ---- */

  const isRtl = () =>
    !!workspaceRef.current &&
    getComputedStyle(workspaceRef.current).direction === "rtl";

  function dragDivider(event: PointerEvent<HTMLDivElement>) {
    if (!event.currentTarget.hasPointerCapture?.(event.pointerId)) return;
    const bounds = workspaceRef.current?.getBoundingClientRect();
    if (!bounds?.width) return;
    const fromStart = isRtl()
      ? bounds.right - event.clientX
      : event.clientX - bounds.left;
    setSplit(clampSplit(fromStart / bounds.width));
  }

  function dividerKeys(event: KeyboardEvent<HTMLDivElement>) {
    const towardsEnd = isRtl() ? "ArrowLeft" : "ArrowRight";
    const towardsStart = isRtl() ? "ArrowRight" : "ArrowLeft";
    let next: number | null = null;
    if (event.key === towardsEnd) next = split + SPLIT_STEP;
    else if (event.key === towardsStart) next = split - SPLIT_STEP;
    else if (event.key === "Home") next = SPLIT_MIN;
    else if (event.key === "End") next = SPLIT_MAX;
    else if (event.key === "Enter") next = SPLIT_DEFAULT;
    if (next === null) return;
    event.preventDefault();
    setSplit(clampSplit(next));
  }

  return createPortal(
    <div
      className={styles.backdrop}
      data-expanded={expanded}
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div
        ref={dialogRef}
        className={styles.dialog}
        data-expanded={expanded}
        data-split={showBoard}
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onKeyDown={handleKeyDown}
      >
        <header className={styles.toolbar}>
          <h2 className={styles.title}>{title}</h2>

          <div className={styles.controls}>
            <button
              type="button"
              onClick={() => goTo(page - 1)}
              disabled={page <= 1}
              aria-label="Previous page"
            >
              ‹
            </button>
            <span className={styles.pageInfo} aria-live="polite">
              Page{" "}
              <input
                type="number"
                min={1}
                max={Math.max(numPages, 1)}
                value={draft ?? String(page)}
                aria-label="Page number"
                onChange={(event) => setDraft(event.target.value)}
                onBlur={commitDraft}
                onKeyDown={(event) => {
                  if (event.key === "Enter") {
                    event.preventDefault();
                    commitDraft();
                  }
                }}
              />{" "}
              of {numPages || "—"}
            </span>
            <button
              type="button"
              onClick={() => goTo(page + 1)}
              disabled={page >= numPages}
              aria-label="Next page"
            >
              ›
            </button>

            <button
              type="button"
              onClick={() => zoomBy(-ZOOM_STEP)}
              disabled={zoom <= MIN_ZOOM}
              aria-label="Zoom out"
            >
              −
            </button>
            <span className={styles.zoom}>{Math.round(zoom * 100)}%</span>
            <button
              type="button"
              onClick={() => zoomBy(ZOOM_STEP)}
              disabled={zoom >= MAX_ZOOM}
              aria-label="Zoom in"
            >
              +
            </button>

            <button
              type="button"
              onClick={toggleFullscreen}
              aria-label={expanded ? "Exit full screen" : "Full screen"}
              aria-pressed={expanded}
            >
              <svg
                aria-hidden="true"
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2.2"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                {expanded ? (
                  <path d="M9 4v5H4 M15 4v5h5 M9 20v-5H4 M15 20v-5h5" />
                ) : (
                  <path d="M4 9V4h5 M20 9V4h-5 M4 15v5h5 M20 15v5h-5" />
                )}
              </svg>
            </button>

            <button
              type="button"
              className={styles.solveToggle}
              onClick={() => setShowBoard((visible) => !visible)}
              aria-pressed={showBoard}
              title="Work on a drawing board beside the document"
            >
              <svg
                aria-hidden="true"
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                <path d="M3 4h18v16H3z M12 4v16 M15 15l3-3 M15.5 11.5l1 1" />
              </svg>
              Solve beside
            </button>

            <a
              className={styles.link}
              href={openHref ?? url}
              target="_blank"
              rel="noopener noreferrer"
            >
              Open in new tab
            </a>
            <button
              ref={closeRef}
              type="button"
              onClick={onClose}
              aria-label="Close viewer"
            >
              ✕
            </button>
          </div>
        </header>

        <div
          ref={workspaceRef}
          className={styles.workspace}
          data-split={showBoard}
          style={{ "--split": split } as CSSProperties}
        >
          <div
            ref={bodyRef}
            className={`${styles.body} themed-scrollbar`}
            tabIndex={0}
            aria-label="Document pages"
            onScroll={handleScroll}
          >
            {failed ? (
              <p role="alert" className={styles.message}>
                This file couldn’t be shown here.{" "}
                <a
                  href={openHref ?? url}
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  Open it in a new tab
                </a>
                .
              </p>
            ) : (
              <Document
                file={url}
                options={DOCUMENT_OPTIONS}
                suspense={false}
                className={styles.pages}
                loading={LOADING_DOCUMENT}
                error={null}
                onLoadSuccess={handleDocumentLoad}
                onLoadError={handleDocumentError}
              >
                {Array.from({ length: numPages }, (_, index) => {
                  const pageNumber = index + 1;
                  return (
                    <PageSlot
                      key={pageNumber}
                      pageNumber={pageNumber}
                      width={pageWidth}
                      defaultAspect={defaultAspect}
                      near={!canObserve || nearPages.has(pageNumber)}
                      devicePixelRatio={devicePixelRatio}
                      register={register}
                    />
                  );
                })}
              </Document>
            )}
          </div>

          {/* Hidden rather than removed, so undo history survives toggling. */}
          {(showBoard || boardOpened) && (
            <>
              <div
                hidden={!showBoard}
                className={styles.divider}
                role="separator"
                aria-orientation="vertical"
                aria-label="Resize document and board"
                aria-valuemin={SPLIT_MIN * 100}
                aria-valuemax={SPLIT_MAX * 100}
                aria-valuenow={Math.round(split * 100)}
                aria-valuetext={`Document ${Math.round(split * 100)}% of the width`}
                tabIndex={0}
                onPointerDown={(event) => {
                  if (event.button !== 0) return;
                  event.preventDefault();
                  event.currentTarget.setPointerCapture?.(event.pointerId);
                }}
                onPointerMove={dragDivider}
                onDoubleClick={() => setSplit(SPLIT_DEFAULT)}
                onKeyDown={dividerKeys}
              />
              <div
                hidden={!showBoard}
                className={styles.boardPane}
                data-pane="board"
              >
                <DrawingBoard boardId={boardId ?? url} boardTitle={title} />
              </div>
            </>
          )}
        </div>
      </div>
    </div>,
    document.body,
  );
}
