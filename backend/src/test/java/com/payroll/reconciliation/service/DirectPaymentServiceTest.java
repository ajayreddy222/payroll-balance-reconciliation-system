package com.payroll.reconciliation.service;

import com.payroll.reconciliation.dto.DirectPaymentDtos.DirectPaymentBatchRequest;
import com.payroll.reconciliation.dto.DirectPaymentDtos.DirectPaymentRequest;
import com.payroll.reconciliation.entity.DirectPayment;
import com.payroll.reconciliation.entity.PaymentType;
import com.payroll.reconciliation.repository.DirectPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DirectPaymentServiceTest {

    @Mock
    private DirectPaymentRepository repository;

    @Mock
    private YearlyBalanceService yearlyBalanceService;

    private DirectPaymentService service;

    @BeforeEach
    void setUp() {
        service = new DirectPaymentService(repository, yearlyBalanceService);
    }

    @Test
    void recalculatesYearlyBalancesWhenCreatingPayment() {
        stubSave();

        service.create(request());

        verify(yearlyBalanceService).recalculate();
    }

    @Test
    void recalculatesYearlyBalancesWhenCreatingPaymentBatch() {
        stubSave();

        service.createBatch(new DirectPaymentBatchRequest(List.of(request())));

        verify(yearlyBalanceService).recalculate();
    }

    @Test
    void recalculatesYearlyBalancesWhenUpdatingPayment() {
        stubSave();
        when(repository.findById(1L)).thenReturn(Optional.of(new DirectPayment()));

        service.update(1L, request());

        verify(yearlyBalanceService).recalculate();
    }

    @Test
    void recalculatesYearlyBalancesWhenDeletingPayment() {
        service.delete(1L);

        verify(yearlyBalanceService).recalculate();
    }

    @Test
    void grossesUpDirectPaymentsAndMarksThemAsAffectingBalance() {
        stubSave();
        DirectPaymentRequest request = new DirectPaymentRequest(
                LocalDate.of(2023, 5, 1),
                PaymentType.DIRECT_PAYMENT,
                null,
                new BigDecimal("80.00"),
                null
        );

        var response = service.create(request);

        assertThat(response.amountReceived()).isEqualByComparingTo("80.00");
        assertThat(response.grossAmount()).isEqualByComparingTo("100.00");
        assertThat(response.affectsBalance()).isTrue();
    }

    @Test
    void tracksPersonalExpensesWithoutAffectingTheBalance() {
        stubSave();
        DirectPaymentRequest request = new DirectPaymentRequest(
                LocalDate.of(2023, 5, 1),
                PaymentType.PERSONAL_EXPENSE,
                null,
                new BigDecimal("25.00"),
                null
        );

        var response = service.create(request);

        assertThat(response.grossAmount()).isEqualByComparingTo("25.00");
        assertThat(response.affectsBalance()).isFalse();
    }

    private DirectPaymentRequest request() {
        return new DirectPaymentRequest(
                LocalDate.of(2023, 5, 1),
                PaymentType.FEE_DEDUCTION,
                null,
                new BigDecimal("10.00"),
                null
        );
    }

    private void stubSave() {
        doAnswer(invocation -> invocation.getArgument(0)).when(repository).save(any(DirectPayment.class));
    }
}