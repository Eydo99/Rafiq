import type { LandingControllerState } from "../../controllers/useLandingController";
import { ClosingCtaSection } from "./sections/ClosingCta";
import { FaqSection } from "./sections/Faq";
import { FooterSection } from "./sections/Footer";
import { HeroSection } from "./sections/Hero";
import { HowItWorksSection } from "./sections/HowItWorks";
import { LeaderBannerSection } from "./sections/LeaderBanner";
import { StudentSpaceSection } from "./sections/StudentSpace";
import { ThreePillarsSection } from "./sections/ThreePillars";

interface Props {
  readonly landing: Pick<
    LandingControllerState,
    "model" | "toggleLocale" | "scrollToSection"
  >;
}

export function LandingPage({ landing }: Props) {
  const { model, toggleLocale, scrollToSection } = landing;

  return (
    <>
      <main>
        <HeroSection data={model.hero} onNavigate={scrollToSection} />
        <ThreePillarsSection data={model.threePillars} />
        <StudentSpaceSection
          data={model.studentAndLeader.student}
          previewCards={model.studentAndLeader.sharedPreviewCards}
        />
        <LeaderBannerSection
          data={model.studentAndLeader.leader}
          previewCards={model.studentAndLeader.sharedPreviewCards}
        />
        <HowItWorksSection data={model.howItWorks} />
        <FaqSection data={model.faq} />
        <ClosingCtaSection
          data={model.closingCta}
          onNavigate={scrollToSection}
        />
      </main>
      <FooterSection
        data={model.footer}
        onToggleLocale={toggleLocale}
        switchLanguageAriaLabel={model.navActions?.switchLanguageAriaLabel}
      />
    </>
  );
}
