package com.healthrecords.service;

import com.healthrecords.model.Appointment;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AppointmentServiceAuthorizationTest {

    @Test
    void doctorCannotScheduleForUnlinkedPatient() {
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        UserRepository users = mock(UserRepository.class);
        NotificationService notifications = mock(NotificationService.class);
        AppointmentService service = new AppointmentService(appointments, users, notifications);

        User doctor = user(1L, "doctor@example.test", UserRole.ROLE_DOCTOR);
        User patient = user(2L, "patient@example.test", UserRole.ROLE_PATIENT);

        when(users.findByEmail(doctor.getEmail())).thenReturn(Optional.of(doctor));
        when(users.findById(doctor.getId())).thenReturn(Optional.of(doctor));
        when(users.findById(patient.getId())).thenReturn(Optional.of(patient));
        when(appointments.existsByDoctorAndPatient(doctor, patient)).thenReturn(false);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(doctor.getEmail(), "n/a"));

        Appointment appointment = Appointment.builder()
                .doctor(doctor)
                .patient(patient)
                .appointmentDateTime(LocalDateTime.now().plusDays(1))
                .title("Follow-up")
                .build();

        try {
            assertThrows(AccessDeniedException.class,
                    () -> service.createAppointment(appointment));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static User user(Long id, String email, UserRole role) {
        return User.builder().id(id).firstName("Test").lastName("User")
                .email(email).password("not-used").role(role).build();
    }
}
