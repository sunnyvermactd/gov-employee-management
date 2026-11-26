package com.gov.ems.service;

import com.gov.ems.dto.employee.EmployeeLeaveRequest;
import com.gov.ems.entity.*;
import com.gov.ems.exception.*;
import com.gov.ems.repository.*;
import com.gov.ems.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;

@Service @RequiredArgsConstructor
public class EmployeeLeaveService {
 private final EmployeeLeaveRepository leaveRepo;
 private final EmployeeLeaveBalanceRepository balanceRepo;
 private final LeaveTypeRepository typeRepo;
 private final EmployeeProfileRepository employeeRepo;
 private final AppUserRepository userRepo;
 private void role(UserPrincipal user,String... allowed) {
  if(user==null || Arrays.stream(allowed).noneMatch(r->r.equals(user.getRoleCode())))
   throw new UnauthorizedAccessException("You are not authorized for this Leave Management action.");
 }
 private EmployeeProfile employee(Long id, UserPrincipal user) {
  EmployeeProfile e=employeeRepo.findById(id).orElseThrow(()->new ResourceNotFoundException("Employee not found"));
  if("EMPLOYEE".equals(user.getRoleCode())) {
   if(user.getEmployeeCode()==null || !user.getEmployeeCode().equalsIgnoreCase(e.getEmployeeCode()))
    throw new UnauthorizedAccessException("Employees can access only their own leave records.");
  } else if (e.getOfficeType()==null || e.getOfficeName()==null || user.getOfficeType()==null || user.getOfficeName()==null ||
    !e.getOfficeType().equalsIgnoreCase(user.getOfficeType()) || !e.getOfficeName().equalsIgnoreCase(user.getOfficeName()))
   throw new UnauthorizedAccessException("Employee is outside your designated office.");
  return e;
 }
 private AppUser actor(UserPrincipal user){return userRepo.findById(user.getId()).orElseThrow(()->new ResourceNotFoundException("User not found"));}
 @Transactional(readOnly=true) public List<EmployeeLeave> list(Long id,UserPrincipal user){
  role(user,"EMPLOYEE","OFFICE_ADMIN_CREATER","OFFICE_ADMIN_APPROVER"); employee(id,user);
  return leaveRepo.findByEmployeeIdOrderByFromDateDesc(id);
 }
 @Transactional(readOnly=true) public List<EmployeeLeaveBalance> balances(Long id,UserPrincipal user){
  role(user,"EMPLOYEE","OFFICE_ADMIN_CREATER","OFFICE_ADMIN_APPROVER"); employee(id,user);
  return balanceRepo.findByEmployeeId(id);
 }
 @Transactional(readOnly=true) public List<LeaveType> types(UserPrincipal user){
  role(user,"EMPLOYEE","OFFICE_ADMIN_CREATER","OFFICE_ADMIN_APPROVER"); return typeRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc();
 }
 @Transactional public EmployeeLeaveBalance allocate(Long id,Long typeId,BigDecimal days,UserPrincipal user){
  role(user,"OFFICE_ADMIN_CREATER"); EmployeeProfile e=employee(id,user);
  if(days==null || days.signum()<0 || days.remainder(new BigDecimal("0.5")).signum()!=0) throw new BusinessValidationException("Available days must be non-negative and in increments of 0.5");
  LeaveType type=typeRepo.findById(typeId).orElseThrow(()->new ResourceNotFoundException("Leave type not found"));
  if(!type.isActive()) throw new BusinessValidationException("Leave type inactive");
  EmployeeLeaveBalance b=balanceRepo.lockBalance(id,typeId).orElseGet(()->{
   EmployeeLeaveBalance n=new EmployeeLeaveBalance();n.setEmployee(e);n.setLeaveType(type);return n;});
  BigDecimal pending=leaveRepo.pendingDays(id,typeId);
  if(days.compareTo(pending)<0) throw new BusinessValidationException("Balance cannot be less than pending leave days: "+pending);
  b.setAvailableDays(days); b.setUpdatedBy(actor(user));b.setUpdatedAt(LocalDateTime.now());return balanceRepo.save(b);
 }
 @Transactional public EmployeeLeave apply(Long id,EmployeeLeaveRequest req,UserPrincipal user){
  role(user,"EMPLOYEE","OFFICE_ADMIN_CREATER");EmployeeProfile e=employee(id,user);
  if(req.getFromDate()==null || req.getToDate()==null || req.getToDate().isBefore(req.getFromDate()))
   throw new BusinessValidationException("Invalid leave dates");
  LeaveType type=typeRepo.findById(req.getLeaveTypeId()).orElseThrow(()->new ResourceNotFoundException("Leave type not found"));
  if(!type.isActive()) throw new BusinessValidationException("Leave type inactive");
  EmployeeLeaveBalance balance=balanceRepo.lockBalance(id,type.getId()).orElseThrow(()->new BusinessValidationException("Creator must allocate a leave balance first"));
  String dayType=req.getDayType()==null?"FULL_DAY":req.getDayType();
  if(!"FULL_DAY".equals(dayType) && !"HALF_DAY".equals(dayType))
   throw new BusinessValidationException("Invalid day type");
  String halfSession=null;
  BigDecimal days;
  if("HALF_DAY".equals(dayType)){
   if(!req.getFromDate().equals(req.getToDate()))
    throw new BusinessValidationException("Half-day leave must be for a single date");
   halfSession=req.getHalfSession();
   if(!"FIRST_HALF".equals(halfSession) && !"SECOND_HALF".equals(halfSession))
    throw new BusinessValidationException("Select First Half or Second Half");
   days=new BigDecimal("0.5");
  }else{
   days=BigDecimal.valueOf(java.time.temporal.ChronoUnit.DAYS.between(req.getFromDate(),req.getToDate())+1);
  }
  if(leaveRepo.countOverlap(id,req.getFromDate(),req.getToDate(),dayType,halfSession)>0)
   throw new BusinessValidationException("An overlapping leave request already exists for this date and session");
  if(days.compareTo(balance.getAvailableDays().subtract(leaveRepo.pendingDays(id,type.getId())))>0)
   throw new BusinessValidationException("Insufficient available leave balance");
  AppUser a=actor(user);
  return leaveRepo.save(EmployeeLeave.builder().employee(e).leaveType(type).fromDate(req.getFromDate()).toDate(req.getToDate())
   .numberOfDays(days).dayType(dayType).halfSession(halfSession).reason(req.getReason()).status("PENDING").createdBy(a).updatedBy(a).build());
 }
 @Transactional(readOnly=true) public List<EmployeeLeave> pending(UserPrincipal user){
  role(user,"OFFICE_ADMIN_APPROVER");
  return leaveRepo.findByStatusOrderByAppliedDateAsc("PENDING").stream().filter(l->
   l.getEmployee().getOfficeType()!=null && l.getEmployee().getOfficeName()!=null && user.getOfficeType()!=null && user.getOfficeName()!=null &&
   l.getEmployee().getOfficeType().equalsIgnoreCase(user.getOfficeType()) && l.getEmployee().getOfficeName().equalsIgnoreCase(user.getOfficeName())).toList();
 }
 @Transactional public EmployeeLeave decide(Long leaveId,boolean approve,String remarks,UserPrincipal user){
  role(user,"OFFICE_ADMIN_APPROVER");
  EmployeeLeave l=leaveRepo.lockById(leaveId).orElseThrow(()->new ResourceNotFoundException("Leave request not found"));
  employee(l.getEmployee().getId(),user);
  if(!"PENDING".equals(l.getStatus()))throw new BusinessValidationException("Leave request already processed");
  if(approve){
   EmployeeLeaveBalance b=balanceRepo.lockBalance(l.getEmployee().getId(),l.getLeaveType().getId())
    .orElseThrow(()->new BusinessValidationException("Leave balance not available"));
   if(b.getAvailableDays().compareTo(l.getNumberOfDays())<0)throw new BusinessValidationException("Insufficient leave balance");
   b.setAvailableDays(b.getAvailableDays().subtract(l.getNumberOfDays()));b.setUpdatedBy(actor(user));b.setUpdatedAt(LocalDateTime.now());balanceRepo.save(b);
  }
  l.setStatus(approve?"APPROVED":"REJECTED");l.setRemarks(remarks);l.setApprovedRejectedDate(LocalDateTime.now());
  l.setApprovedRejectedBy(actor(user));l.setUpdatedBy(actor(user));l.setUpdatedAt(LocalDateTime.now());return leaveRepo.save(l);
 }
}
