package com.passgenerator.domain;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Pass {
    private String firstName;
    private String lastName;
    private LocalDateTime birthDate;
    private boolean vipStatus;
    private LocalDateTime requestDate;
    private LocalDateTime generationDate;
    private byte[] qrCode;
    private String passId;
}