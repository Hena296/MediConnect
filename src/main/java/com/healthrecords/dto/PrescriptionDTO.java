package com.healthrecords.dto;

import com.healthrecords.model.Prescription;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrescriptionDTO {

    private Long id;

    @NotNull
    private Long medicalRecordId;

    @NotBlank
    @Size(max = 200)
    private String medicationName;

    @Size(max = 2000)
    private String dosage;

    @Size(max = 4000)
    private String instructions;

    @NotNull
    private LocalDateTime startDate;
    @NotNull
    private LocalDateTime endDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private String patientName;
    private String doctorName;

    // "available" is a UI flag; the server's disk path is never returned.
    private String fileUrl;
    private String fileName;
    private String fileType;
    private Long fileSize;

    public static PrescriptionDTO fromPrescription(Prescription prescription) {
        String patientName = null;
        String doctorName = null;
        Long recordId = null;

        if (prescription.getMedicalRecord() != null) {
            recordId = prescription.getMedicalRecord().getId();
            if (prescription.getMedicalRecord().getPatient() != null) {
                patientName = prescription.getMedicalRecord().getPatient().getFirstName()
                        + " " + prescription.getMedicalRecord().getPatient().getLastName();
            }
            if (prescription.getMedicalRecord().getDoctor() != null) {
                doctorName = prescription.getMedicalRecord().getDoctor().getFirstName()
                        + " " + prescription.getMedicalRecord().getDoctor().getLastName();
            }
        }

        return PrescriptionDTO.builder()
                .id(prescription.getId())
                .medicalRecordId(recordId)
                .medicationName(prescription.getMedicationName())
                .dosage(prescription.getDosage())
                .instructions(prescription.getInstructions())
                .startDate(prescription.getStartDate())
                .endDate(prescription.getEndDate())
                .createdAt(prescription.getCreatedAt())
                .updatedAt(prescription.getUpdatedAt())
                .patientName(patientName)
                .doctorName(doctorName)
                .fileUrl(prescription.getFileUrl() != null ? "available" : null)
                .fileName(prescription.getFileName())
                .fileType(prescription.getFileType())
                .fileSize(prescription.getFileSize())
                .build();
    }
}
