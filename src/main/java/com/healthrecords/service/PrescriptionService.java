package com.healthrecords.service;

import com.healthrecords.dto.PrescriptionDTO;
import com.healthrecords.model.MedicalRecord;
import com.healthrecords.model.Prescription;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.repository.MedicalRecordRepository;
import com.healthrecords.repository.PrescriptionRepository;
import com.healthrecords.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PrescriptionService {

    private final PrescriptionRepository prescriptionRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public List<PrescriptionDTO> getAllPrescriptions(String email) {
        User currentUser = getCurrentUser(email);
        List<Prescription> prescriptions;
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            prescriptions = prescriptionRepository.findAll();
        } else if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            prescriptions = prescriptionRepository.findByMedicalRecord_Doctor(currentUser);
        } else {
            prescriptions = prescriptionRepository.findByMedicalRecord_Patient(currentUser);
        }
        return prescriptions.stream().map(PrescriptionDTO::fromPrescription).toList();
    }

    public PrescriptionDTO getPrescriptionById(Long id, String email) {
        Prescription prescription = findPrescription(id);
        assertCanView(prescription, getCurrentUser(email));
        return PrescriptionDTO.fromPrescription(prescription);
    }

    @Transactional
    public PrescriptionDTO createPrescription(PrescriptionDTO request, MultipartFile file, String email) {
        String storedFilePath = null;
        try {
            User currentUser = getCurrentUser(email);
            MedicalRecord record = resolveMedicalRecord(request.getMedicalRecordId());
            assertCanManage(record, currentUser);
            validateDates(request);

            Prescription prescription = new Prescription();
            prescription.setMedicalRecord(record);
            applyFields(prescription, request);

            if (file != null && !file.isEmpty()) {
                storedFilePath = fileStorageService.storeFile(file);
                setFileMetadata(prescription, file, storedFilePath);
            }

            Prescription saved = prescriptionRepository.save(prescription);
            return PrescriptionDTO.fromPrescription(saved);
        } catch (IOException exception) {
            deleteStoredFileQuietly(storedFilePath);
            throw new RuntimeException("Failed to store prescription file", exception);
        } catch (RuntimeException exception) {
            deleteStoredFileQuietly(storedFilePath);
            throw exception;
        }
    }

    @Transactional
    public PrescriptionDTO updatePrescription(
            Long id, PrescriptionDTO request, MultipartFile file, String email) {
        Prescription existing = findPrescription(id);
        User currentUser = getCurrentUser(email);
        assertCanManage(existing.getMedicalRecord(), currentUser);

        if (request.getMedicalRecordId() != null
                && !request.getMedicalRecordId().equals(existing.getMedicalRecord().getId())) {
            throw new IllegalArgumentException("A prescription cannot be moved to another medical record");
        }
        validateDates(request);

        String replacementFilePath = null;
        String previousFilePath = existing.getFileUrl();
        try {
            applyFields(existing, request);
            if (file != null && !file.isEmpty()) {
                replacementFilePath = fileStorageService.storeFile(file);
                setFileMetadata(existing, file, replacementFilePath);
            }

            Prescription updated = prescriptionRepository.save(existing);
            if (replacementFilePath != null && previousFilePath != null) {
                deleteStoredFileQuietly(previousFilePath);
            }
            return PrescriptionDTO.fromPrescription(updated);
        } catch (IOException exception) {
            deleteStoredFileQuietly(replacementFilePath);
            throw new RuntimeException("Failed to update prescription file", exception);
        } catch (RuntimeException exception) {
            deleteStoredFileQuietly(replacementFilePath);
            throw exception;
        }
    }

    @Transactional
    public void deletePrescription(Long id, String email) {
        Prescription existing = findPrescription(id);
        assertCanManage(existing.getMedicalRecord(), getCurrentUser(email));
        deleteStoredFileQuietly(existing.getFileUrl());
        prescriptionRepository.delete(existing);
    }

    public ResponseEntity<byte[]> downloadPrescription(Long id, String email) {
        Prescription prescription = findPrescription(id);
        assertCanView(prescription, getCurrentUser(email));
        if (prescription.getFileUrl() == null || prescription.getFileName() == null
                || prescription.getFileType() == null) {
            throw new IllegalStateException("No file is attached to this prescription");
        }
        try {
            return fileStorageService.createFileResponse(
                    prescription.getFileUrl(), prescription.getFileName(), prescription.getFileType());
        } catch (IOException exception) {
            throw new RuntimeException("Failed to download prescription file", exception);
        }
    }

    private Prescription findPrescription(Long id) {
        return prescriptionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Prescription not found"));
    }

    private User getCurrentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));
    }

    private MedicalRecord resolveMedicalRecord(Long recordId) {
        if (recordId == null) {
            throw new IllegalArgumentException("Medical record is required");
        }
        return medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new EntityNotFoundException("Medical record not found"));
    }

    private void validateDates(PrescriptionDTO request) {
        if (request.getStartDate() != null && request.getEndDate() != null
                && request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("Prescription end date cannot be before its start date");
        }
    }

    private void applyFields(Prescription prescription, PrescriptionDTO request) {
        if (request.getMedicationName() != null) {
            prescription.setMedicationName(request.getMedicationName().trim());
        }
        prescription.setDosage(request.getDosage());
        prescription.setInstructions(request.getInstructions());
        prescription.setStartDate(request.getStartDate());
        prescription.setEndDate(request.getEndDate());
    }

    private void setFileMetadata(Prescription prescription, MultipartFile file, String path) {
        prescription.setFileUrl(path);
        prescription.setFileName(file.getOriginalFilename());
        prescription.setFileType(file.getContentType());
        prescription.setFileSize(file.getSize());
    }

    private void deleteStoredFileQuietly(String filePath) {
        if (filePath == null || filePath.isBlank()) return;
        try {
            fileStorageService.deleteFile(filePath);
        } catch (IOException | RuntimeException ignored) {
            // File cleanup should not mask the main database operation.
        }
    }

    private void assertCanView(Prescription prescription, User currentUser) {
        MedicalRecord record = prescription.getMedicalRecord();
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) return;
        if (currentUser.getRole() == UserRole.ROLE_PATIENT
                && record.getPatient().getId().equals(currentUser.getId())) return;
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                && record.getDoctor().getId().equals(currentUser.getId())) return;
        throw new AccessDeniedException("You are not authorized to access this prescription");
    }

    private void assertCanManage(MedicalRecord record, User currentUser) {
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) return;
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                && record.getDoctor().getId().equals(currentUser.getId())) return;
        throw new AccessDeniedException("Only the assigned doctor or an administrator can manage this prescription");
    }
}
