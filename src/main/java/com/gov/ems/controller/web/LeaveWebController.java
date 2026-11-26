package com.gov.ems.controller.web;
import com.gov.ems.dto.employee.EmployeeLeaveRequest;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeLeaveService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;

@Controller @RequestMapping("/leaves") @RequiredArgsConstructor
public class LeaveWebController {
 private final EmployeeLeaveService service;
 private final EmployeeProfileRepository employeeRepo;
 private Long own(UserPrincipal u){
  if(u.getEmployeeCode()==null)throw new IllegalArgumentException("Employee profile is not linked to this login");
  return employeeRepo.findByEmployeeCode(u.getEmployeeCode()).orElseThrow(()->new IllegalArgumentException("Employee profile not found")).getId();
 }
 private List<EmployeeProfile> office(UserPrincipal u){
  if("EMPLOYEE".equals(u.getRoleCode()))return List.of(employeeRepo.findById(own(u)).orElseThrow());
  return employeeRepo.findAll().stream().filter(e->e.getOfficeName()!=null && e.getOfficeType()!=null && u.getOfficeName()!=null && u.getOfficeType()!=null &&
   e.getOfficeName().equalsIgnoreCase(u.getOfficeName()) && e.getOfficeType().equalsIgnoreCase(u.getOfficeType())).sorted(Comparator.comparing(EmployeeProfile::getFullName)).toList();
 }
 @GetMapping public String index(@AuthenticationPrincipal UserPrincipal u,@RequestParam(required=false) Long employeeId,Model model){
  Long selected="EMPLOYEE".equals(u.getRoleCode())?own(u):employeeId;
  model.addAttribute("role",u.getRoleCode());model.addAttribute("employees",office(u));model.addAttribute("selected",selected);
  model.addAttribute("types",service.types(u));
  if(selected!=null){model.addAttribute("history",service.list(selected,u));model.addAttribute("balances",service.balances(selected,u));}
  return "leave/leave-management";
 }
 @PostMapping("/apply") public String apply(@AuthenticationPrincipal UserPrincipal u,@RequestParam Long employeeId,@RequestParam Long leaveTypeId,
  @RequestParam LocalDate fromDate,@RequestParam LocalDate toDate,@RequestParam(defaultValue="FULL_DAY") String dayType,
  @RequestParam(required=false) String halfSession,@RequestParam(required=false) String reason,RedirectAttributes redirect){
  try{service.apply(employeeId,new EmployeeLeaveRequest(leaveTypeId,fromDate,toDate,reason,dayType,halfSession),u);redirect.addFlashAttribute("success","Leave request submitted for approval");}
  catch(RuntimeException e){redirect.addFlashAttribute("error",e.getMessage());}
  return "redirect:/leaves"+("EMPLOYEE".equals(u.getRoleCode())?"":"?employeeId="+employeeId);
 }
 @GetMapping("/master") public String master(@AuthenticationPrincipal UserPrincipal u,@RequestParam(required=false) Long employeeId,Model model){
  model.addAttribute("employees",office(u));model.addAttribute("selected",employeeId);model.addAttribute("types",service.types(u));
  if(employeeId!=null)model.addAttribute("balances",service.balances(employeeId,u));
  return "leave/leave-master";
 }
 @PostMapping("/master") public String allocate(@AuthenticationPrincipal UserPrincipal u,@RequestParam Long employeeId,@RequestParam Long leaveTypeId,@RequestParam BigDecimal availableDays,RedirectAttributes redirect){
  try{service.allocate(employeeId,leaveTypeId,availableDays,u);redirect.addFlashAttribute("success","Leave balance saved");}
  catch(RuntimeException e){redirect.addFlashAttribute("error",e.getMessage());}
  return "redirect:/leaves/master?employeeId="+employeeId;
 }
 @GetMapping("/approvals") public String approvals(@AuthenticationPrincipal UserPrincipal u,Model model){model.addAttribute("pending",service.pending(u));return "leave/leave-approvals";}
 @PostMapping("/approvals/{id}") public String decide(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id,@RequestParam boolean approve,@RequestParam(required=false) String remarks,RedirectAttributes redirect){
  try{service.decide(id,approve,remarks,u);redirect.addFlashAttribute("success","Leave request processed");}
  catch(RuntimeException e){redirect.addFlashAttribute("error",e.getMessage());}
  return "redirect:/leaves/approvals";
 }
}
