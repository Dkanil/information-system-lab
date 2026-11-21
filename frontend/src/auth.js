let accessToken = null;
let refreshPromise = null;
let sessionVersion = 0;

async function authRequest(path, body) {
  const response = await fetch(`/api/auth/${path}`, {
    method: "POST",
    credentials: "same-origin",
    headers: { "Content-Type": "application/json", "X-Requested-With": "RouteManager" },
    ...(body ? { body: JSON.stringify(body) } : {}),
  });
  if (response.status === 204) return null;
  const data = await response.json();
  if (!response.ok) {
    const error = new Error(data.message || `Request failed (${response.status})`);
    error.status = response.status;
    throw error;
  }
  return data;
}

export function restoreSession() {
  if (!refreshPromise) {
    const version = sessionVersion;
    refreshPromise = authRequest("refresh").then((data) => {
      if (version !== sessionVersion) throw new Error("Session changed");
      accessToken = data.accessToken;
      return data.user;
    }).catch((error) => {
      if (error.status === 401 && version === sessionVersion) {
        accessToken = null;
        window.dispatchEvent(new Event("session-expired"));
      }
      throw error;
    }).finally(() => { refreshPromise = null; });
  }
  return refreshPromise;
}

export async function signIn(mode, username, password) {
  const data = await authRequest(mode, { username, password });
  sessionVersion += 1;
  accessToken = data.accessToken;
  return data.user;
}

export async function signOut() {
  // Finish an in-flight rotation before revoking the current cookie.
  if (refreshPromise) await refreshPromise.catch(() => {});
  await authRequest("logout");
  sessionVersion += 1;
  accessToken = null;
}

export async function authenticatedFetch(url, options = {}) {
  const token = accessToken;
  const send = () => fetch(url, {
    ...options,
    headers: { ...options.headers, Authorization: `Bearer ${accessToken}` },
  });
  let response = await send();
  if (response.status === 401) {
    if (token === accessToken) await restoreSession();
    options.signal?.throwIfAborted();
    response = await send();
  }
  return response;
}

export async function subscribeToChanges(signal, onConnected, onChanged) {
  while (!signal.aborted) {
    const connection = new AbortController();
    const stop = () => connection.abort();
    signal.addEventListener("abort", stop, { once: true });
    // Reconnect with a fresh access token before a long-lived connection ages out.
    const timer = setTimeout(stop, 14 * 60 * 1000);
    try {
      const response = await authenticatedFetch("/api/events", { signal: connection.signal });
      if (!response.ok) throw new Error(`Live updates failed (${response.status})`);
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = "";
      try {
        while (!signal.aborted) {
          const { value, done } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });
          const events = buffer.split(/\r?\n\r?\n/);
          buffer = events.pop();
          for (const event of events) {
            const name = /^event:\s*(\S+)/m.exec(event)?.[1];
            if (name === "ready") { onConnected(true); onChanged(); }
            if (name === "changed") onChanged();
          }
        }
      } finally { await reader.cancel().catch(() => {}); }
    } catch {
      // Retry network failures and expired access tokens while the page is open.
    } finally {
      clearTimeout(timer);
      signal.removeEventListener("abort", stop);
      onConnected(false);
    }
    if (!signal.aborted) await new Promise((resolve) => {
      const finish = () => { clearTimeout(delay); signal.removeEventListener("abort", finish); resolve(); };
      const delay = setTimeout(finish, 3000);
      signal.addEventListener("abort", finish, { once: true });
    });
  }
}
