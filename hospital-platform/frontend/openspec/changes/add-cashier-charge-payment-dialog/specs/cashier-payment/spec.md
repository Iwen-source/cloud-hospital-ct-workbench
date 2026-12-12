## ADDED Requirements

### Requirement: Cashier charge payment confirmation
Cashier charge flows SHALL require a simulated payment confirmation step after the cashier confirms charge details and before the system submits the settlement request.

#### Scenario: Cashier confirms a registration fee charge
- **GIVEN** a pending appointment has an unpaid registration fee
- **WHEN** the cashier opens the registration fee charge form, enters a valid amount and payment method, and clicks "确认收费"
- **THEN** the system SHALL display a simulated payment confirmation dialog with the charge amount
- **AND** the system SHALL NOT submit the settlement request until the cashier confirms the simulated payment dialog

#### Scenario: Cashier confirms examination or drug fee charge
- **GIVEN** a pending appointment has unpaid examination or drug fees
- **WHEN** the cashier opens the corresponding charge form, enters a valid amount and payment method, and clicks "确认收费"
- **THEN** the system SHALL display the same simulated payment confirmation dialog with the selected charge amount
- **AND** the system SHALL submit the settlement request only after the cashier confirms the simulated payment dialog

#### Scenario: Cashier cancels simulated payment
- **GIVEN** the simulated payment confirmation dialog is visible
- **WHEN** the cashier clicks "取消"
- **THEN** the system SHALL close the simulated payment confirmation dialog
- **AND** the system SHALL NOT submit a settlement request
