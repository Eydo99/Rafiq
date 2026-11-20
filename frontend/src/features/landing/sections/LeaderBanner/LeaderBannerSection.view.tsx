import React from "react";
import { Doodle } from "../../../../components/layout/StitchedDivider";
import { TaskPreviewStack } from "../../../../components/ui/TaskPreviewStack";
import {
  LandingPageResponseDto,
  TaskPreviewCardDto,
} from "../../../../models/interfaces/landing.dto";
import styles from "./LeaderBannerSection.module.css";

export interface LeaderBannerSectionProps {
  readonly data: LandingPageResponseDto["studentAndLeader"]["leader"];
  readonly previewCards: ReadonlyArray<TaskPreviewCardDto>;
}

export const LeaderBannerSection: React.FC<LeaderBannerSectionProps> = ({
  data,
  previewCards,
}) => {
  return (
    <section id="leaders" className={`section wrap ${styles.leader}`}>
      <Doodle type="leaders" />
      <TaskPreviewStack cards={previewCards} phone />
      <div>
        <div className="eyebrow">{data.eyebrow}</div>
        <h2>{data.heading}</h2>
        <p className="lead">{data.description}</p>
        <div className={styles.checks}>
          {data.bullets.map((bullet) => (
            <div className={styles.check} key={bullet}>
              <span className={styles.checkIcon} aria-hidden="true">
                ✓
              </span>
              <span>{bullet}</span>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
};
