import type { ResourceKind } from "../../../../models/interfaces/resources.dto";

const paths: Record<ResourceKind, string> = {
  sheet: "M6 3h8l4 4v14H6z M14 3v5h4 M9 12h6 M9 16h6",
  lab: "M9 3h6 M10 3v6l-5 8a2 2 0 0 0 2 3h10a2 2 0 0 0 2-3l-5-8V3 M8 14h8",
  lecture: "M3 5h18v12H3z M9 21h6 M12 17v4 M10 8l5 3-5 3z",
  reference:
    "M12 6c-3-2-6-2-9-1v14c3-1 6-1 9 1 3-2 6-2 9-1V5c-3-1-6-1-9 1z M12 6v14",
  exam: "M9 5H6v16h12V5h-3 M9 3h6v4H9z M9 13l2 2 4-4",
  "past-paper": "M8 7h12v14H8z M16 7V3H4v14h4 M11 12h6 M11 16h6",
};

export function ResourceKindIcon({ kind }: { readonly kind: ResourceKind }) {
  return (
    <svg
      aria-hidden="true"
      width="22"
      height="22"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d={paths[kind]} />
    </svg>
  );
}
