import React, { useEffect, useState } from "react";
import { api, query } from "./api.js";
import { Actions, ErrorMessage, Pager, RouteTable } from "./components.jsx";
import Editor from "./Editor.jsx";
import Operations from "./Operations.jsx";

const sections = {
  routes: "Routes",
  coordinates: "Coordinates",
  locations: "Locations",
  operations: "Special operations",
};
const currentSection = () =>
  Object.hasOwn(sections, location.hash.slice(2))
    ? location.hash.slice(2)
    : "routes";

function ObjectList({ kind, version, onAction }) {
  const [offset, setOffset] = useState(0);
  const [limit, setLimit] = useState(20);
  const [filter, setFilter] = useState({
    name: "",
    fromName: "",
    toName: "",
    sort: "ID",
    descending: "false",
  });
  const [page, setPage] = useState({ items: [], hasNext: false });
  const [busy, setBusy] = useState(true);
  const [error, setError] = useState(null);
  const [lookup, setLookup] = useState("");
  useEffect(() => {
    const abort = new AbortController();
    setBusy(true);
    let path = `/${kind}`;
    let params = { offset, limit };
    if (
      kind === "routes" &&
      (filter.name || filter.fromName || filter.toName ||
        filter.sort !== "ID" || filter.descending === "true")
    ) {
      path += "/search";
      params = { ...params, ...filter };
    } else if (kind === "locations") {
      params.descending = filter.descending;
      if (filter.name) {
        path += "/by-name";
        params.substring = filter.name;
      }
    }
    api(`${path}?${query(params)}`, { signal: abort.signal })
      .then((data) => {
        if (!data.items.length && offset > 0)
          setOffset(Math.max(0, offset - limit));
        else setPage(data);
        setError(null);
      })
      .catch((e) => {
        if (e.name !== "AbortError") setError(e);
      })
      .finally(() => {
        if (!abort.signal.aborted) setBusy(false);
      });
    return () => abort.abort();
  }, [kind, offset, limit, filter, version]);
  const updateFilter = (name, value) => {
    setFilter({ ...filter, [name]: value });
    setOffset(0);
  };
  return (
    <section>
      <div className="page-heading">
        <div>
          <p className="eyebrow">ROUTE MANAGER</p>
          <h1>{sections[kind]}</h1>
          <p>
            {kind === "routes"
              ? "Browse routes and manage their related objects."
              : "Reusable objects shared by routes."}
          </p>
        </div>
        <button className="primary" onClick={() => onAction(kind, "create")}>
          + Create{" "}
          {kind === "routes"
            ? "route"
            : kind === "locations"
              ? "location"
              : "coordinates"}
        </button>
      </div>
      <div className="panel">
        <div className="toolbar">
          <form
            className="lookup"
            onSubmit={(e) => {
              e.preventDefault();
              onAction(kind, "view", lookup);
            }}
          >
            <label className="sr-only" htmlFor="lookup-id">
              Object ID
            </label>
            <input
              id="lookup-id"
              placeholder="Find by ID"
              required
              pattern="[0-9]+"
              value={lookup}
              onChange={(e) => setLookup(e.target.value)}
            />
            <button>Open</button>
          </form>
          <span className="muted" role="status">
            {busy ? "Loading…" : `${page.items.length} objects on this page`}
          </span>
        </div>
        {kind !== "coordinates" && (
          <div className="filters">
            <label>
              Name contains
              <input
                value={filter.name}
                onChange={(e) => updateFilter("name", e.target.value)}
                placeholder="Any substring"
              />
            </label>
            {kind === "routes" && (
              <>
                <label>
                  From name contains
                  <input
                    value={filter.fromName}
                    onChange={(e) => updateFilter("fromName", e.target.value)}
                  />
                </label>
                <label>
                  To name contains
                  <input
                    value={filter.toName}
                    onChange={(e) => updateFilter("toName", e.target.value)}
                  />
                </label>
                <label>
                  Sort by
                  <select
                    value={filter.sort}
                    onChange={(e) => updateFilter("sort", e.target.value)}
                  >
                    <option value="ID">ID</option>
                    <option value="NAME">Name</option>
                    <option value="FROM_NAME">From name</option>
                    <option value="TO_NAME">To name</option>
                  </select>
                </label>
              </>
            )}
            <label>
              {kind === "locations" ? "Name order" : "Order"}
              <select
                value={filter.descending}
                onChange={(e) => updateFilter("descending", e.target.value)}
              >
                <option value="false">Ascending</option>
                <option value="true">Descending</option>
              </select>
            </label>
          </div>
        )}
        <ErrorMessage error={error} />
        {kind === "routes" ? (
          <RouteTable items={page.items} onAction={onAction} />
        ) : (
          <div className="table-scroll">
            <table>
              <thead>
                <tr>
                  {[
                    "ID",
                    "X",
                    "Y",
                    ...(kind === "locations" ? ["Z", "Name"] : []),
                    "Actions",
                  ].map((h) => (
                    <th key={h}>{h}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {page.items.map((item) => (
                  <tr key={item.id}>
                    <td>#{item.id}</td>
                    <td>{item.x}</td>
                    <td>{item.y}</td>
                    {kind === "locations" && (
                      <>
                        <td>{item.z}</td>
                        <td>{item.name ?? "—"}</td>
                      </>
                    )}
                    <td>
                      <Actions
                        onAction={(mode) => onAction(kind, mode, item.id)}
                      />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!page.items.length && (
              <div className="empty">
                No objects found. Create one to get started.
              </div>
            )}
          </div>
        )}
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
      </div>
    </section>
  );
}

export default function App() {
  const [section, setSection] = useState(currentSection);
  const [version, setVersion] = useState(0);
  const [connected, setConnected] = useState(false);
  const [editor, setEditor] = useState(null);
  const changed = () => setVersion((v) => v + 1);
  useEffect(() => {
    const navigate = () => {
      setSection(currentSection());
      setEditor(null);
    };
    window.addEventListener("hashchange", navigate);
    const events = new EventSource("/api/events");
    events.addEventListener("ready", () => {
      setConnected(true);
      changed();
    });
    events.addEventListener("changed", changed);
    events.onerror = () => setConnected(false);
    return () => {
      window.removeEventListener("hashchange", navigate);
      events.close();
    };
  }, []);
  const action = (kind, mode, id) => setEditor({ kind, mode, id });
  return (
    <>
      <aside>
        <a className="brand" href="#/routes">
          <span className="brand-icon">↗</span> Route Manager
        </a>
        <p className="nav-label">WORKSPACE</p>
        <nav>
          {Object.entries(sections).map(([key, label]) => (
            <a
              key={key}
              className={section === key ? "active" : ""}
              href={`#/${key}`}
              aria-current={section === key ? "page" : undefined}
            >
              {label}
            </a>
          ))}
        </nav>
        <div className="sync" role="status">
          <span className={`dot ${connected ? "online" : ""}`} />
          {connected ? "Live updates connected" : "Reconnecting live updates…"}
        </div>
      </aside>
      <main>
        {section === "operations" ? (
          <Operations version={version} onAction={action} onChanged={changed} />
        ) : (
          <ObjectList
            key={section}
            kind={section}
            version={version}
            onAction={action}
          />
        )}
      </main>
      {editor && (
        <Editor
          key={`${editor.kind}-${editor.mode}-${editor.id ?? "new"}`}
          {...editor}
          version={version}
          onClose={() => setEditor(null)}
          onMode={(mode) => setEditor({ ...editor, mode })}
          onSaved={() => {
            changed();
            setEditor(null);
          }}
        />
      )}
    </>
  );
}
