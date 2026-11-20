import React from "react";
import { Doodle } from "../../../../components/layout/StitchedDivider";
import { TaskPreviewStack } from "../../../../components/ui/TaskPreviewStack";
import {
  LandingPageResponseDto,
  TaskPreviewCardDto,
} from "../../../../models/interfaces/landing.dto";
import styles from "./StudentSpaceSection.module.css";

export interface StudentSpaceSectionProps {
  readonly data: LandingPageResponseDto["studentAndLeader"]["student"];
  readonly previewCards: ReadonlyArray<TaskPreviewCardDto>;
}

export const StudentSpaceSection: React.FC<StudentSpaceSectionProps> = ({
  data,
  previewCards,
}) => {
  return (
    <section className={`section wrap ${styles.split}`}>
      <Doodle type="students" />
      <div>
        <div className="eyebrow">{data.eyebrow}</div>
        <h2>{data.heading}</h2>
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
      <TaskPreviewStack cards={previewCards} />
    </section>
  );
};
