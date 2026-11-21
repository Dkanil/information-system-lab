import React, { useEffect, useState } from "react";
import { authenticatedFetch } from "./auth.js";
import { ErrorMessage, Pager } from "./components.jsx";

export default function Users() {
  const [offset, setOffset] = useState(0);
  const [limit, setLimit] = useState(20);
  const [users, setUsers] = useState([]);
  const [busy, setBusy] = useState(true);
  const [error, setError] = useState(null);
  const [reload, setReload] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    setBusy(true);
    authenticatedFetch(`/api/admin/users?offset=${offset}&limit=${limit + 1}`, { signal: controller.signal })
      .then(async (response) => {
        const data = await response.json();
        if (!response.ok) throw new Error(data.message || `Request failed (${response.status})`);
        if (!controller.signal.aborted) { setUsers(data); setError(null); }
      }).catch((error) => { if (!controller.signal.aborted) setError(error); })
      .finally(() => { if (!controller.signal.aborted) setBusy(false); });
    return () => controller.abort();
  }, [offset, limit, reload]);
  return <section>
    <div className="page-heading"><h1>Users</h1></div>
    <div className="panel">
      <ErrorMessage error={error} />
      {error && <button disabled={busy} onClick={() => setReload((value) => value + 1)}>Retry</button>}
      {!error && <table><thead><tr><th>ID</th><th>Username</th><th>Role</th></tr></thead>
        <tbody>{users.slice(0, limit).map((user) => <tr key={user.id}>
          <td>{user.id}</td><td>{user.username}</td><td>{user.role}</td>
        </tr>)}</tbody></table>}
      <Pager offset={offset} limit={limit} hasNext={users.length > limit} disabled={busy || !!error}
        onOffset={setOffset} onLimit={(value) => { setLimit(value); setOffset(0); }} />
    </div>
  </section>;
}
