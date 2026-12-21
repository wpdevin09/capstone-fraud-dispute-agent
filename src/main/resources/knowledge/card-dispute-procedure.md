documentId: BFS-CARD-DISPUTE-001
chunkPrefix: cdp
version: 1.0
status: TRAINING_ONLY
effectiveDate: 2026-01-01
owner: Fraud & Dispute Operations Learning Team
approvedFor: Capstone laboratory use

# Card Dispute Procedure (synthetic)

## 1.1 Purpose and scope
This synthetic procedure describes how an analyst triages a disputed card payment. It is a training document and does not describe any real bank policy or threshold. The assistant recommends a route; a human reviewer owns the final decision.

## 2.1 Case intake requirements
Capture the customer statement, the disputed transactions, whether the customer recognises the merchant, whether the customer still holds the card, and the customer's consent to investigate. Use masked references only. Record missing intake fields as missing information instead of assuming values.

## 3.1 Classifying a disputed card payment
Decide between unauthorised use, merchant or billing dispute, duplicate or processing error, customer query, or insufficient evidence. Base the classification on the customer claim, tool evidence and this procedure. When evidence is contradictory or unavailable, classify as insufficient evidence and route to manual review.

## 3.2 Unrecognised card-not-present transaction
When the customer does not recognise an online card-not-present purchase and still holds the card, collect device, location, authentication, customer behaviour and merchant risk signals. If several independent high-severity signals agree, such as a new device together with a geographic anomaly, recommend the fraud investigation queue. List the authentication challenge outcome as missing information when it is not available. Never block the card or contact the customer automatically; record the recommendation for human review.

## 3.3 Pending and posted transactions
Treat pending and posted transactions in the same case consistently. A pending transaction may still change or drop off, so note the state in the evidence summary and let the reviewer decide whether to wait for posting before further action.

## 4.1 Human review and disposition
Every recommendation requires human review. The reviewer can accept the route, change the route, request more information or reject the recommendation, and must record a reason. The original recommendation is retained unchanged.
