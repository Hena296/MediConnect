package com.healthrecords.controller;

import com.healthrecords.dto.LabReportDTO;
import com.healthrecords.service.LabReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/lab-reports")
@RequiredArgsConstructor
public class LabReportsController {

    private final LabReportService labReportService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<List<LabReportDTO>> getAllLabReports(Authentication authentication) {
        return ResponseEntity.ok(labReportService.getAllLabReports(authentication.getName()));
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<List<LabReportDTO>> getLabReportsByPatient(@PathVariable Long patientId, Authentication authentication) {
        return ResponseEntity.ok(labReportService.getLabReportsByPatient(patientId, authentication.getName()));
    }

    @GetMapping("/doctor/{doctorId}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<List<LabReportDTO>> getLabReportsByDoctor(@PathVariable Long doctorId, Authentication authentication) {
        return ResponseEntity.ok(labReportService.getLabReportsByDoctor(doctorId, authentication.getName()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<LabReportDTO> getLabReportById(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(labReportService.getLabReportById(id, authentication.getName()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<LabReportDTO> createLabReport(
            @RequestPart("labReport") @Valid LabReportDTO labReportDTO,
            @RequestPart(value = "file", required = false) MultipartFile file,
            Authentication authentication) {
        LabReportDTO createdReport = labReportService.createLabReport(
                labReportDTO, file, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(createdReport);
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<byte[]> downloadLabReport(@PathVariable Long id, Authentication authentication) {
        return labReportService.downloadLabReport(id, authentication.getName());
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<LabReportDTO> updateLabReport(
            @PathVariable Long id,
            @RequestPart("labReport") @Valid LabReportDTO labReportDTO,
            @RequestPart(value = "file", required = false) MultipartFile file,
            Authentication authentication) {
        return ResponseEntity.ok(labReportService.updateLabReport(id, labReportDTO, file, authentication.getName()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<Void> deleteLabReport(@PathVariable Long id, Authentication authentication) {
        labReportService.deleteLabReport(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
