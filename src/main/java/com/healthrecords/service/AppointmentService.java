package com.healthrecords.service;

import com.healthrecords.model.Appointment;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    /**
     * Get all appointments - accessible only to admins
     */
    public List<Appointment> getAllAppointments() {
        User currentUser = getCurrentUser();
        if (currentUser.getRole() != UserRole.ROLE_ADMIN) {
            throw new AccessDeniedException("Only administrators can access all appointments");
        }
        return appointmentRepository.findAll();
    }

    /**
     * Get appointments by date range - accessible to admins for all appointments,
     * doctors for their appointments, patients for their own appointments
     */
    public List<Appointment> getAppointmentsByDateRange(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || end.isBefore(start)) {
            throw new IllegalArgumentException("A valid appointment date range is required");
        }
        User currentUser = getCurrentUser();
        List<Appointment> appointments;

        if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            appointments = appointmentRepository.findByDateRange(start, end);
        } else if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            appointments = appointmentRepository.findByDoctorAndDateRange(currentUser, start, end);
        } else {
            appointments = appointmentRepository.findByPatientAndDateRange(currentUser, start, end);
        }

        // Ensure we're not returning null
        return appointments != null ? appointments : new ArrayList<>();
    }

    /**
     * Get appointment by ID - with role-based access control
     */
    public Appointment getAppointmentById(Long id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Appointment not found with id: " + id));

        User currentUser = getCurrentUser();

        // Admins can access any appointment
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            return appointment;
        }

        // Doctors can access appointments where they are the doctor
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR &&
            appointment.getDoctor().getId().equals(currentUser.getId())) {
            return appointment;
        }

        // Patients can access only their own appointments
        if (currentUser.getRole() == UserRole.ROLE_PATIENT &&
            appointment.getPatient().getId().equals(currentUser.getId())) {
            return appointment;
        }

        throw new AccessDeniedException("You don't have permission to access this appointment");
    }

    /**
     * Create a new appointment
     */
    @Transactional
    public Appointment createAppointment(Appointment appointment) {

        User currentUser = getCurrentUser();

        // Validate required fields
        if (appointment.getAppointmentDateTime() == null) {

            throw new IllegalArgumentException("Appointment date/time is required");
        }

        if (appointment.getTitle() == null || appointment.getTitle().trim().isEmpty()) {

            throw new IllegalArgumentException("Appointment title is required");
        }

        // Validate doctor exists
        if (appointment.getDoctor() == null || appointment.getDoctor().getId() == null) {

            throw new IllegalArgumentException("Doctor is required");
        }

        User doctor = userRepository.findById(appointment.getDoctor().getId())
                .orElseThrow(() -> new EntityNotFoundException("Doctor not found"));

        if (doctor.getRole() != UserRole.ROLE_DOCTOR) {
            throw new IllegalArgumentException("Selected user is not a doctor");
        }
        appointment.setDoctor(doctor);

        if (!appointment.getAppointmentDateTime().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Appointment date/time must be in the future");
        }
        if (appointmentRepository.existsByDoctorAndAppointmentDateTimeAndStatusIn(
                doctor, appointment.getAppointmentDateTime(), activeAppointmentStatuses())) {
            throw new IllegalStateException("This doctor already has an appointment at that exact time");
        }

        // Set patient based on role
        if (currentUser.getRole() == UserRole.ROLE_PATIENT) {
            // Patients can only create appointments for themselves

            appointment.setPatient(currentUser);
            appointment.setStatus(Appointment.AppointmentStatus.PENDING); // Was REQUESTED

        } else if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            if (!doctor.getId().equals(currentUser.getId())) {
                throw new AccessDeniedException("Doctors can only schedule appointments under their own account");
            }
            // Doctors can schedule appointments for patients already linked to them
            if (appointment.getPatient() == null || appointment.getPatient().getId() == null) {

                throw new IllegalArgumentException("Patient is required");
            }

            User patient = userRepository.findById(appointment.getPatient().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Patient not found"));

            if (patient.getRole() != UserRole.ROLE_PATIENT) {
                throw new IllegalArgumentException("Selected user is not a patient");
            }
            if (!appointmentRepository.existsByDoctorAndPatient(currentUser, patient)) {
                throw new AccessDeniedException("Doctors can only schedule appointments for patients already linked to them");
            }

            appointment.setStatus(Appointment.AppointmentStatus.APPROVED); // Was CONFIRMED

        } else if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            // Admins can create appointments for any patient with any doctor
            if (appointment.getPatient() == null || appointment.getPatient().getId() == null) {

                throw new IllegalArgumentException("Patient is required");
            }

            User patient = userRepository.findById(appointment.getPatient().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Patient not found"));

            if (patient.getRole() != UserRole.ROLE_PATIENT) {

                throw new IllegalArgumentException("Selected user is not a patient");
            }

            appointment.setStatus(Appointment.AppointmentStatus.APPROVED); // Was CONFIRMED

        }

        // Ensure all required fields are set
        if (appointment.getIsVideoConsultation() == null) {

            appointment.setIsVideoConsultation(false);
        }

        // Set createdAt and updatedAt if they're null
        LocalDateTime now = LocalDateTime.now();
        if (appointment.getCreatedAt() == null) {

            appointment.setCreatedAt(now);
        }

        if (appointment.getUpdatedAt() == null) {

            appointment.setUpdatedAt(now);
        }

        // Double-check all required fields
        if (appointment.getPatient() == null) {
            throw new IllegalArgumentException("Patient is required");
        }

        if (appointment.getDoctor() == null) {
            throw new IllegalArgumentException("Doctor is required");
        }

        if (appointment.getAppointmentDateTime() == null) {
            throw new IllegalArgumentException("Appointment date/time is required");
        }

        if (appointment.getTitle() == null || appointment.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Title is required");
        }

        if (appointment.getStatus() == null) {
            throw new IllegalArgumentException("Status is required");
        }

        Appointment savedAppointment = appointmentRepository.save(appointment);

        // Create notification if appointment is requested by a patient
        if (savedAppointment.getStatus() == Appointment.AppointmentStatus.PENDING) {
            notificationService.createAppointmentRequestNotification(savedAppointment);
        } else if (savedAppointment.getStatus() == Appointment.AppointmentStatus.APPROVED) {
            notificationService.createAppointmentConfirmationNotification(savedAppointment);
        }

        return savedAppointment;
    }

    /**
     * Update an appointment with role-based permissions
     */
    @Transactional
    public Appointment updateAppointment(Long id, Appointment appointmentDetails) {
        Appointment appointment = getAppointmentById(id);
        User currentUser = getCurrentUser();
        Appointment.AppointmentStatus previousStatus = appointment.getStatus();

        if (currentUser.getRole() == UserRole.ROLE_PATIENT) {
            if (appointmentDetails.getDescription() != null) {
                appointment.setDescription(appointmentDetails.getDescription());
            }
            if (appointmentDetails.getStatus() != null
                    && appointmentDetails.getStatus() != previousStatus) {
                if (appointmentDetails.getStatus() != Appointment.AppointmentStatus.CANCELLED
                        || (previousStatus != Appointment.AppointmentStatus.PENDING
                        && previousStatus != Appointment.AppointmentStatus.APPROVED)) {
                    throw new AccessDeniedException("Patients may only cancel pending or approved appointments");
                }
                appointment.setStatus(Appointment.AppointmentStatus.CANCELLED);
            }
        } else {
            if (appointmentDetails.getAppointmentDateTime() != null
                    && !appointmentDetails.getAppointmentDateTime().equals(appointment.getAppointmentDateTime())) {
                if (!appointmentDetails.getAppointmentDateTime().isAfter(LocalDateTime.now())) {
                    throw new IllegalArgumentException("Rescheduled appointment must be in the future");
                }
                appointment.setAppointmentDateTime(appointmentDetails.getAppointmentDateTime());
            }
            if (appointmentDetails.getTitle() != null && !appointmentDetails.getTitle().isBlank()) {
                appointment.setTitle(appointmentDetails.getTitle().trim());
            }
            if (appointmentDetails.getDescription() != null) {
                appointment.setDescription(appointmentDetails.getDescription());
            }
            if (appointmentDetails.getNotes() != null) {
                appointment.setNotes(appointmentDetails.getNotes());
            }
            if (appointmentDetails.getIsVideoConsultation() != null) {
                appointment.setIsVideoConsultation(appointmentDetails.getIsVideoConsultation());
            }
            if (appointmentDetails.getMeetingLink() != null) {
                appointment.setMeetingLink(appointmentDetails.getMeetingLink());
            }

            if (appointmentDetails.getStatus() != null
                    && appointmentDetails.getStatus() != previousStatus) {
                if (!isValidStatusTransition(previousStatus, appointmentDetails.getStatus())) {
                    throw new IllegalStateException("Invalid appointment status transition: "
                            + previousStatus + " -> " + appointmentDetails.getStatus());
                }
                appointment.setStatus(appointmentDetails.getStatus());
            }

            if (currentUser.getRole() == UserRole.ROLE_ADMIN
                    && appointmentDetails.getDoctor() != null
                    && appointmentDetails.getDoctor().getId() != null
                    && !appointmentDetails.getDoctor().getId().equals(appointment.getDoctor().getId())) {
                User doctor = userRepository.findById(appointmentDetails.getDoctor().getId())
                        .orElseThrow(() -> new EntityNotFoundException("Doctor not found"));
                if (doctor.getRole() != UserRole.ROLE_DOCTOR) {
                    throw new IllegalArgumentException("Selected user is not a doctor");
                }
                appointment.setDoctor(doctor);
            }
        }

        if (activeAppointmentStatuses().contains(appointment.getStatus())
                && appointmentRepository.existsByDoctorAndAppointmentDateTimeAndStatusInAndIdNot(
                appointment.getDoctor(), appointment.getAppointmentDateTime(),
                activeAppointmentStatuses(), appointment.getId())) {
            throw new IllegalStateException("This doctor already has an appointment at that exact time");
        }

        Appointment saved = appointmentRepository.save(appointment);
        if (saved.getStatus() != previousStatus) {
            if (saved.getStatus() == Appointment.AppointmentStatus.APPROVED) {
                notificationService.createAppointmentConfirmationNotification(saved);
            } else if (saved.getStatus() == Appointment.AppointmentStatus.CANCELLED) {
                notificationService.createAppointmentCancellationNotification(saved);
            }
        }
        return saved;
    }

    private Set<Appointment.AppointmentStatus> activeAppointmentStatuses() {
        return Set.of(Appointment.AppointmentStatus.PENDING, Appointment.AppointmentStatus.APPROVED);
    }

    private boolean isValidStatusTransition(
            Appointment.AppointmentStatus current,
            Appointment.AppointmentStatus requested) {
        if (current == requested) return true;
        return switch (current) {
            case PENDING -> requested == Appointment.AppointmentStatus.APPROVED
                    || requested == Appointment.AppointmentStatus.CANCELLED;
            case APPROVED -> requested == Appointment.AppointmentStatus.COMPLETED
                    || requested == Appointment.AppointmentStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    /**
     * Delete an appointment - only admins and doctors can delete appointments
     */
    @Transactional
    public void deleteAppointment(Long id) {
        Appointment appointment = getAppointmentById(id); // This checks permissions
        User currentUser = getCurrentUser();

        if (currentUser.getRole() == UserRole.ROLE_PATIENT) {
            throw new AccessDeniedException("Patients cannot delete appointments");
        }

        appointmentRepository.delete(appointment);
    }

    /**
     * Get appointments for the current user
     */
    public List<Appointment> getMyAppointments() {
        User currentUser = getCurrentUser();

        if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            return appointmentRepository.findByDoctor(currentUser);
        } else if (currentUser.getRole() == UserRole.ROLE_PATIENT) {
            return appointmentRepository.findByPatient(currentUser);
        } else {
            throw new AccessDeniedException("Invalid role for this operation");
        }
    }

    /**
     * Get upcoming appointments for the current user
     */
    public List<Appointment> getMyUpcomingAppointments() {
        User currentUser = getCurrentUser();
        LocalDateTime now = LocalDateTime.now();
        List<Appointment> appointments;

        if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            appointments = appointmentRepository.findByDoctorAndAppointmentDateTimeAfterAndStatusIn(
                    currentUser, now, activeAppointmentStatuses());
        } else if (currentUser.getRole() == UserRole.ROLE_PATIENT) {
            appointments = appointmentRepository.findByPatientAndAppointmentDateTimeAfterAndStatusIn(
                    currentUser, now, activeAppointmentStatuses());
        } else if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            // Admins see upcoming pending/approved appointments only.
            appointments = appointmentRepository.findByDateRange(now, now.plusMonths(1)).stream()
                    .filter(a -> activeAppointmentStatuses().contains(a.getStatus())).toList();
        } else {
            throw new AccessDeniedException("Invalid role for this operation");
        }

        // Ensure we're not returning null
        return appointments != null ? appointments : new ArrayList<>();
    }

    /**
     * Confirm an appointment - only doctors and admins can confirm appointments
     */
    @Transactional
    public Appointment confirmAppointment(Long id) {
        Appointment appointment = getAppointmentById(id); // This checks permissions
        User currentUser = getCurrentUser();

        if (currentUser.getRole() != UserRole.ROLE_DOCTOR
                || !appointment.getDoctor().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Only the assigned doctor can approve this appointment");
        }

        // Only pending appointments can be confirmed
        if (appointment.getStatus() != Appointment.AppointmentStatus.PENDING) { // Was REQUESTED

            throw new IllegalStateException("Only pending appointments can be confirmed");
        }

        appointment.setStatus(Appointment.AppointmentStatus.APPROVED); // Was CONFIRMED
        Appointment savedAppointment = appointmentRepository.save(appointment);

        // Mark the doctor's request alert as read and notify both parties.
        notificationService.markAppointmentRequestAsRead(savedAppointment, currentUser);
        notificationService.createAppointmentConfirmationNotification(savedAppointment);
        notificationService.createDoctorAppointmentDecisionNotification(savedAppointment, true, null);

        return savedAppointment;
    }

    /**
     * Reject an appointment - only doctors and admins can reject appointments
     */
    @Transactional
    public Appointment rejectAppointment(Long id, String reason) {
        Appointment appointment = getAppointmentById(id); // This checks permissions
        User currentUser = getCurrentUser();

        if (currentUser.getRole() != UserRole.ROLE_DOCTOR
                || !appointment.getDoctor().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Only the assigned doctor can reject this appointment");
        }

        // Only pending appointments can be rejected
        if (appointment.getStatus() != Appointment.AppointmentStatus.PENDING) { // Was REQUESTED

            throw new IllegalStateException("Only pending appointments can be rejected");
        }

        appointment.setStatus(Appointment.AppointmentStatus.CANCELLED);
        appointment.setNotes(appointment.getNotes() != null ?
                            appointment.getNotes() + "\n\nRejection reason: " + reason :
                            "Rejection reason: " + reason);

        Appointment savedAppointment = appointmentRepository.save(appointment);

        // Mark the doctor's request alert as read and notify both parties.
        notificationService.markAppointmentRequestAsRead(savedAppointment, currentUser);
        notificationService.createAppointmentRejectionNotification(savedAppointment, reason);
        notificationService.createDoctorAppointmentDecisionNotification(savedAppointment, false, reason);

        return savedAppointment;
    }

    /**
     * Get the current authenticated user
     */
    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

}
