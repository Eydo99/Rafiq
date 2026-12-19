/// <reference types="jest" />
import { isExternalHref, sanitizeHref } from "../../config/security.util";
import { LandingPageResponseDto } from "../../models/interfaces/landing.dto";
import { ApiNetworkError, IHttpClient } from "../HttpClient";
import { LandingApiService } from "../LandingApiService";

const createMinimalTestDto = (ctaHref = "/signup"): LandingPageResponseDto => ({
  locale: "en",
  navLinks: [
    { id: "features", label: "Features", href: "#features", isActive: true },
  ],
  navActions: {
    loginLabel: "Log in",
    loginHref: "#about",
    signupLabel: "Sign up",
    signupHref: ctaHref,
    toggleThemeAriaLabel: "Toggle dark mode",
    switchLanguageAriaLabel: "Switch language",
  },
  hero: {
    eyebrow: "EYEBROW",
    titleLine1: "Title 1",
    titleHighlight: "Rafiq",
    description: "Description",
    primaryCtaLabel: "Start",
    primaryCtaHref: ctaHref,
    helperNote: "Note",
    offYourPlateLabel: "Off your plate:",
    offYourPlateTags: [],
    archCaption: "Caption",
  },
  threePillars: { eyebrow: "E", heading: "H", cards: [] },
  studentAndLeader: {
    sharedPreviewCards: [],
    student: { eyebrow: "S", heading: "SH", bullets: [] },
    leader: { eyebrow: "L", heading: "LH", description: "LD", bullets: [] },
  },
  howItWorks: {
    eyebrow: "H",
    heading: "HH",
    subheading: "HS",
    steps: [],
    bottomCalmNote: "N",
  },
  faq: { eyebrow: "F", heading: "FH", subheading: "FS", items: [] },
  closingCta: {
    quote: "Q",
    quoteAuthor: "A",
    heading: "CH",
    buttonLabel: "B",
    buttonHref: "/signup",
  },
  footer: {
    tagline: "T",
    copyright: "C",
    columns: [
      {
        id: "contact",
        title: "Contact",
        links: [{ label: "hello@rafiq.app", href: "mailto:hello@rafiq.app" }],
      },
    ],
  },
});

describe("LandingApiService & Security Sanitization Unit Tests", () => {
  let consoleLogSpy: jest.SpyInstance;
  let consoleErrorSpy: jest.SpyInstance;

  beforeEach(() => {
    consoleLogSpy = jest.spyOn(console, "log").mockImplementation(() => {});
    consoleErrorSpy = jest.spyOn(console, "error").mockImplementation(() => {});
  });

  afterEach(() => {
    expect(consoleLogSpy).not.toHaveBeenCalled();
    expect(consoleErrorSpy).not.toHaveBeenCalled();
    jest.restoreAllMocks();
  });

  it("calls Spring Boot GET /public/landing and sanitizes untrusted URLs", async () => {
    const mockHttpClient: IHttpClient = {
      get: jest
        .fn()
        // eslint-disable-next-line no-script-url
        .mockResolvedValue(createMinimalTestDto("javascript:alert(1)")),
    };

    const service = new LandingApiService(mockHttpClient);
    const model = await service.fetchLandingPage("en");

    expect(mockHttpClient.get).toHaveBeenCalledWith("/public/landing?lang=en");
    expect(model.hero.primaryCtaHref).toBe("#");
    expect(model.navActions?.signupHref).toBe("#");
    expect(model.footer.columns[0].links[0].href).toBe(
      "mailto:hello@rafiq.app",
    );
  });

  it("propagates ApiNetworkError when Spring Boot returns non-200 or is unreachable", async () => {
    const mockHttpClient: IHttpClient = {
      get: jest
        .fn()
        .mockRejectedValue(
          new ApiNetworkError("Service Unavailable", 503, "/public/landing"),
        ),
    };

    const service = new LandingApiService(mockHttpClient);

    await expect(service.fetchLandingPage("ar")).rejects.toThrow(
      ApiNetworkError,
    );
  });

  it("loads sanitized bilingual static dataset (EN and AR) when remote mode is disabled", async () => {
    const service = new LandingApiService();
    const enModel = await service.fetchLandingPage("en");
    const arModel = await service.fetchLandingPage("ar");

    expect(enModel.locale).toBe("en");
    expect(enModel.threePillars.cards).toHaveLength(3);
    expect(enModel.howItWorks.steps).toHaveLength(3);
    expect(enModel.faq.items).toHaveLength(6);

    expect(arModel.locale).toBe("ar");
    expect(arModel.threePillars.cards).toHaveLength(3);
    expect(arModel.howItWorks.steps).toHaveLength(3);
    expect(arModel.faq.items).toHaveLength(6);
  });

  it("rejects dangerous schemes and preserves safe anchors, mailto, and https links", () => {
    // eslint-disable-next-line no-script-url
    expect(sanitizeHref("javascript:void(0)")).toBe("#");
    expect(sanitizeHref("data:text/html,<script>alert(1)</script>")).toBe("#");
    expect(sanitizeHref("//evil.example.com")).toBe("#");
    expect(sanitizeHref("https://rafiq.app\u0000")).toBe("#");

    expect(sanitizeHref("#features")).toBe("#features");
    expect(sanitizeHref("/resources")).toBe("/resources");
    expect(sanitizeHref("mailto:hello@rafiq.app")).toBe(
      "mailto:hello@rafiq.app",
    );
    expect(sanitizeHref("https://rafiq.app")).toBe("https://rafiq.app");
    expect(isExternalHref("https://rafiq.app")).toBe(true);
    expect(isExternalHref("#features")).toBe(false);
  });
});
