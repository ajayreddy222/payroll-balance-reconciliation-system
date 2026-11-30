package com.payroll.reconciliation.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BalanceCalculationServiceTest {
    private final BalanceCalculationService service = new BalanceCalculationService();

    @Test
    void calculatesActualEarningsAndMonthlyBalanceWithoutDirectPayment() {
        var result = service.calculate(new BigDecimal("160"), new BigDecimal("50"), new BigDecimal("7000"), BigDecimal.ZERO);
        assertThat(result.actualEarnings()).isEqualByComparingTo("8000.00");
        assertThat(result.finalBalance()).isEqualByComparingTo("1000.00");
    }

    @Test
    void doesNotApplyDirectPaymentGrossUpToMonthlyCalculation() {
        var result = service.calculate(new BigDecimal("200"), new BigDecimal("50"), BigDecimal.ZERO, BigDecimal.ZERO);
        assertThat(result.actualEarnings()).isEqualByComparingTo("10000.00");
        assertThat(result.finalBalance()).isEqualByComparingTo("10000.00");
    }

    @Test
    void deductsPaystubAndInsuranceFromActualEarnings() {
        var result = service.calculate(new BigDecimal("100"), new BigDecimal("50"), new BigDecimal("3000"), new BigDecimal("250"));
        assertThat(result.actualEarnings()).isEqualByComparingTo("5000.00");
        assertThat(result.finalBalance()).isEqualByComparingTo("1750.00");
    }

    @Test
    void preservesNegativeBalanceWhenDeductionsExceedActualEarnings() {
        var result = service.calculate(new BigDecimal("10"), new BigDecimal("20"), new BigDecimal("250"), new BigDecimal("5"));

        assertThat(result.actualEarnings()).isEqualByComparingTo("200.00");
        assertThat(result.finalBalance()).isEqualByComparingTo("-55.00");
    }

    @Test
    void roundsMoneyHalfUpAndTreatsNullInputsAsZero() {
        var rounded = service.calculate(new BigDecimal("1.5"), new BigDecimal("10.005"), BigDecimal.ZERO, BigDecimal.ZERO);
        var zero = service.calculate(null, null, null, null);

        assertThat(rounded.actualEarnings()).isEqualByComparingTo("15.01");
        assertThat(rounded.finalBalance()).isEqualByComparingTo("15.01");
        assertThat(zero.actualEarnings()).isEqualByComparingTo("0.00");
        assertThat(zero.finalBalance()).isEqualByComparingTo("0.00");
    }
}
