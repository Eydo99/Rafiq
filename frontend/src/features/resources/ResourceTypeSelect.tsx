import type { ResourceKind } from "../../models/interfaces/resources.dto";

import type { ResourceTab } from "./resourceNavigation";

export const resourceKindLabels: Record<ResourceKind, string> = {
  sheet: "Sheet",
  lab: "Lab",
  lecture: "Lecture",
  reference: "Reference",
  exam: "Exam",
  "past-paper": "Past paper",
};

interface Props {
  readonly scope: ResourceTab;
  readonly value: ResourceKind | "";
  readonly onChange: (kind: ResourceKind | "") => void;
}

export function ResourceTypeSelect({ scope, value, onChange }: Props) {
  const kinds = (Object.keys(resourceKindLabels) as ResourceKind[]).filter(
    (kind) => {
      const assignment = kind === "sheet" || kind === "lab";
      if (scope === "sheets") return assignment;
      if (scope === "study-room") return !assignment;
      return true;
    },
  );
  return (
    <label>
      Resource type
      <select
        className="themed-select"
        value={value}
        onChange={(event) => onChange(event.target.value as ResourceKind | "")}
      >
        <option value="">All types</option>
        {kinds.map((kind) => (
          <option key={kind} value={kind}>
            {resourceKindLabels[kind]}
          </option>
        ))}
      </select>
    </label>
  );
}
