package com.healthrecords.controller;

import com.healthrecords.dto.PrescriptionDTO;
import com.healthrecords.service.PrescriptionService;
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
@RequestMapping("/api/prescriptions")
@RequiredArgsConstructor
public class PrescriptionsController {

    private final PrescriptionService prescriptionService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<List<PrescriptionDTO>> getAllPrescriptions(Authentication authentication) {
        return ResponseEntity.ok(prescriptionService.getAllPrescriptions(authentication.getName()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<PrescriptionDTO> getPrescriptionById(
            @PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(prescriptionService.getPrescriptionById(id, authentication.getName()));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<PrescriptionDTO> createPrescription(
            @Valid @RequestBody PrescriptionDTO request, Authentication authentication) {
        PrescriptionDTO created = prescriptionService.createPrescription(request, null, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<PrescriptionDTO> createPrescriptionWithFile(
            @RequestPart("prescription") @Valid PrescriptionDTO request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            Authentication authentication) {
        PrescriptionDTO created = prescriptionService.createPrescription(request, file, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<PrescriptionDTO> updatePrescription(
            @PathVariable Long id,
            @Valid @RequestBody PrescriptionDTO request,
            Authentication authentication) {
        return ResponseEntity.ok(prescriptionService.updatePrescription(id, request, null, authentication.getName()));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<PrescriptionDTO> updatePrescriptionWithFile(
            @PathVariable Long id,
            @RequestPart("prescription") @Valid PrescriptionDTO request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            Authentication authentication) {
        return ResponseEntity.ok(
                prescriptionService.updatePrescription(id, request, file, authentication.getName()));
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN', 'ROLE_PATIENT')")
    public ResponseEntity<byte[]> downloadPrescription(
            @PathVariable Long id, Authentication authentication) {
        return prescriptionService.downloadPrescription(id, authentication.getName());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_DOCTOR', 'ROLE_ADMIN')")
    public ResponseEntity<Void> deletePrescription(@PathVariable Long id, Authentication authentication) {
        prescriptionService.deletePrescription(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
