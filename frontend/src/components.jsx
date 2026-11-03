import React, { useEffect, useRef } from "react";

export function ErrorMessage({ error }) {
  if (!error) return null;
  return (
    <div className="error" role="alert">
      <strong>{error.message}</strong>
      {Object.entries(error.errors || {}).map(([key, value]) => (
        <div key={key}>
          {key}: {value}
        </div>
      ))}
    </div>
  );
}

export function Modal({ title, onClose, children, busy = false }) {
  const ref = useRef();
  useEffect(() => {
    ref.current.showModal();
  }, []);
  return (
    <dialog ref={ref} onCancel={(event) => { if (busy) event.preventDefault(); else onClose(); }} aria-label={title}>
      <header>
        <h2>{title}</h2>
        <button
          type="button"
          className="quiet"
          onClick={onClose}
          disabled={busy}
          aria-label="Close dialog"
        >
          ×
        </button>
      </header>
      {children}
    </dialog>
  );
}

export function Pager({
  offset,
  limit,
  hasNext,
  onOffset,
  onLimit,
  disabled = false,
}) {
  return (
    <div className="pager">
      <label>
        Rows{" "}
        <select
          value={limit}
          disabled={disabled}
          onChange={(e) => onLimit(Number(e.target.value))}
        >
          {[10, 20, 50, 100].map((size) => (
            <option key={size}>{size}</option>
          ))}
        </select>
      </label>
      <span>Page {Math.floor(offset / limit) + 1}</span>
      <button
        disabled={offset === 0 || disabled}
        onClick={() => onOffset(Math.max(0, offset - limit))}
      >
        Previous
      </button>
      <button
        disabled={!hasNext || disabled}
        onClick={() => onOffset(offset + limit)}
      >
        Next
      </button>
    </div>
  );
}

const value = (input) => input ?? "—";
export function RouteTable({ items, onAction }) {
  return (
    <div className="table-scroll">
      <table>
        <thead>
          <tr>
            {[
              "ID",
              "Name",
              "Coordinates",
              "Created",
              "From",
              "To",
              "Distance",
              "Rating",
              "Actions",
            ].map((h) => (
              <th key={h}>{h}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {items.map((route) => (
            <tr key={route.id}>
              <td>#{route.id}</td>
              <td className="name">{route.name}</td>
              <td>
                <strong>#{route.coordinates.id}</strong>
                <small>
                  x: {route.coordinates.x} · y: {route.coordinates.y}
                </small>
              </td>
              <td className="nowrap">{route.creationDate}</td>
              {[route.from, route.to].map((location, i) => (
                <td key={i}>
                  <strong>
                    {value(location.name)}{" "}
                    <span className="muted">#{location.id}</span>
                  </strong>
                  <small>
                    x: {location.x} · y: {location.y} · z: {location.z}
                  </small>
                </td>
              ))}
              <td>{value(route.distance)}</td>
              <td>{route.rating}</td>
              <td>
                <Actions
                  onAction={(mode) => onAction("routes", mode, route.id)}
                />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {items.length === 0 && <div className="empty">No routes found.</div>}
    </div>
  );
}

export function Actions({ onAction }) {
  return (
    <div className="actions">
      <button onClick={() => onAction("view")}>View</button>
      <button onClick={() => onAction("edit")}>Edit</button>
      <button className="danger" onClick={() => onAction("delete")}>
        Delete
      </button>
    </div>
  );
}

export function Details({ item, kind }) {
  if (kind === "routes")
    return (
      <div className="details">
        <dl>
          {["id", "name", "creationDate", "distance", "rating"].map((key) => (
            <React.Fragment key={key}>
              <dt>{key}</dt>
              <dd>{value(item[key])}</dd>
            </React.Fragment>
          ))}
        </dl>
        <h3>Coordinates</h3>
        <Details kind="coordinates" item={item.coordinates} />
        <h3>From</h3>
        <Details kind="locations" item={item.from} />
        <h3>To</h3>
        <Details kind="locations" item={item.to} />
      </div>
    );
  return (
    <dl>
      {Object.entries(item).map(([key, val]) => (
        <React.Fragment key={key}>
          <dt>{key}</dt>
          <dd>{value(val)}</dd>
        </React.Fragment>
      ))}
    </dl>
  );
}
