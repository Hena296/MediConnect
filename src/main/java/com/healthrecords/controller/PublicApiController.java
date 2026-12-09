package com.healthrecords.controller;

import com.healthrecords.dto.PublicDoctorDTO;
import com.healthrecords.model.User;
import com.healthrecords.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicApiController {

    private final UserService userService;

    @GetMapping("/doctors")
    public ResponseEntity<List<PublicDoctorDTO>> getAllDoctors() {
        List<PublicDoctorDTO> doctors = userService.getAllDoctors().stream()
                .map(PublicDoctorDTO::fromUser)
                .toList();
        return ResponseEntity.ok(doctors);
    }
}
