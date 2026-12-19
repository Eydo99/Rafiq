import type { IHttpWriter } from "./HttpClient";

interface CacheEntry {
  readonly value: unknown;
  readonly expiresAt: number;
}

const DEFAULT_TTL_MS = 30_000;

export class ApiCache {
  private readonly entries = new Map<string, CacheEntry>();
  private readonly inFlight = new Map<string, Promise<unknown>>();
  private version = 0;

  constructor(private readonly defaultTtlMs: number = DEFAULT_TTL_MS) {}

  getOrLoad<T>(
    key: string,
    load: () => Promise<T>,
    ttlMs: number = this.defaultTtlMs,
  ): Promise<T> {
    const now = Date.now();
    const hit = this.entries.get(key);
    if (hit && hit.expiresAt > now) {
      return Promise.resolve(hit.value as T);
    }
    const pending = this.inFlight.get(key) as Promise<T> | undefined;
    if (pending) return pending;

    const versionAtStart = this.version;
    const promise = load().then(
      (value) => {
        this.inFlight.delete(key);
        if (this.version === versionAtStart) {
          this.entries.set(key, {
            value,
            expiresAt: Date.now() + ttlMs,
          });
        }
        return value;
      },
      (error: unknown) => {
        this.inFlight.delete(key);
        throw error;
      },
    );
    this.inFlight.set(key, promise);
    return promise;
  }

  invalidate(prefix?: string): void {
    this.version += 1;
    if (prefix === undefined) {
      this.entries.clear();
      this.inFlight.clear();
      return;
    }
    for (const key of Array.from(this.entries.keys())) {
      if (key.startsWith(prefix)) this.entries.delete(key);
    }
    for (const key of Array.from(this.inFlight.keys())) {
      if (key.startsWith(prefix)) this.inFlight.delete(key);
    }
  }

  clear(): void {
    this.invalidate();
  }
}

const registeredCaches = new Set<ApiCache>();

export function createApiCache(ttlMs?: number): ApiCache {
  const cache = new ApiCache(ttlMs);
  registeredCaches.add(cache);
  return cache;
}

export function invalidateAllApiCaches(): void {
  for (const cache of registeredCaches) cache.clear();
}

export function withCacheInvalidation(writer: IHttpWriter): IHttpWriter {
  return {
    post<T>(
      path: string,
      body: object,
      headers?: Record<string, string>,
    ): Promise<T> {
      return (
        headers === undefined
          ? writer.post<T>(path, body)
          : writer.post<T>(path, body, headers)
      ).then((result) => {
        invalidateAllApiCaches();
        return result;
      });
    },
    put<T>(
      path: string,
      body: object,
      headers?: Record<string, string>,
    ): Promise<T> {
      return (
        headers === undefined
          ? writer.put<T>(path, body)
          : writer.put<T>(path, body, headers)
      ).then((result) => {
        invalidateAllApiCaches();
        return result;
      });
    },
    patch<T>(
      path: string,
      body: object,
      headers?: Record<string, string>,
    ): Promise<T> {
      return (
        headers === undefined
          ? writer.patch<T>(path, body)
          : writer.patch<T>(path, body, headers)
      ).then((result) => {
        invalidateAllApiCaches();
        return result;
      });
    },
    delete<T>(path: string, headers?: Record<string, string>): Promise<T> {
      return (
        headers === undefined
          ? writer.delete<T>(path)
          : writer.delete<T>(path, headers)
      ).then((result) => {
        invalidateAllApiCaches();
        return result;
      });
    },
  };
}
