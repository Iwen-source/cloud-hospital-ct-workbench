## Why

The cashier refund and fee record pages show empty tables because their `loadRecords()` functions still contain TODO placeholders. They assign empty arrays locally instead of calling the existing settlement query API, so no request is sent and no backend response or error is produced.

## What Changes

- Connect the cashier refund page to the settlement query API.
- Show only refundable paid records in the refund page.
- Connect the cashier fee record page to the settlement query API with pagination.
- Preserve the existing settlement type and date filters on the fee record page.
- Show an error message if record loading fails.

## Impact

- Affects cashier refund and cashier fee record pages.
- Reuses the existing `/appointment-service/settlement/query` backend endpoint.
- Does not change the settlement backend contract.
