package com.healthrecords.dto;

import com.healthrecords.model.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class PublicDoctorDTO {
    private Long id;
    private String firstName;
    private String lastName;
    private String specialization;

    public static PublicDoctorDTO fromUser(User user) {
        return PublicDoctorDTO.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .specialization(user.getSpecialization())
                .build();
    }
}
