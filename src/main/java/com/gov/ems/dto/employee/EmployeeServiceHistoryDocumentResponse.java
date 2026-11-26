package com.gov.ems.dto.employee;

import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class EmployeeServiceHistoryDocumentResponse {
    private String documentType;
    private String fileName;
    private String contentType;
    private Long fileSize;
}
