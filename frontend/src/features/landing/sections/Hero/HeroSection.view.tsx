import React from "react";
import {
  Doodle,
  PatternBand,
} from "../../../../components/layout/StitchedDivider";
import { Button } from "../../../../components/ui/Button";
import { PillBadge } from "../../../../components/ui/PillBadge";
import { LandingPageResponseDto } from "../../../../models/interfaces/landing.dto";
import { useHeroSectionController } from "./HeroSection.controller";
import styles from "./HeroSection.module.css";

export interface HeroSectionProps {
  readonly data: LandingPageResponseDto["hero"];
  readonly onNavigate: (href: string) => void;
}

const CHARACTER_TONES = [
  "saffron",
  "teal",
  "brick",
  "cream",
  "outline",
] as const;

export const HeroSection: React.FC<HeroSectionProps> = ({
  data,
  onNavigate,
}) => {
  const { handlePrimaryCtaClick } = useHeroSectionController({
    primaryCtaHref: data.primaryCtaHref,
    onNavigate,
  });

  return (
    <section className={`${styles.hero} wrap`}>
      <Doodle type="hero" />
      <div className={styles.heroCopy}>
        <div className="eyebrow">{data.eyebrow}</div>
        <h1>
          {data.titleLine1} <br />
          <em>{data.titleHighlight}</em>
        </h1>
        <p className="lead">{data.description}</p>
        <div className={styles.ctaRow}>
          <Button onClick={handlePrimaryCtaClick}>
            {data.primaryCtaLabel} <span>→</span>
          </Button>
          <small>{data.helperNote}</small>
        </div>
        <div className={styles.offPlate}>
          <span className={styles.offPlateLabel}>{data.offYourPlateLabel}</span>
          {data.offYourPlateTags.map((tag) => (
            <PillBadge key={tag.id}>{tag.label}</PillBadge>
          ))}
        </div>
      </div>

      <div className={styles.heroArt}>
        <div className={styles.heroScene}>
          <PatternBand className={styles.scenePatternBand} />
          <img
            src="/brand/rafiq-mark-light-flat.svg"
            alt=""
            className={styles.hangingMark}
          />
          <div className={styles.characters}>
            {CHARACTER_TONES.map((tone, index) => (
              <i
                className={styles[tone]}
                key={tone}
                style={{ height: `${46 + (index % 3) * 12}%` }}
              />
            ))}
          </div>
          <div className={styles.ground} />
          <small>{data.archCaption}</small>
        </div>
      </div>
    </section>
  );
};
