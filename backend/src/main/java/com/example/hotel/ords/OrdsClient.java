package com.example.hotel.ords;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * Gọi module ORDS "hotel". JSON hai chiều dùng snake_case giống tên cột Oracle.
 * Lấy token OAuth2 client credentials khi cần và giữ đến gần lúc hết hạn.
 */
@Component
public class OrdsClient {

	/** Bọc danh sách của handler collection: {"items": [...], ...}. */
	public record Items<T>(List<T> items) {
	}

	private record ErrorBody(Integer errorCode, String errorMessage) {
	}

	private record TokenResponse(String accessToken, Long expiresIn) {
	}

	private record Token(String value, Instant expiresAt) {
	}

	/** Token bị ORDS từ chối, lấy token mới rồi gọi lại một lần. */
	private static final class TokenRejected extends RuntimeException {
	}

	private static final JsonMapper MAPPER = JsonMapper.builder()
			.propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.build();

	private final OrdsProperties props;
	private final RestClient http;
	private Token token;

	@Autowired
	public OrdsClient(OrdsProperties props) {
		this(props, RestClient.builder());
	}

	OrdsClient(OrdsProperties props, RestClient.Builder builder) {
		this.props = props;
		this.http = builder
				.messageConverters(list -> list.addFirst(new JacksonJsonHttpMessageConverter(MAPPER)))
				.build();
	}

	public <T> T get(ParameterizedTypeReference<T> type, String path, Object... uriVars) {
		return withToken(() -> http.get()
				.uri(props.moduleUrl() + path, uriVars)
				.headers(this::authorize)
				.retrieve()
				.onStatus(HttpStatusCode::isError, OrdsClient::raise)
				.body(type));
	}

	public <T> T post(Object body, Class<T> type, String path, Object... uriVars) {
		return withToken(() -> http.post()
				.uri(props.moduleUrl() + path, uriVars)
				.headers(this::authorize)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.onStatus(HttpStatusCode::isError, OrdsClient::raise)
				.body(type));
	}

	public void post(Object body, String path, Object... uriVars) {
		withToken(() -> http.post()
				.uri(props.moduleUrl() + path, uriVars)
				.headers(this::authorize)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.onStatus(HttpStatusCode::isError, OrdsClient::raise)
				.toBodilessEntity());
	}

	private <T> T withToken(Supplier<T> call) {
		try {
			return call.get();
		} catch (TokenRejected e) {
			synchronized (this) {
				token = null;
			}
			try {
				return call.get();
			} catch (TokenRejected again) {
				throw new OrdsException(401, null, "ORDS từ chối quyền truy cập, kiểm tra privilege và client OAuth2");
			}
		}
	}

	private void authorize(HttpHeaders headers) {
		if (props.authEnabled()) {
			headers.setBearerAuth(currentToken());
		}
	}

	private synchronized String currentToken() {
		if (token == null || Instant.now().isAfter(token.expiresAt())) {
			TokenResponse res = http.post()
					.uri(props.tokenUrl())
					.headers(h -> h.setBasicAuth(props.clientId(), props.clientSecret()))
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body("grant_type=client_credentials")
					.retrieve()
					.onStatus(HttpStatusCode::isError, (req, rs) -> {
						throw new OrdsException(rs.getStatusCode().value(), null,
								"ORDS từ chối cấp token, kiểm tra ORDS_CLIENT_ID và ORDS_CLIENT_SECRET");
					})
					.body(TokenResponse.class);
			long ttl = res.expiresIn() == null ? 300 : res.expiresIn();
			token = new Token(res.accessToken(), Instant.now().plusSeconds(Math.max(ttl - 60, 30)));
		}
		return token.value();
	}

	private static void raise(HttpRequest req, ClientHttpResponse res) throws IOException {
		int status = res.getStatusCode().value();
		if (status == 401) {
			throw new TokenRejected();
		}
		ErrorBody err = null;
		byte[] raw = res.getBody().readAllBytes();
		try {
			err = MAPPER.readValue(raw, ErrorBody.class);
		} catch (RuntimeException ignored) {
			// Body không phải JSON lỗi của handler (trang lỗi mặc định của ORDS).
		}
		if (err != null && err.errorCode() != null) {
			throw new OrdsException(status, err.errorCode(), err.errorMessage());
		}
		throw new OrdsException(status, null, "ORDS trả HTTP " + status + " cho " + req.getURI().getPath());
	}

}
