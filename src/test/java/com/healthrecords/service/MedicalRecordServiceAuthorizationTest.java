package com.healthrecords.service;

import com.healthrecords.model.MedicalRecord;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.repository.MedicalRecordRepository;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MedicalRecordServiceAuthorizationTest {

    private MedicalRecordRepository recordRepository;
    private UserRepository userRepository;
    private AppointmentRepository appointmentRepository;
    private MedicalRecordService service;

    private User patient;
    private User otherPatient;
    private User doctor;
    private User otherDoctor;
    private User admin;

    @BeforeEach
    void setUp() {
        recordRepository = mock(MedicalRecordRepository.class);
        userRepository = mock(UserRepository.class);
        appointmentRepository = mock(AppointmentRepository.class);
        service = new MedicalRecordService(recordRepository, appointmentRepository, userRepository);

        patient = user(1L, "patient@example.test", UserRole.ROLE_PATIENT);
        otherPatient = user(2L, "other.patient@example.test", UserRole.ROLE_PATIENT);
        doctor = user(3L, "doctor@example.test", UserRole.ROLE_DOCTOR);
        otherDoctor = user(4L, "other.doctor@example.test", UserRole.ROLE_DOCTOR);
        admin = user(5L, "admin@example.test", UserRole.ROLE_ADMIN);
        lenient().when(userRepository.findById(1L)).thenReturn(Optional.of(patient));
        lenient().when(userRepository.findById(2L)).thenReturn(Optional.of(otherPatient));
        lenient().when(userRepository.findById(3L)).thenReturn(Optional.of(doctor));
        lenient().when(userRepository.findById(4L)).thenReturn(Optional.of(otherDoctor));
        lenient().when(userRepository.findById(5L)).thenReturn(Optional.of(admin));
    }

    @Test
    void patientOnlyGetsTheirOwnRecords() {
        MedicalRecord own = record(10L, patient, doctor);
        when(userRepository.findByEmail(patient.getEmail())).thenReturn(Optional.of(patient));
        when(recordRepository.findByPatient(patient)).thenReturn(List.of(own));

        assertEquals(List.of(own), service.getAllMedicalRecords(patient.getEmail()));
        verify(recordRepository).findByPatient(patient);
        verify(recordRepository, never()).findAll();
    }

    @Test
    void patientCannotReadAnotherPatientsRecord() {
        MedicalRecord privateRecord = record(11L, otherPatient, doctor);
        when(userRepository.findByEmail(patient.getEmail())).thenReturn(Optional.of(patient));
        when(recordRepository.findById(11L)).thenReturn(Optional.of(privateRecord));

        assertThrows(AccessDeniedException.class,
                () -> service.getMedicalRecordById(11L, patient.getEmail()));
    }

    @Test
    void doctorOnlyGetsRecordsAssignedToThem() {
        MedicalRecord assigned = record(12L, patient, doctor);
        when(userRepository.findByEmail(doctor.getEmail())).thenReturn(Optional.of(doctor));
        when(recordRepository.findByDoctor(doctor)).thenReturn(List.of(assigned));

        assertEquals(List.of(assigned), service.getAllMedicalRecords(doctor.getEmail()));
        verify(recordRepository).findByDoctor(doctor);
    }

    @Test
    void doctorCannotReadRecordAssignedToAnotherDoctor() {
        MedicalRecord assignedToOtherDoctor = record(13L, patient, otherDoctor);
        when(userRepository.findByEmail(doctor.getEmail())).thenReturn(Optional.of(doctor));
        when(recordRepository.findById(13L)).thenReturn(Optional.of(assignedToOtherDoctor));

        assertThrows(AccessDeniedException.class,
                () -> service.getMedicalRecordById(13L, doctor.getEmail()));
    }

    @Test
    void administratorCanReadAllRecords() {
        MedicalRecord one = record(14L, patient, doctor);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(recordRepository.findAll()).thenReturn(List.of(one));

        assertEquals(List.of(one), service.getAllMedicalRecords(admin.getEmail()));
        verify(recordRepository).findAll();
    }

    private static User user(Long id, String email, UserRole role) {
        return User.builder()
                .id(id)
                .firstName("Test")
                .lastName("User")
                .email(email)
                .password("not-used")
                .role(role)
                .build();
    }

    private static MedicalRecord record(Long id, User patient, User doctor) {
        MedicalRecord record = new MedicalRecord();
        record.setId(id);
        record.setPatient(patient);
        record.setDoctor(doctor);
        record.setDiagnosis("Test diagnosis");
        return record;
    }
}
