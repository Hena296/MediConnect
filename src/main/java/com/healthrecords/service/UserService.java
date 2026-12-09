package com.healthrecords.service;

import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.dto.UserProfileUpdateRequest;
import com.healthrecords.repository.UserRepository;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.model.Appointment;
import org.springframework.security.access.AccessDeniedException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;

    public List<User> getAllUsers() {
        return userRepository.findAllByEnabledTrue();
    }

    /**
     * Get all doctors - accessible to all authenticated users
     */
    public List<User> getAllDoctors() {

        return userRepository.findByRoleAndEnabledTrue(UserRole.ROLE_DOCTOR);
    }

    public List<User> getPatientsForDoctor(String email) {
        User doctor = getUserByEmail(email);
        if (doctor.getRole() != UserRole.ROLE_DOCTOR) {
            throw new AccessDeniedException("Only doctors can access their patient list");
        }

        Map<Long, User> patients = new LinkedHashMap<>();
        for (Appointment appointment : appointmentRepository.findByDoctorAndStatusIn(
                doctor, List.of(Appointment.AppointmentStatus.APPROVED,
                        Appointment.AppointmentStatus.COMPLETED))) {
            User patient = appointment.getPatient();
            if (patient != null && patient.getId() != null && patient.isEnabled()) {
                patients.putIfAbsent(patient.getId(), patient);
            }
        }
        return List.copyOf(patients.values());
    }

    public User getUserById(Long id) {
        return userRepository.findByIdAndEnabledTrue(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
    }

    public User getUserByEmail(String email) {
        return userRepository.findByEmailAndEnabledTrue(email)
                .orElseThrow(() -> new RuntimeException("User not found with email: " + email));
    }

    @Transactional
    public User updateOwnProfile(String email, UserProfileUpdateRequest request) {
        User user = getUserByEmail(email);
        if (request.getFirstName() != null && !request.getFirstName().isBlank()) {
            user.setFirstName(request.getFirstName().trim());
        }
        if (request.getLastName() != null && !request.getLastName().isBlank()) {
            user.setLastName(request.getLastName().trim());
        }
        if (request.getPhoneNumber() != null) {
            user.setPhoneNumber(request.getPhoneNumber().trim());
        }
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress().trim());
        }
        // Email, password, role, and doctor specialization cannot be changed through this endpoint.
        return userRepository.save(user);
    }

    @Transactional
    public User createUser(User user) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new RuntimeException("Email already registered");
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setEnabled(true);
        return userRepository.save(user);
    }

    @Transactional
    public User updateUser(Long id, User userDetails) {
        User user = getUserById(id);

        // Don't allow email change if it's already in use
        if (!user.getEmail().equals(userDetails.getEmail()) &&
            userRepository.existsByEmail(userDetails.getEmail())) {
            throw new RuntimeException("Email already registered");
        }

        user.setFirstName(userDetails.getFirstName());
        user.setLastName(userDetails.getLastName());
        user.setEmail(userDetails.getEmail());
        user.setRole(userDetails.getRole());
        user.setPhoneNumber(userDetails.getPhoneNumber());
        user.setAddress(userDetails.getAddress());
        user.setSpecialization(userDetails.getSpecialization());

        // Only update password if a new one is provided
        if (userDetails.getPassword() != null && !userDetails.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(userDetails.getPassword()));
        }

        return userRepository.save(user);
    }

    /**
     * Deactivate and anonymize an account while retaining the user row as a
     * non-login tombstone. Historical appointments and clinical records keep
     * their foreign-key references and are not deleted.
     */
    @Transactional
    public void deleteUser(Long id, String requestingEmail) {
        User user = getUserById(id);

        if (user.getEmail().equalsIgnoreCase(requestingEmail)) {
            throw new IllegalArgumentException("You cannot delete your own account while signed in.");
        }

        if (user.getRole() == UserRole.ROLE_ADMIN
                && userRepository.countByRoleAndEnabledTrue(UserRole.ROLE_ADMIN) <= 1) {
            throw new IllegalStateException("The last active administrator account cannot be deleted.");
        }

        user.setEnabled(false);
        user.setFirstName("Deleted");
        user.setLastName("User");
        user.setEmail("deleted-" + user.getId() + "@deleted.invalid");
        user.setPassword(passwordEncoder.encode(java.util.UUID.randomUUID().toString()));
        user.setPhoneNumber(null);
        user.setAddress(null);
        user.setSpecialization(null);
        userRepository.save(user);
    }
}