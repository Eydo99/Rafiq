import { ENV_CONFIG } from "../config/env.config";

export class ApiNetworkError extends Error {
  public readonly statusCode: number;
  public readonly endpoint: string;
  public readonly responseBody: unknown;

  constructor(
    message: string,
    statusCode: number,
    endpoint: string,
    responseBody?: unknown,
  ) {
    super(message);
    this.name = "ApiNetworkError";
    this.statusCode = statusCode;
    this.endpoint = endpoint;
    this.responseBody = responseBody;
    Object.setPrototypeOf(this, ApiNetworkError.prototype);
  }
}

export interface IHttpClient {
  get<TResponse>(
    path: string,
    headers?: Record<string, string>,
  ): Promise<TResponse>;
}

export interface IHttpWriter {
  post<TResponse>(
    path: string,
    body: object,
    headers?: Record<string, string>,
  ): Promise<TResponse>;
  put<TResponse>(
    path: string,
    body: object,
    headers?: Record<string, string>,
  ): Promise<TResponse>;
  patch<TResponse>(
    path: string,
    body: object,
    headers?: Record<string, string>,
  ): Promise<TResponse>;
  delete<TResponse>(
    path: string,
    headers?: Record<string, string>,
  ): Promise<TResponse>;
}

export class HttpClient implements IHttpClient, IHttpWriter {
  private readonly baseUrl: string;
  private readonly timeoutMs: number;

  constructor(
    baseUrl: string = ENV_CONFIG.apiBaseUrl,
    timeoutMs: number = ENV_CONFIG.requestTimeoutMs,
  ) {
    this.baseUrl = baseUrl.replace(/\/+$/, "");
    this.timeoutMs = timeoutMs;
  }

  public get<TResponse>(
    path: string,
    customHeaders: Record<string, string> = {},
  ): Promise<TResponse> {
    return this.request<TResponse>("GET", path, customHeaders);
  }

  public post<TResponse>(
    path: string,
    body: object,
    headers: Record<string, string> = {},
  ): Promise<TResponse> {
    return this.request<TResponse>("POST", path, headers, body);
  }

  public put<TResponse>(
    path: string,
    body: object,
    headers: Record<string, string> = {},
  ): Promise<TResponse> {
    return this.request<TResponse>("PUT", path, headers, body);
  }

  public patch<TResponse>(
    path: string,
    body: object,
    headers: Record<string, string> = {},
  ): Promise<TResponse> {
    return this.request<TResponse>("PATCH", path, headers, body);
  }

  public delete<TResponse>(
    path: string,
    headers: Record<string, string> = {},
  ): Promise<TResponse> {
    return this.request<TResponse>("DELETE", path, headers);
  }

  private async request<TResponse>(
    method: "GET" | "POST" | "PUT" | "PATCH" | "DELETE",
    path: string,
    customHeaders: Record<string, string>,
    body?: object,
  ): Promise<TResponse> {
    const normalizedPath = path.startsWith("/") ? path : `/${path}`;
    const url = `${this.baseUrl}${normalizedPath}`;
    const abortController = new AbortController();
    const timeoutId = setTimeout(() => abortController.abort(), this.timeoutMs);

    try {
      const response = await fetch(url, {
        method,
        credentials: "include",
        body: body === undefined ? undefined : JSON.stringify(body),
        headers: {
          Accept: "application/json",
          ...(body === undefined ? {} : { "Content-Type": "application/json" }),
          ...customHeaders,
        },
        signal: abortController.signal,
      });

      if (!response.ok) {
        const responseBody = await response.json().catch(() => undefined);
        throw new ApiNetworkError(
          `HTTP request failed with status ${response.status}`,
          response.status,
          normalizedPath,
          responseBody,
        );
      }

      if (response.status === 204) return undefined as TResponse;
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
