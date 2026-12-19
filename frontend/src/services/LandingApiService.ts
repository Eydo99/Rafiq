import { ENV_CONFIG, SupportedLocale } from "../config/env.config";
import { LandingPageResponseDto } from "../models/interfaces/landing.dto";
import { LANDING_CONTENT_BY_LOCALE } from "../models/landing.data";
import {
  LandingDomainModel,
  LandingPageModel,
} from "../models/LandingDomainModel";
import { HttpClient, IHttpClient } from "./HttpClient";

export class LandingApiService {
  private readonly httpClient: IHttpClient;
  private readonly useRemoteApi: boolean;

  constructor(
    httpClient?: IHttpClient,
    useRemoteApi: boolean = ENV_CONFIG.useRemoteLandingApi,
  ) {
    this.httpClient = httpClient ?? new HttpClient();
    this.useRemoteApi = Boolean(httpClient) || useRemoteApi;
  }

  public async fetchLandingPage(
    locale: SupportedLocale,
  ): Promise<LandingPageModel> {
    if (!this.useRemoteApi) {
      const localDto =
        LANDING_CONTENT_BY_LOCALE[locale] ?? LANDING_CONTENT_BY_LOCALE.en;
      return LandingDomainModel.fromApiDto(localDto);
    }

    const endpoint = `/public/landing?lang=${encodeURIComponent(locale)}`;
    const rawDto = await this.httpClient.get<LandingPageResponseDto>(endpoint);
    return LandingDomainModel.fromApiDto(rawDto);
  }
}
