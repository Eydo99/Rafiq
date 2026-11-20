import type { ResourceKind } from "../../models/interfaces/resources.dto";

export const resourceKindLabels: Record<ResourceKind, string> = {
  sheet: "Sheet",
  lab: "Lab",
  lecture: "Lecture",
  reference: "Reference",
  exam: "Exam",
  "past-paper": "Past paper",
};

interface Props {
  readonly sheetsOnly: boolean;
  readonly value: ResourceKind | "";
  readonly onChange: (kind: ResourceKind | "") => void;
}

export function ResourceTypeSelect({ sheetsOnly, value, onChange }: Props) {
  const kinds = Object.keys(resourceKindLabels) as ResourceKind[];
  return (
    <label>
      Resource type
      <select
        className="themed-select"
        value={value}
        onChange={(event) => onChange(event.target.value as ResourceKind | "")}
      >
        <option value="">All types</option>
        {kinds
          .filter((kind) => !sheetsOnly || kind === "sheet" || kind === "lab")
          .map((kind) => (
            <option key={kind} value={kind}>
              {resourceKindLabels[kind]}
            </option>
          ))}
      </select>
    </label>
  );
}
