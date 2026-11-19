import { ENV_CONFIG } from "../config/env.config";

export class ApiNetworkError extends Error {
  public readonly statusCode: number;
  public readonly endpoint: string;

  constructor(message: string, statusCode: number, endpoint: string) {
    super(message);
    this.name = "ApiNetworkError";
    this.statusCode = statusCode;
    this.endpoint = endpoint;
    Object.setPrototypeOf(this, ApiNetworkError.prototype);
  }
}

export interface IHttpClient {
  get<TResponse>(
    path: string,
    headers?: Record<string, string>,
  ): Promise<TResponse>;
}

export class HttpClient implements IHttpClient {
  private readonly baseUrl: string;
  private readonly timeoutMs: number;

  constructor(
    baseUrl: string = ENV_CONFIG.apiBaseUrl,
    timeoutMs: number = ENV_CONFIG.requestTimeoutMs,
  ) {
    this.baseUrl = baseUrl.replace(/\/+$/, "");
    this.timeoutMs = timeoutMs;
  }

  public async get<TResponse>(
    path: string,
    customHeaders: Record<string, string> = {},
  ): Promise<TResponse> {
    const normalizedPath = path.startsWith("/") ? path : `/${path}`;
    const url = `${this.baseUrl}${normalizedPath}`;
    const abortController = new AbortController();
    const timeoutId = setTimeout(() => abortController.abort(), this.timeoutMs);

    try {
      const response = await fetch(url, {
        method: "GET",
        headers: {
          Accept: "application/json",
          "Content-Type": "application/json",
          ...customHeaders,
        },
        signal: abortController.signal,
      });

      if (!response.ok) {
        throw new ApiNetworkError(
          `HTTP request failed with status ${response.status}`,
          response.status,
          normalizedPath,
        );
      }

      return (await response.json()) as TResponse;
    } catch (error: unknown) {
      if (error instanceof ApiNetworkError) {
        throw error;
      }
      if (error instanceof DOMException && error.name === "AbortError") {
        throw new ApiNetworkError("Request timed out", 408, normalizedPath);
      }
      throw new ApiNetworkError(
        "Network connection unavailable",
        0,
        normalizedPath,
      );
    } finally {
      clearTimeout(timeoutId);
    }
  }
}
