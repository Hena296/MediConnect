package com.healthrecords.service;

import com.healthrecords.model.Appointment;
import com.healthrecords.model.Notification;
import com.healthrecords.model.User;
import com.healthrecords.repository.NotificationRepository;
import com.healthrecords.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;
import java.time.Instant;
import java.time.Duration;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    // Simple cache for unread notification counts
    private final Map<Long, Long> unreadCountCache = new ConcurrentHashMap<>();
    private final Map<Long, Instant> cacheTimestamps = new ConcurrentHashMap<>();
    private static final Duration CACHE_DURATION = Duration.ofMinutes(2); // Cache for 2 minutes

    /**
     * Get all notifications for the current user
     */
    public List<Notification> getMyNotifications() {
        User currentUser = getCurrentUser();
        return notificationRepository.findByUserOrderByCreatedAtDesc(currentUser);
    }

    /**
     * Get unread notifications for the current user
     */
    public List<Notification> getMyUnreadNotifications() {
        User currentUser = getCurrentUser();
        return notificationRepository.findByUserAndIsRead(currentUser, false);
    }

    /**
     * Get notification by ID with access control
     */
    public Notification getNotificationById(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Notification not found with id: " + id));

        User currentUser = getCurrentUser();

        // Users can only access their own notifications
        if (!notification.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You don't have permission to access this notification");
        }

        return notification;
    }

    /**
     * Mark a notification as read
     */
    @Transactional
    public Notification markAsRead(Long id) {
        Notification notification = getNotificationById(id);
        notification.setIsRead(true);

        // Invalidate cache for this user
        Long userId = notification.getUser().getId();
        unreadCountCache.remove(userId);
        cacheTimestamps.remove(userId);

        return notificationRepository.save(notification);
    }

    /**
     * Mark all notifications as read for the current user
     */
    @Transactional
    public void markAllAsRead() {
        User currentUser = getCurrentUser();
        List<Notification> unreadNotifications = notificationRepository.findByUserAndIsRead(currentUser, false);

        unreadNotifications.forEach(notification -> notification.setIsRead(true));
        notificationRepository.saveAll(unreadNotifications);

        // Invalidate cache for this user
        Long userId = currentUser.getId();
        unreadCountCache.remove(userId);
        cacheTimestamps.remove(userId);
    }

    /**
     * Create a notification for appointment request
     */
    @Transactional
    public Notification createAppointmentRequestNotification(Appointment appointment) {
        User doctor = appointment.getDoctor();

        Notification notification = Notification.builder()
                .user(doctor)
                .title("New Appointment Request")
                .message("Patient " + appointment.getPatient().getFirstName() + " " +
                         appointment.getPatient().getLastName() + " has requested an appointment on " +
                         appointment.getAppointmentDateTime().toLocalDate())
                .type(Notification.NotificationType.APPOINTMENT_REQUESTED)
                .isRead(false)
                .relatedAppointment(appointment)
                .build();

        // Invalidate cache for the doctor
        Long userId = doctor.getId();
        unreadCountCache.remove(userId);
        cacheTimestamps.remove(userId);

        return notificationRepository.save(notification);
    }

    /**
     * Create a notification for appointment confirmation
     */
    @Transactional
    public Notification createAppointmentConfirmationNotification(Appointment appointment) {
        User patient = appointment.getPatient();

        Notification notification = Notification.builder()
                .user(patient)
                .title("Appointment Confirmed")
                .message("Your appointment with Dr. " + appointment.getDoctor().getFirstName() + " " +
                         appointment.getDoctor().getLastName() + " on " +
                         appointment.getAppointmentDateTime().toLocalDate() + " has been confirmed")
                .type(Notification.NotificationType.APPOINTMENT_CONFIRMED)
                .isRead(false)
                .relatedAppointment(appointment)
                .build();

        // Invalidate cache for the patient
        Long userId = patient.getId();
        unreadCountCache.remove(userId);
        cacheTimestamps.remove(userId);

        return notificationRepository.save(notification);
    }

    /** Notify the patient when an appointment is cancelled outside the rejection flow. */
    @Transactional
    public Notification createAppointmentCancellationNotification(Appointment appointment) {
        User patient = appointment.getPatient();
        Notification notification = Notification.builder()
                .user(patient)
                .title("Appointment Cancelled")
                .message("Your appointment with Dr. " + appointment.getDoctor().getFirstName() + " "
                        + appointment.getDoctor().getLastName() + " on "
                        + appointment.getAppointmentDateTime().toLocalDate() + " has been cancelled.")
                .type(Notification.NotificationType.APPOINTMENT_CANCELLED)
                .isRead(false)
                .relatedAppointment(appointment)
                .build();
        unreadCountCache.remove(patient.getId());
        cacheTimestamps.remove(patient.getId());
        return notificationRepository.save(notification);
    }

    /**
     * Create a notification for appointment rejection
     */
    @Transactional
    public Notification createAppointmentRejectionNotification(Appointment appointment, String reason) {
        User patient = appointment.getPatient();

        Notification notification = Notification.builder()
                .user(patient)
                .title("Appointment Rejected")
                .message("Your appointment with Dr. " + appointment.getDoctor().getFirstName() + " " +
                         appointment.getDoctor().getLastName() + " on " +
                         appointment.getAppointmentDateTime().toLocalDate() + " has been rejected. " +
                         "Reason: " + reason)
                .type(Notification.NotificationType.APPOINTMENT_REJECTED)
                .isRead(false)
                .relatedAppointment(appointment)
                .build();

        // Invalidate cache for the patient
        Long userId = patient.getId();
        unreadCountCache.remove(userId);
        cacheTimestamps.remove(userId);

        return notificationRepository.save(notification);
    }


    /** Mark the doctor's original request notification as read after a decision. */
    @Transactional
    public void markAppointmentRequestAsRead(Appointment appointment, User doctor) {
        List<Notification> requests = notificationRepository
                .findByUserAndRelatedAppointmentAndType(
                        doctor, appointment, Notification.NotificationType.APPOINTMENT_REQUESTED);
        for (Notification request : requests) {
            request.setIsRead(true);
        }
        if (!requests.isEmpty()) {
            notificationRepository.saveAll(requests);
            unreadCountCache.remove(doctor.getId());
            cacheTimestamps.remove(doctor.getId());
        }
    }

    /** Notify the doctor that their appointment decision was recorded. */
    @Transactional
    public Notification createDoctorAppointmentDecisionNotification(
            Appointment appointment, boolean approved, String reason) {
        User doctor = appointment.getDoctor();
        String title = approved ? "Appointment Approved" : "Appointment Request Rejected";
        String message = approved
                ? "You approved the appointment requested by "
                    + appointment.getPatient().getFirstName() + " "
                    + appointment.getPatient().getLastName() + " for "
                    + appointment.getAppointmentDateTime().toLocalDate() + "."
                : "You rejected the appointment request from "
                    + appointment.getPatient().getFirstName() + " "
                    + appointment.getPatient().getLastName() + ". Reason: " + reason;

        Notification notification = Notification.builder()
                .user(doctor)
                .title(title)
                .message(message)
                .type(approved ? Notification.NotificationType.APPOINTMENT_CONFIRMED
                               : Notification.NotificationType.APPOINTMENT_REJECTED)
                .isRead(false)
                .relatedAppointment(appointment)
                .build();
        unreadCountCache.remove(doctor.getId());
        cacheTimestamps.remove(doctor.getId());
        return notificationRepository.save(notification);
    }

    /**
     * Count unread notifications for the current user
     * Uses a simple in-memory cache to reduce database queries
     */
    public Long countUnreadNotifications() {
        User currentUser = getCurrentUser();
        Long userId = currentUser.getId();
        Instant cachedAt = cacheTimestamps.get(userId);
        Long cachedCount = unreadCountCache.get(userId);

        if (cachedAt != null && cachedCount != null
                && Duration.between(cachedAt, Instant.now()).compareTo(CACHE_DURATION) < 0) {
            return cachedCount;
        }

        Long count = notificationRepository.countUnreadNotifications(currentUser);
        unreadCountCache.put(userId, count);
        cacheTimestamps.put(userId, Instant.now());
        return count;
    }

    /**
     * Get the current authenticated user
     */
    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            throw new EntityNotFoundException("No authenticated user found");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));
    }
}
