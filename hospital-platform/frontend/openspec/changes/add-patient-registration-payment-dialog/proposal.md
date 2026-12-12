## Why

The patient appointment booking flow currently shows a success message immediately after the user confirms registration details. This skips the expected fee confirmation step and makes the flow unrealistic.

## What Changes

- Add a simulated registration payment dialog after the patient clicks "确认挂号".
- Show a local payment image and the selected registration fee in the payment dialog.
- Keep the original booking API call behind the payment dialog confirmation button.
- Allow the patient to cancel from the payment dialog without creating an appointment.

## Impact

- Affects the patient appointment booking page only.
- Adds one local image asset under `src/assets/`.
