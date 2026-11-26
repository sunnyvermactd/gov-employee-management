package com.gov.ems.controller.web;

import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.IOException;

import java.time.LocalDate;

@Controller
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportWebController {
    private final EmployeeProfileService profileService;

    @GetMapping("/retirement")
    public String retirement(@AuthenticationPrincipal UserPrincipal user,
                             @RequestParam(required=false) LocalDate from,
                             @RequestParam(required=false) LocalDate to,
                             @RequestParam(defaultValue="0") int page, Model model) {
        LocalDate f = from != null ? from : LocalDate.now();
        LocalDate t = to != null ? to : f.plusMonths(3);
        Page<EmployeeProfileResponse> rows = profileService.getEmployeeProfilesFiltered(user, null, null, null, f, t, null, null, PageRequest.of(Math.max(0,page),25, Sort.by(Sort.Order.asc("retirementDate"), Sort.Order.asc("employeeCode"))));
        model.addAttribute("user", user); model.addAttribute("rows", rows); model.addAttribute("from", from); model.addAttribute("to", to); model.addAttribute("page", page); return "reports/retirement";
    }

    @GetMapping("/retirement/export")
    public void retirementExport(@AuthenticationPrincipal UserPrincipal user,
                                 @RequestParam(required=false) LocalDate from,
                                 @RequestParam(required=false) LocalDate to,
                                 HttpServletResponse response) throws IOException {
        LocalDate f = from != null ? from : LocalDate.now();
        LocalDate t = to != null ? to : f.plusMonths(3);
        Page<EmployeeProfileResponse> rows = profileService.getEmployeeProfilesFiltered(
                user, null, null, null, f, t, null, null,
                PageRequest.of(0, 10000, Sort.by(Sort.Order.asc("retirementDate"), Sort.Order.asc("employeeCode"))));

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Retirement Report");
            String[] headers = {"Employee Code", "Employee Name", "Designation", "Office Type", "Office", "Retirement Date", "Employment Status", "Email", "Mobile"};
            Row header = sheet.createRow(0);
            Font font = workbook.createFont();
            font.setBold(true);
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(font);
            for (int i=0; i<headers.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, Math.min(9000, Math.max(3500, headers[i].length()*350)));
            }
            int rowNum = 1;
            for (EmployeeProfileResponse x : rows.getContent()) {
                Row row = sheet.createRow(rowNum++);
                int c=0;
                row.createCell(c++).setCellValue(nvl(x.getEmployeeCode()));
                row.createCell(c++).setCellValue(nvl(x.getFullName()));
                row.createCell(c++).setCellValue(nvl(x.getDesignation()));
                row.createCell(c++).setCellValue(nvl(x.getOfficeType()));
                row.createCell(c++).setCellValue(nvl(x.getOfficeName()));
                row.createCell(c++).setCellValue(x.getRetirementDate()==null?"":x.getRetirementDate().toString());
                row.createCell(c++).setCellValue(x.getEmploymentStatus()==null?"":x.getEmploymentStatus().toString());
                row.createCell(c++).setCellValue(nvl(x.getEmail()));
                row.createCell(c++).setCellValue(nvl(x.getMobileNo()));
            }
            sheet.createFreezePane(0,1);
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment; filename=retirement-report.xlsx");
            workbook.write(response.getOutputStream());
        }
    }

    private String nvl(String value) { return value == null ? "" : value; }

}
