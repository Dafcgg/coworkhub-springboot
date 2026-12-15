import { API_BASE_URL } from "./config.js";

const TOKEN_KEY = "coworkhub.jwt";
let token = localStorage.getItem(TOKEN_KEY);
let pendingRequests = 0;

export function getToken() {
  return token;
}

export function setToken(value) {
  token = value;
  localStorage.setItem(TOKEN_KEY, value);
}

export function clearToken() {
  token = null;
  localStorage.removeItem(TOKEN_KEY);
}

export class ApiError extends Error {
  constructor(message, code, status) {
    super(message);
    this.name = "ApiError";
    this.code = code;
    this.status = status;
  }
}

export async function api(path, options = {}) {
  pendingRequests += 1;
  window.dispatchEvent(new CustomEvent("coworkhub:loading", { detail: { pendingRequests } }));
  try {
    const headers = new Headers(options.headers || {});
    if (token) headers.set("Authorization", `Bearer ${token}`);
    if (options.body !== undefined) headers.set("Content-Type", "application/json");

    const response = await fetch(`${API_BASE_URL}${path}`, {
      ...options,
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
    if (response.status === 401) {
      clearToken();
      window.dispatchEvent(new CustomEvent("coworkhub:unauthorized"));
    }
    const text = response.status === 204 ? "" : await response.text();
    let data = null;
    if (text) {
      if (!response.headers.get("content-type")?.toLowerCase().includes("json")) {
        throw new ApiError(
          `El servidor devolvió una respuesta no JSON (HTTP ${response.status}).`,
          "NON_JSON_RESPONSE",
          response.status,
        );
      }
      try {
        data = JSON.parse(text);
      } catch {
        throw new ApiError(
          `El servidor devolvió JSON inválido (HTTP ${response.status}).`,
          "INVALID_RESPONSE",
          response.status,
        );
      }
    }
    if (!response.ok) {
      throw new ApiError(data?.error || response.statusText, data?.codigo || "HTTP_ERROR", response.status);
    }
    return data;
  } finally {
    pendingRequests -= 1;
    window.dispatchEvent(new CustomEvent("coworkhub:loading", { detail: { pendingRequests } }));
  }
}
