package com.payroll.reconciliation.service;

import com.payroll.reconciliation.entity.MonthlyEntry;
import com.payroll.reconciliation.repository.DirectPaymentRepository;
import com.payroll.reconciliation.repository.MonthlyEntryRepository;
import com.payroll.reconciliation.repository.YearlyBalanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class YearlyBalanceServiceTest {

    @Mock
    private MonthlyEntryRepository entries;

    @Mock
    private YearlyBalanceRepository yearlyBalances;

    @Mock
    private DirectPaymentRepository directPayments;

    private YearlyBalanceService service;

    @BeforeEach
    void setUp() {
        service = new YearlyBalanceService(entries, yearlyBalances, directPayments);
    }

    @Test
    void includesPaymentOnlyYearsInCarryForward() {
        MonthlyEntry entry2022 = entry(2022, "100.00");
        MonthlyEntry entry2024 = entry(2024, "20.00");
        when(entries.findAllWithProject()).thenReturn(List.of(entry2022, entry2024));
        when(directPayments.findDistinctPaymentYears()).thenReturn(List.of(2023));
        when(yearlyBalances.findAllBalanceYears()).thenReturn(List.of());
        when(directPayments.sumGrossAmountByYear(2022)).thenReturn(BigDecimal.ZERO);
        when(directPayments.sumGrossAmountByYear(2023)).thenReturn(new BigDecimal("30.00"));
        when(directPayments.sumGrossAmountByYear(2024)).thenReturn(BigDecimal.ZERO);

        service.recalculate();

        InOrder inOrder = inOrder(yearlyBalances);
        inOrder.verify(yearlyBalances).upsertByYear(2022, BigDecimal.ZERO,
                new BigDecimal("100.00"), new BigDecimal("100.00"));
        inOrder.verify(yearlyBalances).upsertByYear(2023, new BigDecimal("100.00"),
                BigDecimal.ZERO, new BigDecimal("70.00"));
        inOrder.verify(yearlyBalances).upsertByYear(2024, new BigDecimal("70.00"),
                new BigDecimal("20.00"), new BigDecimal("90.00"));
    }

    @Test
    void recalculatesPreviouslyStoredYearsAfterTheirPaymentsAreRemoved() {
        when(entries.findAllWithProject()).thenReturn(List.of());
        when(directPayments.findDistinctPaymentYears()).thenReturn(List.of());
        when(yearlyBalances.findAllBalanceYears()).thenReturn(List.of(2023, 2024));
        when(directPayments.sumGrossAmountByYear(2023)).thenReturn(BigDecimal.ZERO);
        when(directPayments.sumGrossAmountByYear(2024)).thenReturn(BigDecimal.ZERO);

        service.recalculate();

        InOrder inOrder = inOrder(yearlyBalances);
        inOrder.verify(yearlyBalances).upsertByYear(2023, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        inOrder.verify(yearlyBalances).upsertByYear(2024, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private MonthlyEntry entry(int year, String monthlyBalance) {
        MonthlyEntry entry = mock(MonthlyEntry.class);
        when(entry.getMonth()).thenReturn(LocalDate.of(year, 1, 1));
        when(entry.getMonthlyBalance()).thenReturn(new BigDecimal(monthlyBalance));
        return entry;
    }
}