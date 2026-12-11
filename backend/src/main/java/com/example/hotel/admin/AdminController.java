package com.example.hotel.admin;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.hotel.admin.AdminDtos.CreateUserRequest;
import com.example.hotel.admin.AdminDtos.CustomerRequest;
import com.example.hotel.admin.AdminDtos.DashboardDto;
import com.example.hotel.admin.AdminDtos.MonthRevenue;
import com.example.hotel.admin.AdminDtos.ResetPasswordRequest;
import com.example.hotel.admin.AdminDtos.RoomRequest;
import com.example.hotel.admin.AdminDtos.RoomTypeRequest;
import com.example.hotel.admin.AdminDtos.RoomTypeStat;
import com.example.hotel.admin.AdminDtos.ServiceRequest;
import com.example.hotel.admin.AdminDtos.Summary;
import com.example.hotel.admin.AdminDtos.UpdateUserRequest;
import com.example.hotel.admin.AdminDtos.UserDto;
import com.example.hotel.admin.AdminStore.CustomerInput;
import com.example.hotel.admin.AdminStore.NewUser;
import com.example.hotel.admin.AdminStore.RoomInput;
import com.example.hotel.admin.AdminStore.RoomTypeInput;
import com.example.hotel.admin.AdminStore.ServiceInput;
import com.example.hotel.admin.AdminStore.UserUpdate;
import com.example.hotel.security.AppUser;

/**
 * Trang quản trị, chỉ vai trò ADMIN (chặn ở SecurityConfig). Danh sách danh mục dùng lại
 * GET /api/room-types, /api/rooms, /api/services, /api/customers.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

	/** {"id": ...} trả về sau khi tạo. */
	public record IdDto(long id) {
	}

	private final AdminStore store;
	private final PasswordEncoder encoder;

	public AdminController(AdminStore store, PasswordEncoder encoder) {
		this.store = store;
		this.encoder = encoder;
	}

	@GetMapping("/dashboard")
	public DashboardDto dashboard() {
		return new DashboardDto(Summary.of(store.summary()),
				store.revenue().stream().map(MonthRevenue::of).toList(),
				store.roomTypeStats().stream().map(RoomTypeStat::of).toList());
	}

	// ---------- Loại phòng ----------

	@PostMapping("/room-types")
	@ResponseStatus(HttpStatus.CREATED)
	public IdDto createRoomType(@Valid @RequestBody RoomTypeRequest req) {
		return new IdDto(store.createRoomType(roomType(req)));
	}

	@PutMapping("/room-types/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateRoomType(@PathVariable long id, @Valid @RequestBody RoomTypeRequest req) {
		store.updateRoomType(id, roomType(req));
	}

	@DeleteMapping("/room-types/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteRoomType(@PathVariable long id) {
		store.deleteRoomType(id);
	}

	private static RoomTypeInput roomType(RoomTypeRequest r) {
		return new RoomTypeInput(r.name().strip(), r.pricePerNight(), r.capacity());
	}

	// ---------- Phòng ----------

	@PostMapping("/rooms")
	@ResponseStatus(HttpStatus.CREATED)
	public IdDto createRoom(@Valid @RequestBody RoomRequest req) {
		return new IdDto(store.createRoom(room(req)));
	}

	@PutMapping("/rooms/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateRoom(@PathVariable long id, @Valid @RequestBody RoomRequest req) {
		store.updateRoom(id, room(req));
	}

	@DeleteMapping("/rooms/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteRoom(@PathVariable long id) {
		store.deleteRoom(id);
	}

	private static RoomInput room(RoomRequest r) {
		return new RoomInput(r.roomNo().strip(), r.typeId(), r.floorNo(), r.status());
	}

	// ---------- Dịch vụ ----------

	@PostMapping("/services")
	@ResponseStatus(HttpStatus.CREATED)
	public IdDto createService(@Valid @RequestBody ServiceRequest req) {
		return new IdDto(store.createService(new ServiceInput(req.name().strip(), req.price())));
	}

	@PutMapping("/services/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateService(@PathVariable long id, @Valid @RequestBody ServiceRequest req) {
		store.updateService(id, new ServiceInput(req.name().strip(), req.price()));
	}

	@DeleteMapping("/services/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteService(@PathVariable long id) {
		store.deleteService(id);
	}

	// ---------- Khách hàng (thêm mới ở POST /api/customers cho lễ tân) ----------

	@PutMapping("/customers/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateCustomer(@PathVariable long id, @Valid @RequestBody CustomerRequest req) {
		String email = req.email() == null || req.email().isBlank() ? null : req.email().strip();
		store.updateCustomer(id,
				new CustomerInput(req.fullName().strip(), req.phone(), req.idNumber().strip(), email));
	}

	@DeleteMapping("/customers/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteCustomer(@PathVariable long id) {
		store.deleteCustomer(id);
	}

	// ---------- Tài khoản ----------

	@GetMapping("/users")
	public List<UserDto> users() {
		return store.users().stream().map(UserDto::of).toList();
	}

	@PostMapping("/users")
	@ResponseStatus(HttpStatus.CREATED)
	public IdDto createUser(@Valid @RequestBody CreateUserRequest req) {
		return new IdDto(store.createUser(new NewUser(req.username().toLowerCase(), req.fullName().strip(),
				encoder.encode(req.password()), req.role().name(), "Y")));
	}

	/** Không cho tự hạ quyền hoặc tự khoá, tránh mất tài khoản quản trị cuối cùng. */
	@PutMapping("/users/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateUser(@AuthenticationPrincipal AppUser me, @PathVariable long id,
			@Valid @RequestBody UpdateUserRequest req) {
		if (id == me.id() && (!req.active() || req.role() != me.role())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Không thể tự khoá hoặc tự đổi vai trò của chính mình");
		}
		store.updateUser(id, new UserUpdate(req.fullName().strip(), req.role().name(), req.active() ? "Y" : "N"));
	}

	@PutMapping("/users/{id}/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void resetPassword(@PathVariable long id, @Valid @RequestBody ResetPasswordRequest req) {
		store.changePassword(id, encoder.encode(req.password()));
	}

}
