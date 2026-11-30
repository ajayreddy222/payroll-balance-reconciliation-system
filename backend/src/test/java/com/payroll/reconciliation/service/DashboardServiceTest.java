package com.payroll.reconciliation.service;

import com.payroll.reconciliation.dto.DashboardDtos.DashboardSummary;
import com.payroll.reconciliation.entity.MonthlyEntry;
import com.payroll.reconciliation.entity.Project;
import com.payroll.reconciliation.repository.DirectPaymentRepository;
import com.payroll.reconciliation.repository.MonthlyEntryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private MonthlyEntryRepository entries;

    @Mock
    private DirectPaymentRepository directPayments;

    @Test
    void summarySubtractsGrossPaymentsAndAggregatesProjectMargins() {
        Project project = new Project();
        project.setId(3L);
        project.setProjectName("Payroll Project");
        project.setClientName("Client");
        project.setVendorName("Vendor");
        project.setEmployeeHourlyRate(new BigDecimal("100.00"));
        project.setVendorFeePercentage(new BigDecimal("10.00"));
        project.setEightyTwentyRate(new BigDecimal("50.00"));

        MonthlyEntry entry = new MonthlyEntry();
        entry.setProject(project);
        entry.setMonth(LocalDate.of(2024, 5, 1));
        entry.setHoursWorked(new BigDecimal("160.00"));
        entry.setActualEarnings(new BigDecimal("8000.00"));
        entry.setPaystubAmountReceived(new BigDecimal("7000.00"));
        entry.setInsuranceDeduction(new BigDecimal("0.00"));
        entry.setMonthlyBalance(new BigDecimal("1000.00"));
        when(entries.findAllWithProject()).thenReturn(List.of(entry));
        when(directPayments.sumGrossAmount()).thenReturn(new BigDecimal("500.00"));

        DashboardSummary summary = new DashboardService(entries, directPayments).summary();

        assertThat(summary.currentBalance()).isEqualByComparingTo("500.00");
        assertThat(summary.totalHours()).isEqualByComparingTo("160.00");
        assertThat(summary.totalActualEarnings()).isEqualByComparingTo("8000.00");
        assertThat(summary.totalPaystubAmount()).isEqualByComparingTo("7000.00");
        assertThat(summary.totalDirectPaymentsGross()).isEqualByComparingTo("500.00");
        assertThat(summary.totalVendorFee()).isEqualByComparingTo("1600.00");
        assertThat(summary.totalEmployerMargin()).isEqualByComparingTo("6400.00");
        assertThat(summary.balanceByYear()).singleElement().satisfies(item -> {
            assertThat(item.name()).isEqualTo("2024");
            assertThat(item.amount()).isEqualByComparingTo("1000.00");
        });
        assertThat(summary.marginByProject()).singleElement().satisfies(margin -> {
            assertThat(margin.projectName()).isEqualTo("Payroll Project");
            assertThat(margin.vendorFeePerHour()).isEqualByComparingTo("10.00");
            assertThat(margin.employerMarginPerHour()).isEqualByComparingTo("40.00");
            assertThat(margin.monthlyBreakdown()).singleElement().satisfies(month -> {
                assertThat(month.month()).isEqualTo("2024-05");
                assertThat(month.employerMargin()).isEqualByComparingTo("6400.00");
            });
        });
    }
}