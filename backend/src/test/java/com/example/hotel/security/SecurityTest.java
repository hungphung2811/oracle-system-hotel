package com.example.hotel.security;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.MethodMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.hotel.admin.AdminController;
import com.example.hotel.admin.AdminStore;
import com.example.hotel.admin.AdminStore.ServiceInput;
import com.example.hotel.service.BookingService;
import com.example.hotel.service.HotelStore;
import com.example.hotel.web.HotelController;

@WebMvcTest(controllers = { AuthController.class, AdminController.class, HotelController.class })
@Import(SecurityConfig.class)
class SecurityTest {

	private static final AppUser ADMIN = new AppUser(1, "admin", "Quản trị", Role.ADMIN, true, null);
	private static final AppUser LE_TAN = new AppUser(2, "letan", "Lễ tân", Role.RECEPTIONIST, true, null);

	@Autowired
	private MockMvc mvc;

	@Autowired
	private PasswordEncoder encoder;

	@MockitoBean
	private OrdsUserDetailsService users;

	@MockitoBean
	private AdminStore adminStore;

	@MockitoBean
	private HotelStore hotelStore;

	@MockitoBean
	private BookingService bookingService;

	/** csrf() của spring-security-test thay repository CSRF trong context dùng chung, nên test này cần context mới. */
	@Test
	@DirtiesContext(methodMode = MethodMode.BEFORE_METHOD)
	void chuaDangNhapThi401VaNhanCookieCsrf() throws Exception {
		mvc.perform(get("/api/rooms")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/csrf"))
				.andExpect(status().isNoContent())
				.andExpect(cookie().exists("XSRF-TOKEN"));
	}

	@Test
	void leTanKhongVaoDuocTrangQuanTri() throws Exception {
		given(hotelStore.rooms(any(), any())).willReturn(List.of());
		mvc.perform(get("/api/rooms").with(user(LE_TAN))).andExpect(status().isOk());
		mvc.perform(get("/api/admin/users").with(user(LE_TAN))).andExpect(status().isForbidden());
	}

	@Test
	void adminGhiPhaiCoCsrf() throws Exception {
		given(adminStore.createService(any())).willReturn(105L);
		String body = "{\"name\":\"Spa\",\"price\":300000}";

		mvc.perform(post("/api/admin/services").with(user(ADMIN))
				.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/admin/services").with(user(ADMIN)).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(105));
		verify(adminStore).createService(new ServiceInput("Spa", 300000L));
	}

	@Test
	void dangNhapDungThiPhienDungDuocChoRequestSau() throws Exception {
		given(users.loadUserByUsername("admin"))
				.willReturn(new AppUser(1, "admin", "Quản trị", Role.ADMIN, true, encoder.encode("mat-khau-dung")));
		MockHttpSession session = new MockHttpSession();

		mvc.perform(post("/api/auth/login").session(session).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"admin\",\"password\":\"mat-khau-dung\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("ADMIN"))
				.andExpect(jsonPath("$.passwordHash").doesNotExist());

		mvc.perform(get("/api/auth/me").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("admin"));
	}

	@Test
	void saiMatKhauHoacBiKhoaThi401() throws Exception {
		given(users.loadUserByUsername("admin"))
				.willReturn(new AppUser(1, "admin", "Quản trị", Role.ADMIN, true, encoder.encode("mat-khau-dung")));
		given(users.loadUserByUsername("khoa"))
				.willReturn(new AppUser(3, "khoa", "Bị khoá", Role.RECEPTIONIST, false, encoder.encode("mat-khau-dung")));

		mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"admin\",\"password\":\"sai\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Sai tên đăng nhập hoặc mật khẩu"));
		mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"khoa\",\"password\":\"mat-khau-dung\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Tài khoản đã bị khoá"));
	}

	@Test
	void adminKhongTuKhoaChinhMinh() throws Exception {
		mvc.perform(put("/api/admin/users/1").with(user(ADMIN)).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"fullName\":\"Quản trị\",\"role\":\"ADMIN\",\"active\":false}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("chính mình")));
		verify(adminStore, never()).updateUser(eq(1L), any());
	}

	@Test
	void doiMatKhauSaiMatKhauCuThi400() throws Exception {
		given(users.loadUserByUsername("letan"))
				.willReturn(new AppUser(2, "letan", "Lễ tân", Role.RECEPTIONIST, true, encoder.encode("mat-khau-dung")));
		mvc.perform(post("/api/auth/password").with(user(LE_TAN)).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"sai\",\"newPassword\":\"MatKhauMoi1\"}"))
				.andExpect(status().isBadRequest());
		verify(adminStore, never()).changePassword(eq(2L), any());
	}

}
