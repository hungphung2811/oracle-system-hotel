package com.example.hotel.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.hotel.admin.AdminStore;
import com.example.hotel.admin.AdminStore.LoginRow;
import com.example.hotel.admin.AdminStore.NewUser;

class AdminBootstrapTest {

	private final AdminStore store = mock(AdminStore.class);
	private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

	@Test
	void taoAdminKhiChuaCo() {
		given(store.findLogin("quantri")).willReturn(Optional.empty());

		new AdminBootstrap(store, encoder, " QuanTri ", "mot-mat-khau-dai").run(null);

		ArgumentCaptor<NewUser> created = ArgumentCaptor.forClass(NewUser.class);
		verify(store).createUser(created.capture());
		assertThat(created.getValue().username()).isEqualTo("quantri");
		assertThat(created.getValue().role()).isEqualTo("ADMIN");
		assertThat(created.getValue().passwordHash()).startsWith("{bcrypt}");
		assertThat(encoder.matches("mot-mat-khau-dai", created.getValue().passwordHash())).isTrue();
	}

	@Test
	void khongGhiDeKhiDaCo() {
		given(store.findLogin("quantri"))
				.willReturn(Optional.of(new LoginRow(1L, "quantri", "Quản trị", "ADMIN", "Y", "{bcrypt}cu")));

		new AdminBootstrap(store, encoder, "quantri", "mot-mat-khau-dai").run(null);

		verify(store, never()).createUser(any());
	}

	@Test
	void boQuaKhiThieuBienHoacMatKhauNgan() {
		new AdminBootstrap(store, encoder, "", "").run(null);
		new AdminBootstrap(store, encoder, "quantri", "ngan").run(null);

		verify(store, never()).findLogin(any());
		verify(store, never()).createUser(any());
	}

	@Test
	void ordsLoiKhongLamHongKhoiDong() {
		given(store.findLogin("quantri")).willThrow(new IllegalStateException("ORDS chưa sẵn sàng"));

		new AdminBootstrap(store, encoder, "quantri", "mot-mat-khau-dai").run(null);

		verify(store, never()).createUser(any());
	}

}
