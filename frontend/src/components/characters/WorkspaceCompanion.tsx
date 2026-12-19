import { useEffect, useMemo, useRef, useState } from "react";
import { useLocation } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import { CharacterStage } from "./CharacterStage";
import styles from "./WorkspaceCompanion.module.css";

export type SoloCharacterKey = "fajr" | "malik" | "nagham" | "rawi";

interface CompanionConfig {
  readonly key: SoloCharacterKey;
  readonly nameEn: string;
  readonly nameAr: string;
  readonly roleEn: string;
  readonly roleAr: string;
  readonly accent: string;
  readonly loopSrc: string;
  readonly posterSrc: string;
  readonly aspectRatio: string;
  readonly defaultBottomPx: number;
  readonly welcomeEn: (name: string) => ReadonlyArray<string>;
  readonly welcomeAr: (name: string) => ReadonlyArray<string>;
}

const COMPANIONS: Record<SoloCharacterKey, CompanionConfig> = {
  malik: {
    key: "malik",
    nameEn: "Malik",
    nameAr: "مالك",
    roleEn: "Project Management Strategist",
    roleAr: "قائد إدارة المشاريع والفرق",
    accent: "#0b7a6e",
    loopSrc: "/characters/malik-loop.webm",
    posterSrc: "/characters/malik-loop.webp",
    aspectRatio: "9 / 16",
    defaultBottomPx: 28,
    welcomeEn: (name) => [
      `Welcome ${name}! Happy to see you in Project Management — this is your command center to lead your team, milestones, tasks, and docs.`,
      "Break big deliverables into clear steps, assign teammates, and keep every sprint on track — we've got great work to build, let's go!",
    ],
    welcomeAr: (name) => [
      `أهلاً يا ${name}! مبسوط إني شايفك في إدارة المشاريع — دي غرفة القيادة علشان ترتب فريقك والمهام والملفات بكل وضوح.`,
      "قسّم المشروع لخطوات واضحة ووزّع المهام مع تيمك وتابع التقدم خطوة بخطوة — ورانا شغل جامد نبنيه سوا، يلا نبدأ!",
    ],
  },
  fajr: {
    key: "fajr",
    nameEn: "Fajr",
    nameAr: "فجر",
    roleEn: "Dashboard & Smart Planner Guide",
    roleAr: "رفيقة لوحة اليوم والمخطط الذكي",
    accent: "#f2784b",
    loopSrc: "/characters/fajr-loop.webm",
    posterSrc: "/characters/fajr-loop.webp",
    aspectRatio: "9 / 16",
    defaultBottomPx: 28,
    welcomeEn: (name) => [
      `Good to see you, ${name}! Welcome to your Dashboard & Smart Planner — your calm, safe space to preview your day, deadlines, and schedules.`,
      "Switch between College, Deadlines, Study Sessions, and Personal plans anytime. Start with five focused minutes, and the rest will flow!",
    ],
    welcomeAr: (name) => [
      `منور يا ${name}! أهلاً بيك في لوحة اليوم والمخطط الذكي — مساحتك الهادية علشان تتابع مواعيدك وترتب جداولك من غير توتر.`,
      "بدّل بين محاضرات الكلية والتسليمات وجلسات المذاكرة ومشاويرك الشخصية براحتك. ابدأ بخمس دقايق تركيز والباقي هيمشي لوحده!",
    ],
  },
  nagham: {
    key: "nagham",
    nameEn: "Nagham",
    nameAr: "نغم",
    roleEn: "Class Chat & Feed Host",
    roleAr: "رفيقة شات وأخبار الدفعة",
    accent: "#0e9f8e",
    loopSrc: "/characters/nagham-loop.webm",
    posterSrc: "/characters/nagham-loop.webp",
    aspectRatio: "9 / 16",
    // Positioned safely above the Chat message input & Send button by default!
    defaultBottomPx: 108,
    welcomeEn: (name) => [
      `Welcome ${name}! Happy you're in Class Chat — every announcement, pinned deadline, and classmate discussion lives here in harmony.`,
      "No more lost files across scattered groups! Check the pinned updates or say hi to your batchmates — let's go!",
    ],
    welcomeAr: (name) => [
      `يا أهلاً يا ${name}! مبسوطة بوجودك في شات الدفعة — كل الإعلانات المهمة والمواعيد المثبتة ونقاشات زمايلك متجمعة هنا في مكان واحد.`,
      "مفيش ملفات أو مواعيد هتتوه تاني وسط الجروبات! بص على المثبتات أو شارك مع دفعتك — يلا بينا!",
    ],
  },
  rawi: {
    key: "rawi",
    nameEn: "Rawi",
    nameAr: "راوي",
    roleEn: "Lectures, Sheets & Labs Guide",
    roleAr: "راوي المحاضرات والشيتات والمعامل",
    accent: "#8b7cf6",
    loopSrc: "/characters/rawi-loop.webm",
    posterSrc: "/characters/rawi-loop.webp",
    aspectRatio: "9 / 16",
    defaultBottomPx: 28,
    welcomeEn: (name) => [
      `Welcome ${name}! Happy to see you in your Study & Course Vault — every lecture, sheet, and lab from your classes is organized right here.`,
      "Pick up right where you left off, solve sheets step-by-step, or explore classmate tips — knowledge is an adventure, let's dive in!",
    ],
    welcomeAr: (name) => [
      `أهلاً يا ${name}! منور مكتبة المحاضرات والشيتات والمعامل — كل مصادر موادك متجمعة ومترتبة هنا علشان تذاكر بتركيز.`,
      "كمّل من آخر صفحة وقفت عندها، وحل الشيتات والمعامل خطوة بخطوة، واستفيد من ملخصات دفعتك — رحلة العلم ممتعة، يلا نبدأ!",
    ],
  },
};

function resolveCompanionForPath(pathname: string): SoloCharacterKey | null {
  const clean = pathname.replace(/\/+$/, "") || "/";
  if (clean === "/dashboard" || clean === "/planner") return "fajr";
  if (clean === "/projects" || clean.startsWith("/projects/")) return "malik";
  if (
    clean === "/resources" ||
    clean === "/classes" ||
    clean.startsWith("/classes/")
  ) {
    return "rawi";
  }
  if (clean === "/chat") return "nagham";
  return null;
}

interface DragOffset {
  readonly dx: number;
  readonly dy: number;
}

export interface WorkspaceCompanionProps {
  readonly locale: SupportedLocale;
  readonly username?: string | null;
  readonly userId?: string | null;
  readonly signedIn: boolean;
}

export function WorkspaceCompanion({
  locale,
  username,
  userId,
  signedIn,
}: WorkspaceCompanionProps) {
  const location = useLocation();
  const characterKey = useMemo(
    () => (signedIn ? resolveCompanionForPath(location.pathname) : null),
    [location.pathname, signedIn],
  );

  const [bubbleOpen, setBubbleOpen] = useState(false);
  const [stepIndex, setStepIndex] = useState(0);
  const [minimized, setMinimized] = useState(false);
  const [offset, setOffset] = useState<DragOffset>({ dx: 0, dy: 0 });
  const [dragging, setDragging] = useState(false);

  const dragStateRef = useRef<{
    startX: number;
    startY: number;
    baseDx: number;
    baseDy: number;
    moved: boolean;
  } | null>(null);
  const suppressNextClickRef = useRef(false);

  const seenStorageKey = useMemo(() => {
    if (!characterKey) return "";
    return `rafiq:companion-welcome:v1:${userId || "guest"}:${characterKey}`;
  }, [characterKey, userId]);

  const minStorageKey = useMemo(() => {
    if (!characterKey) return "";
    return `rafiq:companion-min:v1:${userId || "guest"}:${characterKey}`;
  }, [characterKey, userId]);

  const posStorageKey = useMemo(() => {
    if (!characterKey) return "";
    return `rafiq:companion-pos:v1:${userId || "guest"}:${characterKey}`;
  }, [characterKey, userId]);

  useEffect(() => {
    if (!characterKey || !seenStorageKey) return;
    setStepIndex(0);
    let alreadySeen = false;
    let savedMin = false;
    let savedPos: DragOffset = { dx: 0, dy: 0 };
    try {
      alreadySeen = window.localStorage.getItem(seenStorageKey) === "1";
      savedMin = window.localStorage.getItem(minStorageKey) === "1";
      const rawPos = window.localStorage.getItem(posStorageKey);
      if (rawPos) {
        const parsed = JSON.parse(rawPos) as Partial<DragOffset>;
        if (typeof parsed.dx === "number" && typeof parsed.dy === "number") {
          savedPos = { dx: parsed.dx, dy: parsed.dy };
        }
      }
    } catch {
      alreadySeen = false;
    }
    setOffset(savedPos);
    setMinimized(savedMin);
    if (!alreadySeen) {
      setMinimized(false);
      setBubbleOpen(true);
      try {
        window.localStorage.setItem(seenStorageKey, "1");
      } catch {
        // Ignore storage quota errors
      }
    } else {
      setBubbleOpen(false);
    }
  }, [characterKey, minStorageKey, posStorageKey, seenStorageKey]);

  if (!characterKey) return null;

  const companion = COMPANIONS[characterKey];
  const isAr = locale === "ar";
  const displayName =
    (username && username.trim()) || (isAr ? "صديقي" : "friend");
  const lines = isAr
    ? companion.welcomeAr(displayName)
    : companion.welcomeEn(displayName);
  const charName = isAr ? companion.nameAr : companion.nameEn;
  const charRole = isAr ? companion.roleAr : companion.roleEn;
  const isLastStep = stepIndex >= lines.length - 1;

  function handleMinimize(next: boolean) {
    setMinimized(next);
    if (next) setBubbleOpen(false);
    try {
      if (minStorageKey) {
        window.localStorage.setItem(minStorageKey, next ? "1" : "0");
      }
    } catch {
      // Ignore storage errors
    }
  }

  function handlePointerDown(e: React.PointerEvent<HTMLElement>) {
    // Only primary mouse button / touch
    if (e.button !== 0) return;
    e.currentTarget.setPointerCapture?.(e.pointerId);
    dragStateRef.current = {
      startX: e.clientX,
      startY: e.clientY,
      baseDx: offset.dx,
      baseDy: offset.dy,
      moved: false,
    };
  }

  function handlePointerMove(e: React.PointerEvent<HTMLElement>) {
    const st = dragStateRef.current;
    if (!st) return;
    const deltaX = e.clientX - st.startX;
    const deltaY = e.clientY - st.startY;
    if (!st.moved && Math.hypot(deltaX, deltaY) < 6) return;
    st.moved = true;
    if (!dragging) setDragging(true);

    const maxW = typeof window !== "undefined" ? window.innerWidth - 110 : 1200;
    const maxH = typeof window !== "undefined" ? window.innerHeight - 90 : 800;
    const clampedDx = Math.max(-maxW, Math.min(120, st.baseDx + deltaX));
    const clampedDy = Math.max(-maxH, Math.min(90, st.baseDy + deltaY));
    setOffset({ dx: clampedDx, dy: clampedDy });
  }

  function handlePointerUp(e: React.PointerEvent<HTMLElement>) {
    const st = dragStateRef.current;
    if (!st) return;
    e.currentTarget.releasePointerCapture?.(e.pointerId);
    dragStateRef.current = null;
    setDragging(false);
    if (st.moved) {
      suppressNextClickRef.current = true;
      try {
        if (posStorageKey) {
          window.localStorage.setItem(posStorageKey, JSON.stringify(offset));
        }
      } catch {
        // Ignore storage errors
      }
    }
  }

  return (
    <aside
      className={styles.dock}
      dir={isAr ? "rtl" : "ltr"}
      data-minimized={minimized}
      data-dragging={dragging}
      style={{
        ["--companion-accent" as string]: companion.accent,
        bottom: `${companion.defaultBottomPx}px`,
        transform: `translate3d(${offset.dx}px, ${offset.dy}px, 0)`,
      }}
      aria-label={`${charName} — ${charRole}`}
    >
      {bubbleOpen && !minimized ? (
        <div className={styles.bubble} role="dialog" aria-label={charName}>
          <div className={styles.bubbleHead}>
            <div>
              <strong className={styles.charName}>{charName}</strong>
              <span className={styles.charRole}>{charRole}</span>
            </div>
            <button
              type="button"
              className={styles.iconBtn}
              aria-label={isAr ? "إغلاق الرسالة" : "Close message"}
              onClick={() => setBubbleOpen(false)}
            >
              ×
            </button>
          </div>
          <p className={styles.bubbleText}>{lines[stepIndex]}</p>
          <div className={styles.bubbleFooter}>
            <span className={styles.stepDots}>
              {lines.map((_, idx) => (
                <i key={idx} data-active={idx === stepIndex} />
              ))}
            </span>
            <div className={styles.bubbleActions}>
              {!isLastStep ? (
                <button
                  type="button"
                  className={styles.nextBtn}
                  onClick={() => setStepIndex((s) => s + 1)}
                >
                  {isAr ? "التالي ←" : "Next →"}
                </button>
              ) : (
                <button
                  type="button"
                  className={styles.nextBtn}
                  onClick={() => setBubbleOpen(false)}
                >
                  {isAr ? "يلا نبدأ! ✨" : "Let's go! ✨"}
                </button>
              )}
            </div>
          </div>
        </div>
      ) : null}

      {minimized ? (
        <button
          type="button"
          className={styles.minimizedPill}
          title={
            isAr
              ? "اسحب لتحريك المكان أو اضغط للفتح"
              : "Drag anywhere or click to expand"
          }
          onPointerDown={handlePointerDown}
          onPointerMove={handlePointerMove}
          onPointerUp={handlePointerUp}
          onPointerCancel={handlePointerUp}
          onClick={() => {
            if (suppressNextClickRef.current) {
              suppressNextClickRef.current = false;
              return;
            }
            handleMinimize(false);
            setStepIndex(0);
            setBubbleOpen(true);
          }}
        >
          <span className={styles.dragGrip} aria-hidden="true">
            ⋮⋮
          </span>
          <img
            src={companion.posterSrc}
            alt=""
            draggable={false}
            className={styles.minimizedThumb}
          />
          <span>{charName}</span>
        </button>
      ) : (
        <div
          className={styles.avatarCard}
          onPointerDown={handlePointerDown}
          onPointerMove={handlePointerMove}
          onPointerUp={handlePointerUp}
          onPointerCancel={handlePointerUp}
        >
          <button
            type="button"
            className={styles.minimizeBtn}
            title={isAr ? "تصغير الشخصية" : "Minimize companion"}
            aria-label={isAr ? "تصغير الشخصية" : "Minimize companion"}
            onPointerDown={(e) => e.stopPropagation()}
            onClick={() => handleMinimize(true)}
          >
            –
          </button>
          <button
            type="button"
            className={styles.avatarTrigger}
            title={
              isAr
                ? `اسحب لتحريك ${charName} أو اضغط للتحدث`
                : `Drag to move ${charName} or click to chat`
            }
            onClick={() => {
              if (suppressNextClickRef.current) {
                suppressNextClickRef.current = false;
                return;
              }
              setStepIndex(0);
              setBubbleOpen((open) => !open);
            }}
          >
            <CharacterStage
              loopSrc={companion.loopSrc}
              posterSrc={companion.posterSrc}
              alt={`${charName} — ${charRole}`}
              aspectRatio={companion.aspectRatio}
            />
          </button>
          <span className={styles.nameTag}>
            <span className={styles.dragGripLight} aria-hidden="true">
              ⋮⋮
            </span>{" "}
            {charName}
          </span>
        </div>
      )}
    </aside>
  );
}
