package com.payroll.reconciliation.service;

import com.payroll.reconciliation.dto.InsuranceRateDtos.InsuranceRateRequest;
import com.payroll.reconciliation.dto.InsuranceRateDtos.InsuranceRateResponse;
import com.payroll.reconciliation.entity.InsuranceRate;
import com.payroll.reconciliation.entity.MonthlyEntry;
import com.payroll.reconciliation.entity.Project;
import com.payroll.reconciliation.repository.InsuranceRateRepository;
import com.payroll.reconciliation.repository.MonthlyEntryRepository;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InsuranceRateServiceTest {

    @Mock
    private InsuranceRateRepository repository;

    @Mock
    private MonthlyEntryRepository monthlyEntries;

    @Mock
    private YearlyBalanceService yearlyBalanceService;

    private InsuranceRateService service;

    @BeforeEach
    void setUp() {
        service = new InsuranceRateService(repository, monthlyEntries, new BalanceCalculationService(),
                yearlyBalanceService);
    }

    @Test
    void createClosesPreviousOpenRateAtMonthBeforeNewRate() {
        InsuranceRate previous = new InsuranceRate();
        previous.setEffectiveFrom(LocalDate.of(2023, 9, 1));
        previous.setMonthlyAmount(new BigDecimal("75.00"));
        when(repository.findByEffectiveToIsNull()).thenReturn(Optional.of(previous));
        doAnswer(invocation -> invocation.getArgument(0)).when(repository).save(any(InsuranceRate.class));

        InsuranceRateResponse response = service.create(new InsuranceRateRequest(
                LocalDate.of(2024, 9, 1), null, new BigDecimal("90.00"), "new plan"));

        assertThat(previous.getEffectiveTo()).isEqualTo(LocalDate.of(2024, 8, 1));
        assertThat(response.effectiveFrom()).isEqualTo(LocalDate.of(2024, 9, 1));
        assertThat(response.monthlyAmount()).isEqualByComparingTo("90.00");
        verify(repository).save(previous);
        verify(repository, times(2)).save(any(InsuranceRate.class));
    }

    @Test
    void rateLookupReturnsZeroForProjectsWithoutLcaAndReturnsActiveRateOtherwise() {
        Project projectWithoutLca = new Project();
        projectWithoutLca.setLcaAmount(BigDecimal.ZERO);
        Project projectWithLca = new Project();
        projectWithLca.setLcaAmount(new BigDecimal("7000.00"));
        InsuranceRate rate = new InsuranceRate();
        rate.setMonthlyAmount(new BigDecimal("80.00"));
        when(repository.findRatesForMonth(LocalDate.of(2024, 5, 1))).thenReturn(List.of(rate));

        BigDecimal noLcaRate = service.getRateForMonth(LocalDate.of(2024, 5, 1), projectWithoutLca);
        BigDecimal activeRate = service.getRateForMonth(LocalDate.of(2024, 5, 1), projectWithLca);

        assertThat(noLcaRate).isEqualByComparingTo("0.00");
        assertThat(activeRate).isEqualByComparingTo("80.00");
        verify(repository).findRatesForMonth(LocalDate.of(2024, 5, 1));
    }

    @Test
    void recalculateAllReappliesRatesToEntriesAndRefreshesYearlyBalances() {
        Project insuredProject = new Project();
        insuredProject.setLcaAmount(new BigDecimal("7000.00"));
        Project nonLcaProject = new Project();
        nonLcaProject.setLcaAmount(BigDecimal.ZERO);
        MonthlyEntry insuredEntry = entry(insuredProject, LocalDate.of(2024, 5, 1), "160", "50", "7000");
        MonthlyEntry nonLcaEntry = entry(nonLcaProject, LocalDate.of(2024, 6, 1), "100", "40", "3500");
        InsuranceRate rate = new InsuranceRate();
        rate.setMonthlyAmount(new BigDecimal("100.00"));
        when(monthlyEntries.findAllWithProject()).thenReturn(List.of(insuredEntry, nonLcaEntry));
        when(repository.findRatesForMonth(LocalDate.of(2024, 5, 1))).thenReturn(List.of(rate));
        doAnswer(invocation -> invocation.getArgument(0)).when(monthlyEntries).save(any(MonthlyEntry.class));

        int updated = service.recalculateAll();

        assertThat(updated).isEqualTo(2);
        assertThat(insuredEntry.getInsuranceDeduction()).isEqualByComparingTo("100.00");
        assertThat(insuredEntry.getMonthlyBalance()).isEqualByComparingTo("900.00");
        assertThat(nonLcaEntry.getInsuranceDeduction()).isEqualByComparingTo("0.00");
        assertThat(nonLcaEntry.getMonthlyBalance()).isEqualByComparingTo("500.00");
        verify(monthlyEntries).save(insuredEntry);
        verify(monthlyEntries).save(nonLcaEntry);
        verify(yearlyBalanceService).recalculate();
    }

    private MonthlyEntry entry(Project project, LocalDate month, String hours, String hourlyRate, String paystub) {
        MonthlyEntry entry = new MonthlyEntry();
        entry.setProject(project);
        entry.setMonth(month);
        entry.setHoursWorked(new BigDecimal(hours));
        entry.setEmployeeHourlyRate(new BigDecimal(hourlyRate));
        entry.setPaystubAmountReceived(new BigDecimal(paystub));
        return entry;
    }
}