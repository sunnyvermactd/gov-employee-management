package com.gov.ems.controller.web;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.salary.MonthlySalaryRequest;
import com.gov.ems.dto.salary.MonthlySalaryResponse;
import com.gov.ems.dto.salary.SalaryUploadResult;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.MonthlySalaryService;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class MonthlySalaryWebController {
    private final MonthlySalaryService salaryService;

    @GetMapping("/salary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER')")
    public String report(@AuthenticationPrincipal UserPrincipal user,
                         @RequestParam(required = false) String employeeCode,
                         @RequestParam(required = false) String employeeName,
                         @RequestParam(required = false) String periodFrom,
                         @RequestParam(required = false) String periodTo,
                         @RequestParam(required = false) String officeType,
                         @RequestParam(required = false) String officeName,
                         @RequestParam(defaultValue = "0") int page,
                         @RequestParam(defaultValue = "25") int size,
                         Model model) {
        LocalDate from = parseMonth(periodFrom), to = parseMonth(periodTo);
        Page<MonthlySalaryResponse> result = salaryService.search(user, employeeCode, employeeName, from, to, officeType, officeName,
                PageRequest.of(Math.max(0, page), Math.min(Math.max(size, 10), 100), Sort.by(Sort.Direction.ASC, "salaryPeriod")));
        model.addAttribute("user", user);
        model.addAttribute("rows", result);
        model.addAttribute("employeeCode", employeeCode); model.addAttribute("employeeName", employeeName);
        model.addAttribute("periodFrom", periodFrom); model.addAttribute("periodTo", periodTo);
        model.addAttribute("officeType", officeType); model.addAttribute("officeName", officeName);
        model.addAttribute("canWrite", canWrite(user));
        return "salary/monthly-report";
    }

    @GetMapping("/employees/{employeeId}/profile/monthly-salary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER','EMPLOYEE')")
    public String employeeSalary(@PathVariable Long employeeId, @AuthenticationPrincipal UserPrincipal user, Model model) {
        List<MonthlySalaryResponse> records = salaryService.employeeHistory(employeeId, user);
        MonthlySalaryRequest form = new MonthlySalaryRequest();
        form.setSalaryPeriod(LocalDate.now().withDayOfMonth(1));
        model.addAttribute("user", user);
        model.addAttribute("records", records);
        model.addAttribute("form", form);
        model.addAttribute("employeeId", employeeId);
        model.addAttribute("canWrite", canWrite(user));
        return "salary/employee-monthly-salary";
    }

    @PostMapping("/employees/{employeeId}/profile/monthly-salary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER')")
    public String saveEmployeeSalary(@PathVariable Long employeeId, @AuthenticationPrincipal UserPrincipal user,
                                     @ModelAttribute("form") MonthlySalaryRequest form,
                                     RedirectAttributes redirect) {
        try {
            salaryService.save(employeeId, form, user);
            redirect.addFlashAttribute("successMessage", "Monthly salary saved successfully.");
        } catch (Exception e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/employees/" + employeeId + "/profile/monthly-salary";
    }

    @PostMapping("/salary/upload")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER')")
    public String upload(@RequestParam("file") MultipartFile file,
                         @RequestParam(value = "employeeId", required = false) Long employeeId,
                         @AuthenticationPrincipal UserPrincipal user,
                         RedirectAttributes redirect) {
        try {
            SalaryUploadResult result = employeeId == null
                    ? salaryService.upload(file, user)
                    : salaryService.uploadForEmployee(file, employeeId, user);
            redirect.addFlashAttribute("successMessage", "Salary upload completed. Inserted: " + result.getInserted()
                    + ", Updated: " + result.getUpdated() + ", Skipped: " + result.getSkipped());
            if (!result.getErrors().isEmpty()) redirect.addFlashAttribute("uploadErrors", result.getErrors());
        } catch (Exception e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return employeeId == null
                ? "redirect:/salary"
                : "redirect:/employees/" + employeeId + "/profile/monthly-salary";
    }

    @GetMapping("/salary/template")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER')")
    public void template(HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("SALARY");
            String[] headers = {"Employee Code", "Employee Name", "Period", "Pay", "Grade Pay", "Basic Pay", "Dearness Allowance", "House Rent", "Medical Allowance", "Others", "Gross Pay", "GPF Subscription", "GIS", "PTAX", "Total Deduction", "Net Amount", "Remarks"};
            Row h = sheet.createRow(0);
            CellStyle style = workbook.createCellStyle(); Font font = workbook.createFont(); font.setBold(true); style.setFont(font);
            for (int i = 0; i < headers.length; i++) { Cell c = h.createCell(i); c.setCellValue(headers[i]); c.setCellStyle(style); sheet.setColumnWidth(i, Math.min(9000, Math.max(3500, headers[i].length() * 350))); }
            Row example = sheet.createRow(1);
            String[] values = {"EMP-001", "MOUSHUMI CHANDA", "MARCH-2025", "39600", "8000", "47600", "26180", "4760", "600", "150", "", "7200", "200", "208", "", "", ""};
            for (int i=0;i<values.length;i++) example.createCell(i).setCellValue(values[i]);
            sheet.createFreezePane(0, 1);
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment; filename=monthly-salary-template.xlsx");
            workbook.write(response.getOutputStream());
        }
    }

    @GetMapping("/salary/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER')")
    public void export(@AuthenticationPrincipal UserPrincipal user,
                       @RequestParam(required = false) String employeeCode,
                       @RequestParam(required = false) String employeeName,
                       @RequestParam(required = false) String periodFrom,
                       @RequestParam(required = false) String periodTo,
                       @RequestParam(required = false) String officeType,
                       @RequestParam(required = false) String officeName,
                       HttpServletResponse response) throws IOException {
        List<MonthlySalaryResponse> rows = salaryService.searchForExport(user, employeeCode, employeeName, parseMonth(periodFrom), parseMonth(periodTo), officeType, officeName);
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Monthly Salary");
            String[] headers = {"Employee Code","Employee Name","Office Type","Office","Period","Pay","Grade Pay","Basic Pay","Dearness Allowance","House Rent","Medical Allowance","Others","Gross Pay","GPF Subscription","GIS","PTAX","Total Deduction","Net Amount"};
            Row h=sheet.createRow(0); CellStyle hs=workbook.createCellStyle(); Font headerFont = workbook.createFont(); headerFont.setBold(true); hs.setFont(headerFont);
            for(int i=0;i<headers.length;i++){h.createCell(i).setCellValue(headers[i]);h.getCell(i).setCellStyle(hs);sheet.setColumnWidth(i, Math.max(3500, headers[i].length()*350));}
            int r=1; BigDecimal totalGross=BigDecimal.ZERO,totalNet=BigDecimal.ZERO,totalDed=BigDecimal.ZERO;
            for(MonthlySalaryResponse x:rows){Row row=sheet.createRow(r++); int c=0; row.createCell(c++).setCellValue(nvl(x.getEmployeeCode())); row.createCell(c++).setCellValue(nvl(x.getEmployeeName())); row.createCell(c++).setCellValue(nvl(x.getOfficeType())); row.createCell(c++).setCellValue(nvl(x.getOfficeName())); row.createCell(c++).setCellValue(x.getSalaryPeriod()==null?"":x.getSalaryPeriod().toString());
                BigDecimal[] nums={x.getPay(),x.getGradePay(),x.getBasicPay(),x.getDearnessAllowance(),x.getHouseRent(),x.getMedicalAllowance(),x.getOthers(),x.getGrossPay(),x.getGpfSubscription(),x.getGis(),x.getPtax(),x.getTotalDeduction(),x.getNetAmount()};
                for(BigDecimal n:nums) row.createCell(c++).setCellValue(n==null?0:n.doubleValue()); totalGross=totalGross.add(nz(x.getGrossPay())); totalDed=totalDed.add(nz(x.getTotalDeduction())); totalNet=totalNet.add(nz(x.getNetAmount())); }
            Row total=sheet.createRow(r+1); total.createCell(0).setCellValue("TOTAL"); total.createCell(12).setCellValue(totalGross.doubleValue()); total.createCell(16).setCellValue(totalDed.doubleValue()); total.createCell(17).setCellValue(totalNet.doubleValue());
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"); response.setHeader("Content-Disposition","attachment; filename=monthly-salary-report.xlsx"); workbook.write(response.getOutputStream());
        }
    }

    private boolean canWrite(UserPrincipal u){ return u!=null && (RoleCode.SUPER_ADMIN.name().equals(u.getRoleCode()) || RoleCode.DEPARTMENT_ADMIN.name().equals(u.getRoleCode()) || RoleCode.OFFICE_ADMIN_CREATER.name().equals(u.getRoleCode())); }
    private LocalDate parseMonth(String value){ if(value==null||value.isBlank()) return null; try{return YearMonth.parse(value).atDay(1);}catch(Exception e){try{return YearMonth.of(Integer.parseInt(value.substring(0,4)),Integer.parseInt(value.substring(5,7))).atDay(1);}catch(Exception x){return null;}} }
    private String nvl(String s){return s==null?"":s;} private BigDecimal nz(BigDecimal b){return b==null?BigDecimal.ZERO:b;}
}
