package com.example.hotel.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.hotel.admin.AdminStore;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	public record LoginRequest(@NotBlank String username, @NotBlank String password) {
	}

	public record ChangePasswordRequest(@NotBlank String currentPassword,
			@NotBlank @Size(min = 8, max = 72, message = "dài 8 đến 72 ký tự") String newPassword) {
	}

	public record MeDto(long id, String username, String fullName, Role role) {
		static MeDto of(AppUser u) {
			return new MeDto(u.id(), u.username(), u.fullName(), u.role());
		}
	}

	private final AuthenticationManager authManager;
	private final SecurityContextRepository contextRepository;
	private final OrdsUserDetailsService users;
	private final PasswordEncoder encoder;
	private final AdminStore store;

	public AuthController(AuthenticationManager authManager, SecurityContextRepository contextRepository,
			OrdsUserDetailsService users, PasswordEncoder encoder, AdminStore store) {
		this.authManager = authManager;
		this.contextRepository = contextRepository;
		this.users = users;
		this.encoder = encoder;
		this.store = store;
	}

	@PostMapping("/login")
	public MeDto login(@Valid @RequestBody LoginRequest req, HttpServletRequest request,
			HttpServletResponse response) {
		Authentication checked = authManager.authenticate(
				UsernamePasswordAuthenticationToken.unauthenticated(req.username(), req.password()));
		AppUser user = ((AppUser) checked.getPrincipal()).withoutPassword();

		// Đổi session ID sau khi đăng nhập để chống session fixation.
		if (request.getSession(false) != null) {
			request.changeSessionId();
		}
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(
				UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
		SecurityContextHolder.setContext(context);
		contextRepository.saveContext(context, request, response);
		return MeDto.of(user);
	}

	/** Phát cookie XSRF-TOKEN cho trang đăng nhập; lấy token ra là đủ để CsrfFilter ghi cookie. */
	@GetMapping("/csrf")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void csrf(CsrfToken token) {
		token.getToken();
	}

	@GetMapping("/me")
	public MeDto me(@AuthenticationPrincipal AppUser user) {
		return MeDto.of(user);
	}

	@PostMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changePassword(@AuthenticationPrincipal AppUser user, @Valid @RequestBody ChangePasswordRequest req) {
		AppUser current = users.loadUserByUsername(user.username());
		if (!encoder.matches(req.currentPassword(), current.passwordHash())) {
			// 400 chứ không 401, để frontend không hiểu nhầm là phiên đăng nhập đã hết.
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu hiện tại không đúng");
		}
		store.changePassword(user.id(), encoder.encode(req.newPassword()));
	}

}
