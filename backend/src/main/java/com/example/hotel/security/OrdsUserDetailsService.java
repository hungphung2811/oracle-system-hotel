package com.example.hotel.security;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import com.example.hotel.admin.AdminStore;

/** Đọc tài khoản từ bảng APP_USERS qua handler ORDS users/login/:username. */
@Component
public class OrdsUserDetailsService implements UserDetailsService {

	private final AdminStore store;

	public OrdsUserDetailsService(AdminStore store) {
		this.store = store;
	}

	@Override
	public AppUser loadUserByUsername(String username) {
		String key = username == null ? "" : username.strip().toLowerCase();
		return store.findLogin(key)
				.map(u -> new AppUser(u.userId(), u.username(), u.fullName(), Role.valueOf(u.role()),
						"Y".equals(u.active()), u.passwordHash()))
				.orElseThrow(() -> new UsernameNotFoundException(key));
	}

}
