documentId: BFS-DUPLICATE-001
chunkPrefix: dtg
version: 1.0
status: TRAINING_ONLY
effectiveDate: 2026-01-01
owner: Fraud & Dispute Operations Learning Team
approvedFor: Capstone laboratory use

# Duplicate Transaction Handling Guide (synthetic)

## 1.1 Purpose and scope
This synthetic guide explains how to recognise a possible duplicate charge or processing error.

## 2.1 Duplicate fingerprint
A transaction fingerprint is the combination of merchant, amount and time window. When two transactions in the same case share the same merchant and amount within a short window, treat them as a possible duplicate or processing error and recommend the payment operations queue.

## 2.2 Verifying a duplicate
Confirm that both transactions belong to the same customer and card, compare timestamps and posting state, and note whether one is pending while the other is posted. Cite the fingerprint evidence. Do not reverse any transaction automatically; a payment operations reviewer decides.

## 3.1 When it is not a duplicate
Repeated purchases at the same merchant with different amounts or well-separated times are not duplicates by themselves. Evaluate them against the other dispute procedures.
