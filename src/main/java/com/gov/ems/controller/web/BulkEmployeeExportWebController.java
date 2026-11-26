package com.gov.ems.controller.web;

import com.gov.ems.service.BulkEmployeeExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/employees/export")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER')")
@RequiredArgsConstructor
public class BulkEmployeeExportWebController {
    private final BulkEmployeeExportService exportService;
    private static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    @GetMapping("/all")
    public ResponseEntity<byte[]> all() { return file(exportService.allEmployees(), "all-employees.xlsx"); }

    @GetMapping("/retiring-within-30-days")
    public ResponseEntity<byte[]> retiringWithin30Days() { return file(exportService.retiringWithin30Days(), "employees-retiring-within-30-days.xlsx"); }

    private ResponseEntity<byte[]> file(byte[] data, String name) {
        return ResponseEntity.ok().contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(data);
    }
}
