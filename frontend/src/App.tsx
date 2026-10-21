import { Navigate, Route, Router } from "@solidjs/router";
import Layout from "./components/Layout";
import Login from "./routes/login";
import Accounts from "./routes/accounts";
import AccountDetail from "./routes/account-detail";
import Payments from "./routes/payments";
import ReconciliationScreen from "./routes/reconciliation";
import NotFound from "./routes/not-found";

export default function App() {
  return (
    <Router root={Layout}>
      <Route path="/login" component={Login} />
      <Route path="/" component={() => <Navigate href="/accounts" />} />
      <Route path="/accounts" component={Accounts} />
      <Route path="/accounts/:accountId" component={AccountDetail} />
      <Route path="/payments" component={Payments} />
      <Route path="/reconciliation" component={ReconciliationScreen} />
      <Route path="*" component={NotFound} />
    </Router>
  );
}
