package com.gov.ems.controller.web;

import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.AdminAuditHistoryService;
import com.gov.ems.service.AdminAuditHistoryService.Filter;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/audit")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminAuditWebController {
    private final AdminAuditHistoryService auditHistory;

    @Data
    public static class SearchForm {
        private String source = "ALL";
        private String performedBy;
        private String action;
        private String module;
        private String outcome;
        private String keyword;
        private Long entityId;
        private String from;
        private String to;

        Filter toFilter() {
            LocalDateTime start = parse(from);
            LocalDateTime end = parse(to);
            if (start != null && end != null && start.isAfter(end))
                throw new IllegalArgumentException("From must be earlier than or equal to To.");
            if (entityId != null && entityId < 1)
                throw new IllegalArgumentException("Entity / Account ID must be positive.");
            return new Filter(source, performedBy, action, module, outcome, keyword, entityId, start, end);
        }

        private static LocalDateTime parse(String input) {
            if (input == null || input.isBlank()) return null;
            try { return LocalDateTime.parse(input, DateTimeFormatter.ISO_LOCAL_DATE_TIME); }
            catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid date/time. Use the date picker in the filter form.");
            }
        }
    }

    @GetMapping
    public String showHistory(@ModelAttribute("filter") SearchForm filter,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "25") int size,
                              @AuthenticationPrincipal UserPrincipal user,
                              Model model) {
        model.addAttribute("user", user);
        try {
            model.addAttribute("audit", auditHistory.search(filter.toFilter(), page, size));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("audit", auditHistory.search(new SearchForm().toFilter(), 0, 25));
        }
        model.addAttribute("actionSuggestions", Arrays.stream(AuditAction.values())
                .map(Enum::name).sorted().toList());
        return "admin/audit-history";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(@ModelAttribute SearchForm filter) {
        Filter parsed;
        try { parsed = filter.toFilter(); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage()); }
        var rows = auditHistory.export(parsed);
        StringBuilder csv = new StringBuilder("Source,Event ID,Date and Time,Module,Action,Performed By,Entity or Account ID,Status,Description,Old Value,New Value,IP Address,User Agent,Correlation ID,Duration (ms)\r\n");
        for (var a : rows) {
            List<String> cells = Arrays.asList(a.getSource(), string(a.getId()), string(a.getHappenedAt()),
                    a.getModule(), a.getAction(), a.getPerformedBy(), string(a.getEntityId()), a.getOutcome(),
                    a.getDescription(), a.getOldValue(), a.getNewValue(), a.getIpAddress(),
                    a.getUserAgent(), a.getCorrelationId(), string(a.getDurationMs()));
            csv.append(cells.stream().map(AdminAuditWebController::csvCell).collect(Collectors.joining(",")))
                    .append("\r\n");
        }
        byte[] body = csv.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ems-audit-history.csv")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    private static String string(Object object) { return object == null ? "" : object.toString(); }
    private static String csvCell(String input) {
        String text = input == null ? "" : input.replace('\r', ' ').replace('\n', ' ');
        // Prevent spreadsheet formula injection when a downloaded audit CSV is opened.
        String leftTrimmed = text.stripLeading();
        if (!leftTrimmed.isEmpty() && "=+-@".indexOf(leftTrimmed.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
