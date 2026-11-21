import React, { useEffect, useState } from "react";
import { authenticatedFetch } from "./auth.js";
import { ErrorMessage, Pager } from "./components.jsx";

const header = "name,coordinates.x,coordinates.y,from.x,from.y,from.z,from.name,to.x,to.y,to.z,to.name,distance,rating";

async function request(url, options) {
  const response = await authenticatedFetch(url, options);
  const data = await response.json();
  if (!response.ok) throw new Error(data.message || `Request failed (${response.status})`);
  return data;
}

export default function Imports() {
  const [offset, setOffset] = useState(0);
  const [limit, setLimit] = useState(20);
  const [reload, setReload] = useState(0);
  const [records, setRecords] = useState([]);
  const [loading, setLoading] = useState(true);
  const [historyError, setHistoryError] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState(null);
  const [result, setResult] = useState(null);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    request(`/api/imports?offset=${offset}&limit=${limit + 1}`, { signal: controller.signal })
      .then((rows) => {
        if (!controller.signal.aborted) { setRecords(rows); setHistoryError(null); }
      })
      .catch((error) => { if (!controller.signal.aborted) setHistoryError(error); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [offset, limit, reload]);

  async function upload(event) {
    event.preventDefault();
    const form = event.currentTarget;
    setUploading(true);
    setUploadError(null);
    setResult(null);
    try {
      const data = await request("/api/imports", {
        method: "POST", headers: { "Content-Type": "text/csv" }, body: form.elements.file.files[0],
      });
      setResult(data);
      form.reset();
    } catch (error) { setUploadError(error); }
    finally { setUploading(false); setOffset(0); setReload((n) => n + 1); }
  }

  return <section>
    <div className="page-heading"><h1>CSV import</h1></div>
    <form className="panel" onSubmit={upload}>
      <label>Routes file (UTF-8 CSV, up to 5 MiB)
        <input name="file" type="file" accept=".csv,text/csv" required disabled={uploading} />
      </label>
      <p>Use the header below. Each record includes both locations and the coordinates.
        Distance and location names may be empty.</p>
      <div className="table-scroll"><code>{header}</code></div>
      <button className="primary" disabled={uploading}>{uploading ? "Importing…" : "Import routes"}</button>
      <ErrorMessage error={uploadError} />
      {result && <p role="status">Import #{result.id} added {result.addedCount} routes.</p>}
    </form>
    <div className="panel">
      <div className="toolbar"><h2>Import history</h2>
        <button disabled={loading} onClick={() => setReload((n) => n + 1)}>Refresh</button></div>
      <ErrorMessage error={historyError} />
      {!historyError && <table><thead><tr><th>ID</th><th>Status</th><th>User</th><th>Routes added</th></tr></thead>
        <tbody>{records.slice(0, limit).map((row) => <tr key={row.id}>
          <td>{row.id}</td><td>{row.status}</td><td>{row.username}</td><td>{row.addedCount ?? "—"}</td>
        </tr>)}</tbody></table>}
      {!historyError && !loading && !records.length && <p>No imports yet.</p>}
      <Pager offset={offset} limit={limit} hasNext={records.length > limit} disabled={loading || !!historyError}
        onOffset={setOffset} onLimit={(n) => { setLimit(n); setOffset(0); }} />
    </div>
  </section>;
}
