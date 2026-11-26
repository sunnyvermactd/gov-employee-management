package com.gov.ems.master.repository;
import com.gov.ems.master.entity.SignupOtpChannelMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface SignupOtpChannelMasterRepository extends JpaRepository<SignupOtpChannelMaster,Long> { List<SignupOtpChannelMaster> findByActiveTrueOrderByDisplayOrderAscNameAsc(); Optional<SignupOtpChannelMaster> findByCodeAndActiveTrue(String code); }
