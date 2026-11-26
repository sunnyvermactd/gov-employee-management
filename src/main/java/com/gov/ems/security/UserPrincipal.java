package com.gov.ems.security;

import com.gov.ems.entity.AppUser;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

@Getter
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String fullName;
    private final String email;
    private final String employeeCode;
    private final String password;
    private final boolean enabled;
    private final boolean accountNonLocked;
    private final String roleCode;
    private final String officeType;
    private final String officeName;
    private final Collection<? extends GrantedAuthority> authorities;
    private final AppUser user;

    public UserPrincipal(AppUser user) {
        this.user = user;
        this.id = user.getId();
        this.fullName = user.getFullName();
        this.email = user.getEmail();
        this.employeeCode = user.getEmployeeCode();
        this.password = user.getPassword();
        this.enabled = user.isEnabled();
        this.accountNonLocked = !user.isAccountLocked();
        this.roleCode = user.getRole().getRoleCode().name();
        this.officeType = user.getOfficeType();
        this.officeName = user.getOfficeName();
        this.authorities = Collections.singletonList(
                new SimpleGrantedAuthority("ROLE_" + user.getRole().getRoleCode().name())
        );
    }

    public UserPrincipal(Long id, String email, String fullName, String employeeCode, String roleCode, String officeType, String officeName, boolean enabled, boolean accountNonLocked) {
        this.user = null;
        this.id = id;
        this.fullName = fullName != null ? fullName : email;
        this.email = email;
        this.employeeCode = employeeCode;
        this.password = "";
        this.enabled = enabled;
        this.accountNonLocked = accountNonLocked;
        this.roleCode = roleCode;
        this.officeType = officeType;
        this.officeName = officeName;
        this.authorities = Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + roleCode));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
