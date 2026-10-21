import { createResource, createSignal, For, Show } from "solid-js";
import { A } from "@solidjs/router";
import { api } from "../lib/api";
import { useAuth } from "../lib/auth";
import {
  EmptyState,
  ErrorBanner,
  Loading,
  PageHeader,
  RoleNote,
} from "../components/ui";
import { formatDateTime, formatMoney } from "../lib/format";
import type { Account, AccountType, Balance } from "../lib/types";

interface AccountsData {
  accounts: Account[];
  balances: Record<string, Balance | null>;
}

const ACCOUNT_TYPES: AccountType[] = ["ASSET", "LIABILITY", "EQUITY", "REVENUE", "EXPENSE"];

async function loadAccounts(): Promise<AccountsData> {
  const accounts = await api<Account[]>("/v1/accounts");
  const results = await Promise.allSettled(
    accounts.map((account) => api<Balance>(`/v1/accounts/${account.id}/balance`)),
  );

  const balances: Record<string, Balance | null> = {};
  accounts.forEach((account, index) => {
    const result = results[index];
    balances[account.id] = result.status === "fulfilled" ? result.value : null;
  });

  return { accounts, balances };
}

export default function Accounts() {
  const auth = useAuth();
  const [data, { refetch }] = createResource(loadAccounts);
  const [showForm, setShowForm] = createSignal(false);

  const isAdmin = () => auth.user()?.role === "ADMIN";

  return (
    <>
      <PageHeader
        eyebrow="Ledger"
        title="Accounts"
        subtitle="Balances are derived from posted journal entries — the ledger is the source of truth."
        actions={
          <Show when={isAdmin()}>
            <button type="button" class="btn btn-primary" onClick={() => setShowForm((open) => !open)}>
              {showForm() ? "Close form" : "Open account"}
            </button>
          </Show>
        }
      />

      <Show when={showForm() && isAdmin()}>
        <div class="card">
          <div class="card-header">
            <h2>Open a new account</h2>
            <p class="small muted">Admin only · tenants are scoped by your token</p>
          </div>
          <div class="card-body">
            <OpenAccountForm
              onCreated={() => {
                setShowForm(false);
                void refetch();
              }}
              onCancel={() => setShowForm(false)}
            />
          </div>
        </div>
      </Show>

      <div class="card">
        <div class="card-header">
          <div>
            <h2>Chart of accounts</h2>
            <p class="small muted">
              {data() ? `${data()!.accounts.length} account(s)` : "Loading accounts"}
            </p>
          </div>
          <button type="button" class="btn btn-ghost btn-sm" onClick={() => void refetch()}>
            Refresh
          </button>
        </div>

        <Show when={data.loading}>
          <div class="card-body">
            <Loading label="Loading accounts and balances…" />
          </div>
        </Show>

        <Show when={data.error}>
          <div class="card-body">
            <ErrorBanner error={data.error} onRetry={() => void refetch()} />
          </div>
        </Show>

        <Show when={data()}>
          {(loaded) => (
            <div class="card-body flush">
              <Show
                when={loaded().accounts.length > 0}
                fallback={
                  <EmptyState
                    title="No accounts yet"
                    hint={
                      isAdmin()
                        ? "Open the first account to start the chart of accounts."
                        : "An administrator has not opened any accounts for this tenant."
                    }
                  />
                }
              >
                <div class="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Account</th>
                        <th>Type</th>
                        <th>Asset</th>
                        <th class="num">Balance</th>
                        <th>Opened</th>
                        <th />
                      </tr>
                    </thead>
                    <tbody>
                      <For each={loaded().accounts}>
                        {(account) => {
                          const balance = () => loaded().balances[account.id];
                          return (
                            <tr>
                              <td>
                                <div class="cell-title">{account.name}</div>
                                <div class="cell-sub mono">{account.id}</div>
                              </td>
                              <td>
                                <span class="badge badge-neutral">{account.type}</span>
                              </td>
                              <td>
                                {account.assetCode}
                                <span class="cell-sub"> · scale {account.assetScale}</span>
                              </td>
                              <td class="num">
                                <Show when={balance()} fallback={<span class="muted">—</span>}>
                                  {(value) => (
                                    <strong>
                                      {formatMoney(value().amount, value().assetCode, value().assetScale)}
                                    </strong>
                                  )}
                                </Show>
                              </td>
                              <td class="small muted">{formatDateTime(account.createdAt)}</td>
                              <td class="num">
                                <A class="btn btn-secondary btn-sm" href={`/accounts/${account.id}`}>
                                  View
                                </A>
                              </td>
                            </tr>
                          );
                        }}
                      </For>
                    </tbody>
                  </table>
                </div>
              </Show>
            </div>
          )}
        </Show>
      </div>

      <Show when={!isAdmin()}>
        <RoleNote role={auth.user()?.role ?? ""}>
          Opening accounts requires the ADMIN role. You can still inspect balances and entries.
        </RoleNote>
      </Show>
    </>
  );
}

function OpenAccountForm(props: { onCreated: () => void; onCancel: () => void }) {
  const [name, setName] = createSignal("");
  const [type, setType] = createSignal<AccountType>("ASSET");
  const [assetCode, setAssetCode] = createSignal("USD");
  const [assetScale, setAssetScale] = createSignal("2");
  const [error, setError] = createSignal<unknown>(null);
  const [busy, setBusy] = createSignal(false);

  const scale = () => Number.parseInt(assetScale(), 10);
  const valid = () =>
    name().trim().length > 0 &&
    assetCode().trim().length > 0 &&
    Number.isInteger(scale()) &&
    scale() >= 0 &&
    scale() <= 8;

  const submit = async () => {
    setError(null);
    setBusy(true);
    try {
      await api<Account>("/v1/accounts", {
        method: "POST",
        body: {
          name: name().trim(),
          type: type(),
          assetCode: assetCode().trim().toUpperCase(),
          assetScale: scale(),
        },
      });
      setName("");
      props.onCreated();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        void submit();
      }}
    >
      <Show when={error()}>
        <ErrorBanner error={error()} />
      </Show>

      <div class="form-grid">
        <div class="field span-2">
          <label for="account-name">Account name</label>
          <input
            id="account-name"
            placeholder="Operating cash"
            value={name()}
            onInput={(event) => setName(event.currentTarget.value)}
          />
        </div>

        <div class="field">
          <label for="account-type">Type</label>
          <select
            id="account-type"
            value={type()}
            onChange={(event) => setType(event.currentTarget.value as AccountType)}
          >
            <For each={ACCOUNT_TYPES}>{(value) => <option value={value}>{value}</option>}</For>
          </select>
          <span class="help">Normal balance follows the accounting class.</span>
        </div>

        <div class="field">
          <label for="asset-code">Asset code</label>
          <input
            id="asset-code"
            placeholder="USD"
            value={assetCode()}
            onInput={(event) => setAssetCode(event.currentTarget.value)}
          />
        </div>

        <div class="field">
          <label for="asset-scale">Asset scale</label>
          <input
            id="asset-scale"
            type="number"
            min="0"
            max="8"
            step="1"
            value={assetScale()}
            onInput={(event) => setAssetScale(event.currentTarget.value)}
          />
          <span class="help">Decimal places (0–8); USD uses 2.</span>
        </div>
      </div>

      <div class="form-actions">
        <button type="button" class="btn btn-ghost" onClick={() => props.onCancel()}>
          Cancel
        </button>
        <button type="submit" class="btn btn-primary" disabled={busy() || !valid()}>
          {busy() ? "Opening…" : "Open account"}
        </button>
      </div>
    </form>
  );
}
