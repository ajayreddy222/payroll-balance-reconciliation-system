package com.payroll.reconciliation.service;

import com.payroll.reconciliation.dto.MonthlyEntryDtos.MonthlyEntryRequest;
import com.payroll.reconciliation.dto.MonthlyEntryDtos.MonthlyEntryResponse;
import com.payroll.reconciliation.entity.MonthlyEntry;
import com.payroll.reconciliation.entity.Project;
import com.payroll.reconciliation.repository.MonthlyEntryRepository;
import com.payroll.reconciliation.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MonthlyEntryServiceTest {

    @Mock
    private MonthlyEntryRepository entries;

    @Mock
    private ProjectRepository projects;

    @Mock
    private InsuranceRateService insuranceRateService;

    @Mock
    private YearlyBalanceService yearlyBalanceService;

    private MonthlyEntryService service;

    @BeforeEach
    void setUp() {
        service = new MonthlyEntryService(entries, projects, new BalanceCalculationService(),
                insuranceRateService, yearlyBalanceService);
    }

    @Test
    void upsertCreatesEntryAppliesInsuranceCalculatesBalanceAndRecalculatesYearlyTotals() {
        Project project = project();
        when(projects.findById(7L)).thenReturn(Optional.of(project));
        when(entries.findByProjectIdAndMonth(7L, LocalDate.of(2024, 5, 1))).thenReturn(Optional.empty());
        when(insuranceRateService.getRateForMonth(LocalDate.of(2024, 5, 1), project))
                .thenReturn(new BigDecimal("100.00"));
        doAnswer(invocation -> invocation.getArgument(0)).when(entries).save(any(MonthlyEntry.class));

        MonthlyEntryResponse response = service.upsert(request(LocalDate.of(2024, 5, 1), "160", "50", "7000"));

        assertThat(response.projectId()).isEqualTo(7L);
        assertThat(response.projectName()).isEqualTo("Payroll Project");
        assertThat(response.actualEarnings()).isEqualByComparingTo("8000.00");
        assertThat(response.insuranceDeduction()).isEqualByComparingTo("100.00");
        assertThat(response.monthlyBalance()).isEqualByComparingTo("900.00");
        verify(yearlyBalanceService).recalculate();
    }

    @Test
    void upsertUpdatesExistingEntryForSameProjectAndMonth() {
        Project project = project();
        MonthlyEntry existing = new MonthlyEntry();
        existing.setId(11L);
        existing.setProject(project);
        when(projects.findById(7L)).thenReturn(Optional.of(project));
        when(entries.findByProjectIdAndMonth(7L, LocalDate.of(2024, 5, 1))).thenReturn(Optional.of(existing));
        when(insuranceRateService.getRateForMonth(LocalDate.of(2024, 5, 1), project)).thenReturn(BigDecimal.ZERO);
        when(entries.save(existing)).thenReturn(existing);

        MonthlyEntryResponse response = service.upsert(request(LocalDate.of(2024, 5, 1), "80", "50", "3000"));

        assertThat(response.id()).isEqualTo(11L);
        assertThat(response.monthlyBalance()).isEqualByComparingTo("1000.00");
        verify(entries).save(existing);
        verify(yearlyBalanceService).recalculate();
    }

    @Test
    void updateReappliesInsuranceAndRecalculatesYearlyTotals() {
        Project project = project();
        MonthlyEntry existing = new MonthlyEntry();
        existing.setId(11L);
        existing.setProject(project);
        when(entries.findById(11L)).thenReturn(Optional.of(existing));
        when(projects.findById(7L)).thenReturn(Optional.of(project));
        when(insuranceRateService.getRateForMonth(LocalDate.of(2024, 6, 1), project))
                .thenReturn(new BigDecimal("25.00"));
        when(entries.save(existing)).thenReturn(existing);

        MonthlyEntryResponse response = service.update(11L,
                request(LocalDate.of(2024, 6, 1), "100", "40", "3500"));

        assertThat(response.insuranceDeduction()).isEqualByComparingTo("25.00");
        assertThat(response.monthlyBalance()).isEqualByComparingTo("475.00");
        verify(yearlyBalanceService).recalculate();
    }

    @Test
    void deleteRemovesEntryAndRecalculatesYearlyTotals() {
        service.delete(11L);

        verify(entries).deleteById(11L);
        verify(yearlyBalanceService).recalculate();
        verify(entries, never()).save(any(MonthlyEntry.class));
    }

    private Project project() {
        Project project = new Project();
        project.setId(7L);
        project.setProjectName("Payroll Project");
        project.setClientName("Client");
        project.setVendorName("Vendor");
        project.setLcaAmount(new BigDecimal("7000.00"));
        return project;
    }

    private MonthlyEntryRequest request(LocalDate month, String hours, String rate, String paystub) {
        return new MonthlyEntryRequest(7L, month, new BigDecimal(hours), new BigDecimal(rate),
                new BigDecimal(paystub), "test entry");
    }
}