import { createResource, createSignal, For, Show } from "solid-js";
import { api } from "../lib/api";
import { useAuth } from "../lib/auth";
import {
  Badge,
  EmptyState,
  ErrorBanner,
  Loading,
  Notice,
  PageHeader,
  RoleNote,
  StatusBadge,
} from "../components/ui";
import { formatAmount, formatDate, formatDateTime, formatMoney, shortId } from "../lib/format";
import type { Account, Reconciliation, Statement } from "../lib/types";

export default function ReconciliationScreen() {
  const auth = useAuth();

  const [statements, { refetch: refetchStatements }] = createResource(() =>
    api<Statement[]>("/v1/statements"),
  );
  const [accounts, { refetch: refetchAccounts }] = createResource(() =>
    api<Account[]>("/v1/accounts"),
  );

  const [showImport, setShowImport] = createSignal(false);
  const [notice, setNotice] = createSignal<string | null>(null);
  const [runError, setRunError] = createSignal<unknown>(null);
  const [runningId, setRunningId] = createSignal<string | null>(null);
  const [result, setResult] = createSignal<Reconciliation | null>(null);

  let resultRef: HTMLDivElement | undefined;

  const role = () => auth.user()?.role;
  const canImport = () => role() === "MAKER" || role() === "ADMIN";
  const canRun = () => role() === "CHECKER" || role() === "ADMIN";

  const accountName = (id: string) =>
    accounts()?.find((account) => account.id === id)?.name ?? shortId(id);

  const run = async (statement: Statement) => {
    setRunningId(statement.id);
    setRunError(null);
    setNotice(null);
    try {
      const reconciliation = await api<Reconciliation>("/v1/reconciliations", {
        method: "POST",
        body: { statementId: statement.id },
      });
      setResult(reconciliation);
      queueMicrotask(() =>
        resultRef?.scrollIntoView({ behavior: "smooth", block: "start" }),
      );
    } catch (err) {
      setRunError(err);
    } finally {
      setRunningId(null);
    }
  };

  return (
    <>
      <PageHeader
        eyebrow="Control"
        title="Reconciliation"
        subtitle="Import a bank statement, then match it against the ledger. Runs are immutable audit records; reconciliation never changes the ledger."
        actions={
          <Show when={canImport()}>
            <button
              type="button"
              class="btn btn-primary"
              onClick={() => setShowImport((open) => !open)}
            >
              {showImport() ? "Close form" : "Import statement"}
            </button>
          </Show>
        }
      />

      <Show when={notice()}>
        <Notice tone="success">
          <strong>{notice()}</strong>
        </Notice>
      </Show>

      <Show when={runError()}>
        <ErrorBanner error={runError()} />
      </Show>

      <Show when={showImport() && canImport()}>
        <div class="card">
          <div class="card-header">
            <h2>Import a bank statement</h2>
            <p class="small muted">
              CSV · date,reference,amount,description · signed amounts
            </p>
          </div>
          <div class="card-body">
            <Show
              when={!accounts.error}
              fallback={
                <ErrorBanner
                  error={accounts.error}
                  onRetry={() => void refetchAccounts()}
                />
              }
            >
              <Show
                when={accounts() && accounts()!.length > 0}
                fallback={
                  <Show
                    when={accounts.loading}
                    fallback={
                      <EmptyState
                        title="No accounts available"
                        hint="Open an account before importing a statement."
                      />
                    }
                  >
                    <Loading label="Loading accounts…" />
                  </Show>
                }
              >
                <ImportStatementForm
                  accounts={accounts() ?? []}
                  onImported={(statement) => {
                    setShowImport(false);
                    setNotice(
                      `Statement ${shortId(statement.id)} imported with ${statement.lines.length} line(s).`,
                    );
                    void refetchStatements();
                  }}
                  onCancel={() => setShowImport(false)}
                />
              </Show>
            </Show>

            <div class="hint-box" style={{ "margin-top": "16px" }}>
              <strong>Canonical CSV</strong>
              <pre class="mono" style={{ margin: "6px 0 0", "white-space": "pre-wrap" }}>
                {`date,reference,amount,description
2026-10-01,OB-1,1000.00,Opening balance
2026-10-02,PAY-1,-150.00,Supplier payment`}
              </pre>
              Positive amounts are inflows; negative amounts are outflows. Opening balance defaults
              to 0 and the period defaults to the min/max line dates.
            </div>
          </div>
        </div>
      </Show>

      <Show when={result()}>
        {(reconciliation) => (
          <div ref={resultRef} class="card result-panel">
            <div class="result-head">
              <div>
                <p class="eyebrow" style={{ "margin-bottom": "2px" }}>
                  Reconciliation run
                </p>
                <h2>{shortId(reconciliation().id)}</h2>
                <p class="small muted">
                  {formatDate(reconciliation().periodStart)} – {formatDate(reconciliation().periodEnd)} ·{" "}
                  {accountName(reconciliation().accountId)}
                </p>
              </div>
              <div class="btn-row">
                <Badge tone={reconciliation().balanced ? "success" : "warning"}>
                  {reconciliation().balanced ? "Balanced" : "Unbalanced"}
                </Badge>
                <StatusBadge status={reconciliation().status} />
              </div>
            </div>

            <div class="result-grid">
              <div class="result-metric">
                <p class="label">Matched</p>
                <p class="value">{reconciliation().matchedCount}</p>
              </div>
              <div class="result-metric">
                <p class="label">Unmatched statement</p>
                <p class="value">{reconciliation().unmatchedStatementCount}</p>
              </div>
              <div class="result-metric">
                <p class="label">Unmatched ledger</p>
                <p class="value">{reconciliation().unmatchedLedgerCount}</p>
              </div>
              <div class="result-metric">
                <p class="label">Breaks</p>
                <p class="value">{reconciliation().breakCount}</p>
              </div>
              <div class="result-metric">
                <p class="label">Ledger closing</p>
                <p class="value" style={{ "font-size": "16px" }}>
                  {formatMoney(
                    reconciliation().ledgerClosingBalance,
                    reconciliation().assetCode,
                    reconciliation().assetScale,
                  )}
                </p>
              </div>
              <div class="result-metric">
                <p class="label">Statement closing</p>
                <p class="value" style={{ "font-size": "16px" }}>
                  {formatMoney(
                    reconciliation().statementClosingBalance,
                    reconciliation().assetCode,
                    reconciliation().assetScale,
                  )}
                </p>
              </div>
            </div>

            <Show when={reconciliation().breaks.length > 0}>
              <div class="subsection">
                <h3>Breaks</h3>
                <div class="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Type</th>
                        <th>Reference</th>
                        <th>Date</th>
                        <th class="num">Amount</th>
                        <th>Details</th>
                      </tr>
                    </thead>
                    <tbody>
                      <For each={reconciliation().breaks}>
                        {(item) => (
                          <tr>
                            <td>
                              <Badge tone="danger">{item.type.replace(/_/g, " ")}</Badge>
                            </td>
                            <td class="mono">{item.reference ?? "—"}</td>
                            <td class="small">{formatDate(item.date)}</td>
                            <td class="num">
                              {item.amount === null
                                ? "—"
                                : formatAmount(item.amount, reconciliation().assetScale)}
                            </td>
                            <td class="small muted">{item.details}</td>
                          </tr>
                        )}
                      </For>
                    </tbody>
                  </table>
                </div>
              </div>
            </Show>

            <Show when={reconciliation().unmatchedStatement.length > 0}>
              <div class="subsection">
                <h3>Unmatched statement lines</h3>
                <div class="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Date</th>
                        <th>Reference</th>
                        <th class="num">Amount</th>
                        <th>Description</th>
                      </tr>
                    </thead>
                    <tbody>
                      <For each={reconciliation().unmatchedStatement}>
                        {(line) => (
                          <tr>
                            <td class="small">{formatDate(line.date)}</td>
                            <td class="mono">{line.reference ?? "—"}</td>
                            <td class="num">
                              {formatAmount(line.amount, reconciliation().assetScale)}
                            </td>
                            <td class="small muted">{line.description ?? "—"}</td>
                          </tr>
                        )}
                      </For>
                    </tbody>
                  </table>
                </div>
              </div>
            </Show>

            <Show when={reconciliation().unmatchedLedger.length > 0}>
              <div class="subsection">
                <h3>Unmatched ledger postings</h3>
                <div class="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Date</th>
                        <th>Entry</th>
                        <th>Reference</th>
                        <th class="num">Amount</th>
                        <th>Description</th>
                      </tr>
                    </thead>
                    <tbody>
                      <For each={reconciliation().unmatchedLedger}>
                        {(posting) => (
                          <tr>
                            <td class="small">{formatDate(posting.date)}</td>
                            <td class="mono">{shortId(posting.entryId)}</td>
                            <td class="mono">{posting.reference ?? "—"}</td>
                            <td class="num">
                              {formatAmount(posting.amount, reconciliation().assetScale)}
                            </td>
                            <td class="small muted">{posting.description}</td>
                          </tr>
                        )}
                      </For>
                    </tbody>
                  </table>
                </div>
              </div>
            </Show>

            <Show
              when={
                reconciliation().breaks.length === 0 &&
                reconciliation().unmatchedStatement.length === 0 &&
                reconciliation().unmatchedLedger.length === 0
              }
            >
              <div class="subsection">
                <p class="small muted">
                  No unmatched lines or breaks — every statement line matched a ledger posting and
                  the closing balances agree.
                </p>
              </div>
            </Show>
          </div>
        )}
      </Show>

      <div class="card">
        <div class="card-header">
          <div>
            <h2>Statements</h2>
            <p class="small muted">
              {statements() ? `${statements()!.length} statement(s)` : "Loading statements"}
            </p>
          </div>
          <button
            type="button"
            class="btn btn-ghost btn-sm"
            onClick={() => void refetchStatements()}
          >
            Refresh
          </button>
        </div>

        <Show when={statements.loading}>
          <div class="card-body">
            <Loading label="Loading statements…" />
          </div>
        </Show>

        <Show when={statements.error}>
          <div class="card-body">
            <ErrorBanner error={statements.error} onRetry={() => void refetchStatements()} />
          </div>
        </Show>

        <Show when={statements()}>
          {(loaded) => (
            <div class="card-body flush">
              <Show
                when={loaded().length > 0}
                fallback={
                  <EmptyState
                    title="No statements imported"
                    hint={
                      canImport()
                        ? "Import a CSV bank statement to start reconciling."
                        : "A maker or administrator must import a statement first."
                    }
                  />
                }
              >
                <div class="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Statement</th>
                        <th>Account</th>
                        <th>Period</th>
                        <th class="num">Opening</th>
                        <th class="num">Closing</th>
                        <th>Lines</th>
                        <th>Imported</th>
                        <th class="num">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      <For each={loaded()}>
                        {(statement) => (
                          <tr>
                            <td>
                              <div class="cell-title mono">{shortId(statement.id)}</div>
                              <div class="cell-sub">{statement.sourceFilename ?? "—"}</div>
                            </td>
                            <td>{accountName(statement.accountId)}</td>
                            <td class="small nowrap">
                              {formatDate(statement.periodStart)} – {formatDate(statement.periodEnd)}
                            </td>
                            <td class="num">
                              {formatAmount(statement.openingBalance, statement.assetScale)}
                            </td>
                            <td class="num">
                              <strong>
                                {formatMoney(
                                  statement.closingBalance,
                                  statement.assetCode,
                                  statement.assetScale,
                                )}
                              </strong>
                            </td>
                            <td>
                              <Badge tone="neutral">{statement.lines.length}</Badge>
                            </td>
                            <td class="small muted nowrap">
                              {formatDateTime(statement.importedAt)}
                            </td>
                            <td class="num">
                              <Show
                                when={canRun()}
                                fallback={<span class="muted small">Checker only</span>}
                              >
                                <button
                                  type="button"
                                  class="btn btn-secondary btn-sm"
                                  disabled={runningId() === statement.id}
                                  onClick={() => void run(statement)}
                                >
                                  {runningId() === statement.id ? "Running…" : "Reconcile"}
                                </button>
                              </Show>
                            </td>
                          </tr>
                        )}
                      </For>
                    </tbody>
                  </table>
                </div>
              </Show>
            </div>
          )}
        </Show>
      </div>

      <Show when={!canRun()}>
        <RoleNote role={role() ?? ""}>
          Running reconciliation requires the CHECKER or ADMIN role. Importing statements requires
          MAKER or ADMIN.
        </RoleNote>
      </Show>
    </>
  );
}

function ImportStatementForm(props: {
  accounts: Account[];
  onImported: (statement: Statement) => void;
  onCancel: () => void;
}) {
  const [file, setFile] = createSignal<File | null>(null);
  const [accountId, setAccountId] = createSignal(props.accounts[0]?.id ?? "");
  const [openingBalance, setOpeningBalance] = createSignal("");
  const [periodStart, setPeriodStart] = createSignal("");
  const [periodEnd, setPeriodEnd] = createSignal("");
  const [error, setError] = createSignal<unknown>(null);
  const [busy, setBusy] = createSignal(false);

  const submit = async () => {
    const selected = file();
    if (!selected) {
      return;
    }

    setError(null);
    setBusy(true);
    try {
      const form = new FormData();
      form.append("file", selected);
      form.append("accountId", accountId());
      if (openingBalance().trim() !== "") {
        form.append("openingBalance", openingBalance().trim());
      }
      if (periodStart() !== "") {
        form.append("periodStart", periodStart());
      }
      if (periodEnd() !== "") {
        form.append("periodEnd", periodEnd());
      }

      const statement = await api<Statement>("/v1/statements/import", {
        method: "POST",
        formData: form,
      });
      setFile(null);
      setOpeningBalance("");
      setPeriodStart("");
      setPeriodEnd("");
      props.onImported(statement);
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
          <label for="statement-file">Statement CSV</label>
          <input
            id="statement-file"
            type="file"
            accept=".csv,text/csv"
            onChange={(event) => setFile(event.currentTarget.files?.[0] ?? null)}
          />
          <span class="help">UTF-8 CSV with header date,reference,amount,description.</span>
        </div>

        <div class="field">
          <label for="statement-account">Account</label>
          <select
            id="statement-account"
            value={accountId()}
            onChange={(event) => setAccountId(event.currentTarget.value)}
          >
            <For each={props.accounts}>
              {(account) => (
                <option value={account.id}>
                  {account.name} · {account.assetCode}
                </option>
              )}
            </For>
          </select>
        </div>

        <div class="field">
          <label for="opening-balance">Opening balance (optional)</label>
          <input
            id="opening-balance"
            inputmode="decimal"
            placeholder="0"
            value={openingBalance()}
            onInput={(event) => setOpeningBalance(event.currentTarget.value)}
          />
        </div>

        <div class="field">
          <label for="period-start">Period start (optional)</label>
          <input
            id="period-start"
            type="date"
            value={periodStart()}
            onInput={(event) => setPeriodStart(event.currentTarget.value)}
          />
        </div>

        <div class="field">
          <label for="period-end">Period end (optional)</label>
          <input
            id="period-end"
            type="date"
            value={periodEnd()}
            onInput={(event) => setPeriodEnd(event.currentTarget.value)}
          />
        </div>
      </div>

      <div class="form-actions">
        <button type="button" class="btn btn-ghost" onClick={() => props.onCancel()}>
          Cancel
        </button>
        <button
          type="submit"
          class="btn btn-primary"
          disabled={busy() || file() === null || accountId() === ""}
        >
          {busy() ? "Importing…" : "Import statement"}
        </button>
      </div>
    </form>
  );
}
