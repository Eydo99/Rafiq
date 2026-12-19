import { useEffect, useRef, useState } from "react";
import styles from "./CharacterStage.module.css";

export interface CharacterStageProps {
  readonly introSrc?: string;
  readonly loopSrc: string;
  readonly overrideLoopSrc?: string;
  readonly overrideActive?: boolean;
  readonly posterSrc: string;
  readonly overridePosterSrc?: string;
  readonly alt: string;
  readonly className?: string;
  readonly aspectRatio?: string;
}

function isJsdomTestEnv(): boolean {
  return typeof navigator !== "undefined" && /jsdom/i.test(navigator.userAgent);
}

function safePlay(video: HTMLVideoElement | null) {
  if (!video || isJsdomTestEnv()) return;
  try {
    video.muted = true;
    video.defaultMuted = true;
    const maybePromise = video.play();
    if (maybePromise && typeof maybePromise.catch === "function") {
      maybePromise.catch(() => undefined);
    }
  } catch {
    // Ignore autoplay errors cleanly.
  }
}

function safePause(video: HTMLVideoElement | null) {
  if (!video || isJsdomTestEnv()) return;
  try {
    video.pause();
  } catch {
    // Ignore stub errors cleanly.
  }
}

export function CharacterStage({
  introSrc,
  loopSrc,
  overrideLoopSrc,
  overrideActive = false,
  posterSrc,
  overridePosterSrc,
  alt,
  className = "",
  aspectRatio,
}: CharacterStageProps) {
  const [phase, setPhase] = useState<"intro" | "loop">(() =>
    introSrc ? "intro" : "loop",
  );

  const introRef = useRef<HTMLVideoElement | null>(null);
  const loopRef = useRef<HTMLVideoElement | null>(null);
  const overrideRef = useRef<HTMLVideoElement | null>(null);

  useEffect(() => {
    setPhase(introSrc ? "intro" : "loop");
  }, [introSrc, loopSrc]);

  useEffect(() => {
    if (overrideActive && overrideLoopSrc) {
      safePause(introRef.current);
      safePause(loopRef.current);
      if (overrideRef.current) {
        overrideRef.current.currentTime = 0;
        safePlay(overrideRef.current);
      }
      return;
    }

    safePause(overrideRef.current);
    if (phase === "intro" && introSrc) {
      safePause(loopRef.current);
      safePlay(introRef.current);
    } else {
      safePause(introRef.current);
      safePlay(loopRef.current);
    }
  }, [introSrc, overrideActive, overrideLoopSrc, phase]);

  function transitionToLoop() {
    if (phase === "loop") return;
    setPhase("loop");
    safePlay(loopRef.current);
  }

  function handleIntroTimeUpdate() {
    const vid = introRef.current;
    if (!vid || phase !== "intro") return;
    if (
      Number.isFinite(vid.duration) &&
      vid.duration > 0 &&
      vid.duration - vid.currentTime <= 0.08
    ) {
      transitionToLoop();
    }
  }

  const showOverride = Boolean(overrideActive && overrideLoopSrc);
  const showIntro = !showOverride && Boolean(introSrc) && phase === "intro";
  const showLoop = !showOverride && !showIntro;

  return (
    <div
      className={`${styles.stage} ${className}`}
      style={aspectRatio ? { aspectRatio } : undefined}
      role="img"
      aria-label={alt}
    >
      {introSrc ? (
        <video
          ref={introRef}
          data-testid="character-video-intro"
          className={styles.layer}
          data-visible={showIntro}
          src={introSrc}
          poster={posterSrc}
          muted
          playsInline
          autoPlay
          preload="auto"
          onLoadedData={() => {
            if (showIntro) safePlay(introRef.current);
          }}
          onTimeUpdate={handleIntroTimeUpdate}
          onEnded={transitionToLoop}
          onError={transitionToLoop}
        />
      ) : null}

      <video
        ref={loopRef}
        data-testid="character-video-loop"
        className={styles.layer}
        data-visible={showLoop}
        src={loopSrc}
        poster={posterSrc}
        muted
        playsInline
        loop
        autoPlay={!introSrc}
        preload="auto"
        onLoadedData={() => {
          if (showLoop) safePlay(loopRef.current);
        }}
      />

      {overrideLoopSrc ? (
        <video
          ref={overrideRef}
          data-testid="character-video-override"
          className={styles.layer}
          data-visible={showOverride}
          src={overrideLoopSrc}
          poster={overridePosterSrc ?? posterSrc}
          muted
          playsInline
          loop
          preload="auto"
          onLoadedData={() => {
            if (showOverride) safePlay(overrideRef.current);
          }}
        />
      ) : null}
    </div>
  );
}
