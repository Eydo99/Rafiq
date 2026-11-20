import React from "react";
import { KhayamiyaCanvas } from "../../components/layout/KhayamiyaCanvas";
import { OuterLatticeFrame } from "../../components/layout/OuterLatticeFrame";
import { useLandingController } from "../../controllers/useLandingController";
import { ClosingCtaSection } from "./sections/ClosingCta";
import { FaqSection } from "./sections/Faq";
import { FooterSection } from "./sections/Footer";
import { HeroSection } from "./sections/Hero";
import { HowItWorksSection } from "./sections/HowItWorks";
import { LeaderBannerSection } from "./sections/LeaderBanner";
import { NavbarSection } from "./sections/Navbar";
import { StudentSpaceSection } from "./sections/StudentSpace";
import { ThreePillarsSection } from "./sections/ThreePillars";

export const LandingPage: React.FC = () => {
  const {
    model,
    isDark,
    isSwitchingTheme,
    toggleLocale,
    toggleTheme,
    scrollToSection,
  } = useLandingController();

  return (
    <OuterLatticeFrame isDark={isDark} isSwitching={isSwitchingTheme}>
      <KhayamiyaCanvas>
        <NavbarSection
          navLinks={model.navLinks}
          navActions={model.navActions}
          isDark={isDark}
          onToggleTheme={toggleTheme}
          onToggleLocale={toggleLocale}
          onNavigate={scrollToSection}
        />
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
        <FooterSection
          data={model.footer}
          onToggleLocale={toggleLocale}
          switchLanguageAriaLabel={model.navActions?.switchLanguageAriaLabel}
        />
      </KhayamiyaCanvas>
    </OuterLatticeFrame>
  );
};
