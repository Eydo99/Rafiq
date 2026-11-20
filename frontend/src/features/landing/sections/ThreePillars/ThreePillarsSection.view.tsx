import React from "react";
import { Doodle } from "../../../../components/layout/StitchedDivider";
import { MihrabArchCard } from "../../../../components/ui/MihrabArchCard";
import { LandingPageResponseDto } from "../../../../models/interfaces/landing.dto";
import styles from "./ThreePillarsSection.module.css";

export interface ThreePillarsSectionProps {
  readonly data: LandingPageResponseDto["threePillars"];
}

export const ThreePillarsSection: React.FC<ThreePillarsSectionProps> = ({
  data,
}) => {
  return (
    <section id="features" className={`section wrap ${styles.pillarsSection}`}>
      <Doodle type="pillars" />
      <div className="section-head">
        <div className="eyebrow">{data.eyebrow}</div>
        <h2>{data.heading}</h2>
      </div>
      <div className={styles.cards}>
        {data.cards.map((card) => (
          <MihrabArchCard
            key={card.id}
            iconType={card.iconType}
            title={card.title}
            description={card.description}
            colorVariant={card.colorVariant}
          />
        ))}
      </div>
    </section>
  );
};
