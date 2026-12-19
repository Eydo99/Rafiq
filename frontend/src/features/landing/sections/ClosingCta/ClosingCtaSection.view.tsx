import React from "react";
import { Doodle } from "../../../../components/layout/StitchedDivider";
import { Button } from "../../../../components/ui/Button";
import { sanitizeHref } from "../../../../config/security.util";
import { LandingPageResponseDto } from "../../../../models/interfaces/landing.dto";
import styles from "./ClosingCtaSection.module.css";

export interface ClosingCtaSectionProps {
  readonly data: LandingPageResponseDto["closingCta"];
  readonly onNavigate: (href: string) => void;
}

export const ClosingCtaSection: React.FC<ClosingCtaSectionProps> = ({
  data,
  onNavigate,
}) => {
  return (
    <section className={styles.closing}>
      <Doodle type="cta" />
      <picture className={styles.brandHorizontal}>
        <img
          className={styles.brandLight}
          src="/brand/rafiq-lockup-horizontal-light-flat.svg"
          alt="Rafiq"
        />
        <img
          className={styles.brandDark}
          src="/brand/rafiq-lockup-horizontal-dark-transparent.svg"
          alt="Rafiq"
        />
      </picture>
      <small>
        <i>{data.quote}</i>
      </small>
      <div className="eyebrow">{data.quoteAuthor}</div>
      <h2>{data.heading}</h2>
      <Button onClick={() => onNavigate(sanitizeHref(data.buttonHref))}>
        {data.buttonLabel}
      </Button>
    </section>
  );
};
