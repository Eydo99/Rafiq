import { useRef, useState, type PointerEvent } from "react";
import styles from "./PdfViewerModal.module.css";

type Point = { x: number; y: number };
type Stroke = { erase: boolean; points: Point[] };

function drawSegment(
  context: CanvasRenderingContext2D,
  erase: boolean,
  from: Point,
  to: Point,
) {
  context.globalCompositeOperation = erase ? "destination-out" : "source-over";
  context.strokeStyle = "#202c38";
  context.fillStyle = context.strokeStyle;
  context.lineWidth = erase ? 32 : 4;
  context.lineCap = "round";
  context.beginPath();
  if (from === to) {
    context.arc(to.x, to.y, context.lineWidth / 2, 0, Math.PI * 2);
    context.fill();
  } else {
    context.moveTo(from.x, from.y);
    context.lineTo(to.x, to.y);
    context.stroke();
  }
}

export function DrawingBoard() {
  const canvas = useRef<HTMLCanvasElement>(null);
  const strokes = useRef<Stroke[]>([]);
  const active = useRef<{ id: number; stroke: Stroke } | null>(null);
  const [erase, setErase] = useState(false);
  const [canUndo, setCanUndo] = useState(false);

  function point(event: PointerEvent<HTMLCanvasElement>): Point {
    const bounds = event.currentTarget.getBoundingClientRect();
    return {
      x:
        ((event.clientX - bounds.left) / bounds.width) *
        event.currentTarget.width,
      y:
        ((event.clientY - bounds.top) / bounds.height) *
        event.currentTarget.height,
    };
  }

  function start(event: PointerEvent<HTMLCanvasElement>) {
    if (event.button !== 0 || active.current) return;
    const context = event.currentTarget.getContext("2d");
    if (!context) return;
    event.currentTarget.setPointerCapture(event.pointerId);
    const first = point(event);
    const stroke = { erase, points: [first] };
    active.current = { id: event.pointerId, stroke };
    strokes.current.push(stroke);
    drawSegment(context, erase, first, first);
    setCanUndo(true);
  }

  function move(event: PointerEvent<HTMLCanvasElement>) {
    const drawing = active.current;
    if (drawing?.id !== event.pointerId) return;
    const context = event.currentTarget.getContext("2d");
    if (!context) return;
    const { points, erase } = drawing.stroke;
    const next = point(event);
    drawSegment(context, erase, points[points.length - 1], next);
    points.push(next);
  }

  function finish(event: PointerEvent<HTMLCanvasElement>) {
    if (active.current?.id === event.pointerId) active.current = null;
  }

  function undo() {
    const surface = canvas.current;
    const context = surface?.getContext("2d");
    if (!surface || !context || active.current) return;
    strokes.current.pop();
    context.clearRect(0, 0, surface.width, surface.height);
    for (const { erase, points } of strokes.current) {
      points.forEach((point, index) => {
        drawSegment(context, erase, points[index - 1] ?? point, point);
      });
    }
    setCanUndo(strokes.current.length > 0);
  }

  return (
    <section className={styles.board} aria-label="Drawing board">
      <div className={`${styles.controls} ${styles.boardToolbar}`}>
        <button
          type="button"
          aria-pressed={!erase}
          onClick={() => setErase(false)}
        >
          Pen
        </button>
        <button
          type="button"
          aria-pressed={erase}
          onClick={() => setErase(true)}
        >
          Eraser
        </button>
        <button type="button" disabled={!canUndo} onClick={undo}>
          Undo
        </button>
      </div>
      <div className={`${styles.boardBody} themed-scrollbar`}>
        <canvas
          ref={canvas}
          className={styles.canvas}
          aria-label="Freehand drawing surface"
          width={1200}
          height={1600}
          onPointerDown={start}
          onPointerMove={move}
          onPointerUp={finish}
          onPointerCancel={finish}
          onLostPointerCapture={finish}
        />
      </div>
    </section>
  );
}
