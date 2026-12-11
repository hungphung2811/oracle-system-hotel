package com.example.hotel.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.hotel.admin.AdminStore;
import com.example.hotel.admin.AdminStore.NewUser;

import lombok.extern.slf4j.Slf4j;

/**
 * Tạo tài khoản quản trị đầu tiên lúc khởi động, vì database/04_admin.sql không chứa tài khoản
 * hay mật khẩu nào. Chỉ chạy khi có đủ BOOTSTRAP_ADMIN_USERNAME và BOOTSTRAP_ADMIN_PASSWORD, và
 * chỉ tạo khi tên đó chưa có, nên để nguyên biến cũng không ghi đè mật khẩu đã đổi.
 */
@Slf4j
@Component
public class AdminBootstrap implements ApplicationRunner {

	private final AdminStore store;
	private final PasswordEncoder encoder;
	private final String username;
	private final String password;

	public AdminBootstrap(AdminStore store, PasswordEncoder encoder,
			@Value("${bootstrap-admin.username:}") String username,
			@Value("${bootstrap-admin.password:}") String password) {
		this.store = store;
		this.encoder = encoder;
		this.username = username.strip().toLowerCase();
		this.password = password;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (username.isEmpty() || password.isEmpty()) {
			return;
		}
		if (password.length() < 8) {
			log.warn("BOOTSTRAP_ADMIN_PASSWORD phải dài ít nhất 8 ký tự, bỏ qua việc tạo tài khoản quản trị");
			return;
		}
		try {
			if (store.findLogin(username).isPresent()) {
				return;
			}
			store.createUser(new NewUser(username, "Quản trị viên", encoder.encode(password), Role.ADMIN.name(), "Y"));
			log.info("Đã tạo tài khoản quản trị '{}'. Nên xoá BOOTSTRAP_ADMIN_PASSWORD khỏi file env.", username);
		} catch (RuntimeException e) {
			// ORDS chưa sẵn sàng không được làm hỏng việc khởi động; lần chạy sau sẽ thử lại.
			log.warn("Không tạo được tài khoản quản trị '{}': {}", username, e.getMessage());
		}
	}

}
