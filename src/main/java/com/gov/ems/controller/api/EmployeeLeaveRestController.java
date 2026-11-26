package com.gov.ems.controller.api;
import com.gov.ems.dto.common.ApiResponse;
import com.gov.ems.dto.employee.EmployeeLeaveRequest;
import com.gov.ems.entity.*;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeLeaveService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.math.BigDecimal;
@RestController @RequiredArgsConstructor
public class EmployeeLeaveRestController {
 private final EmployeeLeaveService service;
 private Map<String,Object> item(EmployeeLeave x){
  Map<String,Object> m=new LinkedHashMap<>();m.put("id",x.getId());m.put("employeeId",x.getEmployee().getId());
  m.put("leaveType",x.getLeaveType().getName());m.put("fromDate",x.getFromDate());m.put("toDate",x.getToDate());
  m.put("numberOfDays",x.getNumberOfDays());m.put("dayType",x.getDayType());m.put("halfSession",x.getHalfSession());m.put("reason",x.getReason());m.put("status",x.getStatus());m.put("remarks",x.getRemarks());return m;
 }
 @GetMapping("/api/employees/{employeeId}/leaves") public ResponseEntity<?> list(@PathVariable Long employeeId,@AuthenticationPrincipal UserPrincipal u){
  return ResponseEntity.ok(ApiResponse.success("Leaves retrieved",service.list(employeeId,u).stream().map(this::item).toList()));
 }
 @PostMapping("/api/employees/{employeeId}/leaves") public ResponseEntity<?> apply(@PathVariable Long employeeId,@Valid @RequestBody EmployeeLeaveRequest r,@AuthenticationPrincipal UserPrincipal u){
  return ResponseEntity.ok(ApiResponse.success("Leave submitted",item(service.apply(employeeId,r,u))));
 }
 @GetMapping("/api/employees/{employeeId}/leave-balances") public ResponseEntity<?> balances(@PathVariable Long employeeId,@AuthenticationPrincipal UserPrincipal u){
  return ResponseEntity.ok(ApiResponse.success("Leave balances",service.balances(employeeId,u).stream().map(b->Map.of("leaveTypeId",b.getLeaveType().getId(),"leaveType",b.getLeaveType().getName(),"availableDays",b.getAvailableDays())).toList()));
 }
 @PutMapping("/api/leaves/master/{employeeId}/{typeId}") public ResponseEntity<?> allocate(@PathVariable Long employeeId,@PathVariable Long typeId,@RequestBody Map<String,BigDecimal> body,@AuthenticationPrincipal UserPrincipal u){
  if(body.get("availableDays")==null) throw new IllegalArgumentException("availableDays is required");
  var b=service.allocate(employeeId,typeId,body.get("availableDays"),u);
  return ResponseEntity.ok(ApiResponse.success("Balance saved",Map.of("id",b.getId(),"availableDays",b.getAvailableDays())));
 }
 @GetMapping("/api/leaves/types") public ResponseEntity<?> types(@AuthenticationPrincipal UserPrincipal u){return ResponseEntity.ok(ApiResponse.success("Leave types",service.types(u)));}
 @GetMapping("/api/leaves/pending") public ResponseEntity<?> pending(@AuthenticationPrincipal UserPrincipal u){return ResponseEntity.ok(ApiResponse.success("Pending requests",service.pending(u).stream().map(this::item).toList()));}
 @PostMapping("/api/leaves/{leaveId}/decision") public ResponseEntity<?> decision(@PathVariable Long leaveId,@RequestBody Map<String,Object> body,@AuthenticationPrincipal UserPrincipal u){
  if(!(body.get("approve") instanceof Boolean))throw new IllegalArgumentException("approve must be boolean");
  return ResponseEntity.ok(ApiResponse.success("Decision recorded",item(service.decide(leaveId,(Boolean)body.get("approve"),(String)body.get("remarks"),u))));
 }
}
