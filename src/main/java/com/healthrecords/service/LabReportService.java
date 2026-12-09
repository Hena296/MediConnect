package com.healthrecords.service;

import com.healthrecords.dto.LabReportDTO;
import com.healthrecords.model.LabReport;
import com.healthrecords.model.MedicalRecord;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import org.springframework.security.access.AccessDeniedException;
import com.healthrecords.repository.LabReportRepository;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.repository.MedicalRecordRepository;
import com.healthrecords.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LabReportService {

    private final LabReportRepository labReportRepository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public List<LabReportDTO> getAllLabReports(String email) {
        User currentUser = getCurrentUser(email);
        List<LabReport> reports;
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            reports = labReportRepository.findAll();
        } else if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            reports = labReportRepository.findByDoctor(currentUser);
        } else {
            reports = labReportRepository.findByPatient(currentUser);
        }
        return reports.stream()
                .map(LabReportDTO::fromLabReport)
                .collect(Collectors.toList());
    }

    public List<LabReportDTO> getLabReportsByPatient(Long patientId, String email) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new EntityNotFoundException("Patient not found with id: " + patientId));
        if (patient.getRole() != UserRole.ROLE_PATIENT) {
            throw new IllegalArgumentException("The requested user is not a patient");
        }

        User currentUser = getCurrentUser(email);
        List<LabReport> reports;
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) {
            reports = labReportRepository.findByPatient(patient);
        } else if (currentUser.getRole() == UserRole.ROLE_PATIENT
                && currentUser.getId().equals(patientId)) {
            reports = labReportRepository.findByPatient(patient);
        } else if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
            reports = labReportRepository.findByPatientAndDoctor(patient, currentUser);
        } else {
            throw new AccessDeniedException("You are not authorized to access these lab reports");
        }
        return reports.stream().map(LabReportDTO::fromLabReport).collect(Collectors.toList());
    }

    public List<LabReportDTO> getLabReportsByDoctor(Long doctorId, String email) {
        User doctor = userRepository.findById(doctorId)
                .orElseThrow(() -> new EntityNotFoundException("Doctor not found with id: " + doctorId));
        if (doctor.getRole() != UserRole.ROLE_DOCTOR) {
            throw new IllegalArgumentException("The requested user is not a doctor");
        }

        User currentUser = getCurrentUser(email);
        if (currentUser.getRole() != UserRole.ROLE_ADMIN
                && !(currentUser.getRole() == UserRole.ROLE_DOCTOR && currentUser.getId().equals(doctorId))) {
            throw new AccessDeniedException("You are not authorized to access these lab reports");
        }
        return labReportRepository.findByDoctor(doctor).stream()
                .map(LabReportDTO::fromLabReport).collect(Collectors.toList());
    }

    public LabReportDTO getLabReportById(Long id, String email) {
        LabReport labReport = labReportRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Lab report not found with id: " + id));
        assertCanView(labReport, getCurrentUser(email));
        return LabReportDTO.fromLabReport(labReport);
    }

    @Transactional
    public LabReportDTO createLabReport(LabReportDTO labReportDTO, MultipartFile file, String email) {
        String storedFilePath = null;
        try {
            // Create and validate the report before storing any uploaded file.
            String fileUrl = null;
            // Create lab report entity
            LabReport labReport = new LabReport();

            // Set patient
            if (labReportDTO.getPatient() != null && labReportDTO.getPatient().getId() != null) {
                User patient = userRepository.findById(labReportDTO.getPatient().getId())
                        .orElseThrow(() -> new EntityNotFoundException("Patient not found"));
                labReport.setPatient(patient);
            } else {
                throw new IllegalArgumentException("Patient is required");
            }

            // Set doctor
            if (labReportDTO.getDoctor() != null && labReportDTO.getDoctor().getId() != null) {
                User doctor = userRepository.findById(labReportDTO.getDoctor().getId())
                        .orElseThrow(() -> new EntityNotFoundException("Doctor not found"));
                labReport.setDoctor(doctor);
            } else {
                throw new IllegalArgumentException("Doctor is required");
            }

            // Set medical record if provided, otherwise explicitly set to null
            if (labReportDTO.getMedicalRecordId() != null) {
                MedicalRecord medicalRecord = medicalRecordRepository.findById(labReportDTO.getMedicalRecordId())
                        .orElseThrow(() -> new EntityNotFoundException("Medical record not found"));
                labReport.setMedicalRecord(medicalRecord);
            } else {
                // Explicitly set to null to avoid any default behavior
                labReport.setMedicalRecord(null);
            }

            User currentUser = getCurrentUser(email);
            if (currentUser.getRole() == UserRole.ROLE_DOCTOR) {
                if (!currentUser.getId().equals(labReport.getDoctor().getId())) {
                    throw new AccessDeniedException("Doctors can only create reports under their own account");
                }
            } else if (currentUser.getRole() != UserRole.ROLE_ADMIN) {
                throw new AccessDeniedException("Only doctors or administrators can create lab reports");
            }
            if (labReport.getPatient().getRole() != UserRole.ROLE_PATIENT
                    || labReport.getDoctor().getRole() != UserRole.ROLE_DOCTOR) {
                throw new IllegalArgumentException("A lab report must reference a patient and a doctor");
            }
            if (labReport.getMedicalRecord() != null
                    && (!labReport.getMedicalRecord().getPatient().getId().equals(labReport.getPatient().getId())
                    || !labReport.getMedicalRecord().getDoctor().getId().equals(labReport.getDoctor().getId()))) {
                throw new IllegalArgumentException("The medical record must belong to the selected patient and doctor");
            }
            if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                    && labReport.getMedicalRecord() == null
                    && !appointmentRepository.existsByDoctorAndPatient(currentUser, labReport.getPatient())) {
                throw new AccessDeniedException("Doctors can only create reports for patients linked to them");
            }

            if (file != null && !file.isEmpty()) {
                fileUrl = fileStorageService.storeFile(file);
                storedFilePath = fileUrl;
            }

            // Set other fields
            labReport.setTestName(labReportDTO.getTestName());
            labReport.setTestResults(labReportDTO.getTestResults());
            labReport.setTestDate(labReportDTO.getTestDate());
            labReport.setReportDate(labReportDTO.getReportDate() != null ?
                    labReportDTO.getReportDate() : LocalDateTime.now());

            // Set file information if file was uploaded
            if (fileUrl != null) {
                labReport.setFileUrl(fileUrl);
                labReport.setFileName(file.getOriginalFilename());
                labReport.setFileType(file.getContentType());
                labReport.setFileSize(file.getSize());
            }

            // Save lab report
            LabReport savedReport = labReportRepository.save(labReport);
            return LabReportDTO.fromLabReport(savedReport);

        } catch (IOException e) {
            deleteStoredFileQuietly(storedFilePath);
            throw new RuntimeException("Failed to store file", e);
        } catch (RuntimeException e) {
            deleteStoredFileQuietly(storedFilePath);
            throw e;
        }
    }

    @Transactional
    public LabReportDTO updateLabReport(Long id, LabReportDTO labReportDTO, MultipartFile file, String email) {
        LabReport existingReport = labReportRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Lab report not found with id: " + id));
        User currentUser = getCurrentUser(email);
        assertCanManage(existingReport, currentUser);

        String replacementFilePath = null;
        String previousFilePath = existingReport.getFileUrl();
        try {
            // Store a replacement first; keep the old file until the DB update succeeds.
            if (file != null && !file.isEmpty()) {
                replacementFilePath = fileStorageService.storeFile(file);
                existingReport.setFileUrl(replacementFilePath);
                existingReport.setFileName(file.getOriginalFilename());
                existingReport.setFileType(file.getContentType());
                existingReport.setFileSize(file.getSize());
            }

            // Update medical record if provided
            if (labReportDTO.getMedicalRecordId() != null) {
                MedicalRecord medicalRecord = medicalRecordRepository.findById(labReportDTO.getMedicalRecordId())
                        .orElseThrow(() -> new EntityNotFoundException("Medical record not found"));
                if (!medicalRecord.getPatient().getId().equals(existingReport.getPatient().getId())
                        || !medicalRecord.getDoctor().getId().equals(existingReport.getDoctor().getId())) {
                    throw new IllegalArgumentException("The medical record must belong to the report's patient and doctor");
                }
                existingReport.setMedicalRecord(medicalRecord);
            }

            // Update other fields if provided
            if (labReportDTO.getTestName() != null) {
                existingReport.setTestName(labReportDTO.getTestName());
            }

            if (labReportDTO.getTestResults() != null) {
                existingReport.setTestResults(labReportDTO.getTestResults());
            }

            if (labReportDTO.getTestDate() != null) {
                existingReport.setTestDate(labReportDTO.getTestDate());
            }

            if (labReportDTO.getReportDate() != null) {
                existingReport.setReportDate(labReportDTO.getReportDate());
            }

            // Save updated report
            LabReport updatedReport = labReportRepository.save(existingReport);
            if (replacementFilePath != null && previousFilePath != null) {
                deleteStoredFileQuietly(previousFilePath);
            }
            return LabReportDTO.fromLabReport(updatedReport);

        } catch (IOException e) {
            deleteStoredFileQuietly(replacementFilePath);
            throw new RuntimeException("Failed to update file", e);
        } catch (RuntimeException e) {
            deleteStoredFileQuietly(replacementFilePath);
            throw e;
        }
    }

    public ResponseEntity<byte[]> downloadLabReport(Long id, String email) {
        LabReport labReport = labReportRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Lab report not found with id: " + id));
        assertCanView(labReport, getCurrentUser(email));

        if (labReport.getFileUrl() == null || labReport.getFileName() == null || labReport.getFileType() == null) {
            throw new IllegalStateException("No file associated with this lab report");
        }

        try {
            return fileStorageService.createFileResponse(
                    labReport.getFileUrl(),
                    labReport.getFileName(),
                    labReport.getFileType()
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to download file", e);
        }
    }

    @Transactional
    public void deleteLabReport(Long id, String email) {
        LabReport labReport = labReportRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Lab report not found with id: " + id));
        assertCanManage(labReport, getCurrentUser(email));

        // Delete file from disk if exists
        if (labReport.getFileUrl() != null) {
            try {
                fileStorageService.deleteFile(labReport.getFileUrl());
            } catch (IOException e) {
                // Log error but continue with deletion

            }
        }

        labReportRepository.deleteById(id);
    }

    private void deleteStoredFileQuietly(String filePath) {
        if (filePath == null || filePath.isBlank()) return;
        try {
            fileStorageService.deleteFile(filePath);
        } catch (IOException | RuntimeException ignored) {
            // The database operation should not fail because cleanup of an orphaned file failed.
        }
    }

    private User getCurrentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));
    }

    private void assertCanView(LabReport report, User currentUser) {
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) return;
        if (currentUser.getRole() == UserRole.ROLE_PATIENT
                && report.getPatient().getId().equals(currentUser.getId())) return;
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                && report.getDoctor().getId().equals(currentUser.getId())) return;
        throw new AccessDeniedException("You are not authorized to access this lab report");
    }

    private void assertCanManage(LabReport report, User currentUser) {
        if (currentUser.getRole() == UserRole.ROLE_ADMIN) return;
        if (currentUser.getRole() == UserRole.ROLE_DOCTOR
                && report.getDoctor().getId().equals(currentUser.getId())) return;
        throw new AccessDeniedException("Only the assigned doctor or an administrator can manage this lab report");
    }
}
