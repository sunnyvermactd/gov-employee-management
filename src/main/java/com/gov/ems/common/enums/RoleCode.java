package com.gov.ems.common.enums;

/**
 * Application roles.
 *
 * DEPARTMENT_ADMIN is a read-only cross-office administrator.
 * OFFICE_ADMIN_CREATER creates/updates/deletes employee profiles and all such actions remain
 * pending until a OFFICE_ADMIN_APPROVER approves them.
 * OFFICE_ADMIN_APPROVER reviews OFFICE_ADMIN_CREATER requests and approves/rejects them.
 * SUPER_ADMIN is reserved for admin@ems.gov.in.
 */
public enum RoleCode {
    DEPARTMENT_ADMIN,
    OFFICE_ADMIN_CREATER,
    OFFICE_ADMIN_APPROVER,
    EMPLOYEE,
    SUPER_ADMIN
}
