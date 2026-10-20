import React, { useEffect, useState } from "react";
import { api, query } from "./api.js";
import { ErrorMessage, Modal, Pager, RouteTable } from "./components.jsx";
import { RelationPicker } from "./Editor.jsx";

const operations = {
  "by-name": "Find routes by name substring",
  "by-rating": "Find routes with a greater rating",
  extreme: "Find the shortest or longest route",
  between: "Find and sort routes between locations",
  delete: "Delete one route with an exact rating",
};
export default function Operations({ version, onAction, onChanged }) {
  const [operation, setOperation] = useState("by-name");
  const [values, setValues] = useState({
    substring: "",
    rating: "",
    fromId: "",
    toId: "",
    shortest: "true",
    sort: "ID",
  });
  const [request, setRequest] = useState(null);
  const [offset, setOffset] = useState(0);
  const [limit, setLimit] = useState(20);
  const [page, setPage] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [confirmation, setConfirmation] = useState(null);
  const [message, setMessage] = useState("");
  useEffect(() => {
    if (!request) {
      setBusy(false);
      return;
    }
    const abort = new AbortController();
    setBusy(true);
    setError(null);
    api(
      `/operations/${request.operation}?${query({ ...request.params, offset, limit })}`,
      { signal: abort.signal },
    )
      .then((result) => {
        const next =
          request.operation === "extreme"
            ? { items: result ? [result] : [], hasNext: false }
            : result;
        if (!next.items.length && offset > 0)
          setOffset(Math.max(0, offset - limit));
        else setPage(next);
      })
      .catch((e) => {
        if (e.name !== "AbortError") {
          setError(e);
          setPage(null);
        }
      })
      .finally(() => {
        if (!abort.signal.aborted) setBusy(false);
      });
    return () => abort.abort();
  }, [request, offset, limit, version]);
  const change = (name) => (event) =>
    setValues({ ...values, [name]: event.target.value });
  function run(event) {
    event.preventDefault();
    setError(null);
    setMessage("");
    if (operation === "delete") {
      setConfirmation(values.rating);
      return;
    }
    const params =
      operation === "by-name"
        ? { substring: values.substring }
        : operation === "by-rating"
          ? { rating: values.rating }
          : {
              fromId: values.fromId,
              toId: values.toId,
              ...(operation === "extreme"
                ? { shortest: values.shortest }
                : { sort: values.sort }),
            };
    setOffset(0);
    setRequest({ operation, params });
  }
  async function remove() {
    setBusy(true);
    setError(null);
    try {
      const id = await api(
        `/operations/by-rating?${query({ rating: confirmation })}`,
        { method: "DELETE" },
      );
      setMessage(`Route #${id} deleted.`);
      setConfirmation(null);
      onChanged();
    } catch (e) {
      setError(e);
      setConfirmation(null);
    } finally {
      setBusy(false);
    }
  }
  return (
    <section>
      <div className="page-heading">
        <div>
          <p className="eyebrow">DATABASE OPERATIONS</p>
          <h1>Special operations</h1>
          <p>Run the five operations required by the assignment.</p>
        </div>
      </div>
      <div className="panel">
        <form onSubmit={run}>
          <label className="field">
            Operation
            <select
              value={operation}
              onChange={(e) => {
                setOperation(e.target.value);
                setRequest(null);
                setPage(null);
                setError(null);
                setMessage("");
              }}
            >
              {Object.entries(operations).map(([key, label]) => (
                <option key={key} value={key}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <div className="form-grid">
            {operation === "by-name" && (
              <label className="field">
                Name contains
                <input
                  value={values.substring}
                  onChange={change("substring")}
                />
              </label>
            )}
            {["by-rating", "delete"].includes(operation) && (
              <label className="field">
                Rating
                <input
                  required
                  type="number"
                  step="any"
                  value={values.rating}
                  onChange={change("rating")}
                />
              </label>
            )}
            {["extreme", "between"].includes(operation) && (
              <>
                {["fromId", "toId"].map((name, i) => (
                  <RelationPicker
                    key={name}
                    kind="locations"
                    label={i === 0 ? "From location" : "To location"}
                    value={values[name]}
                    version={version}
                    onChange={(value) =>
                      setValues({ ...values, [name]: value })
                    }
                  />
                ))}
                {operation === "extreme" ? (
                  <label className="field">
                    Distance
                    <select
                      value={values.shortest}
                      onChange={change("shortest")}
                    >
                      <option value="true">Shortest</option>
                      <option value="false">Longest</option>
                    </select>
                  </label>
                ) : (
                  <label className="field">
                    Sort by
                    <select value={values.sort} onChange={change("sort")}>
                      {[
                        "ID",
                        "NAME",
                        "COORDINATES",
                        "CREATION_DATE",
                        "FROM",
                        "TO",
                        "DISTANCE",
                        "RATING",
                      ].map((field) => (
                        <option key={field}>{field}</option>
                      ))}
                    </select>
                  </label>
                )}
              </>
            )}
          </div>
          <button
            className={operation === "delete" ? "primary danger" : "primary"}
            disabled={busy}
          >
            {busy
              ? "Working…"
              : operation === "delete"
                ? "Delete one route…"
                : "Run operation"}
          </button>
        </form>
      </div>
      <ErrorMessage error={error} />
      {message && (
        <p className="success" role="status">
          {message}
        </p>
      )}
      {page && (
        <div className="panel results">
          <h2>Results</h2>
          <RouteTable items={page.items} onAction={onAction} />
          {request?.operation !== "extreme" && (
            <Pager
              offset={offset}
              limit={limit}
              hasNext={page.hasNext}
              disabled={busy}
              onOffset={setOffset}
              onLimit={(n) => {
                setLimit(n);
                setOffset(0);
              }}
            />
          )}
        </div>
      )}
      {confirmation !== null && (
        <Modal title="Delete one route" onClose={() => setConfirmation(null)}>
          <p>Delete one route with rating {confirmation}?</p>
          <footer>
            <button disabled={busy} onClick={() => setConfirmation(null)}>
              Cancel
            </button>
            <button className="primary danger" disabled={busy} onClick={remove}>
              Delete
            </button>
          </footer>
        </Modal>
      )}
    </section>
  );
}
