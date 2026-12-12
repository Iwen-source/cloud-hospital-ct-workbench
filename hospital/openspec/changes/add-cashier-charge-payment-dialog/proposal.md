## Why

The cashier charge flow currently submits payment after a generic confirmation message. This differs from the patient booking flow, which shows a simulated payment dialog before submitting the final request.

## What Changes

- Show the same simulated payment confirmation dialog after the cashier clicks "确认收费".
- Apply the dialog to registration fee, examination fee, and drug fee charge actions.
- Keep the settlement API call behind the payment dialog confirmation button.
- Allow cancellation from the payment dialog without submitting a settlement.

## Impact

- Affects administrator cashier workbench charge actions.
- Keeps the standalone cashier charge page consistent with the administrator cashier workbench.
- Reuses the existing local mock payment image asset.
