package com.healthrecords.service;

import com.healthrecords.model.MedicalRecord;
import com.healthrecords.model.User;
import com.healthrecords.repository.MedicalRecordRepository;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import com.healthrecords.model.UserRole;

import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;

    public List<MedicalRecord> getAllMedicalRecords(String email) {
        User currentUser = getCurrentUser(email);
        List<MedicalRecord> records;
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            records = medicalRecordRepository.findAll();
        } else if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            records = medicalRecordRepository.findByDoctor(currentUser);
        } else {
            records = medicalRecordRepository.findByPatient(currentUser);
        }

        // Ensure we have the full User entities for doctor and patient in each record
        for (MedicalRecord record : records) {
            if (record.getPatient() != null && record.getPatient().getId() != null) {
                User patient = userRepository.findById(record.getPatient().getId())
                        .orElseThrow(() -> new EntityNotFoundException("Patient not found with ID: " + record.getPatient().getId()));
                record.setPatient(patient);
            }

            if (record.getDoctor() != null && record.getDoctor().getId() != null) {
                User doctor = userRepository.findById(record.getDoctor().getId())
                        .orElseThrow(() -> new EntityNotFoundException("Doctor not found with ID: " + record.getDoctor().getId()));
                record.setDoctor(doctor);
            }
        }

        return records;
    }

    public MedicalRecord getMedicalRecordById(Long id, String email) {
        MedicalRecord record = medicalRecordRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Medical record not found with id: " + id));
        assertCanView(record, getCurrentUser(email));

        // Ensure we have the full User entities for doctor and patient
        if (record.getPatient() != null && record.getPatient().getId() != null) {
            User patient = userRepository.findById(record.getPatient().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Patient not found with ID: " + record.getPatient().getId()));
            record.setPatient(patient);
        }

        if (record.getDoctor() != null && record.getDoctor().getId() != null) {
            User doctor = userRepository.findById(record.getDoctor().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Doctor not found with ID: " + record.getDoctor().getId()));
            record.setDoctor(doctor);
        }

        return record;
    }

    public MedicalRecord createMedicalRecord(MedicalRecord medicalRecord, String email) {
        User currentUser = getCurrentUser(email);
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            medicalRecord.setDoctor(currentUser);
        } else if (currentUser.getRole() != UserRole.ROLE_ADMIN) {
            throw new AccessDeniedException("Only a doctor or administrator can create medical records");
        }
        validateUserReferences(medicalRecord);
        if (medicalRecord.getPatient().getRole() != UserRole.ROLE_PATIENT) {
            throw new IllegalArgumentException("Medical records must belong to a patient account");
        }
        if (medicalRecord.getDoctor().getRole() != UserRole.ROLE_DOCTOR) {
            throw new IllegalArgumentException("A valid doctor must be assigned to the record");
        }
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                && !appointmentRepository.existsByDoctorAndPatient(currentUser, medicalRecord.getPatient())) {
            throw new AccessDeniedException("Doctors can only create records for patients linked to them");
        }
        return medicalRecordRepository.save(medicalRecord);
    }

    public MedicalRecord updateMedicalRecord(Long id, MedicalRecord medicalRecord, String email) {
        MedicalRecord existing = medicalRecordRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Medical record not found with id: " + id));
        User currentUser = getCurrentUser(email);
        assertCanManage(existing, currentUser);
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            medicalRecord.setDoctor(currentUser);
        }
        validateUserReferences(medicalRecord);
        // Keep the original patient and prevent a doctor from transferring ownership.
        medicalRecord.setPatient(existing.getPatient());
        if (currentUser.getRole() == UserRole.ROLE_ADMIN
                && medicalRecord.getDoctor().getRole() != UserRole.ROLE_DOCTOR) {
            throw new IllegalArgumentException("A valid doctor must be assigned to the record");
        }
        medicalRecord.setId(id);
        return medicalRecordRepository.save(medicalRecord);
    }

    public void deleteMedicalRecord(Long id, String email) {
        MedicalRecord existing = medicalRecordRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Medical record not found with id: " + id));
        assertCanManage(existing, getCurrentUser(email));
        medicalRecordRepository.delete(existing);
    }

    private User getCurrentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));
    }

    private void assertCanView(MedicalRecord record, User currentUser) {
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) return;
        if (currentUser.getRole() == UserRole.ROLE_PATIENT
                && record.getPatient().getId().equals(currentUser.getId())) return;
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                && record.getDoctor().getId().equals(currentUser.getId())) return;
        throw new AccessDeniedException("You are not authorized to access this medical record");
    }

    private void assertCanManage(MedicalRecord record, User currentUser) {
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) return;
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                && record.getDoctor().getId().equals(currentUser.getId())) return;
        throw new AccessDeniedException("You are not authorized to modify this medical record");
    }

    private final ObjectMapper objectMapper = new ObjectMapper();

    private void validateUserReferences(MedicalRecord medicalRecord) {

        // Validate and set patient reference
        if (medicalRecord.getPatient() != null) {
            Long patientId = extractId(medicalRecord.getPatient(), "patient");

            if (patientId != null) {
                User patient = userRepository.findById(patientId)
                        .orElseThrow(() -> new EntityNotFoundException("Patient not found with ID: " + patientId));
                medicalRecord.setPatient(patient);
            } else {
                throw new IllegalArgumentException("Patient ID is required");
            }
        } else {
            throw new IllegalArgumentException("Patient is required");
        }

        // Validate and set doctor reference
        if (medicalRecord.getDoctor() != null) {
            Long doctorId = extractId(medicalRecord.getDoctor(), "doctor");

            if (doctorId != null) {
                User doctor = userRepository.findById(doctorId)
                        .orElseThrow(() -> new EntityNotFoundException("Doctor not found with ID: " + doctorId));
                medicalRecord.setDoctor(doctor);
            } else {
                throw new IllegalArgumentException("Doctor ID is required");
            }
        } else {
            throw new IllegalArgumentException("Doctor is required");
        }
    }

    private Long extractId(Object obj, String fieldName) {
        try {
            if (obj instanceof User) {
                return ((User) obj).getId();
            } else if (obj instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) obj;
                if (map.containsKey("id")) {
                    Object id = map.get("id");
                    if (id instanceof Number) {
                        return ((Number) id).longValue();
                    } else if (id instanceof String) {
                        return Long.parseLong((String) id);
                    }
                }
            } else {
                // Try to convert to a Map using Jackson
                @SuppressWarnings("unchecked")
                Map<String, Object> map = objectMapper.convertValue(obj, Map.class);
                if (map.containsKey("id")) {
                    Object id = map.get("id");
                    if (id instanceof Number) {
                        return ((Number) id).longValue();
                    } else if (id instanceof String) {
                        return Long.parseLong((String) id);
                    }
                }
            }

            // If we get here, try to directly parse the object as a number or string
            if (obj instanceof Number) {
                return ((Number) obj).longValue();
            } else if (obj instanceof String) {
                return Long.parseLong((String) obj);
            }

            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
