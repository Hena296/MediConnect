package com.healthrecords.dto;

import lombok.Data;
import jakarta.validation.constraints.Size;

@Data
public class UserProfileUpdateRequest {
    @Size(max = 80)
    private String firstName;
    @Size(max = 80)
    private String lastName;
    @Size(max = 30)
    private String phoneNumber;
    @Size(max = 500)
    private String address;
}
