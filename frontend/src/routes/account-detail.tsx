import { createResource, For, Show } from "solid-js";
import { A, useParams } from "@solidjs/router";
import { api } from "../lib/api";
import {
  EmptyState,
  ErrorBanner,
  Loading,
  PageHeader,
  Stat,
} from "../components/ui";
import { formatAmount, formatDateTime, formatMoney } from "../lib/format";
import type { Account, Balance, JournalEntry } from "../lib/types";

interface AccountDetailData {
  account: Account;
  balance: Balance;
  entries: JournalEntry[];
}

export default function AccountDetail() {
  const params = useParams<{ accountId: string }>();
  const accountId = () => params.accountId ?? "";

  const [data, { refetch }] = createResource(accountId, async (id): Promise<AccountDetailData> => {
    const [account, balance, entries] = await Promise.all([
      api<Account>(`/v1/accounts/${id}`),
      api<Balance>(`/v1/accounts/${id}/balance`),
      api<JournalEntry[]>(`/v1/accounts/${id}/entries`),
    ]);
    return { account, balance, entries };
  });

  const lineFor = (entry: JournalEntry) =>
    entry.lines.find((line) => line.accountId === accountId());

  return (
    <>
      <p class="small" style={{ "margin-bottom": "10px" }}>
        <A href="/accounts">← Back to accounts</A>
      </p>

      <Show when={data.loading}>
        <div class="card">
          <div class="card-body">
            <Loading label="Loading account, balance and entries…" />
          </div>
        </div>
      </Show>

      <Show when={data.error}>
        <div class="card">
          <div class="card-body">
            <ErrorBanner error={data.error} onRetry={() => void refetch()} />
            <p class="small muted">
              The account may not exist in your tenant, or the token may have expired.
            </p>
          </div>
        </div>
      </Show>

      <Show when={data()}>
        {(loaded) => (
          <>
            <PageHeader
              eyebrow="Account detail"
              title={loaded().account.name}
              subtitle={`${loaded().account.type} · ${loaded().account.assetCode} · opened ${formatDateTime(
                loaded().account.createdAt,
              )}`}
              actions={
                <button type="button" class="btn btn-secondary" onClick={() => void refetch()}>
                  Refresh
                </button>
              }
            />

            <div class="stats">
              <Stat
                label="Current balance"
                value={formatMoney(
                  loaded().balance.amount,
                  loaded().balance.assetCode,
                  loaded().balance.assetScale,
                )}
                hint="Derived from posted journal lines"
              />
              <Stat
                label="Ledger entries"
                value={String(loaded().entries.length)}
                hint="Entries touching this account"
              />
              <Stat
                label="Account type"
                value={loaded().account.type}
                hint={
                  loaded().account.type === "ASSET" ||
                  loaded().account.type === "EXPENSE"
                    ? "Debit-normal"
                    : "Credit-normal"
                }
              />
            </div>

            <div class="side-layout">
              <div class="card">
                <div class="card-header">
                  <div>
                    <h2>Journal entries</h2>
                    <p class="small muted">Most recent postings that touch this account.</p>
                  </div>
                </div>

                <Show
                  when={loaded().entries.length > 0}
                  fallback={
                    <EmptyState
                      title="No entries yet"
                      hint="Post a journal entry or settle a payment into this account."
                    />
                  }
                >
                  <div class="card-body flush">
                    <div class="table-wrap">
                      <table>
                        <thead>
                          <tr>
                            <th>Posted</th>
                            <th>Description</th>
                            <th>Reference</th>
                            <th class="num">Debit</th>
                            <th class="num">Credit</th>
                          </tr>
                        </thead>
                        <tbody>
                          <For each={loaded().entries}>
                            {(entry) => {
                              const line = () => lineFor(entry);
                              return (
                                <tr>
                                  <td class="small nowrap">{formatDateTime(entry.postedAt)}</td>
                                  <td>
                                    <div class="cell-title">{entry.description}</div>
                                    <div class="cell-sub mono">{entry.id.slice(0, 13)}…</div>
                                  </td>
                                  <td>{entry.reference ?? <span class="muted">—</span>}</td>
                                  <td class="num">
                                    <Show when={line()?.debit} fallback={<span class="muted">—</span>}>
                                      <span class="amount-neg">
                                        {formatAmount(
                                          line()!.amount,
                                          loaded().account.assetScale,
                                        )}
                                      </span>
                                    </Show>
                                  </td>
                                  <td class="num">
                                    <Show when={line() && !line()!.debit} fallback={<span class="muted">—</span>}>
                                      <span class="amount-pos">
                                        {formatAmount(
                                          line()!.amount,
                                          loaded().account.assetScale,
                                        )}
                                      </span>
                                    </Show>
                                  </td>
                                </tr>
                              );
                            }}
                          </For>
                        </tbody>
                      </table>
                    </div>
                  </div>
                </Show>
              </div>

              <div class="card">
                <div class="card-header">
                  <h2>Account metadata</h2>
                </div>
                <div class="card-body">
                  <dl class="kv">
                    <dt>ID</dt>
                    <dd class="mono">{loaded().account.id}</dd>
                    <dt>Tenant</dt>
                    <dd class="mono">{loaded().account.tenantId}</dd>
                    <dt>Asset</dt>
                    <dd>
                      {loaded().account.assetCode} (scale {loaded().account.assetScale})
                    </dd>
                    <dt>Created</dt>
                    <dd>{formatDateTime(loaded().account.createdAt)}</dd>
                  </dl>
                </div>
              </div>
            </div>
          </>
        )}
      </Show>
    </>
  );
}
