import { SupportedLocale } from "../config/env.config";
import { LandingPageResponseDto } from "../models/interfaces/landing.dto";
import {
  LandingDomainModel,
  LandingPageModel,
} from "../models/LandingDomainModel";
import { HttpClient, IHttpClient } from "./HttpClient";

export class LandingApiService {
  private readonly httpClient: IHttpClient;

  constructor(httpClient: IHttpClient = new HttpClient()) {
    this.httpClient = httpClient;
  }

  public async fetchLandingPage(
    locale: SupportedLocale,
  ): Promise<LandingPageModel> {
    const endpoint = `/public/landing?lang=${encodeURIComponent(locale)}`;
    const rawDto = await this.httpClient.get<LandingPageResponseDto>(endpoint);
    return LandingDomainModel.fromApiDto(rawDto);
  }
}
