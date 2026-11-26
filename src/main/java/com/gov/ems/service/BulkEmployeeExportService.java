package com.gov.ems.service;

import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.repository.EmployeeProfileRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BulkEmployeeExportService {
    private final EmployeeProfileRepository repository;

    public byte[] allEmployees() { return build(repository.findAll()); }

    public byte[] retiringWithin30Days() {
        LocalDate today = LocalDate.now();
        return build(repository.findByRetirementDateGreaterThanEqualAndRetirementDateLessThan(today, today.plusDays(30)));
    }

    private byte[] build(List<EmployeeProfile> employees) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Employees");
            String[] headers = {"Employee Code", "Full Name", "Mobile", "Email", "Office Type", "Office", "Designation", "Joining Date", "Retirement Date", "Employment Status"};
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) header.createCell(i).setCellValue(headers[i]);
            int rowNo = 1;
            for (EmployeeProfile e : employees) {
                Row row = sheet.createRow(rowNo++);
                set(row, 0, e.getEmployeeCode()); set(row, 1, e.getFullName()); set(row, 2, e.getMobileNo()); set(row, 3, e.getEmail());
                set(row, 4, e.getOfficeType()); set(row, 5, e.getOfficeName()); set(row, 6, e.getDesignation());
                set(row, 7, e.getJoiningDate()); set(row, 8, e.getRetirementDate()); set(row, 9, e.getEmploymentStatus());
            }
            for (int i = 0; i < headers.length; i++) sheet.autoSizeColumn(i);
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) { throw new IllegalStateException("Unable to generate employee export", ex); }
    }

    private void set(Row row, int index, Object value) { row.createCell(index).setCellValue(value == null ? "" : String.valueOf(value)); }
}
