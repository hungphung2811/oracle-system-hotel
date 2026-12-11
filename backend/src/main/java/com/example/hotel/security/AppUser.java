package com.example.hotel.security;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Người dùng đã đăng nhập, giữ trong session. passwordHash chỉ có lúc kiểm tra mật khẩu,
 * bản lưu vào session dùng {@link #withoutPassword()}.
 */
public record AppUser(long id, String username, String fullName, Role role, boolean active, String passwordHash)
		implements UserDetails, Serializable {

	public AppUser withoutPassword() {
		return new AppUser(id, username, fullName, role, active, null);
	}

	public boolean isAdmin() {
		return role == Role.ADMIN;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
	}

	@Override
	public String getPassword() {
		return passwordHash;
	}

	@Override
	public String getUsername() {
		return username;
	}

	@Override
	public boolean isEnabled() {
		return active;
	}

}
