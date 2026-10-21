import { Show, type JSX } from "solid-js";
import { errorMessage } from "../lib/format";

export function Loading(props: { label?: string }) {
  return (
    <div class="loading-block" role="status" aria-live="polite">
      <span class="spinner" aria-hidden="true" />
      <span>{props.label ?? "Loading…"}</span>
    </div>
  );
}

export function EmptyState(props: { title: string; hint?: string; children?: JSX.Element }) {
  return (
    <div class="empty-state">
      <p class="empty-title">{props.title}</p>
      <Show when={props.hint}>
        <p class="muted small">{props.hint}</p>
      </Show>
      {props.children}
    </div>
  );
}

export function ErrorBanner(props: { error: unknown; onRetry?: () => void }) {
  return (
    <div class="alert alert-error" role="alert">
      <div>
        <strong>Request failed</strong>
        <p>{errorMessage(props.error)}</p>
      </div>
      <Show when={props.onRetry}>
        <button type="button" class="btn btn-ghost btn-sm" onClick={() => props.onRetry?.()}>
          Retry
        </button>
      </Show>
    </div>
  );
}

export function Notice(props: { tone?: "success" | "info"; children: JSX.Element }) {
  return (
    <div class={`alert alert-${props.tone ?? "info"}`} role="status">
      <div>{props.children}</div>
    </div>
  );
}

export type BadgeTone = "neutral" | "info" | "success" | "warning" | "danger";

export function Badge(props: { children: JSX.Element; tone?: BadgeTone }) {
  return <span class={`badge badge-${props.tone ?? "neutral"}`}>{props.children}</span>;
}

export function statusTone(status: string): BadgeTone {
  switch (status) {
    case "SETTLED":
    case "COMPLETED":
      return "success";
    case "APPROVED":
      return "info";
    case "PENDING_APPROVAL":
      return "warning";
    case "REJECTED":
    case "CANCELLED":
      return "danger";
    default:
      return "neutral";
  }
}

export function StatusBadge(props: { status: string }) {
  return <Badge tone={statusTone(props.status)}>{props.status.replace(/_/g, " ")}</Badge>;
}

export function PageHeader(props: {
  eyebrow?: string;
  title: string;
  subtitle?: string;
  actions?: JSX.Element;
}) {
  return (
    <header class="page-header">
      <div>
        <Show when={props.eyebrow}>
          <p class="eyebrow">{props.eyebrow}</p>
        </Show>
        <h1>{props.title}</h1>
        <Show when={props.subtitle}>
          <p class="subtitle">{props.subtitle}</p>
        </Show>
      </div>
      <Show when={props.actions}>
        <div class="page-actions">{props.actions}</div>
      </Show>
    </header>
  );
}

export function Stat(props: { label: string; value: string; hint?: string }) {
  return (
    <div class="stat">
      <p class="stat-label">{props.label}</p>
      <p class="stat-value">{props.value}</p>
      <Show when={props.hint}>
        <p class="stat-hint">{props.hint}</p>
      </Show>
    </div>
  );
}

export function RoleNote(props: { role: string; children: JSX.Element }) {
  return (
    <p class="role-note">
      <span class="badge badge-neutral">{props.role}</span> {props.children}
    </p>
  );
}
