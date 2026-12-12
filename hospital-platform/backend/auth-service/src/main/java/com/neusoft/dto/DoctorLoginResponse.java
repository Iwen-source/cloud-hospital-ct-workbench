package com.neusoft.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DoctorLoginResponse {

    private String token;

    private String realName;

    private String userType;

    private String doctorType;
}
