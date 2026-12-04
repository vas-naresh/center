const KEY = "dvm-center-token";

export function token() {
  return localStorage.getItem(KEY) || "";
}

export function saveToken(value) {
  if (value) localStorage.setItem(KEY, value);
  else localStorage.removeItem(KEY);
}

export async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  if (options.body && !(options.body instanceof FormData) && !headers["Content-Type"]) headers["Content-Type"] = "application/json";
  const current = token();
  if (current) headers.Authorization = "Bearer " + current;
  const response = await fetch(path, { ...options, headers });
  const text = await response.text();
  let data = null;
  if (text) {
    try { data = JSON.parse(text); } catch (error) { data = { error: text }; }
  }
  if (response.status === 401 && path !== "/api/auth/login") {
    saveToken("");
    if (location.pathname !== "/login") location.assign("/login");
  }
  if (!response.ok) {
    const message = (data && (data.error || data.message)) || "Request failed";
    throw new Error(message);
  }
  return data;
}
