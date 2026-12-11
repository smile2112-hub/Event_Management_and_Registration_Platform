import { afterEach, describe, expect, it, vi } from "vitest";

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("API requests", () => {
  it("uses the CSRF token returned by the API for login and registration requests", async () => {
    vi.resetModules();
    const token = "csrf-token-123";
    const fetchMock = vi.fn()
      .mockResolvedValueOnce({
        ok: true,
        headers: { get: () => "text/plain;charset=UTF-8" },
        text: async () => token,
      })
      .mockResolvedValue({
        ok: true,
        status: 200,
        json: async () => ({ id: 1 }),
      });
    vi.stubGlobal("fetch", fetchMock);
    const { api } = await import("./api.js");

    await api("/auth/register", { method: "POST", body: "{}" });
    await api("/auth/login", { method: "POST", body: "{}" });

    expect(fetchMock).toHaveBeenCalledTimes(3);
    expect(fetchMock.mock.calls[1][1].headers["X-XSRF-TOKEN"]).toBe(token);
    expect(fetchMock.mock.calls[2][1].headers["X-XSRF-TOKEN"]).toBe(token);
  });

  it.each([
    ["registration", "/auth/register"],
    ["login", "/auth/login"],
  ])("rejects an HTML fallback before sending %s credentials", async (_, path) => {
    vi.resetModules();
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      headers: { get: () => "text/html; charset=utf-8" },
      text: async () => "<!doctype html><html></html>",
    });
    vi.stubGlobal("fetch", fetchMock);
    const { api } = await import("./api.js");

    await expect(api(path, { method: "POST", body: "{}" }))
      .rejects.toThrow("Locally, start the backend in backend/ with mvn spring-boot:run; on Render, check that the service is running.");
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it("rejects non-ASCII CSRF values before they can become HTTP headers", async () => {
    vi.resetModules();
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      headers: { get: () => "text/plain;charset=UTF-8" },
      text: async () => "invalid-token-☃",
    });
    vi.stubGlobal("fetch", fetchMock);
    const { api } = await import("./api.js");

    await expect(api("/auth/login", { method: "POST", body: "{}" }))
      .rejects.toThrow("The API returned an invalid CSRF token.");
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});
