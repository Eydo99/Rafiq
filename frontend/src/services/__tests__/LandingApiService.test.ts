/// <reference types="jest" />
import { ApiNetworkError, IHttpClient } from "../HttpClient";
import { LandingApiService } from "../LandingApiService";
import { LandingPageResponseDto } from "../../models/interfaces/landing.dto";

const createMinimalTestDto = (ctaHref = "/signup"): LandingPageResponseDto => ({
  locale: "en",
  navLinks: [],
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
  footer: { tagline: "T", copyright: "C", columns: [] },
});

describe("LandingApiService Unit Tests", () => {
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
        .mockResolvedValue(createMinimalTestDto("javascript:alert(1)")),
    };

    const service = new LandingApiService(mockHttpClient);
    const model = await service.fetchLandingPage("en");

    expect(mockHttpClient.get).toHaveBeenCalledWith("/public/landing?lang=en");
    expect(model.hero.primaryCtaHref).toBe("#");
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
});
