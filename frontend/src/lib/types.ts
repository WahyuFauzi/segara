/**
 * Wire types for the Segara REST API.
 *
 * These mirror the response records in `backend/segara-app/.../web/dto`
 * exactly. Amounts arrive as JSON numbers (Jackson serializes BigDecimal as a
 * number) but are typed as `Decimal` so callers can also handle string values
 * without lying to the compiler.
 */

export type Decimal = number | string;

export type Role = "MAKER" | "CHECKER" | "ADMIN";

export type AccountType = "ASSET" | "LIABILITY" | "EQUITY" | "REVENUE" | "EXPENSE";

export type PaymentStatus =
  | "PENDING_APPROVAL"
  | "APPROVED"
  | "SETTLED"
  | "REJECTED"
  | "CANCELLED";

export interface User {
  id: string;
  tenantId: string;
  username: string;
  role: Role;
  active: boolean;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresInSeconds: number;
  user: User;
}

export interface Account {
  id: string;
  tenantId: string;
  name: string;
  type: AccountType;
  assetCode: string;
  assetScale: number;
  createdAt: string;
}

export interface Balance {
  accountId: string;
  assetCode: string;
  assetScale: number;
  amount: Decimal;
}

export interface LedgerLine {
  accountId: string;
  amount: Decimal;
  debit: boolean;
}

export interface JournalEntry {
  id: string;
  tenantId: string;
  description: string;
  reference: string | null;
  postedAt: string;
  lines: LedgerLine[];
}

export interface Payment {
  id: string;
  tenantId: string;
  status: PaymentStatus;
  sourceAccountId: string;
  destinationAccountId: string;
  amount: Decimal;
  assetCode: string;
  assetScale: number;
  reference: string | null;
  idempotencyKey: string;
  initiatedBy: string;
  approvedBy: string | null;
  rejectedBy: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface StatementLine {
  date: string;
  reference: string | null;
  amount: Decimal;
  description: string | null;
}

export interface Statement {
  id: string;
  tenantId: string;
  accountId: string;
  assetCode: string;
  assetScale: number;
  periodStart: string;
  periodEnd: string;
  openingBalance: Decimal;
  closingBalance: Decimal;
  status: string;
  sourceFilename: string | null;
  importedAt: string;
  lines: StatementLine[];
}

export interface UnmatchedStatementLine {
  date: string;
  reference: string | null;
  amount: Decimal;
  description: string | null;
}

export interface UnmatchedLedgerPosting {
  entryId: string;
  date: string;
  reference: string | null;
  amount: Decimal;
  description: string;
}

export interface ReconciliationBreak {
  type: string;
  reference: string | null;
  date: string | null;
  amount: Decimal | null;
  details: string;
}

export interface Reconciliation {
  id: string;
  tenantId: string;
  accountId: string;
  statementId: string;
  assetCode: string;
  assetScale: number;
  periodStart: string;
  periodEnd: string;
  status: string;
  matchedCount: number;
  unmatchedStatementCount: number;
  unmatchedLedgerCount: number;
  breakCount: number;
  balanced: boolean;
  ledgerClosingBalance: Decimal;
  statementClosingBalance: Decimal;
  createdAt: string;
  unmatchedStatement: UnmatchedStatementLine[];
  unmatchedLedger: UnmatchedLedgerPosting[];
  breaks: ReconciliationBreak[];
}
