import React from "react";
import { Doodle } from "../../../../components/layout/StitchedDivider";
import { LandingPageResponseDto } from "../../../../models/interfaces/landing.dto";
import { useFaqSectionController } from "./FaqSection.controller";
import styles from "./FaqSection.module.css";

export interface FaqSectionProps {
  readonly data: LandingPageResponseDto["faq"];
}

export const FaqSection: React.FC<FaqSectionProps> = ({ data }) => {
  const { headingLines } = useFaqSectionController(data.heading);

  return (
    <section id="faq" className={`section wrap ${styles.faq}`}>
      <div>
        <div className="eyebrow">{data.eyebrow}</div>
        <h2>
          {headingLines.map((line, index) => (
            <React.Fragment key={line}>
              {line}
              {index < headingLines.length - 1 && <br />}
            </React.Fragment>
          ))}
        </h2>
        <p>{data.subheading}</p>
      </div>
      <Doodle type="faq" />
      <div className={styles.accordions}>
        {data.items.map((item, index) => (
          <details
            key={item.id}
            className={styles.accordionItem}
            open={index === 0}
          >
            <summary className={styles.summary}>
              {item.question}
              <span>+</span>
            </summary>
            <p>{item.answer}</p>
          </details>
        ))}
      </div>
    </section>
  );
};
