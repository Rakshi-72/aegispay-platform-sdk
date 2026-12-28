# ADR 004: `Decimal128` Double-Entry Ledger Modeling

- **Status:** Accepted

## Context
Binary floating-point (`double`/`float`) introduces rounding drift in financial arithmetic. Relational schemas normalize debit and credit lines across tables with FK constraints, which MongoDB does not enforce.

## Decision
1. Represent monetary values exclusively via immutable `Money(BigDecimal, Currency)` in Java and `org.bson.types.Decimal128` + ISO-4217 `currency` string in MongoDB (`MoneyCodec`).
2. Store each journal entry as an immutable document with **embedded balanced `lines[]`** (single-document atomicity guarantees debits always equal credits).
3. Update `accounts` balances inside the same replica-set transaction in **deterministic sorted account-ID lock order** with optimistic `version` checks (`$inc: { balance, version: 1 }`).
4. Enforce structure via `$jsonSchema` validation (`validationLevel: MODERATE`) and expose `aegis_ledger_reconciliation_drift` (must equal `0`).

## Consequences
- Zero binary float drift; atomic double-entry writes; avoids deadlocks/WriteConflict storms under concurrency.
- Requires replica-set transactions and bounded retry on `TransientTransactionError`.
