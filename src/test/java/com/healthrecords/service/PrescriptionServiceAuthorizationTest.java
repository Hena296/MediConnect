package com.healthrecords.service;

import com.healthrecords.model.MedicalRecord;
import com.healthrecords.model.Prescription;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.repository.MedicalRecordRepository;
import com.healthrecords.repository.PrescriptionRepository;
import com.healthrecords.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class PrescriptionServiceAuthorizationTest {

    @Test
    void patientCannotReadAnotherPatientsPrescription() {
        PrescriptionRepository prescriptions = mock(PrescriptionRepository.class);
        MedicalRecordRepository records = mock(MedicalRecordRepository.class);
        UserRepository users = mock(UserRepository.class);
        FileStorageService storage = mock(FileStorageService.class);
        PrescriptionService service = new PrescriptionService(prescriptions, records, users, storage);

        User owner = user(1L, "owner@example.test", UserRole.ROLE_PATIENT);
        User other = user(2L, "other@example.test", UserRole.ROLE_PATIENT);
        User doctor = user(3L, "doctor@example.test", UserRole.ROLE_DOCTOR);
        MedicalRecord record = new MedicalRecord();
        record.setPatient(owner);
        record.setDoctor(doctor);
        Prescription prescription = new Prescription();
        prescription.setId(100L);
        prescription.setMedicalRecord(record);

        when(users.findByEmail(other.getEmail())).thenReturn(Optional.of(other));
        when(prescriptions.findById(100L)).thenReturn(Optional.of(prescription));

        assertThrows(AccessDeniedException.class,
                () -> service.getPrescriptionById(100L, other.getEmail()));
    }

    private static User user(Long id, String email, UserRole role) {
        return User.builder().id(id).firstName("Test").lastName("User")
                .email(email).password("not-used").role(role).build();
    }
}
