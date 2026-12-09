package com.healthrecords.service;

import com.healthrecords.model.LabReport;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.repository.LabReportRepository;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.repository.MedicalRecordRepository;
import com.healthrecords.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class LabReportServiceAuthorizationTest {

    @Test
    void patientCannotReadAnotherPatientsLabReport() {
        LabReportRepository reports = mock(LabReportRepository.class);
        MedicalRecordRepository records = mock(MedicalRecordRepository.class);
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        UserRepository users = mock(UserRepository.class);
        FileStorageService storage = mock(FileStorageService.class);
        LabReportService service = new LabReportService(reports, appointments, records, users, storage);

        User owner = user(1L, "owner@example.test", UserRole.ROLE_PATIENT);
        User other = user(2L, "other@example.test", UserRole.ROLE_PATIENT);
        User doctor = user(3L, "doctor@example.test", UserRole.ROLE_DOCTOR);
        LabReport report = new LabReport();
        report.setId(70L);
        report.setPatient(owner);
        report.setDoctor(doctor);

        when(users.findByEmail(other.getEmail())).thenReturn(Optional.of(other));
        when(reports.findById(70L)).thenReturn(Optional.of(report));

        assertThrows(AccessDeniedException.class,
                () -> service.getLabReportById(70L, other.getEmail()));
    }

    @Test
    void doctorCannotDeleteAnotherDoctorsLabReport() {
        LabReportRepository reports = mock(LabReportRepository.class);
        MedicalRecordRepository records = mock(MedicalRecordRepository.class);
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        UserRepository users = mock(UserRepository.class);
        FileStorageService storage = mock(FileStorageService.class);
        LabReportService service = new LabReportService(reports, appointments, records, users, storage);

        User owner = user(1L, "owner@example.test", UserRole.ROLE_PATIENT);
        User assignedDoctor = user(3L, "assigned@example.test", UserRole.ROLE_DOCTOR);
        User otherDoctor = user(4L, "other.doctor@example.test", UserRole.ROLE_DOCTOR);
        LabReport report = new LabReport();
        report.setId(71L);
        report.setPatient(owner);
        report.setDoctor(assignedDoctor);

        when(users.findByEmail(otherDoctor.getEmail())).thenReturn(Optional.of(otherDoctor));
        when(reports.findById(71L)).thenReturn(Optional.of(report));

        assertThrows(AccessDeniedException.class,
                () -> service.deleteLabReport(71L, otherDoctor.getEmail()));
        verify(reports, never()).delete(any(LabReport.class));
    }

    private static User user(Long id, String email, UserRole role) {
        return User.builder().id(id).firstName("Test").lastName("User")
                .email(email).password("not-used").role(role).build();
    }
}
