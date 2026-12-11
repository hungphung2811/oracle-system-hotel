package com.example.hotel.ords;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.example.hotel.ords.OrdsClient.Items;

class OrdsClientTest {

	private static final String BASE = "https://ords.test/ords/demo";
	private static final String TOKEN_JSON = """
			{"access_token":"tok-%s","token_type":"bearer","expires_in":3600}""";

	record TypeRow(Long typeId, String typeName) {
	}

	record Created(Long bookingId) {
	}

	private MockRestServiceServer server;
	private OrdsClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		client = new OrdsClient(new OrdsProperties(BASE + "/", "id", "secret"), builder);
	}

	private void expectToken(String suffix) {
		server.expect(once(), requestTo(BASE + "/oauth/token"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", "Basic aWQ6c2VjcmV0"))
				.andExpect(content().string("grant_type=client_credentials"))
				.andRespond(withSuccess(TOKEN_JSON.formatted(suffix), MediaType.APPLICATION_JSON));
	}

	@Test
	void layTokenRoiDocDanhSachSnakeCase() {
		expectToken("1");
		server.expect(requestTo(BASE + "/hotel/room-types"))
				.andExpect(header("Authorization", "Bearer tok-1"))
				.andRespond(withSuccess("""
						{"items":[{"type_id":1,"type_name":"Standard","links":[]}],"hasMore":false}""",
						MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/hotel/room-types"))
				.andExpect(header("Authorization", "Bearer tok-1"))
				.andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

		var type = new ParameterizedTypeReference<Items<TypeRow>>() {
		};
		assertThat(client.get(type, "/room-types").items()).containsExactly(new TypeRow(1L, "Standard"));
		assertThat(client.get(type, "/room-types").items()).isEmpty();
		server.verify();
	}

	@Test
	void guiBodySnakeCaseVaDocKetQua() {
		expectToken("1");
		server.expect(requestTo(BASE + "/hotel/bookings"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(content().json("{\"room_id\":5}"))
				.andExpect(header("Content-Length", "13"))
				.andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
						.body("{\"booking_id\":123}"));

		record NewBooking(long roomId) {
		}
		assertThat(client.post(new NewBooking(5), Created.class, "/bookings").bookingId()).isEqualTo(123L);
		server.verify();
	}

	@Test
	void loiTuHandlerMangTheoMaOra() {
		expectToken("1");
		server.expect(requestTo(BASE + "/hotel/bookings/7/status"))
				.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body("""
						{"error_code":-20010,"error_message":"ORA-20010: Booking không ở trạng thái BOOKED"}"""));

		assertThatThrownBy(() -> client.post(Map.of("action", "CHECK_IN"), "/bookings/{id}/status", 7))
				.isInstanceOfSatisfying(OrdsException.class, e -> {
					assertThat(e.httpStatus()).isEqualTo(400);
					assertThat(e.oraCode()).isEqualTo(20010);
					assertThat(e.getMessage()).startsWith("ORA-20010:");
				});
	}

	@Test
	void tokenHetHanThiLayLaiVaGoiLai() {
		expectToken("1");
		server.expect(requestTo(BASE + "/hotel/services"))
				.andRespond(withStatus(HttpStatus.UNAUTHORIZED));
		expectToken("2");
		server.expect(requestTo(BASE + "/hotel/services"))
				.andExpect(header("Authorization", "Bearer tok-2"))
				.andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

		assertThat(client.get(new ParameterizedTypeReference<Items<TypeRow>>() {
		}, "/services").items()).isEqualTo(List.of());
		server.verify();
	}

	@Test
	void putVaDeleteKhongCanBodyTraVe() {
		expectToken("1");
		server.expect(requestTo(BASE + "/hotel/rooms/9"))
				.andExpect(method(HttpMethod.PUT))
				.andExpect(content().json("{\"room_no\":\"501\",\"room_status\":\"MAINTENANCE\"}"))
				.andRespond(withSuccess());
		server.expect(requestTo(BASE + "/hotel/rooms/9"))
				.andExpect(method(HttpMethod.DELETE))
				.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body("""
						{"error_code":-2292,"error_message":"ORA-02292: integrity constraint violated"}"""));

		record RoomInput(String roomNo, String roomStatus) {
		}
		client.put(new RoomInput("501", "MAINTENANCE"), "/rooms/{id}", 9);
		assertThatThrownBy(() -> client.delete("/rooms/{id}", 9))
				.isInstanceOfSatisfying(OrdsException.class, e -> assertThat(e.oraCode()).isEqualTo(2292));
		server.verify();
	}

}
