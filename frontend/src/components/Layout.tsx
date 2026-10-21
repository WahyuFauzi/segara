import { A, Navigate, useLocation, type RouteSectionProps } from "@solidjs/router";
import { Show, type JSX } from "solid-js";
import { AuthProvider, useAuth } from "../lib/auth";
import { Loading } from "./ui";

const NAV_ITEMS = [
  { href: "/accounts", label: "Accounts", hint: "Balances & ledger" },
  { href: "/payments", label: "Payments", hint: "Maker-checker queue" },
  { href: "/reconciliation", label: "Reconciliation", hint: "Statements & breaks" },
];

export default function Layout(props: RouteSectionProps) {
  return (
    <AuthProvider>
      <Shell>{props.children}</Shell>
    </AuthProvider>
  );
}

function Shell(props: { children: JSX.Element }) {
  const auth = useAuth();
  const location = useLocation();

  const isLoginRoute = () => location.pathname === "/login";

  return (
    <Show when={!isLoginRoute()} fallback={props.children}>
      <Show
        when={!auth.loading()}
        fallback={
          <div class="splash">
            <Loading label="Restoring your session…" />
          </div>
        }
      >
        <Show when={auth.user()} fallback={<Navigate href="/login" />}>
          <div class="app-shell">
            <aside class="sidebar">
              <div class="brand">
                <span class="brand-mark" aria-hidden="true">
                  S
                </span>
                <div>
                  <p class="brand-name">Segara</p>
                  <p class="brand-sub">Treasury console</p>
                </div>
              </div>

              <nav class="nav" aria-label="Primary">
                {NAV_ITEMS.map((item) => (
                  <A href={item.href} class="nav-link" activeClass="nav-link-active">
                    <span class="nav-label">{item.label}</span>
                    <span class="nav-hint">{item.hint}</span>
                  </A>
                ))}
              </nav>

              <div class="sidebar-footer">
                <p class="signed-in-label">Signed in as</p>
                <p class="signed-in-name">{auth.user()?.username}</p>
                <p class="signed-in-role">{auth.user()?.role}</p>
                <p class="tenant">Tenant {auth.user()?.tenantId.slice(0, 8)}</p>
                <button type="button" class="btn btn-sidebar" onClick={() => auth.logout()}>
                  Sign out
                </button>
              </div>
            </aside>

            <main class="content">{props.children}</main>
          </div>
        </Show>
      </Show>
    </Show>
  );
}
