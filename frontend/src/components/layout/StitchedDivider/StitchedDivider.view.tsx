import React from "react";
import styles from "./StitchedDivider.module.css";

export type DoodleVariant =
  "hero" | "pillars" | "students" | "leaders" | "works" | "faq" | "cta";

export interface StitchedDividerProps {
  readonly className?: string;
}

export const StitchedDivider: React.FC<StitchedDividerProps> = ({
  className = "",
}) => {
  return (
    <hr
      className={[styles.divider, className].filter(Boolean).join(" ")}
      aria-hidden="true"
    />
  );
};

export const PatternBand: React.FC<{ readonly className?: string }> = ({
  className = "",
}) => {
  return (
    <div
      className={[styles.patternBand, className].filter(Boolean).join(" ")}
      aria-hidden="true"
    >
      {Array.from({ length: 80 }, (_, index) => (
        <span key={index}>
          <i />
          <b />
        </span>
      ))}
    </div>
  );
};

export const Doodle: React.FC<{ readonly type: DoodleVariant }> = ({
  type,
}) => {
  const renderDrawing = (): React.ReactNode => {
    switch (type) {
      case "hero":
        return (
          <>
            <path d="M620 510V210Q620 55 830 55t210 155v300M670 510V235Q670 105 830 105t160 130v275M720 510V265Q720 160 830 160t110 105v245" />
            <path
              d="M0 300c230-140 390 130 620 0s380-80 580 10"
              className={styles.dotted}
            />
            <rect
              x="24"
              y="420"
              width="56"
              height="56"
              transform="rotate(45 52 448)"
            />
            <rect x="33" y="429" width="38" height="38" />
            <path
              className={styles.accent}
              d="M90 55l5 13 13 5-13 5-5 13-5-13-13-5 13-5z"
            />
          </>
        );
      case "pillars":
        return (
          <path d="M0 80Q220 15 440 80t440 0 440 0M0 125Q220 60 440 125t440 0 440 0M0 170Q220 105 440 170t440 0 440 0" />
        );
      case "students":
        return (
          <>
            <rect
              x="1050"
              y="80"
              width="300"
              height="300"
              transform="rotate(45 1200 230)"
            />
            <rect x="1050" y="80" width="300" height="300" />
          </>
        );
      case "leaders":
        return (
          <>
            <circle cx="320" cy="300" r="100" />
            <circle cx="320" cy="300" r="175" />
            <circle cx="320" cy="300" r="250" />
          </>
        );
      case "works":
        return (
          <>
            <path
              d="M570 100c240 100-220 230 40 340s-210 240 20 370"
              className={styles.dotted}
            />
            <path
              d="M590 330h55l-14-12m14 12-14 12M590 650h55l-14-12m14 12-14 12"
              className={styles.stitched}
            />
          </>
        );
      case "faq":
        return (
          <path d="M70 70l8 20 20 8-20 8-8 20-8-20-20-8 20-8zM1110 150l6 15 15 6-15 6-6 15-6-15-15-6 15-6zM90 650l5 13 13 5-13 5-5 13-5-13-13-5 13-5z" />
        );
      case "cta":
        return (
          <>
            <path d="M70 360V150Q70 25 600 25t530 125v210M130 360V170Q130 70 600 70t470 100v190M190 360V195Q190 115 600 115t410 80v165" />
            <path
              className={styles.accent}
              d="M80 55l5 13 13 5-13 5-5 13-5-13-13-5 13-5zM1120 285l5 13 13 5-13 5-5 13-5-13-13-5 13-5z"
            />
          </>
        );
    }
  };

  const variantClass =
    type === "hero"
      ? styles.doodleHero
      : type === "cta"
        ? styles.doodleCta
        : "";

  return (
    <svg
      className={[styles.doodle, variantClass].filter(Boolean).join(" ")}
      viewBox="0 0 1200 800"
      preserveAspectRatio="none"
      aria-hidden="true"
    >
      {renderDrawing()}
    </svg>
  );
};
