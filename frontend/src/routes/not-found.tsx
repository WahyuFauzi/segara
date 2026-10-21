import { A } from "@solidjs/router";
import { PageHeader } from "../components/ui";

export default function NotFound() {
  return (
    <>
      <PageHeader
        eyebrow="404"
        title="Page not found"
        subtitle="That route does not exist in the treasury console."
      />
      <div class="card">
        <div class="card-body">
          <p class="muted">
            Return to <A href="/accounts">Accounts</A>, <A href="/payments">Payments</A>, or{" "}
            <A href="/reconciliation">Reconciliation</A>.
          </p>
        </div>
      </div>
    </>
  );
}
