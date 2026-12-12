## ADDED Requirements

### Requirement: Patient Booking Payment Confirmation

The patient appointment booking flow SHALL require a simulated fee confirmation step after the patient confirms the selected appointment details and before the system submits the booking request.

#### Scenario: Patient proceeds from appointment confirmation to payment

- **GIVEN** a patient has selected an available schedule
- **WHEN** the patient clicks "确认挂号" in the appointment confirmation dialog
- **THEN** the system SHALL display a payment dialog with a payment image and the selected registration fee
- **AND** the system SHALL NOT submit the booking request yet

#### Scenario: Patient confirms simulated payment

- **GIVEN** the payment dialog is visible
- **WHEN** the patient clicks "确认"
- **THEN** the system SHALL submit the booking request
- **AND** the system SHALL show the booking success message after the request succeeds

#### Scenario: Patient cancels simulated payment

- **GIVEN** the payment dialog is visible
- **WHEN** the patient clicks "取消"
- **THEN** the system SHALL close the payment dialog
- **AND** the system SHALL NOT submit the booking request
