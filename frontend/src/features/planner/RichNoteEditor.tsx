import { useEffect, useRef, useState } from "react";
import type {
  ChecklistItemDto,
  NoteBundleDto,
  NoteContentStructure,
  PlannerNoteDto,
} from "../../models/interfaces/planner.dto";
import type { PlannerApiService } from "../../services/PlannerApiService";
import type { PlannerStrings } from "./planner.strings";
import styles from "./PlannerPage.module.css";

interface Props {
  readonly service: PlannerApiService;
  readonly targetType:
    "series" | "occurrence" | "course_event" | "assignment" | "personal_event";
  readonly targetId: string;
  readonly occurrenceDate: string | null;
  readonly courseId: string | null;
  readonly canManageCourse: boolean;
  readonly s: PlannerStrings;
  readonly onChanged: () => void;
}

const NOTE_COLORS: ReadonlyArray<{
  readonly id: string;
  readonly hex: string;
}> = [
  { id: "default", hex: "transparent" },
  { id: "amber", hex: "rgba(245, 158, 11, 0.16)" },
  { id: "teal", hex: "rgba(15, 118, 110, 0.16)" },
  { id: "rose", hex: "rgba(225, 29, 72, 0.15)" },
  { id: "indigo", hex: "rgba(79, 70, 229, 0.15)" },
];

function parseContentJson(raw: string): NoteContentStructure {
  try {
    const parsed = JSON.parse(raw) as NoteContentStructure;
    return parsed && typeof parsed === "object" ? parsed : {};
  } catch {
    return {};
  }
}

export function RichNoteEditor({
  service,
  targetType,
  targetId,
  occurrenceDate,
  courseId,
  canManageCourse,
  s,
  onChanged,
}: Props) {
  const [bundle, setBundle] = useState<NoteBundleDto>({
    classNotes: [],
    myNotes: [],
    lastTimeNote: null,
  });
  const [loading, setLoading] = useState(false);

  const [editingId, setEditingId] = useState<string | null>(null);
  const [noteScope, setNoteScope] = useState<"occurrence" | "series">(
    occurrenceDate && (targetType === "occurrence" || targetType === "series")
      ? "occurrence"
      : "series",
  );
  const [visibility, setVisibility] = useState<"private" | "class">("private");
  const [title, setTitle] = useState("");
  const [html, setHtml] = useState("");
  const [checklist, setChecklist] = useState<ReadonlyArray<ChecklistItemDto>>(
    [],
  );
  const [newCheckText, setNewCheckText] = useState("");
  const [links, setLinks] = useState<
    ReadonlyArray<{ readonly label: string; readonly url: string }>
  >([]);
  const [color, setColor] = useState("default");
  const [pinned, setPinned] = useState(false);
  const [busy, setBusy] = useState(false);
  const editorRef = useRef<HTMLDivElement | null>(null);

  const loadNotes = async () => {
    setLoading(true);
    try {
      const res = await service.getNoteBundle({
        targetType,
        targetId,
        date: occurrenceDate,
        courseId,
      });
      setBundle(res);
    } catch {
      // keep previous state on transient network error
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    resetComposer();
    void loadNotes();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [targetType, targetId, occurrenceDate]);

  function resetComposer() {
    setEditingId(null);
    setTitle("");
    setHtml("");
    setChecklist([]);
    setLinks([]);
    setColor("default");
    setPinned(false);
    setVisibility("private");
    setNoteScope(
      occurrenceDate && (targetType === "occurrence" || targetType === "series")
        ? "occurrence"
        : "series",
    );
    if (editorRef.current) {
      editorRef.current.innerHTML = "";
    }
  }

  function startEdit(note: PlannerNoteDto) {
    setEditingId(note.id);
    setTitle(note.title ?? "");
    setHtml(note.contentHtml);
    const parsed = parseContentJson(note.contentJson);
    setChecklist(parsed.checklist ?? []);
    setLinks(parsed.links ?? []);
    setColor(note.color || "default");
    setPinned(note.pinned);
    setVisibility(note.visibility);
    if (editorRef.current) {
      editorRef.current.innerHTML = note.contentHtml;
    }
  }

  function applyCommand(cmd: string, value?: string) {
    editorRef.current?.focus();
    if (typeof document.execCommand === "function") {
      document.execCommand(cmd, false, value);
      setHtml(editorRef.current?.innerHTML ?? "");
    }
  }

  function insertPromptLink() {
    const url = window.prompt("URL (Vault link or external URL):", "https://");
    if (!url || !url.trim()) return;
    const label = window.prompt("Link label:", url.trim()) || url.trim();
    setLinks((prev) => [...prev, { label: label.trim(), url: url.trim() }]);
  }

  function addChecklistRow() {
    const trimmed = newCheckText.trim();
    if (!trimmed) return;
    setChecklist((prev) => [
      ...prev,
      { id: `chk-${Date.now()}-${prev.length}`, text: trimmed, done: false },
    ]);
    setNewCheckText("");
  }

  function toggleChecklistRow(id: string) {
    setChecklist((prev) =>
      prev.map((item) =>
        item.id === id ? { ...item, done: !item.done } : item,
      ),
    );
  }

  async function toggleSavedNoteChecklist(
    note: PlannerNoteDto,
    checkId: string,
  ) {
    const parsed = parseContentJson(note.contentJson);
    const updatedList = (parsed.checklist ?? []).map((item) =>
      item.id === checkId ? { ...item, done: !item.done } : item,
    );
    const nextJson = JSON.stringify({ ...parsed, checklist: updatedList });
    await service.updateNote(note.id, { contentJson: nextJson });
    await loadNotes();
  }

  async function saveCurrentNote(event: React.FormEvent) {
    event.preventDefault();
    const currentHtml = editorRef.current?.innerHTML ?? html;
    const textOnly =
      editorRef.current?.textContent?.trim() ||
      currentHtml.replace(/<[^>]+>/g, " ").trim();
    const plainCombined = [
      title.trim(),
      textOnly,
      ...checklist.map((c) => c.text),
      ...links.map((l) => l.label),
    ]
      .filter(Boolean)
      .join(" · ");

    if (!plainCombined) return;
    const contentJson = JSON.stringify({ checklist, links });

    setBusy(true);
    try {
      if (editingId) {
        await service.updateNote(editingId, {
          title: title.trim() || null,
          contentHtml: currentHtml,
          contentJson,
          plainText: plainCombined,
          color,
          pinned,
        });
      } else {
        const effectiveTargetType =
          targetType === "occurrence" || targetType === "series"
            ? noteScope
            : targetType;
        await service.createNote({
          courseId,
          visibility: canManageCourse ? visibility : "private",
          targetType: effectiveTargetType,
          targetId,
          occurrenceDate:
            effectiveTargetType === "occurrence" ? occurrenceDate : null,
          title: title.trim() || null,
          contentHtml: currentHtml,
          contentJson,
          plainText: plainCombined,
          color,
          pinned,
        });
      }
      resetComposer();
      await loadNotes();
      onChanged();
    } finally {
      setBusy(false);
    }
  }

  async function handleDelete(noteId: string) {
    await service.deleteNote(noteId);
    if (editingId === noteId) resetComposer();
    await loadNotes();
    onChanged();
  }

  function renderSavedNote(note: PlannerNoteDto) {
    const struct = parseContentJson(note.contentJson);
    const swatch =
      NOTE_COLORS.find((c) => c.id === note.color)?.hex ?? "transparent";
    return (
      <article
        key={note.id}
        className={styles.noteCard}
        style={{ background: swatch }}
      >
        <div className={styles.noteCardHead}>
          <div>
            {note.pinned ? <span title="Pinned">📌 </span> : null}
            <strong>{note.title || note.authorName}</strong>
            <small className={styles.noteMeta}>
              {note.targetType === "series"
                ? ` · ${s.notes.scopeSeries}`
                : note.occurrenceDate
                  ? ` · ${note.occurrenceDate}`
                  : ""}
            </small>
          </div>
          {note.canEdit ? (
            <div className={styles.noteCardActions}>
              <button
                type="button"
                className={styles.tinyBtn}
                onClick={() => startEdit(note)}
              >
                ✎
              </button>
              <button
                type="button"
                className={styles.tinyBtn}
                aria-label={s.notes.deleteNote}
                onClick={() => void handleDelete(note.id)}
              >
                ×
              </button>
            </div>
          ) : null}
        </div>
        {note.contentHtml ? (
          <div
            className={styles.noteRichBody}
            dangerouslySetInnerHTML={{ __html: note.contentHtml }}
          />
        ) : null}
        {struct.checklist && struct.checklist.length > 0 ? (
          <ul className={styles.checklistView}>
            {struct.checklist.map((item) => (
              <li key={item.id}>
                <label>
                  <input
                    type="checkbox"
                    checked={item.done}
                    disabled={!note.canEdit}
                    onChange={() =>
                      void toggleSavedNoteChecklist(note, item.id)
                    }
                  />
                  <span data-done={item.done}>{item.text}</span>
                </label>
              </li>
            ))}
          </ul>
        ) : null}
        {struct.links && struct.links.length > 0 ? (
          <div className={styles.noteLinks}>
            {struct.links.map((lnk, i) => (
              <a
                key={`${lnk.url}-${i}`}
                href={lnk.url}
                target="_blank"
                rel="noreferrer"
              >
                🔗 {lnk.label}
              </a>
            ))}
          </div>
        ) : null}
      </article>
    );
  }

  return (
    <div className={styles.notesBlock}>
      <h4>{s.notes.sectionTitle}</h4>

      {bundle.lastTimeNote ? (
        <div className={styles.lastTimeCard}>
          <span className={styles.lastTimeEyebrow}>
            ⏮ {s.notes.lastTimeTitle} ({bundle.lastTimeNote.occurrenceDate})
          </span>
          <strong>
            {bundle.lastTimeNote.title || bundle.lastTimeNote.plainText}
          </strong>
          {bundle.lastTimeNote.title &&
          bundle.lastTimeNote.plainText &&
          bundle.lastTimeNote.plainText !== bundle.lastTimeNote.title ? (
            <p>{bundle.lastTimeNote.plainText}</p>
          ) : null}
        </div>
      ) : null}

      {bundle.classNotes.length > 0 ? (
        <div className={styles.noteGroup}>
          <span className={styles.noteGroupLabel}>
            📢 {s.notes.classNotesTitle}
          </span>
          {bundle.classNotes.map(renderSavedNote)}
        </div>
      ) : null}

      <div className={styles.noteGroup}>
        <span className={styles.noteGroupLabel}>🔒 {s.notes.myNotesTitle}</span>
        {loading ? (
          <small className={styles.mutedSmall}>…</small>
        ) : bundle.myNotes.length === 0 ? (
          <small className={styles.mutedSmall}>{s.notes.noNotes}</small>
        ) : (
          bundle.myNotes.map(renderSavedNote)
        )}
      </div>

      <form className={styles.noteComposer} onSubmit={saveCurrentNote}>
        <div className={styles.composerTopRow}>
          {(targetType === "occurrence" || targetType === "series") &&
          occurrenceDate &&
          !editingId ? (
            <select
              className={styles.miniSelect}
              value={noteScope}
              aria-label="Note scope"
              onChange={(e) =>
                setNoteScope(e.target.value as "occurrence" | "series")
              }
            >
              <option value="occurrence">{s.notes.scopeOccurrence}</option>
              <option value="series">{s.notes.scopeSeries}</option>
            </select>
          ) : null}

          {canManageCourse && !editingId ? (
            <select
              className={styles.miniSelect}
              value={visibility}
              aria-label="Note visibility"
              onChange={(e) =>
                setVisibility(e.target.value as "private" | "class")
              }
            >
              <option value="private">{s.notes.visibilityPrivate}</option>
              <option value="class">{s.notes.visibilityClass}</option>
            </select>
          ) : null}

          <label className={styles.pinToggle}>
            <input
              type="checkbox"
              checked={pinned}
              onChange={(e) => setPinned(e.target.checked)}
            />
            <span>📌 {s.notes.pin}</span>
          </label>
        </div>

        <input
          className={styles.noteTitleInput}
          placeholder={s.notes.noteTitlePlaceholder}
          value={title}
          onChange={(e) => setTitle(e.target.value)}
        />

        <div
          className={styles.richToolbar}
          role="toolbar"
          aria-label="Formatting"
        >
          <button
            type="button"
            className={styles.toolBtn}
            onClick={() => applyCommand("bold")}
            title="Bold"
          >
            <strong>B</strong>
          </button>
          <button
            type="button"
            className={styles.toolBtn}
            onClick={() => applyCommand("italic")}
            title="Italic"
          >
            <em>I</em>
          </button>
          <button
            type="button"
            className={styles.toolBtn}
            onClick={() => applyCommand("underline")}
            title="Underline"
          >
            <u>U</u>
          </button>
          <button
            type="button"
            className={styles.toolBtn}
            onClick={() => applyCommand("insertUnorderedList")}
            title="Bullet list"
          >
            • List
          </button>
          <button
            type="button"
            className={styles.toolBtn}
            onClick={() => applyCommand("formatBlock", "H3")}
            title="Heading"
          >
            H3
          </button>
          <button
            type="button"
            className={styles.toolBtn}
            onClick={insertPromptLink}
          >
            {s.notes.addLink}
          </button>
          <div className={styles.colorDots}>
            {NOTE_COLORS.map((c) => (
              <button
                key={c.id}
                type="button"
                className={styles.colorDot}
                data-active={color === c.id}
                style={{
                  background: c.id === "default" ? "#e2e8f0" : c.hex,
                }}
                aria-label={`Color ${c.id}`}
                onClick={() => setColor(c.id)}
              />
            ))}
          </div>
        </div>

        <div
          ref={editorRef}
          className={styles.richEditable}
          contentEditable
          role="textbox"
          aria-label={s.notes.noteBodyPlaceholder}
          data-placeholder={s.notes.noteBodyPlaceholder}
          onInput={(e) => setHtml(e.currentTarget.innerHTML)}
          suppressContentEditableWarning
        />

        {checklist.length > 0 ? (
          <ul className={styles.checklistView}>
            {checklist.map((item) => (
              <li key={item.id}>
                <label>
                  <input
                    type="checkbox"
                    checked={item.done}
                    onChange={() => toggleChecklistRow(item.id)}
                  />
                  <span data-done={item.done}>{item.text}</span>
                </label>
                <button
                  type="button"
                  className={styles.tinyBtn}
                  onClick={() =>
                    setChecklist((prev) => prev.filter((x) => x.id !== item.id))
                  }
                >
                  ×
                </button>
              </li>
            ))}
          </ul>
        ) : null}

        <div className={styles.checklistAddRow}>
          <input
            placeholder={s.notes.checklistPlaceholder}
            value={newCheckText}
            onChange={(e) => setNewCheckText(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter") {
                e.preventDefault();
                addChecklistRow();
              }
            }}
          />
          <button
            type="button"
            className={styles.secondaryBtn}
            onClick={addChecklistRow}
          >
            {s.notes.addChecklistItem}
          </button>
        </div>

        <div className={styles.composerActions}>
          <button type="submit" className={styles.primaryBtn} disabled={busy}>
            {s.notes.saveNote}
          </button>
          {editingId ? (
            <button
              type="button"
              className={styles.secondaryBtn}
              onClick={resetComposer}
            >
              {s.quickCreate.cancel}
            </button>
          ) : null}
        </div>
      </form>
    </div>
  );
}
