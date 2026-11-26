package com.gov.ems.controller.web;

import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/employees/{employeeId}/profile/export")
@RequiredArgsConstructor
public class EmployeeExportWebController {
    private final EmployeeProfileExportService exportService;

    @GetMapping("/excel")
    public ResponseEntity<byte[]> excel(@PathVariable Long employeeId, @AuthenticationPrincipal UserPrincipal user) {
        byte[] data = exportService.excel(employeeId, user);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("employee-profile-" + employeeId + ".xlsx").build().toString())
                .body(data);
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long employeeId, @AuthenticationPrincipal UserPrincipal user) {
        byte[] data = exportService.pdf(employeeId, user);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("employee-profile-" + employeeId + ".pdf").build().toString())
                .body(data);
    }
}
