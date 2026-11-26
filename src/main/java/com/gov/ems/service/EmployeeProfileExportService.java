package com.gov.ems.service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import com.gov.ems.dto.employee.EmployeeDocumentResponse;
import com.gov.ems.dto.employee.EmployeeFamilyDetailsRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.dto.employee.EmployeeQualificationResponse;
import com.gov.ems.dto.employee.EmployeeSalaryResponse;
import com.gov.ems.dto.employee.EmployeeServiceHistoryResponse;
import com.gov.ems.dto.employee.EmployeeSkillResponse;
import com.gov.ems.dto.employee.EmployeeTrainingResponse;
import com.gov.ems.entity.EmployeeBankDetails;
import com.gov.ems.security.UserPrincipal;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

@Service
public class EmployeeProfileExportService {
	private final EmployeeProfileService service;

	public EmployeeProfileExportService(EmployeeProfileService service) {
		this.service = service;
	}

	public byte[] excel(Long id, UserPrincipal user) {
		EmployeeProfileResponse e = service.getEmployeeProfileById(id, user);
		try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			sheet(wb, "Personal", new String[] { "Field", "Value" },
					new String[][] { { "Employee Code", e.getEmployeeCode() }, { "Full Name", e.getFullName() },
							{ "Date of Birth", str(e.getDateOfBirth()) }, { "Gender", str(e.getGender()) },
							{ "Mobile", e.getMobileNo() }, { "Email", e.getEmail() },
							{ "Office Type", e.getOfficeType() }, { "Office", e.getOfficeName() }, { "Joining Date", str(e.getJoiningDate()) },
							{ "Employee Type", str(e.getEmployeeType()) },
							{ "Employment Status", str(e.getEmploymentStatus()) },
							{ "Retirement Date", str(e.getRetirementDate()) }, { "Address", e.getAddress() },
							{ "District", e.getDistrict() }, { "State", e.getState() }, { "PIN", e.getPinCode() } });
			sheet(wb, "Identity", new String[] { "Field", "Value" }, new String[][] { { "PAN", e.getPanNumberMasked() },
					{ "GPF No.", e.getGpfNumberMasked() }, { "PRAN", e.getPranNumberMasked() } });
			List<EmployeeServiceHistoryResponse> history = service.getServiceHistory(id, user);
			sheet(wb, "Service History",
					new String[] { "From", "To", "Office", "Designation", "Order No",
							"Order Copy", "Remarks" },
					history.stream()
							.map(x -> new String[] { str(x.getFromDate()), str(x.getToDate()), x.getOfficeName(),
									x.getDesignationName(), x.getOrderNumber(),
									x.getOrderCopyFileName(), x.getRemarks() })
							.toArray(String[][]::new));
			List<EmployeeSalaryResponse> salaries = service.getSalaryHistory(id, user);
			sheet(wb, "Salary",
					new String[] { "Effective From", "Effective To", "Basic Pay", "Grade Pay", "Pay Scale", "Pay Level",
							"Remarks" },
					salaries.stream()
							.map(x -> new String[] { str(x.getEffectiveFrom()), str(x.getEffectiveTo()),
									str(x.getBasicPay()), str(x.getGradePay()), x.getPayScale(), x.getPayLevel(),
									x.getRemarks() })
							.toArray(String[][]::new));
			List<EmployeeQualificationResponse> qs = service.getQualifications(id, user);
			sheet(wb, "Qualifications",
					new String[] { "Qualification", "Type", "Specialization", "Board/University", "Passing Year",
							"Start", "End", "Percentage", "Grade", "Roll No" },
					qs.stream()
							.map(x -> new String[] { x.getQualificationName(), x.getQualificationType(),
									x.getSpecialization(), x.getBoardUniversity(), str(x.getPassingYear()),
									str(x.getStartDate()), str(x.getEndDate()), str(x.getPercentage()), x.getGrade(),
									x.getRollNumber() })
							.toArray(String[][]::new));
			List<EmployeeTrainingResponse> ts = service.getTrainings(id, user);
			sheet(wb, "Training",
					new String[] { "Training", "Type", "Institute", "From", "To", "Certificate", "Remarks" },
					ts.stream()
							.map(x -> new String[] { x.getTrainingName(), x.getTrainingType(), x.getTrainingInstitute(),
									str(x.getFromDate()), str(x.getToDate()), x.getCertificateNumber(),
									x.getRemarks() })
							.toArray(String[][]::new));
			List<EmployeeSkillResponse> skills = service.getSkills(id, user);
			sheet(wb, "Skills", new String[] { "Skill", "Code", "Level", "Other Skill", "Years" },
					skills.stream().map(x -> new String[] { x.getSkillName(), x.getSkillCode(), x.getSkillLevel(),
							x.getOtherSkill(), str(x.getYearsOfExperience()) }).toArray(String[][]::new));
			List<EmployeeDocumentResponse> docs = service.getDocuments(id, user);
			sheet(wb, "Documents", new String[] { "Type", "Document Name", "File Name", "Number", "Date", "Size" },
					docs.stream()
							.map(x -> new String[] { x.getDocumentType(), x.getDocumentName(), x.getFileName(),
									x.getDocumentNumber(), str(x.getDocumentDate()), str(x.getFileSize()) })
							.toArray(String[][]::new));
			EmployeeBankDetails bank = service.getBankDetails(id, user);
			sheet(wb, "Bank", new String[] { "Field", "Value" },
					new String[][] { { "Account Number", bank == null ? "" : bank.getAccountNumber() },
							{ "IFSC", bank == null ? "" : bank.getIfscCode() },
							{ "Branch", bank == null ? "" : bank.getBranchName() } });
			EmployeeFamilyDetailsRequest family = service.getFamilyDetails(id, user);
			sheet(wb, "Family", new String[] { "Field", "Value" },
					new String[][] { { "Father", family.getFatherName() }, { "Father DOB", str(family.getFatherDob()) },
							{ "Mother", family.getMotherName() }, { "Mother DOB", str(family.getMotherDob()) },
							{ "Spouse", family.getSpouseName() }, { "Spouse DOB", str(family.getSpouseDob()) } });
			wb.write(out);
			return out.toByteArray();
		} catch (Exception ex) {
			throw new IllegalStateException("Unable to generate Excel profile export", ex);
		}
	}

	private void sheet(Workbook wb, String name, String[] headers, String[][] rows) {
		Sheet s = wb.createSheet(name);
		Row h = s.createRow(0);
		for (int i = 0; i < headers.length; i++)
			h.createCell(i).setCellValue(nvl(headers[i]));
		for (int r = 0; r < rows.length; r++) {
			Row row = s.createRow(r + 1);
			for (int c = 0; c < headers.length; c++)
				row.createCell(c).setCellValue(c < rows[r].length ? nvl(rows[r][c]) : "");
		}
		for (int i = 0; i < headers.length; i++)
			s.autoSizeColumn(i);
	}

    // Government of Assam Commissionerate of Taxes styling based on the supplied employee-profile PDF.
    private static final java.awt.Color INK = new java.awt.Color(32, 51, 71);
    private static final java.awt.Color GOLD = new java.awt.Color(187, 141, 71);
    private static final java.awt.Color MUTED = new java.awt.Color(99, 119, 140);
    private static final java.awt.Color PANEL = new java.awt.Color(245, 247, 250);
    private static final java.awt.Color HAIRLINE = new java.awt.Color(216, 225, 233);
    private static final java.awt.Color WHITE = java.awt.Color.WHITE;

    private static com.lowagie.text.Font style(float size, boolean bold, java.awt.Color color) {
        return new com.lowagie.text.Font(com.lowagie.text.Font.HELVETICA, size,
                bold ? com.lowagie.text.Font.BOLD : com.lowagie.text.Font.NORMAL, color);
    }

    public byte[] pdf(Long id, UserPrincipal user) {
        EmployeeProfileResponse e = service.getEmployeeProfileById(id, user);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 38, 38, 33, 46);
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPageEvent(new ProfilePdfPageEvent());
            doc.open();
            addGovernmentHeader(doc, false);
            addDocumentTitle(doc, "EMPLOYEE PROFILE", "GENERATED " + printDate());
            addEmployeeBanner(doc, e, false);
            section(doc, 1, "PERSONAL & EMPLOYMENT INFORMATION");
            addInfoGrid(doc, new String[][] {
                {"OFFICE TYPE", e.getOfficeType(), "OFFICE", e.getOfficeName()},
                {"DATE OF BIRTH", str(e.getDateOfBirth()), "GENDER", str(e.getGender())},
                {"JOINING DATE", str(e.getJoiningDate()), "RETIREMENT DATE", str(e.getRetirementDate())},
                {"EMPLOYEE TYPE", str(e.getEmployeeType()), "EMPLOYMENT STATUS", str(e.getEmploymentStatus())},
                {"MOBILE", e.getMobileNo(), "EMAIL", e.getEmail()}
            });
            section(doc, 2, "ADDRESS");
            addAddressCard(doc, "RESIDENTIAL ADDRESS", e.getAddress(), e.getDistrict(), e.getState(), e.getPinCode());
            if (present(e.getAdditionalAddress())) {
                addAddressCard(doc, "TEMPORARY".equalsIgnoreCase(e.getAdditionalAddressType())
                         ? "TEMPORARY ADDRESS" : "PERMANENT ADDRESS", e.getAdditionalAddress(),
                         e.getAdditionalDistrict(), e.getAdditionalState(), e.getAdditionalPinCode());
            }
            section(doc, 3, "IDENTITY INFORMATION");
            addIdentityCards(doc, new String[][] {
                {"PAN", e.getPanNumberMasked()},
                {"GPF NO.", e.getGpfNumberMasked()},
                {"PRAN", e.getPranNumberMasked()}
            });
            section(doc, 4, "SERVICE HISTORY");
            addDataTable(doc, new String[]{"FROM", "TO", "OFFICE", "DESIGNATION", "ORDER COPY"},
                new float[]{13, 14, 23, 25, 25},
                service.getServiceHistory(id, user).stream().map(x -> new String[]{
                    str(x.getFromDate()), x.getToDate() == null ? "Present*" : str(x.getToDate()),
                    x.getOfficeName(), x.getDesignationName(), x.getOrderCopyFileName()
                }).toArray(String[][]::new));
            doc.add(spaced("* No end date was supplied for the current service entry.", 7, MUTED, 4));

            // Section 5 is on a new page to mirror the supplied two-page reference.
            doc.newPage();
            addGovernmentHeader(doc, true);
            addEmployeeBanner(doc, e, true);
            section(doc, 5, "SALARY HISTORY");
            addDataTable(doc, new String[]{"FROM", "TO", "BASIC", "GRADE", "PAY SCALE", "LEVEL"},
                new float[]{16, 16, 16, 16, 19, 17},
                service.getSalaryHistory(id, user).stream().map(x -> new String[]{
                    str(x.getEffectiveFrom()), str(x.getEffectiveTo()), str(x.getBasicPay()),
                    str(x.getGradePay()), x.getPayScale(), x.getPayLevel()
                }).toArray(String[][]::new));
            section(doc, 6, "QUALIFICATIONS");
            addDataTable(doc, new String[]{"QUALIFICATION", "TYPE", "UNIVERSITY", "YEAR", "GRADE"},
                new float[]{24, 17, 31, 13, 15},
                service.getQualifications(id, user).stream().map(x -> new String[]{
                    x.getQualificationName(), x.getQualificationType(), x.getBoardUniversity(),
                    str(x.getPassingYear()), x.getGrade()
                }).toArray(String[][]::new));
            section(doc, 7, "TRAINING");
            addDataTable(doc, new String[]{"TRAINING", "INSTITUTE", "FROM", "TO", "CERTIFICATE"},
                new float[]{23, 28, 16, 16, 17},
                service.getTrainings(id, user).stream().map(x -> new String[]{
                    x.getTrainingName(), x.getTrainingInstitute(), str(x.getFromDate()),
                    str(x.getToDate()), x.getCertificateNumber()
                }).toArray(String[][]::new));
            section(doc, 8, "SKILLS");
            addDataTable(doc, new String[]{"SKILL", "LEVEL", "YEARS"},
                new float[]{55, 25, 20},
                service.getSkills(id, user).stream().map(x -> new String[]{
                    x.getSkillName(), x.getSkillLevel(), str(x.getYearsOfExperience())
                }).toArray(String[][]::new));
            section(doc, 9, "DOCUMENTS");
            addDataTable(doc, new String[]{"DOCUMENT TYPE", "DOCUMENT NAME", "FILE NAME", "DATE"},
                new float[]{22, 25, 35, 18},
                service.getDocuments(id, user).stream().map(x -> new String[]{
                    x.getDocumentType(), x.getDocumentName(), x.getFileName(), str(x.getDocumentDate())
                }).toArray(String[][]::new));
            addBankAndFamily(doc, id, user);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate the Commissionerate employee profile PDF", ex);
        }
    }

    private void addGovernmentHeader(Document doc, boolean continuation) throws Exception {
        PdfPTable t = new PdfPTable(new float[]{67, 433});
        t.setWidthPercentage(100);
        t.setSpacingAfter(7);
        PdfPCell emblemCell = new PdfPCell();
        emblemCell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        emblemCell.setPadding(1);
        try (java.io.InputStream in = getClass().getResourceAsStream("/pdf-assets/assam-emblem.png")) {
            if (in != null) {
                com.lowagie.text.Image emblem = com.lowagie.text.Image.getInstance(in.readAllBytes());
                emblem.scaleToFit(47, continuation ? 48 : 67);
                emblemCell.addElement(emblem);
            }
        }
        t.addCell(emblemCell);
        PdfPCell titles = new PdfPCell();
        titles.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        titles.setPaddingTop(4);
        titles.addElement(spaced("GOVERNMENT OF ASSAM", 10, GOLD, 0));
        titles.addElement(spaced("COMMISSIONERATE OF TAXES", continuation ? 15 : 17, INK, 0, true));
        titles.addElement(spaced(continuation ? "EMPLOYEE PROFILE / CONTINUED"
                : "EMPLOYEE ADMINISTRATION / PERSONNEL RECORD", 8, MUTED, 0));
        t.addCell(titles);
        doc.add(t);
        PdfPTable line = new PdfPTable(1);
        line.setWidthPercentage(100);
        PdfPCell c = new PdfPCell(new Phrase(""));
        c.setFixedHeight(1.5f);
        c.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        c.setBackgroundColor(GOLD);
        line.addCell(c);
        line.setSpacingAfter(7);
        doc.add(line);
    }

    private static Paragraph spaced(String text, float size, java.awt.Color color, float after) {
        return spaced(text, size, color, after, false);
    }
    private static Paragraph spaced(String text, float size, java.awt.Color color, float after, boolean bold) {
        Paragraph p = new Paragraph(text, style(size, bold, color));
        p.setSpacingAfter(after);
        p.setLeading(size * 1.25f);
        return p;
    }

    private void addDocumentTitle(Document doc, String title, String stamp) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{73, 27});
        t.setWidthPercentage(100);
        t.setSpacingAfter(9);
        PdfPCell heading = noBorder(new Phrase(title, style(15, true, INK)));
        heading.setPadding(0);
        PdfPCell generated = noBorder(new Phrase(stamp, style(7, false, MUTED)));
        generated.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_RIGHT);
        generated.setVerticalAlignment(com.lowagie.text.Element.ALIGN_MIDDLE);
        t.addCell(heading);
        t.addCell(generated);
        doc.add(t);
    }

    private void addEmployeeBanner(Document doc, EmployeeProfileResponse e, boolean compact) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{5, 56, 39});
        t.setWidthPercentage(100);
        t.setSpacingAfter(9);
        PdfPCell accent = new PdfPCell(new Phrase(""));
        accent.setBackgroundColor(GOLD);
        accent.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        t.addCell(accent);
        PdfPCell left = new PdfPCell();
        left.setBackgroundColor(PANEL);
        left.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        left.setPadding(9);
        left.addElement(spaced(shown(e.getFullName()), compact ? 13 : 17, INK, 3, true));
        left.addElement(spaced("EMPLOYEE ID   " + shown(e.getEmployeeCode()), 8, MUTED, 4));
        left.addElement(spaced(shown(e.getCurrentDesignationName() != null ? e.getCurrentDesignationName() : e.getDesignation()), 9, INK, 0));
        t.addCell(left);
        PdfPCell right = new PdfPCell();
        right.setBackgroundColor(PANEL);
        right.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        right.setPadding(9);
        right.addElement(spaced(shown(e.getOfficeName()).toUpperCase(java.util.Locale.ROOT), 9, INK, 3, true));
        right.addElement(spaced(shown(e.getOfficeType()) + " OFFICE  -  " + shown(str(e.getEmployeeType())), 8, MUTED, 4));
        right.addElement(spaced(shown(str(e.getEmploymentStatus())), 8, new java.awt.Color(31, 112, 78), 0, true));
        t.addCell(right);
        doc.add(t);
    }

    private void section(Document doc, int number, String title) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{30, 470});
        t.setWidthPercentage(100);
        t.setSpacingBefore(4);
        t.setSpacingAfter(7);
        PdfPCell badge = new PdfPCell(new Phrase(String.format("%02d", number), style(8, true, WHITE)));
        badge.setBackgroundColor(GOLD);
        badge.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_CENTER);
        badge.setVerticalAlignment(com.lowagie.text.Element.ALIGN_MIDDLE);
        badge.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        badge.setPadding(5);
        t.addCell(badge);
        PdfPCell heading = noBorder(new Phrase(title, style(10, true, INK)));
        heading.setPaddingLeft(8);
        heading.setVerticalAlignment(com.lowagie.text.Element.ALIGN_MIDDLE);
        t.addCell(heading);
        doc.add(t);
    }

    private void addInfoGrid(Document doc, String[][] values) throws DocumentException {
        PdfPTable grid = new PdfPTable(2);
        grid.setWidthPercentage(100);
        grid.setSpacingAfter(7);
        int row = 0;
        for (String[] pair : values) {
            for (int i = 0; i < 2; i++) {
                PdfPCell c = fieldCard(pair[i * 2], pair[i * 2 + 1]);
                c.setBackgroundColor(row % 2 == 0 ? WHITE : PANEL);
                grid.addCell(c);
            }
            row++;
        }
        doc.add(grid);
    }

    private static PdfPCell fieldCard(String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(HAIRLINE);
        cell.setPadding(5);
        cell.addElement(spaced(label, 7, MUTED, 2, true));
        cell.addElement(spaced(shown(value), 9, INK, 0));
        return cell;
    }

    private void addAddressCard(Document doc, String label, String address,
                                String district, String state, String pin) throws DocumentException {
        PdfPTable t = new PdfPTable(1);
        t.setWidthPercentage(100);
        t.setSpacingAfter(6);
        PdfPCell c = new PdfPCell();
        c.setBorderColor(HAIRLINE);
        c.setPadding(10);
        c.addElement(spaced(label, 7, MUTED, 3, true));
        c.addElement(spaced(shown(address), 9, INK, 6));
        c.addElement(spaced("DISTRICT   " + shown(district) + "       STATE   " + shown(state)
                + "       PIN   " + shown(pin), 8, INK, 0));
        t.addCell(c);
        doc.add(t);
    }

    private void addIdentityCards(Document doc, String[][] values) throws DocumentException {
        PdfPTable t = new PdfPTable(values.length);
        t.setWidthPercentage(100);
        t.setSpacingAfter(6);
        for (String[] v : values) {
            PdfPCell c = fieldCard(v[0], v[1]);
            c.setPadding(9);
            t.addCell(c);
        }
        doc.add(t);
    }

    private void addDataTable(Document doc, String[] headings, float[] widths, String[][] records)
            throws DocumentException {
        PdfPTable t = new PdfPTable(widths);
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        t.setSpacingAfter(7);
        for (String h : headings) {
            PdfPCell c = new PdfPCell(new Phrase(h, style(7, true, WHITE)));
            c.setBackgroundColor(INK);
            c.setBorderColor(INK);
            c.setPadding(6);
            t.addCell(c);
        }
        if (records.length == 0) {
            PdfPCell empty = new PdfPCell(new Phrase("No records available", style(8, false, MUTED)));
            empty.setColspan(headings.length);
            empty.setPadding(8);
            empty.setBorderColor(HAIRLINE);
            t.addCell(empty);
        }
        for (int ri = 0; ri < records.length; ri++) {
            String[] record = records[ri];
            for (int ci = 0; ci < headings.length; ci++) {
                PdfPCell cell = new PdfPCell(new Phrase(ci < record.length ? shown(record[ci]) : "-",
                        style(7.6f, false, INK)));
                cell.setPadding(6);
                cell.setBorderColor(HAIRLINE);
                cell.setBackgroundColor(ri % 2 == 0 ? WHITE : PANEL);
                t.addCell(cell);
            }
        }
        doc.add(t);
    }

    private void addBankAndFamily(Document doc, Long employeeId, UserPrincipal user) throws DocumentException {
        EmployeeBankDetails bank = service.getBankDetails(employeeId, user);
        EmployeeFamilyDetailsRequest family = service.getFamilyDetails(employeeId, user);
        PdfPTable columns = new PdfPTable(new float[]{50, 50});
        columns.setWidthPercentage(100);
        columns.setSpacingBefore(4);
        PdfPCell bankCol = new PdfPCell();
        bankCol.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        bankCol.setPaddingRight(5);
        bankCol.addElement(spaced("10  BANK DETAILS", 10, GOLD, 5, true));
        bankCol.addElement(smallDetails(new String[][] {
            {"Account", bank == null ? null : bank.getAccountNumber()},
            {"IFSC", bank == null ? null : bank.getIfscCode()},
            {"Branch", bank == null ? null : bank.getBranchName()}
        }));
        columns.addCell(bankCol);
        PdfPCell familyCol = new PdfPCell();
        familyCol.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        familyCol.setPaddingLeft(5);
        familyCol.addElement(spaced("11  FAMILY DETAILS", 10, GOLD, 5, true));
        familyCol.addElement(smallDetails(new String[][] {
            {"Father", family == null ? null : family.getFatherName()},
            {"Mother", family == null ? null : family.getMotherName()},
            {"Spouse", family == null ? null : family.getSpouseName()},
            {"Sons", childSummary(family == null ? null : family.getSons())},
            {"Daughters", childSummary(family == null ? null : family.getDaughters())}
        }));
        columns.addCell(familyCol);
        doc.add(columns);
    }

    private static PdfPTable smallDetails(String[][] values) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{33, 67});
        t.setWidthPercentage(100);
        for (String[] pair : values) {
            PdfPCell label = new PdfPCell(new Phrase(pair[0], style(8, true, MUTED)));
            label.setPadding(5);
            label.setBorderColor(HAIRLINE);
            t.addCell(label);
            PdfPCell value = new PdfPCell(new Phrase(shown(pair[1]), style(8, false, INK)));
            value.setPadding(5);
            value.setBorderColor(HAIRLINE);
            t.addCell(value);
        }
        return t;
    }

    private static String childSummary(List<com.gov.ems.dto.employee.EmployeeFamilyChildRequest> children) {
        if (children == null || children.isEmpty()) return "Not provided";
        return children.stream().filter(x -> x != null && present(x.getName()))
            .map(x -> x.getName() + (x.getDateOfBirth() == null ? "" : " (" + x.getDateOfBirth() + ")"))
            .collect(java.util.stream.Collectors.joining(", "));
    }

    private static PdfPCell noBorder(Phrase phrase) {
        PdfPCell c = new PdfPCell(phrase);
        c.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        return c;
    }
    private static String shown(String x) { return present(x) ? x : "Not provided"; }
    private static boolean present(String x) { return x != null && !x.isBlank(); }
    private static String printDate() {
        return java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", java.util.Locale.ENGLISH))
                .toUpperCase(java.util.Locale.ENGLISH);
    }
    private static String str(Object x) { return x == null ? "" : x.toString(); }
    private static String nvl(String s) { return s == null ? "" : s; }

    private static class ProfilePdfPageEvent extends com.lowagie.text.pdf.PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            try {
                com.lowagie.text.pdf.PdfContentByte cb = writer.getDirectContent();
                float y = document.bottom() - 18;
                cb.setColorStroke(HAIRLINE);
                cb.moveTo(document.left(), y + 18);
                cb.lineTo(document.right(), y + 18);
                cb.stroke();
                com.lowagie.text.pdf.ColumnText.showTextAligned(cb, com.lowagie.text.Element.ALIGN_LEFT,
                        new Phrase("COMMISSIONERATE OF TAXES / EMPLOYEE RECORDS", style(7, true, MUTED)),
                        document.left(), y, 0);
                com.lowagie.text.pdf.ColumnText.showTextAligned(cb, com.lowagie.text.Element.ALIGN_RIGHT,
                        new Phrase("Page " + writer.getPageNumber(), style(7, false, MUTED)),
                        document.right(), y, 0);
            } catch (Exception ignore) { /* Do not prevent profile export if footer drawing fails. */ }
        }
    }
}
