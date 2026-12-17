import type {
  ClassDetailDto,
  ClassesListResponseDto,
  PinClassResponseDto,
} from "../models/interfaces/classes.dto";
import { AuthSessionService } from "./AuthSessionService";
import { HttpClient, IHttpClient, IHttpWriter } from "./HttpClient";

export class ClassesApiService {
  constructor(
    private readonly http: IHttpClient = new HttpClient(),
    private readonly writer: IHttpWriter = new SessionClassWriter(),
  ) {}

  listClasses(): Promise<ClassesListResponseDto> {
    return this.http.get<ClassesListResponseDto>("/classes");
  }

  getClassDetail(courseId: string): Promise<ClassDetailDto> {
    return this.http.get<ClassDetailDto>(
      `/classes/${encodeURIComponent(courseId)}`,
    );
  }

  setPinned(courseId: string, pinned: boolean): Promise<PinClassResponseDto> {
    return this.writer.patch<PinClassResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/pin`,
      { pinned },
    );
  }
}

class SessionClassWriter extends HttpClient {
  private readonly auth = new AuthSessionService();

  override async patch<T>(path: string, body: object): Promise<T> {
    return super.patch<T>(path, body, await this.auth.csrfHeaders());
  }
}
