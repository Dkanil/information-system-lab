import React, { useEffect, useState } from "react";
import { api, query } from "./api.js";
import { Details, ErrorMessage, Modal } from "./components.jsx";

export function RelationPicker({
  kind,
  label,
  value,
  onChange,
  version,
  error,
}) {
  const [offset, setOffset] = useState(0);
  const [page, setPage] = useState({ items: [], hasNext: false });
  const [loadError, setLoadError] = useState(null);
  useEffect(() => {
    const abort = new AbortController();
    api(`/${kind}?${query({ offset, limit: 20 })}`, { signal: abort.signal })
      .then((data) => {
        setPage(data);
        setLoadError(null);
      })
      .catch((e) => {
        if (e.name !== "AbortError") setLoadError(e);
      });
    return () => abort.abort();
  }, [kind, offset, version]);
  return (
    <div className="field relation">
      <label>
        {label}
        <select
          required
          value={value}
          onChange={(e) => onChange(e.target.value)}
        >
          <option value="">Select an existing object</option>
          {value &&
            !page.items.some((item) => String(item.id) === String(value)) && (
              <option value={value}>Selected #{value}</option>
            )}
          {page.items.map((item) => (
            <option key={item.id} value={item.id}>
              #{item.id} {item.name ?? ""} (x: {item.x}, y: {item.y}
              {item.z !== undefined ? `, z: ${item.z}` : ""})
            </option>
          ))}
        </select>
      </label>
      {error && <small className="field-error">{error}</small>}
      <div className="relation-pages">
        <button
          type="button"
          disabled={!offset}
          onClick={() => setOffset(offset - 20)}
        >
          Previous options
        </button>
        <span>Page {offset / 20 + 1}</span>
        <button
          type="button"
          disabled={!page.hasNext}
          onClick={() => setOffset(offset + 20)}
        >
          Next options
        </button>
      </div>
      <ErrorMessage error={loadError} />
    </div>
  );
}

export default function Editor({
  kind,
  mode,
  id,
  version,
  onClose,
  onSaved,
  onMode,
}) {
  const [item, setItem] = useState(null);
  const [data, setData] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [initialVersion] = useState(version);
  useEffect(() => {
    if (mode === "create") return;
    const abort = new AbortController();
    api(`/${kind}/${id}`, { signal: abort.signal })
      .then((value) => {
        setItem(value);
        setData(
          kind === "routes"
            ? {
                ...value,
                coordinatesId: value.coordinates.id,
                fromId: value.from.id,
                toId: value.to.id,
              }
            : value,
        );
        setError(null);
      })
      .catch((e) => {
        if (e.name !== "AbortError") {
          setError(e);
          setItem(null);
        }
      });
    return () => abort.abort();
  }, [kind, id, mode, mode === "view" ? version : 0]);
  const title = `${{ create: "Create", edit: "Edit", view: "View", delete: "Delete" }[mode]} ${kind === "routes" ? "route" : kind === "locations" ? "location" : "coordinates"}${id ? ` #${id}` : ""}`;
  const field = (name, label, type = "number", options = {}) => (
    <label className="field" key={name}>
      {label}
      <input
        name={name}
        type={type}
        step="any"
        required
        value={data[name] ?? ""}
        {...options}
        aria-invalid={!!error?.errors?.[name]}
        onChange={(e) => setData({ ...data, [name]: e.target.value })}
      />
      {error?.errors?.[name] && (
        <small className="field-error">{error.errors[name]}</small>
      )}
    </label>
  );
  async function submit(event) {
    event.preventDefault();
    setError(null);
    setBusy(true);
    try {
      if (mode === "delete") {
        await api(`/${kind}/${id}`, { method: "DELETE" });
      } else {
        const number = (name) => {
          const n = Number(data[name]);
          if (
            data[name] === undefined ||
            data[name] === "" ||
            !Number.isFinite(n)
          )
            throw new Error(`${name} must be a valid number`);
          return n;
        };
        const long = (name) => {
          const text = String(data[name] ?? "");
          if (
            !/^-?\d+$/.test(text) ||
            BigInt(text) < -9223372036854775808n ||
            BigInt(text) > 9223372036854775807n
          )
            throw new Error(`${name} must be a 64-bit integer`);
          return text;
        };
        let body;
        if (kind === "routes")
          body = {
            name: data.name,
            coordinatesId: long("coordinatesId"),
            fromId: long("fromId"),
            toId: long("toId"),
            distance:
              data.distance === "" || data.distance == null
                ? null
                : number("distance"),
            rating: number("rating"),
          };
        else if (kind === "locations")
          body = {
            x: long("x"),
            y: number("y"),
            z: long("z"),
            name: data.name === "" || data.name == null ? null : data.name,
          };
        else body = { x: number("x"), y: number("y") };
        await api(`/${kind}${mode === "edit" ? `/${id}` : ""}`, {
          method: mode === "edit" ? "PUT" : "POST",
          body: JSON.stringify(body),
        });
      }
      onSaved();
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal title={title} onClose={onClose}>
      <ErrorMessage error={error} />
      {mode !== "create" && !item ? (
        <p>{error ? "Object could not be loaded." : "Loading…"}</p>
      ) : mode === "view" ? (
        <>
          <Details kind={kind} item={item} />
          <footer>
            <button onClick={() => onMode("edit")}>Edit</button>
            <button className="danger" onClick={() => onMode("delete")}>
              Delete
            </button>
          </footer>
        </>
      ) : (
        <form onSubmit={submit}>
          {initialVersion !== version && mode === "edit" && (
            <p className="notice">
              Data changed while this dialog was open. Review the current object
              before saving if another user may have edited it.
            </p>
          )}
          {mode === "delete" ? (
            <>
              <p>
                Delete {kind === "routes" ? "route" : kind} #{id}?
              </p>
              {kind !== "routes" && (
                <p className="notice">
                  All routes using this object will also be deleted.
                </p>
              )}
            </>
          ) : (
            <div className="form-grid">
              {kind === "routes" ? (
                <>
                  {field("name", "Name", "text", { maxLength: 255 })}
                  {field("distance", "Distance (optional, > 1)", "number", {
                    required: false,
                    min: 1,
                  })}
                  {field("rating", "Rating (> 0)", "number", { min: 0 })}
                  <p className="hint">
                    Create reusable coordinates and locations from the menu
                    before creating a route.
                  </p>
                  {[
                    ["coordinatesId", "coordinates", "Coordinates"],
                    ["fromId", "locations", "From location"],
                    ["toId", "locations", "To location"],
                  ].map(([name, type, label]) => (
                    <RelationPicker
                      key={name}
                      kind={type}
                      label={label}
                      value={data[name] ?? ""}
                      onChange={(value) => setData({ ...data, [name]: value })}
                      version={version}
                      error={error?.errors?.[name]}
                    />
                  ))}
                </>
              ) : (
                <>
                  {field(
                    "x",
                    kind === "coordinates" ? "X (> -558)" : "X",
                    kind === "locations" ? "text" : "number",
                    kind === "locations"
                      ? { pattern: "-?[0-9]+", inputMode: "numeric" }
                      : { min: -558 },
                  )}
                  {field(
                    "y",
                    kind === "coordinates" ? "Y (> -844)" : "Y",
                    "number",
                    kind === "coordinates" ? { min: -844 } : {},
                  )}
                  {kind === "locations" && (
                    <>
                      {field("z", "Z", "text", {
                        pattern: "-?[0-9]+",
                        inputMode: "numeric",
                      })}
                      {field("name", "Name (optional)", "text", {
                        required: false,
                        maxLength: 255,
                      })}
                    </>
                  )}
                </>
              )}
            </div>
          )}
          <footer>
            <button type="button" onClick={onClose} disabled={busy}>
              Cancel
            </button>
            <button
              className={mode === "delete" ? "danger primary" : "primary"}
              disabled={busy}
            >
              {busy ? "Saving…" : mode === "delete" ? "Delete" : "Save"}
            </button>
          </footer>
        </form>
      )}
    </Modal>
  );
}
