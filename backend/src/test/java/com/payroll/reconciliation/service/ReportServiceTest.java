package com.payroll.reconciliation.service;

import com.payroll.reconciliation.entity.MonthlyEntry;
import com.payroll.reconciliation.entity.Project;
import com.payroll.reconciliation.repository.MonthlyEntryRepository;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private MonthlyEntryRepository entries;

    private ReportService service;

    @BeforeEach
    void setUp() {
        service = new ReportService(entries);
    }

    @Test
    void retrievesMonthlyQuarterlyAndYearlyEntriesUsingExpectedRanges() {
        List<MonthlyEntry> monthlyRows = List.of();
        List<MonthlyEntry> quarterlyRows = List.of();
        List<MonthlyEntry> yearlyRows = List.of();
        when(entries.findByMonthBetweenOrderByMonthAsc(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 29)))
                .thenReturn(monthlyRows);
        when(entries.findByMonthBetweenOrderByMonthAsc(LocalDate.of(2024, 10, 1), LocalDate.of(2024, 12, 31)))
                .thenReturn(quarterlyRows);
        when(entries.findByYearWithProject(2024)).thenReturn(yearlyRows);

        assertThat(service.monthly(2024, 2)).isSameAs(monthlyRows);
        assertThat(service.quarterly(2024, 4)).isSameAs(quarterlyRows);
        assertThat(service.yearly(2024)).isSameAs(yearlyRows);

        verify(entries).findByMonthBetweenOrderByMonthAsc(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 29));
        verify(entries).findByMonthBetweenOrderByMonthAsc(LocalDate.of(2024, 10, 1), LocalDate.of(2024, 12, 31));
        verify(entries).findByYearWithProject(2024);
    }

    @Test
    void excelReportContainsTitleHeadersAndEntryValues() throws Exception {
        byte[] report = service.excel(List.of(entry()), "May Payroll");

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(report))) {
            var sheet = workbook.getSheet("May Payroll");
            assertThat(sheet).isNotNull();
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Month");
            assertThat(sheet.getRow(0).getCell(10).getStringCellValue()).isEqualTo("Notes");
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("2024-05-01");
            assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("Project A");
            assertThat(sheet.getRow(1).getCell(4).getNumericCellValue()).isEqualTo(160.0);
            assertThat(sheet.getRow(1).getCell(10).getStringCellValue()).isEqualTo("May notes");
        }
    }

    @Test
    void pdfReportProducesPdfDocumentBytes() {
        byte[] report = service.pdf(List.of(entry()), "May Payroll");

        assertThat(report).isNotEmpty();
        assertThat(new String(report, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }

    private MonthlyEntry entry() {
        Project project = new Project();
        project.setProjectName("Project A");
        project.setClientName("Client");
        project.setVendorName("Vendor");

        MonthlyEntry entry = new MonthlyEntry();
        entry.setProject(project);
        entry.setMonth(LocalDate.of(2024, 5, 1));
        entry.setHoursWorked(new BigDecimal("160.00"));
        entry.setEmployeeHourlyRate(new BigDecimal("50.00"));
        entry.setActualEarnings(new BigDecimal("8000.00"));
        entry.setPaystubAmountReceived(new BigDecimal("7000.00"));
        entry.setInsuranceDeduction(new BigDecimal("100.00"));
        entry.setMonthlyBalance(new BigDecimal("900.00"));
        entry.setNotes("May notes");
        return entry;
    }
}