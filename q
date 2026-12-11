[1mdiff --git a/README.md b/README.md[m
[1mindex 04cb6bf..f3b19fe 100644[m
[1m--- a/README.md[m
[1m+++ b/README.md[m
[36m@@ -131,6 +131,8 @@[m [mUse the direct Neon URL for this long-running Java service; HikariCP manages the[m
 [m
 The Vercel rewrite keeps browser requests same-origin, so session cookies and CSRF requests work through the proxy. The API health check is `/actuator/health/readiness`. For Vercel preview deployments, add their exact origins to `FRONTEND_ORIGIN` if those previews need API access.[m
 [m
[32m+[m[32mIf registration or login reports an invalid CSRF response, check the browser's Network panel for `GET /api/auth/csrf`. It must return `200` with a plain-text token, not the Vercel HTML page. Confirm `BACKEND_URL` is set for that Vercel environment to the backend origin without `/api`, and redeploy; also confirm the backend's `FRONTEND_ORIGIN` matches the site origin.[m
[32m+[m
 ## Kubernetes deployment[m
 [m
 The `k8s/` directory contains a ConfigMap, a single-replica Deployment, and an internal Service. Use a managed PostgreSQL database and a TLS-enabled Ingress for production; the app currently keeps HTTP session state in process memory, so do not scale it beyond one replica without adding shared session storage.[m
[1mdiff --git a/frontend/src/App.jsx b/frontend/src/App.jsx[m
[1mindex 0a058bb..645a724 100644[m
[1m--- a/frontend/src/App.jsx[m
[1m+++ b/frontend/src/App.jsx[m
[36m@@ -1,4 +1,5 @@[m
 import { useEffect, useState } from "react";[m
[32m+[m[32mimport { api } from "./api.js";[m
 [m
 /** Returns a fresh event form model so editors never share nested mutable state. */[m
 function createEmptyEvent() {[m
[36m@@ -32,37 +33,6 @@[m [mfunction createEmptyEvent() {[m
   };[m
 }[m
 [m
[31m-/** Sends an API request and surfaces backend errors as user-readable messages. */[m
[31m-async function api(path, options = {}) {[m
[31m-  const headers = { ...(options.body ? { "Content-Type": "application/json" } : {}), ...options.headers };[m
[31m-  if (["POST", "PUT", "DELETE"].includes(options.method)) {[m
[31m-    const token = await getCsrfToken();[m
[31m-    headers["X-XSRF-TOKEN"] = token;[m
[31m-  }[m
[31m-  const response = await fetch(`/api${path}`, {[m
[31m-    credentials: "include",[m
[31m-    ...options,[m
[31m-    headers,[m
[31m-  });[m
[31m-  if (!response.ok) {[m
[31m-    const body = await response.json().catch(() => ({}));[m
[31m-    throw new Error(body.error || Object.values(body)[0] || `Request failed (${response.status})`);[m
[31m-  }[m
[31m-  if (response.status === 204) return null;[m
[31m-  return response.json();[m
[31m-}[m
[31m-[m
[31m-let csrfToken;[m
[31m-/** Fetches the CSRF cookie token once for state-changing API requests. */[m
[31m-async function getCsrfToken() {[m
[31m-  if (!csrfToken) {[m
[31m-    const response = await fetch("/api/auth/csrf", { credentials: "include" });[m
[31m-    if (!response.ok) throw new Error("Could not start a secure session");[m
[31m-    csrfToken = await response.text();[m
[31m-  }[m
[31m-  return csrfToken;[m
[31m-}[m
[31m-[m
 function go(path) {[m
   window.location.assign(path);[m
 }[m
[1mdiff --git a/frontend/src/api.js b/frontend/src/api.js[m
[1mnew file mode 100644[m
[1mindex 0000000..ffecfe1[m
[1m--- /dev/null[m
[1m+++ b/frontend/src/api.js[m
[36m@@ -0,0 +1,39 @@[m
[32m+[m[32m/** Sends an API request and surfaces backend errors as user-readable messages. */[m
[32m+[m[32mexport async function api(path, options = {}) {[m
[32m+[m[32m  const headers = { ...(options.body ? { "Content-Type": "application/json" } : {}), ...options.headers };[m
[32m+[m[32m  if (["POST", "PUT", "DELETE"].includes(options.method)) {[m
[32m+[m[32m    headers["X-XSRF-TOKEN"] = await getCsrfToken();[m
[32m+[m[32m  }[m
[32m+[m[32m  const response = await fetch(`/api${path}`, {[m
[32m+[m[32m    credentials: "include",[m
[32m+[m[32m    ...options,[m
[32m+[m[32m    headers,[m
[32m+[m[32m  });[m
[32m+[m[32m  if (!response.ok) {[m
[32m+[m[32m    const body = await response.json().catch(() => ({}));[m
[32m+[m[32m    throw new Error(body.error || Object.values(body)[0] || `Request failed (${response.status})`);[m
[32m+[m[32m  }[m
[32m+[m[32m  if (response.status === 204) return null;[m
[32m+[m[32m  return response.json();[m
[32m+[m[32m}[m
[32m+[m
[32m+[m[32mlet csrfToken;[m
[32m+[m
[32m+[m[32m/** Fetches and validates the CSRF token used by state-changing API requests. */[m
[32m+[m[32masync function getCsrfToken() {[m
[32m+[m[32m  if (csrfToken) return csrfToken;[m
[32m+[m
[32m+[m[32m  const response = await fetch("/api/auth/csrf", { credentials: "include" });[m
[32m+[m[32m  const contentType = response.headers.get("content-type") || "";[m
[32m+[m[32m  if (!response.ok || !contentType.toLowerCase().includes("text/plain")) {[m
[32m+[m[32m    throw new Error("The API did not return a CSRF token. Check Vercel BACKEND_URL and the backend deployment.");[m
[32m+[m[32m  }[m
[32m+[m
[32m+[m[32m  const token = (await response.text()).trim();[m
[32m+[m[32m  if (!token || /[^\x21-\x7E]/.test(token)) {[m
[32m+[m[32m    throw new Error("The API did not return a valid CSRF token. Check Vercel BACKEND_URL and the backend deployment.");[m
[32m+[m[32m  }[m
[32m+[m
[32m+[m[32m  csrfToken = token;[m
[32m+[m[32m  return csrfToken;[m
[32m+[m[32m}[m
[1mdiff --git a/frontend/src/api.test.js b/frontend/src/api.test.js[m
[1mnew file mode 100644[m
[1mindex 0000000..ef10320[m
[1m--- /dev/null[m
[1m+++ b/frontend/src/api.test.js[m
[36m@@ -0,0 +1,65 @@[m
[32m+[m[32mimport { afterEach, describe, expect, it, vi } from "vitest";[m
[32m+[m
[32m+[m[32mafterEach(() => {[m
[32m+[m[32m  vi.unstubAllGlobals();[m
[32m+[m[32m});[m
[32m+[m
[32m+[m[32mdescribe("API requests", () => {[m
[32m+[m[32m  it("uses the CSRF token returned by the API for login and registration requests", async () => {[m
[32m+[m[32m    vi.resetModules();[m
[32m+[m[32m    const token = "csrf-token-123";[m
[32m+[m[32m    const fetchMock = vi.fn()[m
[32m+[m[32m      .mockResolvedValueOnce({[m
[32m+[m[32m        ok: true,[m
[32m+[m[32m        headers: { get: () => "text/plain;charset=UTF-8" },[m
[32m+[m[32m        text: async () => token,[m
[32m+[m[32m      })[m
[32m+[m[32m      .mockResolvedValue({[m
[32m+[m[32m        ok: true,[m
[32m+[m[32m        status: 200,[m
[32m+[m[32m        json: async () => ({ id: 1 }),[m
[32m+[m[32m      });[m
[32m+[m[32m    vi.stubGlobal("fetch", fetchMock);[m
[32m+[m[32m    const { api } = await import("./api.js");[m
[32m+[m
[32m+[m[32m    await api("/auth/register", { method: "POST", body: "{}" });[m
[32m+[m[32m    await api("/auth/login", { method: "POST", body: "{}" });[m
[32m+[m
[32m+[m[32m    expect(fetchMock).toHaveBeenCalledTimes(3);[m
[32m+[m[32m    expect(fetchMock.mock.calls[1][1].headers["X-XSRF-TOKEN"]).toBe(token);[m
[32m+[m[32m    expect(fetchMock.mock.calls[2][1].headers["X-XSRF-TOKEN"]).toBe(token);[m
[32m+[m[32m  });[m
[32m+[m
[32m+[m[32m  it.each([[m
[32m+[m[32m    ["registration", "/auth/register"],[m
[32m+[m[32m    ["login", "/auth/login"],[m
[32m+[m[32m  ])("rejects an HTML fallback before sending %s credentials", async (_, path) => {[m
[32m+[m[32m    vi.resetModules();[m
[32m+[m[32m    const fetchMock = vi.fn().mockResolvedValue({[m
[32m+[m[32m      ok: true,[m
[32m+[m[32m      headers: { get: () => "text/html; charset=utf-8" },[m
[32m+[m[32m      text: async () => "<!doctype html><html></html>",[m
[32m+[m[32m    });[m
[32m+[m[32m    vi.stubGlobal("fetch", fetchMock);[m
[32m+[m[32m    const { api } = await import("./api.js");[m
[32m+[m
[32m+[m[32m    await expect(api(path, { method: "POST", body: "{}" }))[m
[32m+[m[32m      .rejects.toThrow("Check Vercel BACKEND_URL and the backend deployment.");[m
[32m+[m[32m    expect(fetchMock).toHaveBeenCalledTimes(1);[m
[32m+[m[32m  });[m
[32m+[m
[32m+[m[32m  it("rejects non-ASCII CSRF values before they can become HTTP headers", async () => {[m
[32m+[m[32m    vi.resetModules();[m
[32m+[m[32m    const fetchMock = vi.fn().mockResolvedValue({[m
[32m+[m[32m      ok: true,[m
[32m+[m[32m      headers: { get: () => "text/plain;charset=UTF-8" },[m
[32m+[m[32m      text: async () => "invalid-token-☃",[m
[32m+[m[32m    });[m
[32m+[m[32m    vi.stubGlobal("fetch", fetchMock);[m
[32m+[m[32m    const { api } = await import("./api.js");[m
[32m+[m
[32m+[m[32m    await expect(api("/auth/login", { method: "POST", body: "{}" }))[m
[32m+[m[32m      .rejects.toThrow("The API did not return a valid CSRF token.");[m
[32m+[m[32m    expect(fetchMock).toHaveBeenCalledTimes(1);[m
[32m+[m[32m  });[m
[32m+[m[32m});[m
