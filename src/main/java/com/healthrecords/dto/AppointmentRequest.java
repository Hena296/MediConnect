package com.healthrecords.dto;

import com.healthrecords.model.Appointment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AppointmentRequest {
    @NotNull
    private Long doctorId;
    private Long patientId;
    @NotNull @Future
    private LocalDateTime appointmentDateTime;
    @NotBlank @Size(max = 120)
    private String title;
    @Size(max = 2000)
    private String description;
    private Appointment.AppointmentStatus status;
    @Size(max = 2000)
    private String notes;
    private Boolean isVideoConsultation;
    private String meetingLink;
}
