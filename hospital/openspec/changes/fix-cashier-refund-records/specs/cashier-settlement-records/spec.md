## ADDED Requirements

### Requirement: Cashier refund page loads refundable records
The cashier refund page SHALL request settlement records from the settlement query API when the page loads or refreshes.

#### Scenario: Cashier opens refund page
- **GIVEN** settlement records exist
- **WHEN** the cashier opens the refund page
- **THEN** the system SHALL request settlement records
- **AND** the page SHALL display paid positive-amount records that can be refunded

#### Scenario: Cashier searches refund records by patient name
- **GIVEN** the cashier enters a patient name keyword
- **WHEN** the cashier refreshes the refund records
- **THEN** the system SHALL pass the patient name keyword to the settlement query API
- **AND** the page SHALL display matching refundable records

### Requirement: Cashier fee record page loads settlement records
The cashier fee record page SHALL request settlement records from the settlement query API when the page loads, refreshes, or changes pagination.

#### Scenario: Cashier opens fee record page
- **GIVEN** settlement records exist
- **WHEN** the cashier opens the fee record page
- **THEN** the system SHALL request paged settlement records
- **AND** the page SHALL display the returned records and total count

#### Scenario: Cashier filters fee records
- **GIVEN** the cashier selects settlement type or date range filters
- **WHEN** records are displayed
- **THEN** the page SHALL filter the loaded records by the selected criteria

#### Scenario: Settlement record loading fails
- **GIVEN** the settlement query API fails
- **WHEN** either cashier record page loads data
- **THEN** the page SHALL clear stale records
- **AND** the system SHALL show a user-visible loading failure message
