export type ArchColorVariant = "brick" | "teal" | "navy";

export interface NavLinkDto {
  readonly id: string;
  readonly label: string;
  readonly href: string;
  readonly isActive?: boolean;
}

export interface NavActionsDto {
  readonly loginLabel: string;
  readonly loginHref: string;
  readonly signupLabel: string;
  readonly signupHref: string;
  readonly toggleThemeAriaLabel: string;
  readonly switchLanguageAriaLabel: string;
}

export interface PillTagDto {
  readonly id: string;
  readonly label: string;
}

export interface TaskPreviewCardDto {
  readonly id: string;
  readonly title: string;
  readonly subtitle: string;
  readonly variant: "default" | "urgent-brick";
}

export interface PillarArchDto {
  readonly id: string;
  readonly iconType: "calendar" | "notebook" | "chat";
  readonly title: string;
  readonly description: string;
  readonly colorVariant: ArchColorVariant;
}

export interface WorkflowPairDto {
  readonly stepNumber: number;
  readonly painPointQuote: string;
  readonly solutionTitle: string;
  readonly solutionBody: string;
}

export interface FaqItemDto {
  readonly id: string;
  readonly question: string;
  readonly answer: string;
}

export interface FooterColumnDto {
  readonly id: string;
  readonly title: string;
  readonly links: ReadonlyArray<{
    readonly label: string;
    readonly href: string;
  }>;
}

export interface LandingPageResponseDto {
  readonly locale: "ar" | "en";
  readonly navLinks: ReadonlyArray<NavLinkDto>;
  readonly navActions?: NavActionsDto;
  readonly hero: {
    readonly eyebrow: string;
    readonly titleLine1: string;
    readonly titleHighlight: string;
    readonly description: string;
    readonly primaryCtaLabel: string;
    readonly primaryCtaHref: string;
    readonly helperNote: string;
    readonly offYourPlateLabel: string;
    readonly offYourPlateTags: ReadonlyArray<PillTagDto>;
    readonly archCaption: string;
  };
  readonly threePillars: {
    readonly eyebrow: string;
    readonly heading: string;
    readonly cards: ReadonlyArray<PillarArchDto>;
  };
  readonly studentAndLeader: {
    readonly sharedPreviewCards: ReadonlyArray<TaskPreviewCardDto>;
    readonly student: {
      readonly eyebrow: string;
      readonly heading: string;
      readonly bullets: ReadonlyArray<string>;
    };
    readonly leader: {
      readonly eyebrow: string;
      readonly heading: string;
      readonly description: string;
      readonly bullets: ReadonlyArray<string>;
    };
  };
  readonly howItWorks: {
    readonly eyebrow: string;
    readonly heading: string;
    readonly subheading: string;
    readonly steps: ReadonlyArray<WorkflowPairDto>;
    readonly bottomCalmNote: string;
  };
  readonly faq: {
    readonly eyebrow: string;
    readonly heading: string;
    readonly subheading: string;
    readonly items: ReadonlyArray<FaqItemDto>;
  };
  readonly closingCta: {
    readonly quote: string;
    readonly quoteAuthor: string;
    readonly heading: string;
    readonly buttonLabel: string;
    readonly buttonHref: string;
  };
  readonly footer: {
    readonly tagline: string;
    readonly copyright: string;
    readonly columns: ReadonlyArray<FooterColumnDto>;
  };
}
