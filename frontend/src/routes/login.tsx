import { createEffect, createSignal, Show } from "solid-js";
import { useNavigate } from "@solidjs/router";
import { useAuth } from "../lib/auth";
import { ApiError } from "../lib/api";
import { ErrorBanner } from "../components/ui";

const DEMO_USERS = [
  { username: "admin", password: "admin123", role: "ADMIN" },
  { username: "maker", password: "maker123", role: "MAKER" },
  { username: "checker", password: "checker123", role: "CHECKER" },
];

export default function Login() {
  const auth = useAuth();
  const navigate = useNavigate();

  const [username, setUsername] = createSignal("");
  const [password, setPassword] = createSignal("");
  const [error, setError] = createSignal<unknown>(null);
  const [busy, setBusy] = createSignal(false);

  createEffect(() => {
    if (auth.user()) {
      navigate("/accounts", { replace: true });
    }
  });

  const backendDown = () => {
    const current = error();
    return current instanceof ApiError && current.status === 0;
  };

  const submit = async () => {
    setError(null);
    setBusy(true);
    try {
      await auth.login(username().trim(), password());
      navigate("/accounts", { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  const fill = (demo: (typeof DEMO_USERS)[number]) => {
    setUsername(demo.username);
    setPassword(demo.password);
    setError(null);
  };

  return (
    <div class="login-screen">
      <section class="login-brand">
        <div class="brand">
          <span class="brand-mark" aria-hidden="true">
            S
          </span>
          <div>
            <p class="brand-name">Segara</p>
            <p class="brand-sub">Treasury console</p>
          </div>
        </div>

        <div class="login-copy">
          <h1>A tree of your organization's financial history.</h1>
          <p>
            Double-entry ledger, maker-checker payments, and statement reconciliation — every
            movement is a ring in the ledger, and the structure grows as the company grows.
          </p>
        </div>

        <p class="login-foot">Simulated funds only. Reference implementation — not a bank.</p>
      </section>

      <section class="login-panel">
        <div class="login-card">
          <h2>Sign in</h2>
          <p class="muted">Use a demo role to explore the treasury console.</p>

          <Show when={error()}>
            <ErrorBanner error={error()} />
          </Show>

          <form
            onSubmit={(event) => {
              event.preventDefault();
              void submit();
            }}
          >
            <div class="field">
              <label for="username">Username</label>
              <input
                id="username"
                name="username"
                autocomplete="username"
                placeholder="maker"
                value={username()}
                onInput={(event) => setUsername(event.currentTarget.value)}
                required
              />
            </div>

            <div class="field">
              <label for="password">Password</label>
              <input
                id="password"
                name="password"
                type="password"
                autocomplete="current-password"
                placeholder="••••••••"
                value={password()}
                onInput={(event) => setPassword(event.currentTarget.value)}
                required
              />
            </div>

            <button
              type="submit"
              class="btn btn-primary"
              disabled={busy() || username().trim() === "" || password() === ""}
            >
              {busy() ? "Signing in…" : "Sign in"}
            </button>
          </form>

          <div class="demo-users">
            <p>Demo accounts</p>
            <div class="demo-chips">
              {DEMO_USERS.map((demo) => (
                <button type="button" class="chip" onClick={() => fill(demo)}>
                  {demo.role} · {demo.username}
                </button>
              ))}
            </div>
          </div>

          <Show when={backendDown()}>
            <p class="file-note">Start the API with `make backend`, then retry.</p>
          </Show>
        </div>
      </section>
    </div>
  );
}
