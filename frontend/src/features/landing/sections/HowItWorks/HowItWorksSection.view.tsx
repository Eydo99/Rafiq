import React from "react";
import { Doodle } from "../../../../components/layout/StitchedDivider";
import { LandingPageResponseDto } from "../../../../models/interfaces/landing.dto";
import styles from "./HowItWorksSection.module.css";

export interface HowItWorksSectionProps {
  readonly data: LandingPageResponseDto["howItWorks"];
}

export const HowItWorksSection: React.FC<HowItWorksSectionProps> = ({
  data,
}) => {
  return (
    <section id="works" className={`section ${styles.stepsSection}`}>
      <Doodle type="works" />
      <div className="wrap">
        <div className="section-head">
          <div className="eyebrow">{data.eyebrow}</div>
          <h2>{data.heading}</h2>
          <p className="lead">{data.subheading}</p>
        </div>

        <div className={styles.storyPath}>
          {data.steps.map((step) => (
            <article className={styles.storyRow} key={step.stepNumber}>
              <div className={styles.chatStack}>
                <div />
                <div />
                <blockquote>{step.painPointQuote}</blockquote>
              </div>
              <div className={styles.rafiqCard}>
                <b>{step.stepNumber}</b>
                <h3>{step.solutionTitle}</h3>
                <p>{step.solutionBody}</p>
              </div>
            </article>
          ))}
        </div>

        <div className={styles.howEnding}>
          <picture>
            <img
              className={styles.markLight}
              src="/brand/rafiq-mark-light-flat.svg"
              alt=""
            />
            <img
              className={styles.markDark}
              src="/brand/rafiq-mark-dark.svg"
              alt=""
            />
          </picture>
          <p>{data.bottomCalmNote}</p>
        </div>
      </div>
    </section>
  );
};
