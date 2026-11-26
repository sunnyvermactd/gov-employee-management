package com.gov.ems.master.dto;

import java.util.*;
import lombok.*;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SignupMastersResponse {
    private List<OfficeTypeOption> officeTypes;
    private List<OfficeOption> offices;
    private List<AccountTypeOption> accountTypes;
    private List<DesignationOption> designations;
    private List<OtpChannelOption> otpChannels;

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class OfficeTypeOption { private Long id; private String code; private String name; }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class OfficeOption { private Long id; private String officeCode; private String officeName; private Long officeTypeId; private String officeTypeCode; }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AccountTypeOption { private Long id; private String code; private String name; private String roleCode; }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DesignationOption { private Long id; private String code; private String name; }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class OtpChannelOption { private Long id; private String code; private String name; }
}
