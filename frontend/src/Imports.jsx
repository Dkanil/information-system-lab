import React, { useEffect, useState } from "react";
import { authenticatedFetch } from "./auth.js";
import { ErrorMessage, Pager } from "./components.jsx";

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
  const [downloading, setDownloading] = useState(false);
  const [templateError, setTemplateError] = useState(null);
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

  async function downloadTemplate() {
    setDownloading(true);
    setTemplateError(null);
    try {
      const response = await authenticatedFetch("/api/imports/template");
      if (!response.ok) throw new Error(`Template download failed (${response.status})`);
      if (response.headers.get("content-type")?.split(";")[0] !== "text/csv") {
        throw new Error("Server did not return a CSV template");
      }
      const url = URL.createObjectURL(await response.blob());
      const link = document.createElement("a");
      link.href = url;
      link.download = "routes-template.csv";
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (error) {
      setTemplateError(error);
    } finally {
      setDownloading(false);
    }
  }

  async function upload(event) {
    event.preventDefault();
    const form = event.currentTarget;
    setUploading(true);
    setUploadError(null);
    setResult(null);
    try {
      const data = await request(`/api/imports?mode=${encodeURIComponent(form.elements.mode.value)}`, {
        method: "POST", headers: { "Content-Type": "text/csv" }, body: form.elements.file.files[0],
      });
      setResult(data);
      form.elements.file.value = "";
    } catch (error) { setUploadError(error); }
    finally { setUploading(false); setOffset(0); setReload((n) => n + 1); }
  }

  return <section>
    <div className="page-heading"><h1>CSV import</h1></div>
    <form className="panel" onSubmit={upload}>
      <div className="toolbar">
        <label>Routes file (UTF-8 CSV, up to 5 MiB)
          <input name="file" type="file" accept=".csv,text/csv" required disabled={uploading} />
        </label>
        <button type="button" onClick={downloadTemplate} disabled={downloading}>
          {downloading ? "Downloading…" : "Download CSV template"}
        </button>
      </div>
      <ErrorMessage error={templateError} />
      <label>On an invalid record
        <select name="mode" defaultValue="ATOMIC" disabled={uploading}>
          <option value="ATOMIC">Roll back the entire file</option>
          <option value="SKIP_INVALID">Skip the invalid record</option>
        </select>
      </label>
      <p>For each related object (coordinates, from, and to), fill in either its ID or the fields required
        to create it. Leave the other columns for that object empty.</p>
      <p>To create coordinates, enter x and y. To create a location, enter x, y, and z.
        Location names and route distance are optional.</p>
      <button className="primary" disabled={uploading}>{uploading ? "Importing…" : "Import routes"}</button>
      <ErrorMessage error={uploadError} />
      {result && <div>
        <p role="status">Import #{result.id} added {result.addedCount} routes.
          {result.skippedCount > 0 && ` Skipped ${result.skippedCount} records.`}
        </p>
        {result.errors?.length > 0 && <ul>
          {result.errors.map(({ record, message }) => <li key={record}>Record {record} — {message}</li>)}
          {result.skippedCount > result.errors.length && <li>
            {result.skippedCount - result.errors.length} more invalid records
          </li>}
        </ul>}
      </div>}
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
