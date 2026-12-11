/**
 * Sends an API request with session cookies and CSRF protection when needed.
 * Errors are raised for the calling screen to display; successful 204 responses return null.
 */
export async function api(path, options = {}) {
  const headers = { ...(options.body ? { "Content-Type": "application/json" } : {}), ...options.headers };
  if (["POST", "PUT", "DELETE"].includes(options.method)) {
    headers["X-XSRF-TOKEN"] = await getCsrfToken();
  }
  const response = await fetch(`/api${path}`, {
    credentials: "include",
    ...options,
    headers,
  });
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    throw new Error(body.error || Object.values(body)[0] || `Request failed (${response.status})`);
  }
  if (response.status === 204) return null;
  return response.json();
}

let csrfToken;

/**
 * Fetches and validates the CSRF token used by state-changing API requests.
 * A bad response is rejected before its body can be placed in an HTTP header.
 */
async function getCsrfToken() {
  if (csrfToken) return csrfToken;

  const response = await fetch("/api/auth/csrf", { credentials: "include" });
  const contentType = response.headers.get("content-type") || "";
  if (!response.ok || !contentType.toLowerCase().includes("text/plain")) {
    throw new Error("Could not get a CSRF token from the API. Locally, start the backend in backend/ with mvn spring-boot:run; on Render, check that the service is running.");
  }

  const token = (await response.text()).trim();
  if (!token || /[^\x21-\x7E]/.test(token)) {
    throw new Error("The API returned an invalid CSRF token. Locally, start the backend in backend/ with mvn spring-boot:run; on Render, check that the service is running.");
  }

  csrfToken = token;
  return csrfToken;
}
