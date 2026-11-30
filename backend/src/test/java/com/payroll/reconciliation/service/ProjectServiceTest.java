package com.payroll.reconciliation.service;

import com.payroll.reconciliation.dto.ProjectDtos.ProjectRequest;
import com.payroll.reconciliation.dto.ProjectDtos.ProjectResponse;
import com.payroll.reconciliation.entity.Project;
import com.payroll.reconciliation.repository.ProjectRepository;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projects;

    private ProjectService service;

    @BeforeEach
    void setUp() {
        service = new ProjectService(projects);
    }

    @Test
    void createMapsFieldsAndDefaultsOptionalValues() {
        when(projects.save(any(Project.class))).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            project.setId(5L);
            return project;
        });

        ProjectResponse response = service.create(request(null, null, null, null));

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.clientName()).isEqualTo("Client");
        assertThat(response.vendorName()).isEqualTo("Vendor");
        assertThat(response.projectName()).isEqualTo("Project A");
        assertThat(response.employeeHourlyRate()).isEqualByComparingTo("120.00");
        assertThat(response.vendorFeePercentage()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.eightyTwentyRate()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.lcaAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.startDate()).isEqualTo(LocalDate.of(2024, 1, 1));
        assertThat(response.active()).isTrue();
    }

    @Test
    void updateChangesExistingProjectFields() {
        Project existing = new Project();
        existing.setId(8L);
        when(projects.findById(8L)).thenReturn(Optional.of(existing));

        ProjectResponse response = service.update(8L,
                request("12.50", "80.00", "7000.00", false));

        assertThat(response.id()).isEqualTo(8L);
        assertThat(response.vendorFeePercentage()).isEqualByComparingTo("12.50");
        assertThat(response.eightyTwentyRate()).isEqualByComparingTo("80.00");
        assertThat(response.lcaAmount()).isEqualByComparingTo("7000.00");
        assertThat(response.active()).isFalse();
        assertThat(existing.getProjectName()).isEqualTo("Project A");
    }

    @Test
    void listMapsRepositoryProjectsToResponses() {
        Project project = new Project();
        project.setId(3L);
        project.setClientName("Client");
        project.setVendorName("Vendor");
        project.setProjectName("Project A");
        project.setEmployeeHourlyRate(new BigDecimal("120.00"));
        project.setStartDate(LocalDate.of(2024, 1, 1));
        when(projects.findAll()).thenReturn(List.of(project));

        List<ProjectResponse> response = service.list();

        assertThat(response).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(3L);
            assertThat(item.projectName()).isEqualTo("Project A");
            assertThat(item.vendorFeePercentage()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(item.active()).isTrue();
        });
    }

    private ProjectRequest request(String vendorFee, String eightyTwentyRate, String lcaAmount, Boolean active) {
        return new ProjectRequest("Client", "Vendor", "Project A", new BigDecimal("120.00"),
                vendorFee == null ? null : new BigDecimal(vendorFee),
                eightyTwentyRate == null ? null : new BigDecimal(eightyTwentyRate),
                lcaAmount == null ? null : new BigDecimal(lcaAmount),
                LocalDate.of(2024, 1, 1), null, active);
    }
}