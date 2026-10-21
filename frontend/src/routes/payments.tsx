import { createResource, createSignal, For, Show } from "solid-js";
import { api } from "../lib/api";
import { useAuth } from "../lib/auth";
import {
  EmptyState,
  ErrorBanner,
  Loading,
  Notice,
  PageHeader,
  RoleNote,
  StatusBadge,
} from "../components/ui";
import { formatDateTime, formatMoney, shortId } from "../lib/format";
import type { Account, Payment } from "../lib/types";

type PaymentAction = "approve" | "reject" | "settle";

export default function Payments() {
  const auth = useAuth();

  const [payments, { refetch: refetchPayments }] = createResource(() =>
    api<Payment[]>("/v1/payments"),
  );
  const [accounts, { refetch: refetchAccounts }] = createResource(() =>
    api<Account[]>("/v1/accounts"),
  );

  const [showForm, setShowForm] = createSignal(false);
  const [actionKey, setActionKey] = createSignal<string | null>(null);
  const [actionError, setActionError] = createSignal<unknown>(null);
  const [notice, setNotice] = createSignal<string | null>(null);

  const role = () => auth.user()?.role;
  const canInitiate = () => role() === "MAKER" || role() === "ADMIN";
  const canCheck = () => role() === "CHECKER" || role() === "ADMIN";

  const accountName = (id: string) =>
    accounts()?.find((account) => account.id === id)?.name ?? shortId(id);

  const act = async (payment: Payment, action: PaymentAction) => {
    setActionKey(`${payment.id}:${action}`);
    setActionError(null);
    setNotice(null);
    try {
      await api<Payment>(`/v1/payments/${payment.id}/${action}`, { method: "POST" });
      const done = { approve: "approved", reject: "rejected", settle: "settled" }[action];
      setNotice(`Payment ${shortId(payment.id)} ${done}.`);
      await refetchPayments();
    } catch (err) {
      setActionError(err);
    } finally {
      setActionKey(null);
    }
  };

  return (
    <>
      <PageHeader
        eyebrow="Money movement"
        title="Payments"
        subtitle="Maker-checker flow: a maker initiates, a different checker approves, then settlement posts the ledger entry."
        actions={
          <Show when={canInitiate()}>
            <button
              type="button"
              class="btn btn-primary"
              onClick={() => setShowForm((open) => !open)}
            >
              {showForm() ? "Close form" : "Initiate payment"}
            </button>
          </Show>
        }
      />

      <Show when={notice()}>
        <Notice tone="success">
          <strong>{notice()}</strong>
        </Notice>
      </Show>

      <Show when={actionError()}>
        <ErrorBanner error={actionError()} />
      </Show>

      <Show when={showForm() && canInitiate()}>
        <div class="card">
          <div class="card-header">
            <h2>Initiate a payment</h2>
            <p class="small muted">A fresh Idempotency-Key is sent for every submission</p>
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
                when={accounts() && accounts()!.length >= 2}
                fallback={
                  <Show
                    when={accounts.loading}
                    fallback={
                      <EmptyState
                        title="Two accounts are needed"
                        hint="An administrator must open a source and destination account before a payment can be initiated."
                      />
                    }
                  >
                    <Loading label="Loading accounts…" />
                  </Show>
                }
              >
                <InitiatePaymentForm
                  accounts={accounts() ?? []}
                  onCreated={(payment) => {
                    setShowForm(false);
                    setNotice(
                      `Payment ${shortId(payment.id)} initiated and is awaiting approval.`,
                    );
                    void refetchPayments();
                  }}
                  onCancel={() => setShowForm(false)}
                />
              </Show>
            </Show>
          </div>
        </div>
      </Show>

      <div class="card">
        <div class="card-header">
          <div>
            <h2>Payment queue</h2>
            <p class="small muted">
              {payments() ? `${payments()!.length} payment(s)` : "Loading payments"}
            </p>
          </div>
          <button type="button" class="btn btn-ghost btn-sm" onClick={() => void refetchPayments()}>
            Refresh
          </button>
        </div>

        <Show when={payments.loading}>
          <div class="card-body">
            <Loading label="Loading payments…" />
          </div>
        </Show>

        <Show when={payments.error}>
          <div class="card-body">
            <ErrorBanner error={payments.error} onRetry={() => void refetchPayments()} />
          </div>
        </Show>

        <Show when={payments()}>
          {(loaded) => (
            <div class="card-body flush">
              <Show
                when={loaded().length > 0}
                fallback={
                  <EmptyState
                    title="No payments yet"
                    hint={
                      canInitiate()
                        ? "Initiate the first payment to see the maker-checker queue in action."
                        : "A maker has not initiated any payments for this tenant."
                    }
                  />
                }
              >
                <div class="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Payment</th>
                        <th>Route</th>
                        <th class="num">Amount</th>
                        <th>Status</th>
                        <th>Created</th>
                        <th class="num">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      <For each={loaded()}>
                        {(payment) => {
                          const selfInitiated = () => payment.initiatedBy === auth.user()?.id;
                          return (
                            <tr>
                              <td>
                                <div class="cell-title mono">{shortId(payment.id)}</div>
                                <div class="cell-sub">{payment.reference ?? "No reference"}</div>
                              </td>
                              <td>
                                <div class="small">{accountName(payment.sourceAccountId)}</div>
                                <div class="cell-sub">→ {accountName(payment.destinationAccountId)}</div>
                              </td>
                              <td class="num">
                                <strong>
                                  {formatMoney(
                                    payment.amount,
                                    payment.assetCode,
                                    payment.assetScale,
                                  )}
                                </strong>
                              </td>
                              <td>
                                <StatusBadge status={payment.status} />
                              </td>
                              <td class="small muted nowrap">{formatDateTime(payment.createdAt)}</td>
                              <td class="num">
                                <div class="actions-cell">
                                  <Show when={canCheck() && payment.status === "PENDING_APPROVAL"}>
                                    <Show
                                      when={!selfInitiated()}
                                      fallback={
                                        <span class="cell-sub" title="You cannot approve your own payment">
                                          Self-approval blocked
                                        </span>
                                      }
                                    >
                                      <button
                                        type="button"
                                        class="btn btn-success btn-sm"
                                        disabled={actionKey() === `${payment.id}:approve`}
                                        onClick={() => void act(payment, "approve")}
                                      >
                                        {actionKey() === `${payment.id}:approve` ? "…" : "Approve"}
                                      </button>
                                    </Show>
                                    <button
                                      type="button"
                                      class="btn btn-danger btn-sm"
                                      disabled={actionKey() === `${payment.id}:reject`}
                                      onClick={() => void act(payment, "reject")}
                                    >
                                      {actionKey() === `${payment.id}:reject` ? "…" : "Reject"}
                                    </button>
                                  </Show>

                                  <Show when={canCheck() && payment.status === "APPROVED"}>
                                    <button
                                      type="button"
                                      class="btn btn-primary btn-sm"
                                      disabled={actionKey() === `${payment.id}:settle`}
                                      onClick={() => void act(payment, "settle")}
                                    >
                                      {actionKey() === `${payment.id}:settle` ? "…" : "Settle"}
                                    </button>
                                  </Show>

                                  <Show
                                    when={
                                      !canCheck() ||
                                      (payment.status !== "PENDING_APPROVAL" &&
                                        payment.status !== "APPROVED")
                                    }
                                  >
                                    <span class="muted small">—</span>
                                  </Show>
                                </div>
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

      <Show when={!canCheck()}>
        <RoleNote role={role() ?? ""}>
          Approve, reject and settle require the CHECKER or ADMIN role. You can initiate and track
          payments as {role() === "MAKER" ? "a maker" : "this role"}.
        </RoleNote>
      </Show>
    </>
  );
}

function InitiatePaymentForm(props: {
  accounts: Account[];
  onCreated: (payment: Payment) => void;
  onCancel: () => void;
}) {
  const [sourceAccountId, setSourceAccountId] = createSignal(props.accounts[0]?.id ?? "");
  const [destinationAccountId, setDestinationAccountId] = createSignal(
    props.accounts[1]?.id ?? "",
  );
  const [amount, setAmount] = createSignal("");
  const [reference, setReference] = createSignal("");
  const [error, setError] = createSignal<unknown>(null);
  const [busy, setBusy] = createSignal(false);

  const amountValue = () => Number(amount());
  const valid = () =>
    sourceAccountId() !== "" &&
    destinationAccountId() !== "" &&
    sourceAccountId() !== destinationAccountId() &&
    amount().trim() !== "" &&
    Number.isFinite(amountValue()) &&
    amountValue() > 0;

  const submit = async () => {
    setError(null);
    setBusy(true);
    try {
      const payment = await api<Payment>("/v1/payments", {
        method: "POST",
        headers: { "Idempotency-Key": crypto.randomUUID() },
        body: {
          sourceAccountId: sourceAccountId(),
          destinationAccountId: destinationAccountId(),
          amount: amount().trim(),
          reference: reference().trim() === "" ? null : reference().trim(),
        },
      });
      props.onCreated(payment);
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
        <div class="field">
          <label for="source">Source account</label>
          <select
            id="source"
            value={sourceAccountId()}
            onChange={(event) => setSourceAccountId(event.currentTarget.value)}
          >
            <option value="" disabled>
              Select an account
            </option>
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
          <label for="destination">Destination account</label>
          <select
            id="destination"
            value={destinationAccountId()}
            onChange={(event) => setDestinationAccountId(event.currentTarget.value)}
          >
            <option value="" disabled>
              Select an account
            </option>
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
          <label for="amount">Amount</label>
          <input
            id="amount"
            inputmode="decimal"
            placeholder="100.00"
            value={amount()}
            onInput={(event) => setAmount(event.currentTarget.value)}
          />
          <span class="help">Positive amount, scaled to the source asset.</span>
        </div>

        <div class="field">
          <label for="reference">Reference</label>
          <input
            id="reference"
            placeholder="Invoice 42"
            value={reference()}
            onInput={(event) => setReference(event.currentTarget.value)}
          />
        </div>
      </div>

      <Show when={sourceAccountId() !== "" && sourceAccountId() === destinationAccountId()}>
        <p class="file-note" style={{ color: "var(--red)" }}>
          Source and destination must be different accounts.
        </p>
      </Show>

      <div class="form-actions">
        <button type="button" class="btn btn-ghost" onClick={() => props.onCancel()}>
          Cancel
        </button>
        <button type="submit" class="btn btn-primary" disabled={busy() || !valid()}>
          {busy() ? "Initiating…" : "Initiate payment"}
        </button>
      </div>
    </form>
  );
}
