/**
 * Thin, typed REST client for the Segara API.
 *
 * - Injects `Authorization: Bearer <token>` on every authenticated call.
 * - Sends/parses JSON unless a `FormData` body is supplied (CSV upload).
 * - On a 401 for a request that carried a token, clears the token and notifies
 *   the auth layer so the UI can redirect to the login screen.
 */

const TOKEN_KEY = "segara.token";

export function readToken(): string | null {
  try {
    return window.localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function writeToken(token: string | null): void {
  try {
    if (token === null) {
      window.localStorage.removeItem(TOKEN_KEY);
    } else {
      window.localStorage.setItem(TOKEN_KEY, token);
    }
  } catch {
    // Storage can be unavailable (private mode); the in-memory token still works.
  }
}

let unauthorizedHandler: (() => void) | null = null;

/** Registered by the auth provider; invoked once per 401 on a token request. */
export function setUnauthorizedHandler(handler: (() => void) | null): void {
  unauthorizedHandler = handler;
}

export class ApiError extends Error {
  readonly status: number;
  readonly path: string | null;

  constructor(status: number, message: string, path: string | null = null) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.path = path;
  }
}

export interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  /** JSON-serialized body. Ignored when `formData` is supplied. */
  body?: unknown;
  /** Multipart body, used for statement CSV import. */
  formData?: FormData;
  headers?: Record<string, string>;
  /** Set false for anonymous calls (login). Defaults to true. */
  auth?: boolean;
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers = new Headers(options.headers);
  headers.set("Accept", "application/json");

  const token = readToken();
  if (options.auth !== false && token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  let body: BodyInit | undefined;
  if (options.formData) {
    body = options.formData;
  } else if (options.body !== undefined) {
    headers.set("Content-Type", "application/json");
    body = JSON.stringify(options.body);
  }

  let response: Response;
  try {
    response = await fetch(path, {
      method: options.method ?? (body === undefined ? "GET" : "POST"),
      headers,
      body,
    });
  } catch {
    throw new ApiError(0, "Cannot reach the Segara API. Is the backend running on port 8080?");
  }

  const text = await response.text();
  let payload: unknown;
  if (text.length > 0) {
    try {
      payload = JSON.parse(text) as unknown;
    } catch {
      payload = text;
    }
  }

  if (!response.ok) {
    const message =
      extractMessage(payload) ?? (response.statusText || `Request failed (${response.status})`);

    if (response.status === 401 && token) {
      writeToken(null);
      unauthorizedHandler?.();
    }

    throw new ApiError(response.status, message, extractPath(payload));
  }

  return payload as T;
}

function extractMessage(payload: unknown): string | null {
  if (payload && typeof payload === "object" && "message" in payload) {
    const message = (payload as { message?: unknown }).message;
    if (typeof message === "string" && message.length > 0) {
      return message;
    }
  }
  return null;
}

function extractPath(payload: unknown): string | null {
  if (payload && typeof payload === "object" && "path" in payload) {
    const path = (payload as { path?: unknown }).path;
    return typeof path === "string" ? path : null;
  }
  return null;
}
