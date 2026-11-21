import React, { useState } from "react";
import { signIn } from "./auth.js";
import { ErrorMessage } from "./components.jsx";

export default function Auth({ onSignedIn }) {
  const [mode, setMode] = useState("login");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try { onSignedIn(await signIn(mode, username, password)); }
    catch (error) { setError(error); }
    finally { setBusy(false); }
  }
  return <div className="auth-screen"><form className="panel auth-form" onSubmit={submit}>
    <h1>Route Manager</h1>
    <h2>{mode === "login" ? "Sign in" : "Create account"}</h2>
    <label>Username<input autoComplete="username" required pattern="[A-Za-z0-9_.-]{3,64}"
      title="3–64 letters, digits, dots, underscores or hyphens" value={username}
      onChange={(event) => setUsername(event.target.value)} disabled={busy} /></label>
    <label>Password<input type="password" autoComplete={mode === "login" ? "current-password" : "new-password"}
      required minLength={8} maxLength={256} value={password}
      onChange={(event) => setPassword(event.target.value)} disabled={busy} /></label>
    <ErrorMessage error={error} />
    <button className="primary" disabled={busy}>{busy ? "Please wait…" : mode === "login" ? "Sign in" : "Register"}</button>
    <button type="button" disabled={busy} onClick={() => {
      setMode(mode === "login" ? "register" : "login"); setError(null);
    }}>{mode === "login" ? "Create account" : "Back to sign in"}</button>
  </form></div>;
}
