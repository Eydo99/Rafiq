import { useState } from "react";

interface Props {
  readonly label: string;
  readonly current: boolean;
  readonly moving: boolean;
  readonly dragging: boolean;
  readonly onChoose: (draggedId?: string) => void;
}

export function SavedFolderTarget({
  label,
  current,
  moving,
  dragging,
  onChoose,
}: Props) {
  const [over, setOver] = useState(false);
  return (
    <button
      type="button"
      aria-current={current ? "true" : undefined}
      data-destination={moving}
      data-drag-over={dragging && over}
      onClick={() => onChoose()}
      onDragOver={(event) => {
        if (!dragging) return;
        event.preventDefault();
        event.dataTransfer.dropEffect = "move";
        setOver(true);
      }}
      onDragLeave={() => setOver(false)}
      onDrop={(event) => {
        if (!dragging) return;
        event.preventDefault();
        setOver(false);
        onChoose(event.dataTransfer.getData("text/plain"));
      }}
    >
      {label}
    </button>
  );
}
