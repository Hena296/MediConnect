package com.healthrecords.controller;

import com.healthrecords.dto.MedicalRecordDTO;
import com.healthrecords.model.MedicalRecord;
import com.healthrecords.service.MedicalRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/medical-records")
@RequiredArgsConstructor
public class MedicalRecordsController {

    private final MedicalRecordService medicalRecordService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<List<MedicalRecordDTO>> getAllMedicalRecords(Authentication authentication) {
        List<MedicalRecordDTO> records = medicalRecordService
                .getAllMedicalRecords(authentication.getName())
                .stream()
                .map(MedicalRecordDTO::fromMedicalRecord)
                .toList();
        return ResponseEntity.ok(records);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<MedicalRecordDTO> getMedicalRecordById(
            @PathVariable Long id, Authentication authentication) {
        MedicalRecord record = medicalRecordService.getMedicalRecordById(id, authentication.getName());
        return ResponseEntity.ok(MedicalRecordDTO.fromMedicalRecord(record));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<MedicalRecordDTO> createMedicalRecord(
            @RequestBody MedicalRecord medicalRecord, Authentication authentication) {
        MedicalRecord created = medicalRecordService.createMedicalRecord(medicalRecord, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(MedicalRecordDTO.fromMedicalRecord(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<MedicalRecordDTO> updateMedicalRecord(
            @PathVariable Long id,
            @RequestBody MedicalRecord medicalRecord,
            Authentication authentication) {
        MedicalRecord updated = medicalRecordService.updateMedicalRecord(id, medicalRecord, authentication.getName());
        return ResponseEntity.ok(MedicalRecordDTO.fromMedicalRecord(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<Void> deleteMedicalRecord(@PathVariable Long id, Authentication authentication) {
        medicalRecordService.deleteMedicalRecord(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
